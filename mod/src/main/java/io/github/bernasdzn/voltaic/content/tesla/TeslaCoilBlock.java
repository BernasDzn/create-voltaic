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
package io.github.bernasdzn.voltaic.content.tesla;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.multiblock.MultiblockController;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.Facing;
import io.github.bernasdzn.voltaic.util.Tunable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The foot of a Tesla coil, 3 x 3: its high-voltage supply, the tank capacitor, a wheel of electrodes on a shaft from behind,
 * and the flat spiral of the primary. {@link SecondaryWindingBlock Windings} and a {@link ToroidBlock toroid} go on its
 * middle. The shaft's speed is how often it sparks, and so its power and the note it sings; the dial is the primary's
 * tap, which has to match the height of the winding. A redstone signal stops it.
 */
public class TeslaCoilBlock extends HorizontalKineticBlock implements IBE<TeslaCoilBlockEntity>, ElectricalBlock, MultiblockController, Tunable {
    /** Turns of the primary to a step of the dial. */
    public static final double STEP = 0.1;
    private static final List<int[]> FRAMES = new ArrayList<>();

    static {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                // the middle at the back is left to the shaft
                if (x != 0 || z == -1) {
                    FRAMES.add(new int[] {x, 0, z});
                }
            }
        }
    }

    public TeslaCoilBlock(Properties properties) {
        super(properties);
    }

    @Override
    public List<int[]> frameOffsets() {
        return FRAMES;
    }

    @Override
    public Direction facing(BlockState state) {
        return state.getValue(HORIZONTAL_FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        return hasRoom(context.getLevel(), context.getClickedPos(), facing) ? defaultBlockState().setValue(HORIZONTAL_FACING, facing) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            placeFrames(level, pos, state.getValue(HORIZONTAL_FACING), VoltaicBlocks.MACHINE_FRAME.get());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            removeFrames(level, pos, state.getValue(HORIZONTAL_FACING));
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(HORIZONTAL_FACING).getOpposite();
    }

    // ---- wiring -----------------------------------------------------------------------------

    @Override
    public Device createDevice(long id, BlockState state) {
        return new TeslaCoilDevice(id);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        return Facing.pixel(-8, 8, -16, facing(state));
    }

    /** On the front, to the reader's right of the wheel (art/tools/kit/tesla.py). */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Facing.pixel(terminal == 0 ? -5 : -11, 8, -16, facing(state));
    }

    @Override
    public Direction terminalDirection(BlockGetter level, BlockPos pos, BlockState state, int terminal) {
        return facing(state);
    }

    @Override
    public String terminalLabel(BlockState state, int terminal) {
        return terminal == 0 ? "voltaic.terminal.line_a" : "voltaic.terminal.line_b";
    }

    /** The foot of the winding is on the frame: this is the earth that the whole coil pushes against. */
    @Override
    public double frameRating(BlockState state) {
        return TeslaCoilDevice.VOLTS;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Facing.pixel(24, 8, -16, facing(state));
    }

    // ---- by hand ------------------------------------------------------------------------------

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.live(Tunable.title("primary_tap"), steps(), step(be.turns()),
            i -> Component.translatable("voltaic.tuning.primary_tap.value", String.format(Locale.ROOT, "%.1f", turns(i)),
                String.format(Locale.ROOT, "%.1f", TeslaCoilDevice.tankHertz(turns(i)) / 1000)))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        withBlockEntityDo(level, pos, be -> be.setTurns(turns(step)));
    }

    static int steps() {
        return (int) Math.round((CoilShape.MOST_TURNS - CoilShape.LEAST_TURNS) / STEP);
    }

    static int step(double turns) {
        return (int) Math.round((turns - CoilShape.LEAST_TURNS) / STEP);
    }

    static double turns(int step) {
        return CoilShape.LEAST_TURNS + step * STEP;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return wrenchTurn(state, context);
    }

    @Override
    public Class<TeslaCoilBlockEntity> getBlockEntityClass() {
        return TeslaCoilBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends TeslaCoilBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.TESLA_COIL.get();
    }
}
