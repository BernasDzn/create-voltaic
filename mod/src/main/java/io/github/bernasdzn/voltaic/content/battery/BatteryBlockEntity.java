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

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.content.board.BoardSurroundings;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.element.BatteryRating;
import io.github.bernasdzn.voltaic.solver.element.BatteryState;
import io.github.bernasdzn.voltaic.solver.element.Chemistry;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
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
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class BatteryBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    /** Largest bank the goggles add up; bigger banks still work, they just read "64+". */
    private static final int MAX_BANK_SCAN = 64;

    /** State of charge, 0 to 1; mirrors the device so it can travel with the dropped item. */
    private double charge = BatteryBlock.NEW_CHARGE;
    /** What it has suffered, 0 to 1, and its water; mirrored for the same reason. */
    private double sulphate, wear, water = 1;
    /** The figures above come from the placed item: the device takes them over once it exists. */
    private boolean pending;
    private int comparator;
    // readouts synced to the client
    private float voltage;
    private float current;
    private int bankSize = 1;
    private float bankCharge;
    private float surface, temperature = 20, gassing, ice;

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
        if (GridBlockEntityHelper.ensureDevice(this) instanceof BatteryDevice battery) {
            double air = BoardSurroundings.ambientAir(serverLevel, worldPosition);
            if (pending) {
                battery.state().setCharge(charge);
                battery.state().setCondition(sulphate, wear, water);
                battery.state().setTemperature(air);
                battery.stateChanged();
                pending = false;
            }
            battery.setAmbient(air);
        }
        joinBank(serverLevel);
    }

    /**
     * Straps this battery in parallel to the batteries directly in front and behind it with
     * the same facing and chemistry: their terminals line up, so the busbars run straight back.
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
            if (otherState.is(getBlockState().getBlock()) && otherState.getValue(BatteryBlock.FACING) == facing) {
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
        copy(battery);
        voltage = (float) battery.terminalVoltage();
        // what an instrument's own resistance would take is no load
        current = Math.abs(battery.current()) < 1e-4 ? 0 : (float) battery.current();
        if ((level.getGameTime() + worldPosition.hashCode()) % 20 == 0) {
            battery.setAmbient(BoardSurroundings.ambientAir(serverLevel, worldPosition));
            int newComparator = (int) Math.round(charge * 15);
            if (newComparator != comparator) {
                comparator = newComparator;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
            scanBank(LevelGrid.get(serverLevel));
            sendData();
        }
    }

    private void copy(BatteryDevice battery) {
        BatteryState state = battery.state();
        charge = battery.stateOfCharge();
        surface = (float) state.surfaceCharge();
        sulphate = state.sulphate();
        wear = state.wear();
        water = state.water();
        temperature = (float) state.temperature();
        gassing = (float) battery.gassingCurrent();
        ice = (float) battery.frozen();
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

    /** The whole bank's state of charge, 0 to 1, as the goggles show it. */
    public float bankCharge() {
        return bankCharge;
    }

    public double charge() {
        return charge;
    }

    /** Current that goes into gas, amps (synced to the client). */
    float gassing() {
        return gassing;
    }

    /** Capacity it still has, 0 to 1 of a new one's. */
    double health() {
        return (1 - sulphate) * (1 - wear);
    }

    /** Whole ml of water that still go in. */
    int waterRoom() {
        return (int) Math.round((1 - water) * rating().waterMl());
    }

    void addWater(int ml) {
        if (GridBlockEntityHelper.device(this) instanceof BatteryDevice battery) {
            battery.addWater(ml);
            changed(battery);
        }
    }

    /** New plates, which hold no charge yet. */
    void replate() {
        if (GridBlockEntityHelper.device(this) instanceof BatteryDevice battery) {
            battery.state().replate();
            battery.stateChanged();
            changed(battery);
        }
    }

    private void changed(BatteryDevice battery) {
        copy(battery);
        notifyUpdate();
    }

    private BatteryRating rating() {
        return ((BatteryBlock) getBlockState().getBlock()).rating();
    }

    /** Water comes in by pipe too. Nothing comes out again. */
    public IFluidHandler cells() {
        return cells;
    }

    private final IFluidHandler cells = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            int ml = getTankCapacity(tank) - waterRoom();
            return ml <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, ml);
        }

        @Override
        public int getTankCapacity(int tank) {
            return (int) rating().waterMl();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(Fluids.WATER);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            int ml = isFluidValid(0, resource) ? Math.min(resource.getAmount(), waterRoom()) : 0;
            if (ml > 0 && action.execute()) {
                addWater(ml);
            }
            return ml;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    };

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
        // small marks are left out, so that batteries as good as new stay alike
        if (sulphate > 0.005) {
            tag.putDouble(BatteryBlock.SULPHATE_KEY, sulphate);
        }
        if (wear > 0.005) {
            tag.putDouble(BatteryBlock.WEAR_KEY, wear);
        }
        if (water < 0.995) {
            tag.putDouble(BatteryBlock.WATER_KEY, water);
        }
        components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        CustomData data = input.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        if (tag.contains(BatteryBlock.CHARGE_KEY)) {
            charge = tag.getDouble(BatteryBlock.CHARGE_KEY);
            sulphate = tag.getDouble(BatteryBlock.SULPHATE_KEY);
            wear = tag.getDouble(BatteryBlock.WEAR_KEY);
            water = tag.contains(BatteryBlock.WATER_KEY) ? tag.getDouble(BatteryBlock.WATER_KEY) : 1;
            pending = true;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Charge", charge);
        tag.putDouble("Sulphate", sulphate);
        tag.putDouble("Wear", wear);
        tag.putDouble("Water", water);
        if (pending) {
            tag.putBoolean("Pending", true);
        }
        if (clientPacket) {
            tag.putFloat("Surface", surface);
            tag.putFloat("Temperature", temperature);
            tag.putFloat("Gas", gassing);
            tag.putFloat("Ice", ice);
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
        sulphate = tag.getDouble("Sulphate");
        wear = tag.getDouble("Wear");
        water = tag.contains("Water") ? tag.getDouble("Water") : 1;
        pending = tag.getBoolean("Pending");
        if (clientPacket) {
            surface = tag.getFloat("Surface");
            temperature = tag.getFloat("Temperature");
            gassing = tag.getFloat("Gas");
            ice = tag.getFloat("Ice");
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            bankSize = tag.getInt("BankSize");
            bankCharge = tag.getFloat("BankCharge");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(getBlockState().getBlock().getName()));
        Units.addElectricalLines(tooltip, voltage, current);
        String key = Math.abs(current) < 0.05 ? "voltaic.battery.idle"
            : current > 0 ? "voltaic.battery.discharging" : "voltaic.battery.charging";
        line(tooltip, ChatFormatting.GOLD, key, BatteryBlock.figure(charge * 100));
        if (isPlayerSneaking || Math.abs(surface - charge) > 0.12) {
            line(tooltip, ChatFormatting.GRAY, "voltaic.battery.surface", BatteryBlock.figure(surface * 100));
        }
        if (bankSize > 1) {
            String size = bankSize > MAX_BANK_SCAN ? MAX_BANK_SCAN + "+" : String.valueOf(bankSize);
            line(tooltip, ChatFormatting.GRAY, "voltaic.battery.bank", size, BatteryBlock.figure(bankCharge * 100),
                BatteryBlock.figure(bankSize * rating().ampHours()));
        }
        condition(tooltip, isPlayerSneaking);
        return true;
    }

    /** What the cells suffer from. All is well: nothing, unless {@code everything} is asked for. */
    private void condition(List<Component> tooltip, boolean everything) {
        Chemistry chemistry = rating().chemistry();
        if (everything || health() < 0.97) {
            line(tooltip, ChatFormatting.GRAY, "voltaic.battery.health", BatteryBlock.figure(health() * 100));
        }
        if (everything || water < 0.5) {
            line(tooltip, ChatFormatting.GRAY, "voltaic.battery.water", BatteryBlock.figure(water * 100));
        }
        if (everything || temperature > 40 || temperature < 0) {
            line(tooltip, ChatFormatting.GRAY, "voltaic.battery.temperature", BatteryBlock.figure(temperature));
        }
        if (water < BatteryState.PLATES_COVERED) {
            line(tooltip, ChatFormatting.RED, "voltaic.battery.dry");
        }
        if (ice > 0.02) {
            line(tooltip, ChatFormatting.RED, "voltaic.battery.frozen");
        }
        if (temperature > Chemistry.COOKING) {
            line(tooltip, ChatFormatting.RED, "voltaic.battery.hot");
        }
        if (gassing > 0.1f) {
            line(tooltip, ChatFormatting.YELLOW, "voltaic.battery.gassing");
        }
        if (sulphate > 0.03) {
            line(tooltip, ChatFormatting.YELLOW, "voltaic.battery.sulphated", BatteryBlock.figure(sulphate * 100));
        } else if (chemistry.sulphates() && charge < 0.3 && current > -0.05f) {
            line(tooltip, ChatFormatting.YELLOW, "voltaic.battery.sulphating");
        }
    }

    private static void line(List<Component> tooltip, ChatFormatting colour, String key, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable(key, args).withStyle(colour)));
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
