/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.bernasdzn.voltaic.content.radio;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A horn loudspeaker: an 8 ohm voice coil on a driver behind a flared brass horn. Whatever
 * current the grid puts through the coil, it plays, out of the horn's mouth (the front),
 * loud enough to carry across a town square: a function generator's tone, mains hum, an
 * alternator's whine. Rated 10 W; held far over that the coil burns open.
 *
 * <p>It stands on a floor on its base plate, hangs on a wall on a bracket behind the driver (the
 * horn pointing out of the wall), or hangs from a ceiling on a rod: the same horn in the same
 * place each time, so its posts and mouth don't move ({@link Placement#UPRIGHT}).
 *
 * <p>Boards swap values with the grid once a tick, so a board's audio comes out of the
 * speaker or headphones on the board itself, not through the grid to a horn.
 */
public class HornSpeakerBlock extends Block implements IBE<HornSpeakerBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    public static final EnumProperty<AttachFace> FACE = Placement.FACE;
    public static final double IMPEDANCE = 8;
    public static final double RATED_WATTS = 10;
    /** The coil power at full volume. */
    public static final double LOUD_WATTS = 1;

    /** Terminal posts on the casing top, model pixels (art/tools/create_style/gen_radio.py). */
    private static final Vec3 POST_POS = new Vec3(5, 14.75, 13);
    private static final Vec3 POST_NEG = new Vec3(11, 14.75, 13);
    /** The middle of the horn's mouth, where the sound comes from. */
    static final Vec3 MOUTH = new Vec3(8, 8, 0.5);

    /** The horn, driver and posts, whatever the mount. */
    private static final double[][] HORN = {
        {3, 1, 10, 13, 13, 16},
        {1, 1, 0, 15, 15, 3},
        {3, 3, 3, 13, 13, 8},
        {5, 5, 8, 11, 11, 10},
        {3.75, 13, 11.75, 12.25, 14.75, 14.25}};
    private static final Placement.ShapeCache FLOOR_SHAPES = shapes(new double[] {1.5, 0, 0.5, 14.5, 1, 16});
    private static final Placement.ShapeCache WALL_SHAPES = shapes(new double[] {4, 3, 15.5, 12, 11, 16});
    private static final Placement.ShapeCache CEILING_SHAPES = shapes(new double[] {7.25, 13, 11.5, 8.75, 16, 13},
        new double[] {6, 15.5, 10, 10, 16, 14.5});

    private static Placement.ShapeCache shapes(double[]... mount) {
        double[][] all = java.util.Arrays.copyOf(HORN, HORN.length + mount.length);
        System.arraycopy(mount, 0, all, HORN.length, mount.length);
        return new Placement.ShapeCache(Placement.UPRIGHT, all);
    }

    public HornSpeakerBlock(Properties properties) {
        super(properties);
        // on the floor by default: horns from older saves stood on their base plate
        registerDefaultState(Placement.UPRIGHT.defaults(defaultBlockState()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FACE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // on a floor or ceiling the horn faces the player who places it; on a wall it points out of it
        return Placement.UPRIGHT.place(defaultBlockState(), context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> FLOOR_SHAPES.get(state);
            case WALL -> WALL_SHAPES.get(state);
            case CEILING -> CEILING_SHAPES.get(state);
        };
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new LoudspeakerDevice(id, IMPEDANCE, RATED_WATTS, LOUD_WATTS, false);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Placement.UPRIGHT.pixel(state, 8, 14.75, 13);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Vec3 p = terminal % 2 == 0 ? POST_POS : POST_NEG;
        return Placement.UPRIGHT.pixel(state, p.x, p.y, p.z);
    }

    @Override
    public Class<HornSpeakerBlockEntity> getBlockEntityClass() {
        return HornSpeakerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends HornSpeakerBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.HORN_SPEAKER.get();
    }

    @Override
    public Placement placement() {
        return Placement.UPRIGHT;
    }
}
