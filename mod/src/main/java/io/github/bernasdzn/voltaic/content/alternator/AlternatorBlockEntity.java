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
package io.github.bernasdzn.voltaic.content.alternator;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Turns shaft power into AC, and the electrical load back into stress on the shaft. */
public class AlternatorBlockEntity extends KineticBlockEntity implements Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Mechanical to electrical efficiency at full load. */
    private static final double EFFICIENCY = 0.97;

    private float impact;
    // readouts synced to the client
    private float voltage;
    private float current;
    private float frequency;
    private float power;
    private float powerFactor;
    private float load;
    private float excitation = 1;
    private float fieldFlux;
    private float fieldAmps;
    private boolean selfExcited = true;

    public AlternatorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(LevelGrid.get(serverLevel).device(worldPosition) instanceof AlternatorDevice alt)) {
            return;
        }
        alt.setRpm(getSpeed());
        Network n = alt.network();
        voltage = (float) alt.voltage();
        current = (float) alt.current();
        frequency = n == null ? 0 : (float) n.frequency();
        power = (float) alt.outputPower();
        powerFactor = (float) alt.powerFactor();
        load = (float) alt.loadFraction();
        excitation = (float) alt.excitation();
        fieldFlux = (float) alt.fieldFlux();
        fieldAmps = (float) alt.fieldCurrent();
        selfExcited = alt.isSelfExcited();

        // stress (SU) = impact x RPM; 1 SU stands for Units.WATTS_PER_SU watts of shaft power
        float rpm = Math.abs(getSpeed());
        double shaftWatts = Math.max(0, power) / EFFICIENCY;
        float newImpact = rpm < 1 ? 0 : (float) (shaftWatts / Units.WATTS_PER_SU / rpm);
        if (Math.abs(newImpact - impact) > Math.max(0.05f * impact, 0.01f)) {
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
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(worldPosition) instanceof AlternatorDevice alt) {
            alt.releaseShaft();
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    /** Whether the field is fed from the machine's own exciter. */
    public boolean selfExcited() {
        return selfExcited;
    }

    public float excitation() {
        return excitation;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putFloat("Impact", impact);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Hz", frequency);
            tag.putFloat("Power", power);
            tag.putFloat("Pf", powerFactor);
            tag.putFloat("Load", load);
            tag.putFloat("Excitation", excitation);
            tag.putFloat("Flux", fieldFlux);
            tag.putFloat("FieldAmps", fieldAmps);
            tag.putBoolean("SelfExcited", selfExcited);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        impact = tag.getFloat("Impact");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            frequency = tag.getFloat("Hz");
            power = tag.getFloat("Power");
            powerFactor = tag.getFloat("Pf");
            load = tag.getFloat("Load");
            excitation = tag.getFloat("Excitation");
            fieldFlux = tag.getFloat("Flux");
            fieldAmps = tag.getFloat("FieldAmps");
            selfExcited = tag.getBoolean("SelfExcited");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Units.addElectricalLines(tooltip, voltage, current, true);
        if (getSpeed() == 0) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.not_turning").withStyle(ChatFormatting.DARK_GRAY)));
            return true;
        }
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.alternator",
            String.format(Locale.ROOT, "%.1f", frequency), Units.si(power, "W"),
            String.format(Locale.ROOT, "%.2f", powerFactor)).withStyle(ChatFormatting.AQUA)));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.alternator_field",
            Math.round(Math.abs(fieldFlux) * 100), String.format(Locale.ROOT, "%.0f", load * 100))
            .withStyle(load > 1 ? ChatFormatting.RED : ChatFormatting.GRAY)));
        String amps = String.format(Locale.ROOT, "%.2f A", Math.abs(fieldAmps));
        tooltip.add(Component.literal("     ").append((selfExcited
            ? Component.translatable("voltaic.goggles.alternator_exciter", amps, Math.round(excitation * 100))
            : Component.translatable("voltaic.goggles.alternator_external", amps)).withStyle(ChatFormatting.GRAY)));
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
        return Math.abs(power);
    }

    @Override
    public float readoutFrequency() {
        return frequency;
    }
}
