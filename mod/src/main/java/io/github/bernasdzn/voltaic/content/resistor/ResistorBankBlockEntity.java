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
package io.github.bernasdzn.voltaic.content.resistor;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ResistorBankBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    public static final double AMBIENT_C = 20;
    /** Steady temperature rise per watt dissipated, in kelvin. */
    public static final double KELVIN_PER_WATT = 0.25;
    /** Seconds for the grid to approach a new temperature. */
    public static final double TIME_CONSTANT = 30;
    /** The grid glows dull red above this. */
    public static final double GLOW_C = 400;
    /** Above this the paint and dust on it smoke. */
    public static final double SMOKE_C = 700;

    private double setting = ResistorBankBlock.DEFAULT_RESISTANCE;
    private double temperatureC = AMBIENT_C;
    private int signal;

    /** The bank's temperature, degrees Celsius. */
    public double temperatureC() {
        return temperatureC;
    }
    // readouts synced to the client
    private float resistance = (float) setting;
    private float voltage;
    private float current;

    public ResistorBankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        apply(); // a printed bank's new device doesn't know its setting
    }

    /** Effective resistance at the current setting and redstone signal. */
    double effectiveResistance() {
        double r = setting * (15 - signal) / 15.0;
        return Math.max(ResistorBankBlock.MIN_RESISTANCE, r);
    }

    void cycleSetting(Player player) {
        setting = ResistorBankBlock.nextSetting(setting);
        apply();
        level.playSound(null, worldPosition, SoundEvents.COPPER_BULB_TURN_ON, SoundSource.BLOCKS, 0.6f, 1.2f);
        player.displayClientMessage(Component.translatable("voltaic.resistor.setting", Units.si(setting, "Ω")),
            true);
        setChanged();
        sendData();
    }

    private void apply() {
        if (GridBlockEntityHelper.device(this) instanceof ResistorDevice r) {
            double target = effectiveResistance();
            if (Math.abs(r.resistance() - target) > 1e-9) {
                r.setResistance(target);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (level.getGameTime() % 4 == 0) {
            int newSignal = level.getBestNeighborSignal(worldPosition);
            if (newSignal != signal) {
                signal = newSignal;
                apply();
            }
        }
        if (!(GridBlockEntityHelper.device(this) instanceof ResistorDevice r)) {
            return;
        }
        resistance = (float) r.resistance();
        voltage = (float) r.voltage();
        current = (float) r.current();
        double power = Math.abs(r.power());
        double steady = AMBIENT_C + power * KELVIN_PER_WATT;
        temperatureC += (steady - temperatureC) * (1 - Math.exp(-0.05 / TIME_CONSTANT));

        BlockState state = getBlockState();
        boolean hot = temperatureC > GLOW_C;
        if (hot != state.getValue(ResistorBankBlock.HOT)) {
            level.setBlock(worldPosition, state.setValue(ResistorBankBlock.HOT, hot), Block.UPDATE_ALL);
        }
        if (temperatureC > SMOKE_C && level.random.nextInt(8) == 0) {
            serverLevel.sendParticles(ParticleTypes.SMOKE, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05,
                worldPosition.getZ() + 0.5, 2, 0.25, 0.02, 0.25, 0.01);
        }
        if (news.due()) {
            sendData();
        }
    }

    @Override
    public void remove() {
        super.remove();
        GridBlockEntityHelper.removeDevice(this);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble("Setting", setting);
        tag.putDouble("Temperature", temperatureC);
        tag.putInt("Signal", signal);
        if (clientPacket) {
            tag.putFloat("Resistance", resistance);
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("Setting")) {
            setting = tag.getDouble("Setting");
        }
        temperatureC = tag.contains("Temperature") ? tag.getDouble("Temperature") : AMBIENT_C;
        signal = tag.getInt("Signal");
        if (clientPacket) {
            resistance = tag.getFloat("Resistance");
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.literal("    ").append(Component.translatable("block.voltaic.resistor_bank")));
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.resistor.setting",
            Units.si(resistance, "Ω")).withStyle(ChatFormatting.GOLD)));
        Units.addElectricalLines(tooltip, voltage, current);
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.temperature",
            String.format(Locale.ROOT, "%.0f", temperatureC))
            .withStyle(temperatureC > GLOW_C ? ChatFormatting.RED : ChatFormatting.GRAY)));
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
