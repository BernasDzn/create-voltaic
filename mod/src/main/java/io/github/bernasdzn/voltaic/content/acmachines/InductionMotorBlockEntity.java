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
package io.github.bernasdzn.voltaic.content.acmachines;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Drives the induction motor. The rotor's speed runs up towards the speed its
 * load allows (synchronous speed less the slip) over about a second; while it
 * lags, the slip is large and the motor draws its starting current, which a
 * meter or an undersized breaker will notice.
 */
public class InductionMotorBlockEntity extends GeneratingKineticBlockEntity implements Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    private static final int SPEED_UPDATE_INTERVAL = 10;
    /** Run-up time constant of rotor plus load, in seconds. */
    private static final double RUN_UP_SECONDS = 0.4;

    private float announced;
    private double rotorRpm;
    private int cooldown;
    // readouts synced to the client
    private float voltage;
    private float current;
    private float slip;
    private float powerFactor;

    public InductionMotorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private Direction facing() {
        return getBlockState().getValue(DirectionalKineticBlock.FACING);
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this);
        if (!hasSource() || Math.abs(getGeneratedSpeed()) > Math.abs(getTheoreticalSpeed())) {
            updateGeneratedRotation();
        }
    }

    @Override
    public float getGeneratedSpeed() {
        return convertToDirection(announced, facing());
    }

    @Override
    public float calculateAddedStressCapacity() {
        double ratedTorque = InductionMotorBlock.RATED_POWER / (InductionMotorBlock.SYNC_RPM * Units.RPM_TO_RAD_PER_SEC);
        float perRpm = (float) (ratedTorque * Units.RPM_TO_RAD_PER_SEC / Units.WATTS_PER_SU);
        lastCapacityProvided = perRpm;
        return perRpm;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(LevelGrid.get(serverLevel).device(worldPosition) instanceof InductionMotorDevice motor)) {
            return;
        }
        double load = capacity > 0 ? stress / capacity : 0;
        motor.setLoadFraction(load);
        double sync = motor.synchronousRpm();
        double target = motor.isStalled() ? 0 : sync * (1 - motor.slip());
        rotorRpm += (target - rotorRpm) * (1 - Math.exp(-LevelGrid.TICK_SECONDS / RUN_UP_SECONDS));
        if (sync > 0) {
            // the electrical side sees the rotor's real speed: a slow rotor means a big slip
            motor.setSlip(Math.max(motor.slip(), Math.min(1, 1 - rotorRpm / sync)));
        }
        voltage = (float) motor.voltage();
        current = (float) motor.current();
        slip = (float) motor.slip();
        powerFactor = (float) motor.powerFactor();

        float rounded = Math.round(rotorRpm);
        float drift = Math.abs(rounded - announced);
        if (--cooldown <= 0 && drift > 0 && (drift >= Math.max(2, 0.03f * Math.abs(announced)) || rounded == 0)) {
            cooldown = SPEED_UPDATE_INTERVAL;
            announced = rounded;
            updateGeneratedRotation();
        } else if (news.due()) {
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
        tag.putFloat("Announced", announced);
        tag.putDouble("Rotor", rotorRpm);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("Slip", slip);
            tag.putFloat("PowerFactor", powerFactor);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        announced = tag.getFloat("Announced");
        rotorRpm = tag.getDouble("Rotor");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            slip = tag.getFloat("Slip");
            powerFactor = tag.getFloat("PowerFactor");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Units.addElectricalLines(tooltip, voltage, current, true);
        if (Math.abs(voltage) < 1) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.no_supply").withStyle(ChatFormatting.DARK_GRAY)));
            return true;
        }
        tooltip.add(Component.literal("     ").append(Component.translatable("voltaic.goggles.slip",
            String.format(Locale.ROOT, "%.1f", slip * 100), String.format(Locale.ROOT, "%.2f", powerFactor))
            .withStyle(ChatFormatting.GRAY)));
        double rated = InductionMotorBlock.RATED_VA / InductionMotorBlock.RATED_VOLTAGE;
        if (slip >= 0.999f) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.stalled").withStyle(ChatFormatting.RED)));
        } else if (Math.abs(current) > 2 * rated) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.starting").withStyle(ChatFormatting.GOLD)));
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
