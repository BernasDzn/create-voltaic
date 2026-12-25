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
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A direction-finding loop: four turns of copper on a wooden frame that turns on a brass
 * turntable. Wire its + post to a board's aerial post and its - post back to the board's
 * earth post, and tune the loop with a capacitor across those posts: the loop is the tuned
 * circuit's coil.
 *
 * <p>A loop hears a station loudest edge-on and not at all face-on, so turning the frame
 * until a station fades away points its face (the null, shown by the pointer) straight at
 * the transmitter, or straight away from it. Two loops some way apart, each on its null,
 * cross at the transmitter. Hold right-click on it and drag to
 * turn the frame.
 *
 * <p>Next to a mast and wire the loop is a poor aerial (a few millimetres of effective
 * height), so it wants a sensitive receiver and a station not too far off. A flat-top
 * transmitting aerial's horizontal wire blurs the nulls, as on real loops; a plain vertical
 * gives sharp ones.
 */
public class LoopAerialBlock extends Block implements IBE<LoopAerialBlockEntity>, ElectricalBlock, PlacedBlock,
    Tunable {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Copper resistance of the turns at DC, ohms (the grid sees the loop as this between its posts). */
    public static final double DC_OHMS = 0.2;

    /** Terminal posts on the base, model pixels (art/tools/kit). */
    private static final Vec3 POST_POS = new Vec3(4, 5, 2.5);
    private static final Vec3 POST_NEG = new Vec3(12, 5, 2.5);

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL,
        new double[] {1, 0, 1, 15, 2, 15},
        new double[] {4, 2, 4, 12, 3, 12},
        new double[] {2.5, 2, 1, 5.5, 5, 4},
        new double[] {10.5, 2, 1, 13.5, 5, 4},
        new double[] {7, 3, 7, 9, 16, 9});

    public LoopAerialBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // the frame stands two blocks tall: it needs the block above clear
        if (!context.getLevel().getBlockState(context.getClickedPos().above()).canBeReplaced()) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
        return SHAPES.get(state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Its bearing, a degree at a time. */
    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> new Dial(0, Tunable.title("loop_aerial"), 359, be.bearing(),
            i -> Component.literal(i + "\u00b0"), true, true)).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setBearing(step));
    }

    @Override
    public void preview(BlockState state, Level level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setBearing(step));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ResistorDevice(id, DC_OHMS);
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 2;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Placement.HORIZONTAL.pixel(state, 8, 5, 2.5);
    }

    @Override
    public net.minecraft.core.Direction terminalDirection(net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos, BlockState state, int terminal) {
        return net.minecraft.core.Direction.UP;
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Vec3 p = terminal % 2 == 0 ? POST_POS : POST_NEG;
        return Placement.HORIZONTAL.pixel(state, p.x, p.y, p.z);
    }

    @Override
    public Class<LoopAerialBlockEntity> getBlockEntityClass() {
        return LoopAerialBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LoopAerialBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LOOP_AERIAL.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
