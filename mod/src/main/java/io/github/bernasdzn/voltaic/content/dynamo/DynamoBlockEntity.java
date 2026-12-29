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
package io.github.bernasdzn.voltaic.content.dynamo;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class DynamoBlockEntity extends KineticBlockEntity implements Readout {
    /** Below this speed the shunt field never catches, and there is only a volt or two of residual magnetism. */
    private static final int BUILDS_UP_RPM = 80;

    private final ReadingNews news = new ReadingNews(this, 10);
    /** Stress impact in SU per RPM, derived from the electrical load. */
    private float impact;
    // readouts synced to the client
    private float voltage;
    private float current;
    // field readouts synced to the client
    private float fieldAmps;
    private float flux;
    private boolean shuntLinked = true;
    private float rheostat = 1;
    private boolean slipping;
    private float rotorRpm;

    public DynamoBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this, WoundDcMachineDevice.class);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(LevelGrid.get(serverLevel).device(worldPosition) instanceof WoundDcMachineDevice dynamo)) {
            return;
        }
        // The brush gear rocks over with the shaft, as on a train-lighting dynamo: whichever way it is
        // turned, + stays + and the field helps the magnetism left in the iron instead of killing it.
        // The belt gives no more than the kinetic network has to spare. Past that it slips: the voltage
        // sags, where a stalled shaft would hold the rotor still, a dead short across any battery.
        float rpm = Math.abs(getTheoreticalSpeed());
        float spare = IRotate.StressImpact.isEnabled() ? 0.999f * capacity - (stress - impact * rpm) : Float.POSITIVE_INFINITY;
        boolean turning = getSpeed() != 0;
        // A shaft at rest leaves the rotor free, and a battery then turns it as an idling motor.
        dynamo.drive(turning ? rpm : 0, turning ? Math.max(0, spare) * Units.WATTS_PER_SU / (rpm * Units.RPM_TO_RAD_PER_SEC) : 0);
        voltage = (float) dynamo.voltage();
        current = (float) -dynamo.current(); // positive while generating
        fieldAmps = (float) dynamo.fieldCurrent();
        flux = (float) dynamo.fluxPu();
        shuntLinked = dynamo.isShuntLinked();
        rheostat = (float) dynamo.rheostat();

        // stress (SU) = impact x RPM, and 1 SU stands for Units.WATTS_PER_SU watts of shaft power
        float newImpact = (float) (dynamo.shaftLoad() * Units.RPM_TO_RAD_PER_SEC / Units.WATTS_PER_SU);
        slipping = turning && dynamo.isSlipping() && Math.abs(dynamo.rpm()) < rpm;
        rotorRpm = (float) Math.abs(dynamo.rpm());
        if (!turning) {
            newImpact = 0;
        }
        if (Math.abs(newImpact - impact) > Math.max(0.05f * impact, 0.01f) || newImpact < impact && impact * rpm > spare) {
            impact = newImpact;
            if (hasNetwork()) {
                getOrCreateNetwork().updateStressFor(this, calculateStressApplied());
            }
        }
        if (news.due()) {
            sendData();
        }
    }

    @Override
    public float calculateStressApplied() {
        lastStressApplied = impact;
        return impact;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        // unloaded: nothing drives the shaft, and nothing holds it (a held rotor is a dead short
        // across a battery or a second dynamo that is still there)
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(worldPosition) instanceof WoundDcMachineDevice dynamo) {
            dynamo.releaseShaft();
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    /** Whether the field is fed through the machine's own rheostat. */
    public boolean shuntLinked() {
        return shuntLinked;
    }

    public float rheostat() {
        return rheostat;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("Impact", impact);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("FieldAmps", fieldAmps);
            tag.putFloat("Flux", flux);
            tag.putBoolean("Linked", shuntLinked);
            tag.putFloat("Rheostat", rheostat);
            tag.putBoolean("Slipping", slipping);
            tag.putFloat("Rotor", rotorRpm);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        impact = tag.getFloat("Impact");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            fieldAmps = tag.getFloat("FieldAmps");
            flux = tag.getFloat("Flux");
            shuntLinked = tag.getBoolean("Linked");
            rheostat = tag.getFloat("Rheostat");
            slipping = tag.getBoolean("Slipping");
            rotorRpm = tag.getFloat("Rotor");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Units.addElectricalLines(tooltip, voltage, current);
        FieldTerminals.addGoggleLine(tooltip, fieldAmps, flux, shuntLinked, true, ratedVolts(), rheostat);
        if (getSpeed() == 0) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.not_turning").withStyle(ChatFormatting.DARK_GRAY)));
        } else if (shuntLinked && Math.abs(getSpeed()) < BUILDS_UP_RPM && flux < 0.1f) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.too_slow", BUILDS_UP_RPM).withStyle(ChatFormatting.GOLD)));
        }
        if (slipping) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.slipping", Math.round(rotorRpm)).withStyle(ChatFormatting.GOLD)));
        }
        return true;
    }

    private double ratedVolts() {
        return getBlockState().getBlock() instanceof StationDynamoBlock
            ? StationDynamoBlock.RATED_VOLTAGE : DynamoBlock.RATED_VOLTAGE;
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
