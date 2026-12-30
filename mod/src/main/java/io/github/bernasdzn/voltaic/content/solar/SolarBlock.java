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
package io.github.bernasdzn.voltaic.content.solar;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One square metre of solar cells (see {@link SolarPanelDevice}). Panels put down side by side join into a row, each one's
 * &minus; to the next one's +, up to {@link #MOST_IN_A_ROW}; put down while sneaking, a panel stays on its own.
 */
public abstract class SolarBlock extends Block implements IBE<SolarPanelBlockEntity>, ElectricalBlock, PlacedBlock {
    /** The side with the terminals, which a tilted panel leans towards. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Whether it is joined to the panel beside its + (counterclockwise of its front), and beside its &minus;. */
    public static final BooleanProperty PLUS = BooleanProperty.create("plus"), MINUS = BooleanProperty.create("minus");
    /** Its bypass diodes are gone. */
    public static final BooleanProperty BURNT = BooleanProperty.create("burnt");

    /** Panels that join by themselves: 370 V, and no more than a Solar Charger stands on the coldest morning. */
    public static final int MOST_IN_A_ROW = 10;

    protected SolarBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PLUS, false).setValue(MINUS, false)
            .setValue(BURNT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PLUS, MINUS, BURNT);
    }

    /** Where its face is; {@code angle}: how far a tracker has turned towards its front, radians. */
    public abstract SolarPlane plane(BlockState state, double angle);

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }

    // ---- rows ----------------------------------------------------------------------

    /** The way to the next panel of the row, past the &minus; or the +. */
    public static Direction side(BlockState state, boolean minus) {
        Direction f = state.getValue(FACING);
        return minus ? f.getClockWise() : f.getCounterClockWise();
    }

    static BooleanProperty flag(boolean minus) {
        return minus ? MINUS : PLUS;
    }

    /** Whether two panels side by side stand alike, so that their straps meet. */
    protected boolean alike(BlockState a, BlockState b) {
        return b.is(this) && a.is(this) && a.getValue(FACING) == b.getValue(FACING);
    }

    /** Whether the panel at {@code pos} is joined to its neighbour past its &minus; or its +. */
    static boolean joined(BlockGetter level, BlockPos pos, BlockState state, boolean minus) {
        if (!state.getValue(flag(minus))) {
            return false;
        }
        BlockState other = level.getBlockState(pos.relative(side(state, minus)));
        return ((SolarBlock) state.getBlock()).alike(state, other) && other.getValue(flag(!minus));
    }

    /** The panels of the row of the one at {@code pos}, from its + end to its &minus; end. */
    public static List<BlockPos> row(BlockGetter level, BlockPos pos) {
        List<BlockPos> out = new ArrayList<>(List.of(pos.immutable()));
        for (boolean minus : new boolean[] {false, true}) {
            BlockPos at = pos;
            BlockState state = level.getBlockState(at);
            while (out.size() < 64 && state.getBlock() instanceof SolarBlock && joined(level, at, state, minus)) {
                at = at.relative(side(state, minus));
                state = level.getBlockState(at);
                out.add(minus ? out.size() : 0, at);
            }
        }
        return out;
    }

    /** Joins {@code state}, about to stand at {@code pos}, to the ends of the rows beside it. */
    private BlockState join(LevelAccessor level, BlockPos pos, BlockState state) {
        state = state.setValue(PLUS, false).setValue(MINUS, false);
        int length = 1;
        for (boolean minus : new boolean[] {false, true}) {
            BlockPos at = pos.relative(side(state, minus));
            BlockState other = level.getBlockState(at);
            if (alike(state, other) && !other.getValue(flag(!minus))) {
                int more = row(level, at).size();
                if (length + more <= MOST_IN_A_ROW) {
                    length += more;
                    state = state.setValue(flag(minus), true);
                }
            }
        }
        return state;
    }

    /** How one put down on its own stands. */
    protected abstract BlockState fresh(BlockPlaceContext context);

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (context.getPlayer() != null && context.getPlayer().isShiftKeyDown()) {
            return fresh(context);
        }
        // like a panel beside it, one of the row's own ends first
        BlockState like = null;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState other = level.getBlockState(pos.relative(d));
            if (other.is(this) && (like == null || other.getValue(FACING).getAxis() != d.getAxis())) {
                like = other;
            }
        }
        return join(level, pos, like == null ? fresh(context) : like.setValue(BURNT, false));
    }

    /** A join holds as long as both sides have it. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbour, LevelAccessor level, BlockPos pos,
                                     BlockPos neighbourPos) {
        for (boolean minus : new boolean[] {false, true}) {
            if (direction == side(state, minus)) {
                return state.setValue(flag(minus), alike(state, neighbour) && neighbour.getValue(flag(!minus)));
            }
        }
        return state;
    }

    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction clicked) {
        return placement().wrench(state, clicked); // (and then joined anew)
    }

    @Override
    public BlockState updateAfterWrenched(BlockState turned, UseOnContext context) {
        return join(context.getLevel(), context.getClickedPos(), turned);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return placement().rotate(state, rotation);
    }

    /** In a mirror the row runs the other way. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) {
            return state;
        }
        return placement().mirror(state, mirror).setValue(PLUS, state.getValue(MINUS)).setValue(MINUS, state.getValue(PLUS));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    // ---- the circuit ----------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        SolarPanelDevice d = new SolarPanelDevice(id);
        Vec3 n = plane(state, 0).normal(state.getValue(FACING));
        d.setAspect(n.x, n.y, n.z);
        return d;
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return terminalAnchor(state, 0).add(terminalAnchor(state, 1)).scale(0.5);
    }

    /** On the foot of its frame, in front (art/tools/kit/solar.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return placement().pixel(state, terminal == 0 ? 3 : 13, 2, 0);
    }

    @Override
    @Nullable
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return state.getValue(FACING);
    }

    // ---- by hand --------------------------------------------------------------------

    /** New bypass diodes for a burnt one. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (state.getValue(BURNT) && stack.is(VoltaicItems.component(BoardDesign.Kind.SCHOTTKY))) {
            if (!level.isClientSide) {
                stack.consume(1, player);
                withBlockEntityDo(level, pos, SolarPanelBlockEntity::mend);
                level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.5f, 1.4f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    // ---- what it shows --------------------------------------------------------------

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The light on it: 15 is a clear day at noon. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(SolarPanelBlockEntity::comparatorLevel).orElse(0);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(BURNT) && random.nextInt(4) == 0) {
            Vec3 at = placement().toBlock(state, plane(state, 0).at(random.nextDouble(), random.nextDouble() * 2 - 1))
                .add(Vec3.atLowerCornerOf(pos));
            level.addParticle(ParticleTypes.SMOKE, at.x, at.y + 0.05, at.z, 0, 0.02, 0);
        }
    }

    @Override
    public Class<SolarPanelBlockEntity> getBlockEntityClass() {
        return SolarPanelBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends SolarPanelBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.SOLAR_PANEL.get();
    }
}
