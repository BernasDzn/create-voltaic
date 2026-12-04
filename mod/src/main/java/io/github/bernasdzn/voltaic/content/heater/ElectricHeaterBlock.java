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
package io.github.bernasdzn.voltaic.content.heater;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalTool;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A resistance heater for Create's basins. It carries the blaze burner's heat level
 * property, so a basin above reads it exactly like a burner. Sneak-use with an empty
 * hand switches between the 2 kW heated coil and the 8 kW superheated coil.
 * <p>
 * It deliberately doesn't heat boilers: a steam engine turns heat into far more
 * shaft power than the heater consumes, which would make a perpetual motion loop.
 */
public class ElectricHeaterBlock extends Block implements IBE<ElectricHeaterBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty SUPERHEAT = BooleanProperty.create("superheat");

    public static final double RATED_VOLTAGE = 120;
    public static final double HEATED_WATTS = 2000;
    public static final double SUPERHEATED_WATTS = 8000;

    public ElectricHeaterBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(SUPERHEAT, false)
            .setValue(BlazeBurnerBlock.HEAT_LEVEL, HeatLevel.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SUPERHEAT, BlazeBurnerBlock.HEAT_LEVEL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // nameplate towards the player, terminals at the back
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

    /** Coil resistance for a mode: the rated power at the rated voltage. */
    public static double resistance(boolean superheat) {
        double watts = superheat ? SUPERHEATED_WATTS : HEATED_WATTS;
        return RATED_VOLTAGE * RATED_VOLTAGE / watts;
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
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        boolean superheat = !state.getValue(SUPERHEAT);
        if (level instanceof ServerLevel serverLevel) {
            level.setBlock(pos, state.setValue(SUPERHEAT, superheat), Block.UPDATE_ALL);
            if (LevelGrid.get(serverLevel).device(pos) instanceof ResistorDevice coil) {
                coil.setResistance(resistance(superheat));
            }
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6f, superheat ? 1.2f : 0.9f);
            player.displayClientMessage(Component.translatable(
                superheat ? "voltaic.heater.mode_superheated" : "voltaic.heater.mode_heated")
                .withStyle(ChatFormatting.GOLD), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Device createDevice(long id, BlockState state) {
        return new ResistorDevice(id, resistance(state.getValue(SUPERHEAT)));
    }

    /** The two studs under the terminal hood at the back. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(FACING);
        return terminal == 0 ? Facing.pixel(5, 8, 16, facing) : Facing.pixel(11, 8, 16, facing);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // between the two studs under the terminal hood at the back
        return Facing.pixel(8, 8, 16, state.getValue(FACING));
    }

    /** A metal frame round its windings: its earth terminal is on the back of the base, beside the terminals. */
    @Override
    public double frameRating(BlockState state) {
        return RATED_VOLTAGE;
    }

    @Override
    public Vec3 frameAnchor(BlockState state) {
        return Facing.pixel(13, 1, 16, state.getValue(FACING));
    }

    @Override
    public Class<ElectricHeaterBlockEntity> getBlockEntityClass() {
        return ElectricHeaterBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ElectricHeaterBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.ELECTRIC_HEATER.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
