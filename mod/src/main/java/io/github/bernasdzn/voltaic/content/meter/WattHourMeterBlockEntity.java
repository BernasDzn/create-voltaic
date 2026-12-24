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
package io.github.bernasdzn.voltaic.content.meter;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mirrors the meter's disc and register to the client, and works the pulse contact. The count
 * itself lives in the grid device, which keeps turning while the chunk is unloaded.
 */
public class WattHourMeterBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Ticks the pulse contact stays closed for each kilowatt-hour. */
    static final int PULSE_TICKS = 4;

    // server: the latest from the device
    private double revolutions;
    private double speed;
    private float voltage;
    private float current;
    private float power;
    private float powerFactor = 1;
    private float ownConsumption;
    private boolean alternating;
    private long lastWholeKwh = Long.MIN_VALUE;
    private int pulse;

    // client: the disc, following the server's count smoothly
    private double shown;
    private double prevShown;
    private boolean shownSet;

    public WattHourMeterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            tickClient();
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof WattHourMeterDevice meter)) {
            return;
        }
        revolutions = meter.revolutions();
        speed = meter.speed();
        voltage = (float) meter.voltage();
        current = (float) meter.current();
        power = (float) meter.meanPower();
        double va = meter.voltage() * meter.current();
        powerFactor = va > 1e-6 ? (float) Math.min(1, Math.abs(meter.meanPower()) / va) : 1;
        ownConsumption = (float) meter.ownConsumption();
        alternating = meter.isAlternating();

        long whole = (long) Math.floor(registerKwh());
        if (lastWholeKwh != Long.MIN_VALUE && whole != lastWholeKwh) {
            pulse = PULSE_TICKS;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        } else if (pulse > 0 && --pulse == 0) {
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        lastWholeKwh = whole;
        if (news.due()) {
            sendData();
        }
    }

    private void tickClient() {
        prevShown = shown;
        if (!shownSet) {
            shown = prevShown = revolutions;
            shownSet = true;
            return;
        }
        // run at the disc's speed, and close in on the server's count between updates
        revolutions += speed / 20;
        shown += speed / 20;
        double behind = revolutions - shown;
        if (Math.abs(behind) > 50) {
            shown = prevShown = revolutions;
        } else {
            shown += 0.25 * behind;
        }
    }

    /** Turns of the disc for rendering, interpolated between ticks. */
    public double discTurns(float partialTicks) {
        return prevShown + (shown - prevShown) * partialTicks;
    }

    /** Energy on the register for rendering the dials, kilowatt-hours. */
    public double dialKwh(float partialTicks) {
        return discTurns(partialTicks) * WattHourMeterDevice.WH_PER_REV / 1000;
    }

    /** Energy on the register, kilowatt-hours (may be negative if it ran back past zero). */
    public double registerKwh() {
        return revolutions * WattHourMeterDevice.WH_PER_REV / 1000;
    }

    int comparatorLevel() {
        return pulse > 0 ? 15 : 0;
    }

    /** The register as the dials show it: four figures and the tenths dial, wrapping at 10 000 kWh. */
    public static String formatRegister(double kwh) {
        double shown = ((kwh % 10_000) + 10_000) % 10_000;
        return String.format(Locale.ROOT, "%06.1f kWh", Math.floor(shown * 10) / 10);
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (clientPacket) {
            tag.putDouble("Revs", revolutions);
            tag.putDouble("Speed", speed);
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Power", power);
            tag.putFloat("PowerFactor", powerFactor);
            tag.putFloat("Own", ownConsumption);
            tag.putBoolean("Alternating", alternating);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket) {
            revolutions = tag.getDouble("Revs");
            speed = tag.getDouble("Speed");
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            power = tag.getFloat("Power");
            powerFactor = tag.getFloat("PowerFactor");
            ownConsumption = tag.getFloat("Own");
            alternating = tag.getBoolean("Alternating");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.watt_hour_meter")));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.watt_hour_meter.register",
            formatRegister(registerKwh())).withStyle(ChatFormatting.GOLD)));
        double rpm = speed * 60;
        String disc = Math.abs(rpm) < 1e-3 ? Component.translatable("voltaic.watt_hour_meter.still").getString()
            : String.format(Locale.ROOT, "%.1f rpm%s", Math.abs(rpm), rpm < 0 ? " ↺" : "");
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.watt_hour_meter.disc", disc)
            .withStyle(ChatFormatting.GRAY)));
        Units.addElectricalLines(tooltip, voltage, current, alternating);
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.watt_hour_meter.power",
            Units.si(power, "W"), String.format(Locale.ROOT, "%.2f", powerFactor)).withStyle(ChatFormatting.AQUA)));
        if (power < -1) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.watt_hour_meter.backwards")
                .withStyle(ChatFormatting.YELLOW)));
        }
        if (isPlayerSneaking) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.watt_hour_meter.constant",
                String.format(Locale.ROOT, "%.0f", WattHourMeterDevice.WH_PER_REV)).withStyle(ChatFormatting.DARK_GRAY)));
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.watt_hour_meter.own",
                Units.si(ownConsumption, "W")).withStyle(ChatFormatting.DARK_GRAY)));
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

    @Override
    public float readoutPower() {
        return power;
    }
}
