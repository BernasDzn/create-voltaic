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
package io.github.bernasdzn.voltaic.content.railway;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.wire.WireConnectorBlockEntity;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.util.Facing;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Holds the contact wire over a track: an arm that reaches out from a mast or a wall, a block and a half, or a drop
 * from a beam or a tunnel's roof. {@link #FACING} is the way it points. Its one terminal is the clamp on the contact
 * wire, which ordinary wire goes on too: that is how a line is fed.
 */
public class CatenaryBracketBlock extends Block implements IBE<WireConnectorBlockEntity>, ElectricalBlock {
    /** Down, or away from the wall. */
    public static final DirectionProperty FACING = DirectionProperty.create("facing", d -> d != Direction.UP);
    /** The clamp, in the model that points north (its foot at z = 16), and in the one that hangs. */
    private static final Vec3 ON_ARM = new Vec3(8 / 16.0, 3 / 16.0, -8 / 16.0), ON_DROP = new Vec3(8 / 16.0, 3 / 16.0, 8 / 16.0);
    /** From the contact wire up to the wire that carries it, blocks. */
    public static final double CARRIER = 8 / 16.0;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.DOWN, box(5, 2, 5, 11, 16, 11));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Vec3 a = Facing.rotate(new Vec3(5 / 16.0, 2 / 16.0, 0), d), b = Facing.rotate(new Vec3(11 / 16.0, 1, 1), d);
            SHAPES.put(d, Shapes.box(Math.min(a.x, b.x), a.y, Math.min(a.z, b.z), Math.max(a.x, b.x), b.y, Math.max(a.z, b.z)));
        }
    }

    public CatenaryBracketBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (context.getClickedFace() != Direction.UP) {
            BlockState s = defaultBlockState().setValue(FACING, context.getClickedFace());
            if (s.canSurvive(context.getLevel(), context.getClickedPos())) {
                return s;
            }
        }
        for (Direction d : context.getNearestLookingDirections()) {
            if (d != Direction.DOWN) {
                BlockState s = defaultBlockState().setValue(FACING, d.getOpposite());
                if (s.canSurvive(context.getLevel(), context.getClickedPos())) {
                    return s;
                }
            }
        }
        return null;
    }

    /** Anything with something solid in the middle of its side holds it: a wall, a fence post, a girder. */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction out = state.getValue(FACING);
        BlockPos on = pos.relative(out.getOpposite());
        return canSupportCenter(level, on, out) || !level.getBlockState(on).getCollisionShape(level, on).isEmpty()
            && com.simibubi.create.AllBlocks.METAL_GIRDER.has(level.getBlockState(on));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos,
                                     BlockPos neighbourPos) {
        return direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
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
        return new JunctionDevice(id);
    }

    @Override
    public boolean hasTerminal(BlockState state, int terminal) {
        return terminal == 0;
    }

    @Nullable
    @Override
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return null; // a clamp: wires go through it
    }

    @Override
    public double terminalWidth(BlockState state, int terminal) {
        return 5;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        Direction d = state.getValue(FACING);
        return d == Direction.DOWN ? ON_DROP : Facing.rotate(ON_ARM, d);
    }

    @Override
    public int terminalTint(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return TINT_INLINE;
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return "voltaic.terminal.contact_wire";
    }

    @Override
    public Class<WireConnectorBlockEntity> getBlockEntityClass() {
        return WireConnectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends WireConnectorBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CATENARY_BRACKET.get();
    }
}
