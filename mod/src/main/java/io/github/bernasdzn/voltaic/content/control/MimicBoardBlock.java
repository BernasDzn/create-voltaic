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
package io.github.bernasdzn.voltaic.content.control;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.content.control.ControlView.Unit;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IntSummaryStatistics;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A piece of the control room's wall. Boards that make a rectangle are one, and show what the {@linkplain ControlCabinetBlock cabinet}
 * knows that touches it: the network as one line, with every breaker, machine and reading. Touching a breaker chooses it, touching it
 * again works it; a machine's knob is turned by holding on it and dragging.
 */
public class MimicBoardBlock extends Block implements IBE<MimicBoardBlockEntity>, PlacedBlock, Tunable {
    public static final DirectionProperty FACING = Placement.HORIZONTAL_FACING;
    /** Where its frame ends it, as one looks at it: on sides without another board. */
    public static final BooleanProperty TOP = BooleanProperty.create("top"), BOTTOM = BooleanProperty.create("bottom"),
        LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right");
    public static final int MOST_ACROSS = 14, MOST_DOWN = 8;
    /** How far its face is behind the front of its block, pixels. */
    public static final double FACE = 8;

    private static final Placement.ShapeCache SHAPES = new Placement.ShapeCache(Placement.HORIZONTAL, new double[] {0, 0, 7, 16, 16, 16});

    /** A whole board: its block at the top left as one looks at it, and how many blocks it is across and down. */
    public record Whole(BlockPos home, int across, int down) {}

    public MimicBoardBlock(Properties properties) {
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

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state);
    }

    // ---- the frame round it -----------------------------------------------------------

    /** The way that is left for one who looks at a board with its front to {@code facing}. */
    static Direction left(Direction facing) {
        return facing.getClockWise();
    }

    @Nullable
    private static BooleanProperty edge(BlockState state, Direction side) {
        Direction left = left(state.getValue(FACING));
        return side == Direction.UP ? TOP : side == Direction.DOWN ? BOTTOM : side == left ? LEFT : side == left.getOpposite() ? RIGHT : null;
    }

    private static boolean goesOn(BlockState state, BlockState other) {
        return other.getBlock() instanceof MimicBoardBlock && other.getValue(FACING) == state.getValue(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = placement().place(defaultBlockState(), context);
        // one set against a board, or its cabinet, goes on with it
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        boolean alone = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        if (!alone && (against.getBlock() instanceof MimicBoardBlock || against.getBlock() instanceof ControlCabinetBlock)
            && context.getClickedFace().getAxis() != against.getValue(FACING).getAxis()) {
            state = state.setValue(FACING, against.getValue(FACING));
        }
        for (Direction side : Direction.values()) {
            BooleanProperty edge = edge(state, side);
            if (edge != null) {
                state = state.setValue(edge, !goesOn(state, context.getLevel().getBlockState(context.getClickedPos().relative(side))));
            }
        }
        return state;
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

    /** The board that the block at {@code pos} is a part of, or null while what stands there makes no rectangle, or too large a one. */
    @Nullable
    public static Whole whole(Level level, BlockPos pos, BlockState state) {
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
                if (!level.isLoaded(beside) || all.size() > MOST_ACROSS * MOST_DOWN) {
                    return null;
                }
                if (goesOn(state, level.getBlockState(beside))) {
                    all.add(beside);
                    next.add(beside);
                }
            }
        }
        Direction left = left(state.getValue(FACING));
        ToIntFunction<BlockPos> along = p -> p.getX() * left.getStepX() + p.getZ() * left.getStepZ();
        IntSummaryStatistics x = all.stream().mapToInt(along).summaryStatistics(), y = all.stream().mapToInt(BlockPos::getY).summaryStatistics();
        int across = x.getMax() - x.getMin() + 1, down = y.getMax() - y.getMin() + 1;
        if (all.size() != across * down || across > MOST_ACROSS || down > MOST_DOWN) {
            return null;
        }
        return new Whole(pos.atY(y.getMax()).relative(left, x.getMax() - along.applyAsInt(pos)), across, down);
    }

    // ---- hands on it ------------------------------------------------------------------------

    /** The station drawn where {@code hit} is, on the board that the block at {@code pos} is a part of; 0: none. */
    private static int stationAt(BlockState state, Level level, BlockPos pos, Vec3 hit) {
        Whole w = whole(level, pos, state);
        if (w == null || !(level.getBlockEntity(w.home) instanceof MimicBoardBlockEntity home) || home.cabinet() == null) {
            return 0;
        }
        Direction facing = state.getValue(FACING), left = left(facing);
        Vec3 from = hit.subtract(Vec3.atCenterOf(w.home));
        double front = from.x * facing.getStepX() + from.z * facing.getStepZ();
        if (front < 0.5 - FACE / 16 - 0.1) {
            return 0; // its side or its back
        }
        double x = 16 * (0.5 - (from.x * left.getStepX() + from.z * left.getStepZ())), y = 16 * (0.5 - from.y);
        ControlView view = home.cabinet().view();
        BoardFit fit = BoardFit.of(w.across, w.down, view.drawing());
        int item = view.drawing().at(fit.unitX(x), fit.unitY(y));
        return item < 0 ? 0 : view.drawn(item).number;
    }

    @Nullable
    private static ControlCabinetBlockEntity cabinet(BlockState state, Level level, BlockPos pos) {
        Whole w = whole(level, pos, state);
        return w != null && level.getBlockEntity(w.home) instanceof MimicBoardBlockEntity home ? home.cabinet() : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int station = stationAt(state, level, pos, hit.getLocation());
        if (station == 0) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ControlCabinetBlockEntity be = cabinet(state, level, pos);
            if (be != null) {
                be.touch(station);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @Nullable
    public Dial dialAt(BlockState state, Level level, BlockPos pos, Vec3 hit) {
        int station = stationAt(state, level, pos, hit);
        return station == 0 ? null : dial(state, level, pos, station);
    }

    @Override
    @Nullable
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        ControlCabinetBlockEntity be = cabinet(state, level, pos);
        Unit u = be == null || !be.view().isOn() ? null : be.view().unit(part), t = u == null ? null : be.view().turned(u);
        if (t == null || !t.heard()) {
            return null;
        }
        Knob knob = t.knob();
        return new Dial(part, u.name(), t.reading().dialLast(), t.reading().dial(), i -> Component.literal(knob.text(i)), true, false);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        ControlCabinetBlockEntity be = cabinet(state, level, pos);
        if (be != null) {
            be.turn(part, step);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        IBE.onRemove(state, level, pos, now);
    }

    @Override
    public Class<MimicBoardBlockEntity> getBlockEntityClass() {
        return MimicBoardBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends MimicBoardBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.MIMIC_BOARD.get();
    }
}
