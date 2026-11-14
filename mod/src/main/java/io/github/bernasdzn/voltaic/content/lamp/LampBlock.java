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
package io.github.bernasdzn.voltaic.content.lamp;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An incandescent lamp on a porcelain rose. It is a plain two-terminal load: one wire goes to
 * the red (+) post and one to the black (-) post. It mounts
 * on a ceiling (hanging), a floor (standing) or a wall (bracket); {@link #FACING} is the way
 * the bulb points, away from the mounting surface. Its light level follows the filament.
 */
public class LampBlock extends Block implements IBE<LampBlockEntity>, ElectricalBlock {
    public static final double RATED_VOLTAGE = 120;
    public static final double RATED_POWER = 60;

    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    public static final BooleanProperty LIT = BooleanProperty.create("lit");

    /** Terminal posts in the hanging model's pixels: + (red) at low x, - (black) at high x. */
    private static final Vec3 POST_POS = new Vec3(4.5, 13, 8);
    private static final Vec3 POST_NEG = new Vec3(11.5, 13, 8);
    private static final Vec3 PORT_MID = new Vec3(8, 13.25, 8);

    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.values()) {
            SHAPES.put(d, Shapes.or(shape(d, 3.5, 13, 3.5, 12.5, 16, 12.5), shape(d, 4, 4, 4, 12, 13, 12)));
        }
    }

    public LampBlock(Properties properties) {
        super(properties);
        // DOWN (hanging from a ceiling) is the default, so lamps from older saves keep their look
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.DOWN).setValue(LIGHT, 0)
            .setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIGHT, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace());
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        return canSupportCenter(level, pos.relative(facing.getOpposite()), facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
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
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new LampDevice(id, RATED_VOLTAGE, RATED_POWER);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return orient(PORT_MID, state.getValue(FACING));
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return orient(terminal % 2 == 1 ? POST_NEG : POST_POS, state.getValue(FACING));
    }

    /**
     * Maps a point in the hanging (FACING = DOWN) model, in pixels, to block units for
     * {@code facing}, matching the blockstate rotations: UP is x=180, SOUTH x=90, WEST
     * x=90 y=90, NORTH x=90 y=180, EAST x=90 y=270.
     */
    static Vec3 orient(Vec3 px, Direction facing) {
        double x = px.x / 16 - 0.5, y = px.y / 16 - 0.5, z = px.z / 16 - 0.5;
        if (facing == Direction.UP) {
            y = -y;
            z = -z;
        } else if (facing.getAxis().isHorizontal()) {
            double ny = z, nz = -y; // x=90
            y = ny;
            z = nz;
            int turns = switch (facing) {
                case WEST -> 1;
                case NORTH -> 2;
                case EAST -> 3;
                default -> 0;
            };
            for (int i = 0; i < turns; i++) { // y=90 each: north -> east
                double nx = -z;
                z = x;
                x = nx;
            }
        }
        return new Vec3(x + 0.5, y + 0.5, z + 0.5);
    }

    private static VoxelShape shape(Direction facing, double x1, double y1, double z1, double x2, double y2,
                                    double z2) {
        Vec3 a = orient(new Vec3(x1, y1, z1), facing);
        Vec3 b = orient(new Vec3(x2, y2, z2), facing);
        return Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
            Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }

    @Override
    public Class<LampBlockEntity> getBlockEntityClass() {
        return LampBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LampBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LAMP.get();
    }
}
