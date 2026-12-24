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
package io.github.bernasdzn.voltaic.content.capacitor;

import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.util.Dial;
import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A rack of oil-filled power capacitors on the 2400 V distribution, in four switched
 * steps of 5 kVAr. Their leading current cancels the lagging current of motors and the
 * arc furnace, so the alternator and the cables carry real power instead of vars, and
 * the voltage at the far end holds up. Hold and drag on it to pick how many steps are in; a
 * redstone signal (from a relay, say) overrides it, one step per quarter of the signal.
 * A step that has just come out stays out until its bleeder has drained it.
 */
public class CapacitorBankBlock extends Block implements IBE<CapacitorBankBlockEntity>, ElectricalBlock, PlacedBlock,
    Tunable {
    public static final double RATED_VOLTAGE = 2400;
    public static final double RATED_HZ = 50;
    public static final double STEP_VAR = 5000;
    public static final int MAX_STEPS = 4;

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty STEPS = IntegerProperty.create("steps", 0, MAX_STEPS);

    public CapacitorBankBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(STEPS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STEPS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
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
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof ElectricalTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    public Dial dial(BlockState state, Level level, BlockPos pos, int part) {
        return getBlockEntityOptional(level, pos).map(be -> Dial.onRelease(Tunable.title("capacitor_bank"), MAX_STEPS,
            be.setting(), i -> Component.translatable("voltaic.tuning.capacitor_bank.steps", i,
                Numbers.of(i * STEP_VAR, "VAr")))).orElse(null);
    }

    @Override
    public void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step) {
        getBlockEntityOptional(level, pos).ifPresent(be -> be.setSetting(step));
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new CapacitorBankDevice(id, RATED_VOLTAGE, RATED_HZ, STEP_VAR, MAX_STEPS);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // between the two back bushings on the lid (art/tools/create_style)
        return Placement.HORIZONTAL.pixel(state, 8, 18.75, 11);
    }

    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        return Placement.HORIZONTAL.pixel(state, terminal == 0 ? 5 : 11, 18.75, 11);
    }

    /** A metal frame round its windings: its earth terminal is on the side of the plinth, at the back. */
    @Override
    public double frameRating(BlockState state) {
        return RATED_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Placement.HORIZONTAL.pixel(state, 0, 1.5, 13);
    }

    @Override
    public Class<CapacitorBankBlockEntity> getBlockEntityClass() {
        return CapacitorBankBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CapacitorBankBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.CAPACITOR_BANK.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
