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
package io.github.bernasdzn.voltaic.content.bus;

import com.simibubi.create.content.equipment.wrench.IWrenchable;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A duct with all the wires of a bus in it, from one cabinet to the next. It joins whatever has a bus beside it, as a
 * pipe does.
 */
public class BusDuctBlock extends Block implements BusBlock, IWrenchable {
    /** Which sides it goes on to. */
    public static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;
    private static final double LOW = 5, HIGH = 11;
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class);
    private static final VoxelShape CORE = Block.box(LOW, LOW, LOW, HIGH, HIGH, HIGH);

    static {
        for (Direction d : Direction.values()) {
            double[] a = {LOW, LOW, LOW}, b = {HIGH, HIGH, HIGH};
            int axis = d.getAxis().ordinal();
            if (d.getAxisDirection() == Direction.AxisDirection.POSITIVE) {
                a[axis] = HIGH;
                b[axis] = 16;
            } else {
                a[axis] = 0;
                b[axis] = LOW;
            }
            ARMS.put(d, Block.box(a[0], a[1], a[2], b[0], b[1], b[2]));
        }
    }

    private final Map<BlockState, VoxelShape> shapes;

    public BusDuctBlock(Properties properties) {
        super(properties);
        BlockState none = defaultBlockState();
        for (BooleanProperty side : SIDES.values()) {
            none = none.setValue(side, false);
        }
        registerDefaultState(none);
        shapes = getShapeForEachState(state -> {
            VoxelShape s = CORE;
            for (Direction d : Direction.values()) {
                s = state.getValue(SIDES.get(d)) ? Shapes.or(s, ARMS.get(d)) : s;
            }
            return s;
        });
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction d : Direction.values()) {
            state = state.setValue(SIDES.get(d), BusBlock.joined(state, d, context.getLevel().getBlockState(context.getClickedPos().relative(d))));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        return state.setValue(SIDES.get(side), BusBlock.joined(state, side, beside));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction d : Direction.values()) {
            turned = turned.setValue(SIDES.get(rotation.rotate(d)), state.getValue(SIDES.get(d)));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = state;
        for (Direction d : Direction.values()) {
            turned = turned.setValue(SIDES.get(mirror.mirror(d)), state.getValue(SIDES.get(d)));
        }
        return turned;
    }

    @Override
    public boolean busAt(BlockState state, Direction side) {
        return true;
    }

    @Override
    public boolean carriesBus() {
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        BusBlock.changed(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        BusBlock.changed(level, pos);
    }
}
