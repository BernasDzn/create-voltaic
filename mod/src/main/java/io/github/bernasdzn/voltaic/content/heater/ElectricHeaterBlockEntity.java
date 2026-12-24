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

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ElectricHeaterBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Seconds for the coil to warm up or cool down. */
    public static final double TIME_CONSTANT = 3;
    /** Fraction of the coil's rated power needed to hold the heat level. */
    public static final double HOLD_FRACTION = 0.75;

    /** Smoothed fraction of the rated power being dissipated. */
    private double warmth;
    // readouts synced to the client
    private float voltage;
    private float current;

    public ElectricHeaterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    /** Smoothed fraction of the rated power the coil is dissipating (1 = rated), what its glow follows. */
    public double warmth() {
        return warmth;
    }

    /** Sets the coil's warmth outright (for tests). */
    public void setWarmth(double warmth) {
        this.warmth = warmth;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (GridBlockEntityHelper.ensureDevice(this) instanceof ResistorDevice coil) {
            coil.setResistance(ElectricHeaterBlock.resistance(getBlockState().getValue(ElectricHeaterBlock.SUPERHEAT)));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) {
            return;
        }
        if (!(GridBlockEntityHelper.device(this) instanceof ResistorDevice coil)) {
            return;
        }
        BlockState state = getBlockState();
        boolean superheat = state.getValue(ElectricHeaterBlock.SUPERHEAT);
        double rated = superheat ? ElectricHeaterBlock.SUPERHEATED_WATTS : ElectricHeaterBlock.HEATED_WATTS;
        voltage = (float) coil.voltage();
        current = (float) coil.current();
        double fraction = Math.abs(coil.power()) / rated;
        warmth += (fraction - warmth) * (1 - Math.exp(-0.05 / TIME_CONSTANT));

        HeatLevel heat = heatLevel(warmth, superheat);
        if (state.getValue(BlazeBurnerBlock.HEAT_LEVEL) != heat) {
            level.setBlock(worldPosition, state.setValue(BlazeBurnerBlock.HEAT_LEVEL, heat), Block.UPDATE_ALL);
        }
        if (news.due()) {
            sendData();
        }
    }

    public static HeatLevel heatLevel(double warmth, boolean superheat) {
        if (warmth >= HOLD_FRACTION) {
            return superheat ? HeatLevel.SEETHING : HeatLevel.KINDLED;
        }
        return warmth >= 0.25 ? HeatLevel.SMOULDERING : HeatLevel.NONE;
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Warmth", warmth);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        warmth = tag.getDouble("Warmth");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        BlockState state = getBlockState();
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.electric_heater")));
        Units.addElectricalLines(tooltip, voltage, current);
        String mode = state.getValue(ElectricHeaterBlock.SUPERHEAT) ? "voltaic.heater.mode_superheated"
            : "voltaic.heater.mode_heated";
        tooltip.add(Component.literal("     ").append(Component.translatable(mode).withStyle(ChatFormatting.GOLD)));
        HeatLevel heat = state.getValue(BlazeBurnerBlock.HEAT_LEVEL);
        String key = heat == HeatLevel.SEETHING ? "voltaic.heater.superheated"
            : heat == HeatLevel.KINDLED ? "voltaic.heater.heated" : "voltaic.heater.warming";
        tooltip.add(Component.literal("     ").append(Component.translatable(key,
            String.format(Locale.ROOT, "%.0f", Math.min(warmth, 9.99) * 100))
            .withStyle(heat.isAtLeast(HeatLevel.KINDLED) ? ChatFormatting.RED : ChatFormatting.GRAY)));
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
