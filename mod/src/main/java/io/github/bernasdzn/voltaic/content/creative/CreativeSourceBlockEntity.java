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
package io.github.bernasdzn.voltaic.content.creative;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.CurrentSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectronicLoadDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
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

/**
 * Holds a creative instrument's settings and pushes them, with its redstone input, into its grid
 * device; measures what it puts out (or takes in) for the panel and the goggles.
 */
public class CreativeSourceBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 5);
    private CompoundTag settings = new CompoundTag();
    private boolean powered;
    private boolean dirty = true;
    // readouts, synced to the client
    private float voltage;
    private float current;
    /** Positive: delivered to the network (sources), or taken from it (the load). */
    private float power;
    private float frequency;
    private float speed = 1;
    private boolean limiting;
    private boolean alternating;

    public CreativeSourceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    public CreativeKind kind() {
        return getBlockState().getBlock() instanceof CreativeSourceBlock b ? b.kind() : CreativeKind.DC_SOURCE;
    }

    /** The settings (a copy), every one present. */
    public CompoundTag settings() {
        return kind().sanitize(settings);
    }

    @Override
    public void initialize() {
        super.initialize();
        settings = kind().sanitize(settings);
        GridBlockEntityHelper.ensureDevice(this);
        dirty = true;
    }

    /** New settings from the panel (server side): clamped, stored, applied. */
    public void applySettings(CompoundTag in) {
        settings = kind().sanitize(in);
        dirty = true;
        syncWaveState();
        setChanged();
        sendData();
    }

    private void syncWaveState() {
        BlockState state = getBlockState();
        if (level != null && state.hasProperty(CreativeFunctionGeneratorBlock.WAVE)) {
            int wave = kind().choiceOf(settings, "wave");
            if (state.getValue(CreativeFunctionGeneratorBlock.WAVE) != wave) {
                level.setBlock(worldPosition, state.setValue(CreativeFunctionGeneratorBlock.WAVE, wave),
                    Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel)) {
            return;
        }
        boolean nowPowered = level.hasNeighborSignal(worldPosition);
        if (nowPowered != powered) {
            powered = nowPowered;
            dirty = true;
            setChanged();
        }
        Device d = GridBlockEntityHelper.device(this);
        if (d == null || !kind().owns(d)) {
            return;
        }
        if (dirty) {
            kind().apply(d, settings, powered);
            dirty = false;
        }
        readFrom(d);
        if (news.due()) {
            sendData();
        }
    }

    private void readFrom(Device d) {
        if (d instanceof ThreePhaseSourceDevice tp) {
            voltage = (float) tp.measuredLineVoltage();
            current = (float) Math.max(tp.phaseCurrent(0), Math.max(tp.phaseCurrent(1), tp.phaseCurrent(2)));
            power = (float) tp.outputPower();
            alternating = true;
        } else if (d instanceof TwoTerminalDevice<?> t) {
            voltage = (float) Math.abs(t.voltage());
            current = (float) Math.abs(t.current());
            power = (float) (d instanceof ElectronicLoadDevice ? t.power() : -t.power());
            alternating = t.isAlternating();
        }
        limiting = d instanceof CurrentSourceDevice cs && cs.isLimiting();
        Network n = d.network();
        frequency = n == null ? 0 : (float) n.frequency();
        speed = n == null ? 1 : (float) n.simulationSpeed();
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("Settings", settings.copy());
        tag.putBoolean("Powered", powered);
        if (clientPacket) {
            tag.putFloat("V", voltage);
            tag.putFloat("I", current);
            tag.putFloat("P", power);
            tag.putFloat("F", frequency);
            tag.putFloat("Speed", speed);
            tag.putBoolean("Limiting", limiting);
            tag.putBoolean("AC", alternating);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        settings = tag.getCompound("Settings");
        powered = tag.getBoolean("Powered");
        dirty = true;
        if (clientPacket) {
            voltage = tag.getFloat("V");
            current = tag.getFloat("I");
            power = tag.getFloat("P");
            frequency = tag.getFloat("F");
            speed = tag.contains("Speed") ? tag.getFloat("Speed") : 1;
            limiting = tag.getBoolean("Limiting");
            alternating = tag.getBoolean("AC");
        }
    }

    // ---- readouts -------------------------------------------------------------------------

    public boolean isPowered() {
        return powered;
    }

    /** Whether the output is live (on, or on redstone and powered). */
    public boolean isLive() {
        return kind().live(settings(), powered);
    }

    public float voltage() {
        return voltage;
    }

    public float current() {
        return current;
    }

    public float power() {
        return power;
    }

    public float frequency() {
        return frequency;
    }

    public float speed() {
        return speed;
    }

    public boolean isLimiting() {
        return limiting;
    }

    public boolean isAlternating() {
        return alternating;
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
        return alternating ? frequency : Float.NaN;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreativeKind kind = kind();
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic." + kind.id())));
        tooltip.add(Component.literal("     ").append(Component.translatable(isLive()
            ? "voltaic.creative.live" : "voltaic.creative.idle")
            .withStyle(isLive() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY)));
        Units.addElectricalLines(tooltip, voltage, current, alternating);
        String verb = kind == CreativeKind.ELECTRONIC_LOAD ? "voltaic.creative.taking" : "voltaic.creative.giving";
        tooltip.add(Component.literal("     ").append(Component.translatable(verb, Units.si(power, "W"))
            .withStyle(ChatFormatting.YELLOW)));
        if (alternating && frequency > 0) {
            tooltip.add(Component.literal("     ").append(Component.literal(
                String.format(Locale.ROOT, "%s", Units.si(frequency, "Hz"))).withStyle(ChatFormatting.GRAY)));
        }
        if (limiting) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.creative.limiting")
                .withStyle(ChatFormatting.RED)));
        }
        if (speed < 0.95) {
            tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.creative.slow",
                String.format(Locale.ROOT, "%.0f", speed * 100)).withStyle(ChatFormatting.RED)));
        }
        return true;
    }
}
