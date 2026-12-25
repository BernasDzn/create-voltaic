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

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.BusFitting;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IntSummaryStatistics;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import org.jetbrains.annotations.Nullable;

/**
 * A screen of coloured LEDs. Screens side by side with their fronts the same way are one, if they make a rectangle; a
 * bus may reach it at any side but the front.
 */
public class LedScreenBlock extends Block implements IBE<LedScreenBlockEntity>, PlacedBlock, BusBlock {
    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    /** Where its frame ends the picture, as one looks at it: on sides without another screen. */
    public static final BooleanProperty TOP = BooleanProperty.create("top"), BOTTOM = BooleanProperty.create("bottom"),
        LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right");

    /** A whole screen: its block at the top left as one looks at it, and how many blocks it is across and down. */
    public record Whole(BlockPos home, int across, int down) {}

    public LedScreenBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(TOP, true).setValue(BOTTOM, true)
            .setValue(LEFT, true).setValue(RIGHT, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TOP, BOTTOM, LEFT, RIGHT);
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    // ---- the frame round it -----------------------------------------------------------

    /** The way that is left for one who looks at a screen with its front to {@code facing}. */
    private static Direction left(Direction facing) {
        return facing.getClockWise();
    }

    @Nullable
    private static BooleanProperty edge(BlockState state, Direction side) {
        Direction facing = state.getValue(FACING);
        return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : side == left(facing) ? LEFT
            : side == left(facing).getOpposite() ? RIGHT : null;
    }

    private static boolean goesOn(BlockState state, BlockState other) {
        return other.getBlock() instanceof LedScreenBlock && other.getValue(FACING) == state.getValue(FACING);
    }

    private static BlockState framed(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BooleanProperty edge = edge(state, side);
            if (edge != null) {
                state = state.setValue(edge, !goesOn(state, level.getBlockState(pos.relative(side))));
            }
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = placement().place(defaultBlockState(), context);
        // one set against a screen goes on with it
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        if (against.getBlock() instanceof LedScreenBlock && edge(against, context.getClickedFace()) != null
            && (context.getPlayer() == null || !context.getPlayer().isShiftKeyDown())) {
            state = state.setValue(FACING, against.getValue(FACING));
        }
        return framed(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        BooleanProperty edge = edge(state, side);
        return edge == null ? state : state.setValue(edge, !goesOn(state, beside));
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction clicked) {
        return state.setValue(FACING, placement().wrench(state, clicked).getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return placement().rotate(state, rotation);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = placement().mirror(state, mirror);
        return mirror == Mirror.NONE ? turned : turned.setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    // ---- several that make one ----------------------------------------------------------

    /** The screens that hang together with the one at {@code pos}, or null if some of that isn't loaded or it is far too large. */
    @Nullable
    private static Set<BlockPos> together(Level level, BlockPos pos, BlockState state) {
        Set<BlockPos> all = new LinkedHashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        all.add(pos.immutable());
        next.add(pos.immutable());
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            for (Direction side : Direction.values()) {
                BlockPos beside = at.relative(side);
                if (edge(state, side) == null || all.contains(beside)) {
                    continue;
                }
                if (!level.isLoaded(beside) || all.size() > 4 * LedScreen.MOST_ACROSS * LedScreen.MOST_DOWN) {
                    return null;
                }
                if (goesOn(state, level.getBlockState(beside))) {
                    all.add(beside);
                    next.add(beside);
                }
            }
        }
        return all;
    }

    /** The screen that the block at {@code pos} is a part of, or null while what stands there makes none. */
    @Nullable
    public static Whole whole(Level level, BlockPos pos, BlockState state) {
        Set<BlockPos> all = together(level, pos, state);
        if (all == null) {
            return null;
        }
        Direction left = left(state.getValue(FACING));
        ToIntFunction<BlockPos> along = p -> p.getX() * left.getStepX() + p.getZ() * left.getStepZ();
        IntSummaryStatistics x = all.stream().mapToInt(along).summaryStatistics(), y = all.stream().mapToInt(BlockPos::getY).summaryStatistics();
        int across = x.getMax() - x.getMin() + 1, down = y.getMax() - y.getMin() + 1;
        if (all.size() != across * down || across > LedScreen.MOST_ACROSS || down > LedScreen.MOST_DOWN) {
            return null;
        }
        BlockPos home = pos.atY(y.getMax()).relative(left, x.getMax() - along.applyAsInt(pos));
        return new Whole(home, across, down);
    }

    // ---- the bus -------------------------------------------------------------------------

    @Override
    public boolean busAt(BlockState state, Direction side) {
        return side != state.getValue(FACING);
    }

    @Override
    public Fitted fitted(Level level, BlockPos pos, BlockState state) {
        Whole w = whole(level, pos, state);
        return w == null ? null : new Fitted(w.home, new BusFitting.Screen(w.across, w.down));
    }

    /** Has the bus look again at every screen that hangs together with one at or beside {@code pos}. */
    static void changed(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        BusBlock.changed(level, pos);
        Set<BlockPos> done = new LinkedHashSet<>();
        for (int i = -1; i < 6; i++) {
            BlockPos at = i < 0 ? pos : pos.relative(Direction.from3DDataValue(i));
            if (done.contains(at) || !level.isLoaded(at) || !(level.getBlockState(at).getBlock() instanceof LedScreenBlock)) {
                continue;
            }
            Set<BlockPos> all = together(level, at, level.getBlockState(at));
            if (all != null) {
                all.forEach(p -> BusBlock.changed(level, p));
                done.addAll(all);
            }
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        changed(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        IBE.onRemove(state, level, pos, now);
        changed(level, pos);
    }

    @Override
    public Class<LedScreenBlockEntity> getBlockEntityClass() {
        return LedScreenBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends LedScreenBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.LED_SCREEN.get();
    }
}
