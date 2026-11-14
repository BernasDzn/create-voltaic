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
package io.github.bernasdzn.voltaic.content.battery;

import io.github.bernasdzn.voltaic.util.PlacedBlock;
import io.github.bernasdzn.voltaic.util.Placement;

import com.simibubi.create.foundation.block.IBE;
import io.github.bernasdzn.voltaic.VoltaicBlockEntityTypes;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.util.Facing;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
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
import net.minecraft.world.phys.Vec3;

/**
 * A 120 V lead-acid battery: sixty cells in an oak crate. Batteries placed one behind the
 * other with the same facing are strapped together in parallel by busbars, forming a bank.
 * The charge travels with the item when the battery is broken.
 */
public class BatteryBlock extends Block implements IBE<BatteryBlockEntity>, ElectricalBlock, PlacedBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public static final double NOMINAL_VOLTAGE = 120;
    public static final double CAPACITY_AH = 40;
    /** Sixty cells at about 4 m&Omega; each. */
    public static final double INTERNAL_RESISTANCE = 0.25;
    /** Charge of a freshly crafted battery. */
    public static final double NEW_CHARGE = 0.5;
    /** Item data key holding the state of charge. */
    public static final String CHARGE_KEY = "VoltaicCharge";

    public BatteryBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // terminals face the player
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
    public Device createDevice(long id, BlockState state) {
        return new BatteryDevice(id, NOMINAL_VOLTAGE, CAPACITY_AH, INTERNAL_RESISTANCE, NEW_CHARGE);
    }

    /** The red (+) and black (-) terminal caps. */
    @Override
    public Vec3 terminalAnchor(BlockState state, int terminal) {
        Direction facing = state.getValue(FACING);
        return terminal == 0 ? Facing.pixel(5, 16, 4.5, facing) : Facing.pixel(11, 16, 4.5, facing);
    }

    @Override
    public Vec3 portAnchor(BlockState state, int port) {
        // between the red and black terminal caps
        return Facing.pixel(8, 15.5, 4.5, state.getValue(FACING));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(BatteryBlockEntity::comparatorLevel).orElse(0);
    }

    /** The charge stored on a battery item, or {@link #NEW_CHARGE}. */
    public static double chargeOf(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            if (tag.contains(CHARGE_KEY)) {
                return tag.getDouble(CHARGE_KEY);
            }
        }
        return NEW_CHARGE;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("voltaic.battery.tooltip.rating",
            String.format(Locale.ROOT, "%.0f", NOMINAL_VOLTAGE),
            String.format(Locale.ROOT, "%.0f", CAPACITY_AH)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltaic.battery.tooltip.charge",
            String.format(Locale.ROOT, "%.0f", chargeOf(stack) * 100)).withStyle(ChatFormatting.GOLD));
    }

    @Override
    public Class<BatteryBlockEntity> getBlockEntityClass() {
        return BatteryBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends BatteryBlockEntity> getBlockEntityType() {
        return VoltaicBlockEntityTypes.BATTERY.get();
    }

    @Override
    public Placement placement() {
        return Placement.HORIZONTAL;
    }
}
