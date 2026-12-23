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

import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class BatteryBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    /** Largest bank the goggles add up; bigger banks still work, they just read "64+". */
    private static final int MAX_BANK_SCAN = 64;

    /** State of charge, 0 to 1; mirrors the device so it can travel with the dropped item. */
    private double charge = BatteryBlock.NEW_CHARGE;
    /** Charge read from the placed item, applied once the device exists. */
    private double pendingCharge = -1;
    private int comparator;
    // readouts synced to the client
    private float voltage;
    private float current;
    private int bankSize = 1;
    private float bankCharge;

    public BatteryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (GridBlockEntityHelper.ensureDevice(this) instanceof BatteryDevice battery && pendingCharge >= 0) {
            battery.setStateOfCharge(pendingCharge);
            pendingCharge = -1;
        }
        joinBank(serverLevel);
    }

    /**
     * Straps this battery in parallel to the batteries directly in front and behind it with
     * the same facing: their terminals line up, so the busbars run straight back.
     */
    private void joinBank(ServerLevel serverLevel) {
        LevelGrid grid = LevelGrid.get(serverLevel);
        Direction facing = getBlockState().getValue(BatteryBlock.FACING);
        for (Direction d : new Direction[] {facing, facing.getOpposite()}) {
            BlockPos other = worldPosition.relative(d);
            if (!serverLevel.isLoaded(other)) {
                continue; // it joins from its side when its chunk loads
            }
            BlockState otherState = serverLevel.getBlockState(other);
            if (otherState.getBlock() instanceof BatteryBlock && otherState.getValue(BatteryBlock.FACING) == facing) {
                grid.ensureDevice(other, otherState);
                grid.connectBusbar(worldPosition, other);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof BatteryDevice battery)) {
            return;
        }
        charge = battery.stateOfCharge();
        voltage = (float) battery.terminalVoltage();
        current = (float) battery.current();
        if ((level.getGameTime() + worldPosition.hashCode()) % 20 == 0) {
            int newComparator = (int) Math.round(charge * 15);
            if (newComparator != comparator) {
                comparator = newComparator;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
            scanBank(LevelGrid.get(serverLevel));
            sendData();
        }
    }

    private void scanBank(LevelGrid grid) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        queue.add(worldPosition.asLong());
        seen.add(worldPosition.asLong());
        double total = 0;
        while (!queue.isEmpty() && seen.size() <= MAX_BANK_SCAN) {
            BlockPos pos = BlockPos.of(queue.poll());
            if (grid.device(pos) instanceof BatteryDevice b) {
                total += b.stateOfCharge();
            }
            for (CableLink c : grid.cablesAt(pos)) {
                if (!c.busbar()) {
                    continue;
                }
                long other = c.a() == pos.asLong() ? c.b() : c.a();
                if (seen.add(other)) {
                    queue.add(other);
                }
            }
        }
        bankSize = seen.size();
        bankCharge = (float) (total / Math.max(1, bankSize));
    }

    /** State of charge, 0 to 1 (synced to the client). */
    /** The whole bank's state of charge, 0 to 1, as the goggles show it. */
    public float bankCharge() {
        return bankCharge;
    }

    public double charge() {
        return charge;
    }

    int comparatorLevel() {
        return comparator;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    // ---- the charge travels with the item ----------------------------------------

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        CompoundTag tag = new CompoundTag();
        tag.putDouble(BatteryBlock.CHARGE_KEY, charge);
        components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        CustomData data = input.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.copyTag().contains(BatteryBlock.CHARGE_KEY)) {
            pendingCharge = data.copyTag().getDouble(BatteryBlock.CHARGE_KEY);
            charge = pendingCharge;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Charge", charge);
        if (pendingCharge >= 0) {
            tag.putDouble("PendingCharge", pendingCharge);
        }
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putInt("BankSize", bankSize);
            tag.putFloat("BankCharge", bankCharge);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        charge = tag.getDouble("Charge");
        pendingCharge = tag.contains("PendingCharge") ? tag.getDouble("PendingCharge") : -1;
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            bankSize = tag.getInt("BankSize");
            bankCharge = tag.getFloat("BankCharge");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.lead_acid_battery")));
        Units.addElectricalLines(tooltip, voltage, current);
        String key = Math.abs(current) < 0.05 ? "voltaic.battery.idle"
            : current > 0 ? "voltaic.battery.discharging" : "voltaic.battery.charging";
        tooltip.add(Component.literal("     ").append(Component.translatable(key,
            String.format(Locale.ROOT, "%.0f", charge * 100)).withStyle(ChatFormatting.GOLD)));
        if (bankSize > 1) {
            String size = bankSize > MAX_BANK_SCAN ? MAX_BANK_SCAN + "+" : String.valueOf(bankSize);
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.battery.bank", size,
                String.format(Locale.ROOT, "%.0f", bankCharge * 100),
                String.format(Locale.ROOT, "%.0f", bankSize * BatteryBlock.CAPACITY_AH)))
                .withStyle(ChatFormatting.GRAY));
        }
        return true;
    }

    @Override
    public float readoutVoltage() {
        return voltage;
    }

    @Override
    public float readoutCurrent() {
        return current;
    }
}
