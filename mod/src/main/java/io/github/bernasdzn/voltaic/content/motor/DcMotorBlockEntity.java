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
package io.github.bernasdzn.voltaic.content.motor;

import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.infrastructure.config.AllConfigs;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.content.dynamo.FieldTerminals;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MotorSpeedFollower;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.List;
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
 * Turns electrical power into rotation. Create generators announce a speed rather than
 * integrating torque, so the motor finds its operating point each tick with a
 * {@link MotorSpeedFollower} and re-announces its speed when it has drifted far
 * enough to matter.
 */
public class DcMotorBlockEntity extends GeneratingKineticBlockEntity implements Readout {
    private final ReadingNews news = new ReadingNews(this, 10);
    /** Ticks between speed re-announcements; each one rebuilds Create's network. */
    private static final int SPEED_UPDATE_INTERVAL = 10;
    /** Ticks of a steady speed after which it is announced to the fraction of a turn. */
    private static final int SETTLE_TICKS = 40;

    /** Announced speed in RPM, in the rotor's frame (positive turns clockwise seen from the front). */
    private float announced;
    private float target;
    private int cooldown;
    /** The speed it last changed to, and for how many ticks it has kept it. */
    private float settling;
    private int settled;
    // readouts synced to the client
    private float voltage;
    private float current;
    // field readouts synced to the client
    private float fieldAmps;
    private float flux;
    private boolean shuntLinked = true;
    private float rheostat = 1;

    public DcMotorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private Direction facing() {
        return getBlockState().getValue(DirectionalKineticBlock.FACING);
    }

    @Override
    public void initialize() {
        super.initialize();
        GridBlockEntityHelper.ensureDevice(this, WoundDcMachineDevice.class);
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
        // capacity is per RPM: rated torque times one RPM, in SU
        float perRpm = (float) (ratedTorque() * Units.RPM_TO_RAD_PER_SEC / Units.WATTS_PER_SU);
        lastCapacityProvided = perRpm;
        return perRpm;
    }

    private static double ratedTorque() {
        double k = DcMotorBlock.RATED_VOLTAGE / (DcMotorBlock.RATED_RPM * Units.RPM_TO_RAD_PER_SEC);
        return k * DcMotorBlock.RATED_CURRENT;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!(LevelGrid.get(serverLevel).device(worldPosition) instanceof WoundDcMachineDevice motor)) {
            return;
        }
        // the shaft really turns at the network's speed: stalled when overstressed, faster if overdriven
        motor.setRpm(convertToDirection(getSpeed(), facing()));
        voltage = (float) motor.voltage();
        current = (float) motor.current();
        fieldAmps = (float) motor.fieldCurrent();
        flux = (float) motor.fluxPu();
        shuntLinked = motor.isShuntLinked();
        rheostat = (float) motor.rheostat();

        double loadFraction = capacity > 0 ? stress / capacity : 0;
        int max = AllConfigs.server().kinetics.maxRotationSpeed.get();
        target = (float) Math.max(-max, Math.min(max, follow(motor, target, loadFraction)));
        // No current at all means the supply is gone (even friction draws a few percent of the
        // rating). The follower would read the motor's own back-EMF as its supply and hold the
        // shaft at speed forever, so stop it instead.
        if (Math.abs(motor.current()) < 0.01 * DcMotorBlock.RATED_CURRENT) {
            target = 0;
        }

        // While the speed changes, the shaft follows in strides. Once it has settled the last little bit counts as
        // well: a shaft held 3 % below the speed it wants draws half the rated current for nothing.
        if (Math.abs(target - settling) > 0.1f) {
            settling = target;
            settled = 0;
        } else {
            settled++;
        }
        boolean rest = settled >= SETTLE_TICKS;
        float rounded = rest ? Math.round(target * 4) / 4f : Math.round(target);
        float drift = Math.abs(rounded - announced);
        float stride = rest ? 0.5f : Math.max(2, 0.03f * Math.abs(announced));
        if (--cooldown <= 0 && drift > 0 && (drift >= stride || rounded == 0)) {
            cooldown = SPEED_UPDATE_INTERVAL;
            settled = 0;
            announced = rounded;
            updateGeneratedRotation();
        } else if (news.due()) {
            sendData();
        }
    }

    /** The speed a motor goes to, a tick after it went to {@code before}. */
    public static double follow(WoundDcMachineDevice motor, double before, double loadFraction) {
        MotorSpeedFollower follower = new MotorSpeedFollower(motor, DcMotorBlock.RATED_CURRENT, DcMotorBlock.NO_LOAD_FRACTION);
        follower.setTarget(before);
        double next = follower.update(loadFraction);
        // One that gives current instead of taking it has lost its supply, and feeds what else hangs on its wires
        // by its own momentum: that runs down.
        if (motor.voltage() * motor.current() < 0) {
            double left = Math.max(0, Math.abs(before) - 0.05 * motor.runDown(before, loadFraction));
            next = Math.copySign(Math.min(Math.abs(next), left), next);
        }
        return next;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level instanceof ServerLevel serverLevel
            && LevelGrid.get(serverLevel).device(worldPosition) instanceof WoundDcMachineDevice motor) {
            motor.releaseShaft();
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
        tag.putFloat("Announced", announced);
        tag.putFloat("Target", target);
        if (clientPacket) {
            tag.putFloat("Voltage", voltage);
            tag.putFloat("Current", current);
            tag.putFloat("FieldAmps", fieldAmps);
            tag.putFloat("Flux", flux);
            tag.putBoolean("Linked", shuntLinked);
            tag.putFloat("Rheostat", rheostat);
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        announced = tag.getFloat("Announced");
        target = tag.getFloat("Target");
        if (clientPacket) {
            voltage = tag.getFloat("Voltage");
            current = tag.getFloat("Current");
            fieldAmps = tag.getFloat("FieldAmps");
            flux = tag.getFloat("Flux");
            shuntLinked = tag.getBoolean("Linked");
            rheostat = tag.getFloat("Rheostat");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        Units.addElectricalLines(tooltip, voltage, current);
        FieldTerminals.addGoggleLine(tooltip, fieldAmps, flux, shuntLinked, false, DcMotorBlock.RATED_VOLTAGE,
            rheostat);
        if (Math.abs(current) > 2 * DcMotorBlock.RATED_CURRENT) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.overcurrent").withStyle(ChatFormatting.RED)));
        } else if (Math.abs(voltage) < 1) {
            tooltip.add(Component.literal("     ").append(
                Component.translatable("voltaic.goggles.no_supply").withStyle(ChatFormatting.DARK_GRAY)));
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
