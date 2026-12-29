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
package io.github.bernasdzn.voltaic.content.inverter;

import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import io.github.bernasdzn.voltaic.grid.GridBlockEntityHelper;
import io.github.bernasdzn.voltaic.grid.ReadingNews;
import io.github.bernasdzn.voltaic.grid.Readout;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice;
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

/** Hands the speed that the motor's rotor has in the circuit to the shaft, and the shaft's load to the rotor. */
public class ThreePhaseMotorBlockEntity extends GeneratingKineticBlockEntity implements Readout {
    private static final int SPEED_UPDATE_INTERVAL = 10, SETTLED = 40;
    /** The fastest that Create's shafts turn. */
    private static final float MOST_RPM = 256;

    private final ReadingNews news = new ReadingNews(this, 10);
    private float announced;
    private int cooldown;
    // synced to the client
    private float volts, amps, watts, hertz, slip;

    public ThreePhaseMotorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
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
        return convertToDirection(announced, getBlockState().getValue(DirectionalKineticBlock.FACING));
    }

    /** How much of its rated torque it can give at a speed: past the rated one the lines have no more volts, and its power stays the same. */
    public static double torqueAt(double rpm) {
        return Math.min(1, ThreePhaseMotorBlock.SYNC_RPM / Math.max(1, Math.abs(rpm)));
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = (float) (ThreePhaseMotorBlock.RATED_POWER / ThreePhaseMotorBlock.SYNC_RPM / Units.WATTS_PER_SU * torqueAt(announced));
        return lastCapacityProvided;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || !(GridBlockEntityHelper.device(this) instanceof ThreePhaseMotorDevice motor)) {
            return;
        }
        // of the rated torque; a shaft that stands still turns nothing
        motor.setLoadFraction(capacity > 0 ? stress / capacity * torqueAt(announced) : 0);
        volts = (float) motor.voltage();
        amps = (float) motor.current();
        watts = (float) motor.power();
        hertz = (float) motor.fieldHz();
        slip = (float) motor.slip();

        float rpm = Math.max(-MOST_RPM, Math.min(MOST_RPM, Math.round(motor.rpm())));
        float drift = Math.abs(rpm - announced);
        // a change of the shaft's speed is work for Create, so small ones wait until the motor has settled
        boolean settled = cooldown < -SETTLED && Math.abs(motor.rpm() - announced) > 0.8;
        if (--cooldown <= 0 && drift > 0 && (drift >= Math.max(2, 0.03f * Math.abs(announced)) || rpm == 0 || settled)) {
            cooldown = SPEED_UPDATE_INTERVAL;
            announced = rpm;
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
        if (clientPacket) {
            tag.putFloat("V", volts);
            tag.putFloat("I", amps);
            tag.putFloat("W", watts);
            tag.putFloat("Hz", hertz);
            tag.putFloat("Slip", slip);
        }
    }

    /** What a client is told of a motor in a circuit of the guide. */
    public static void readings(ThreePhaseMotorDevice d, CompoundTag tag) {
        tag.putFloat("V", (float) d.voltage());
        tag.putFloat("I", (float) d.current());
        tag.putFloat("W", (float) d.power());
        tag.putFloat("Hz", (float) d.fieldHz());
        tag.putFloat("Slip", (float) d.slip());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        announced = tag.getFloat("Announced");
        if (clientPacket) {
            volts = tag.getFloat("V");
            amps = tag.getFloat("I");
            watts = tag.getFloat("W");
            hertz = tag.getFloat("Hz");
            slip = tag.getFloat("Slip");
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        if (volts < 1) {
            line(tooltip, "voltaic.goggles.no_supply", ChatFormatting.DARK_GRAY);
            return true;
        }
        line(tooltip, "voltaic.goggles.three_phase", ChatFormatting.AQUA, Units.si(volts, "V"), Units.si(amps, "A"));
        if (watts < -50) {
            line(tooltip, "voltaic.goggles.motor_gives", ChatFormatting.GREEN, Units.si(-watts, "W"));
        }
        if (Math.abs(hertz) < 0.5 && volts > 20) {
            line(tooltip, "voltaic.goggles.two_lines", ChatFormatting.RED);
        } else {
            line(tooltip, "voltaic.goggles.motor_field", ChatFormatting.GRAY, String.format(Locale.ROOT, "%.1f", Math.abs(hertz)),
                String.format(Locale.ROOT, "%.1f", Math.abs(slip) < 0.003 ? 0 : 100 * slip));
        }
        if (slip > 0.5 && Math.abs(hertz) > 5) {
            line(tooltip, amps > 1.5 * ThreePhaseMotorBlock.RATED_VA / Math.sqrt(3) / ThreePhaseMotorBlock.RATED_VOLTAGE
                ? "voltaic.goggles.starting" : "voltaic.goggles.stalled", ChatFormatting.GOLD);
        }
        return true;
    }

    private static void line(List<Component> tooltip, String key, ChatFormatting colour, Object... args) {
        tooltip.add(Component.literal("     ").append(Component.translatable(key, args).withStyle(colour)));
    }

    @Override
    public float readoutVoltage() {
        return volts;
    }

    @Override
    public float readoutCurrent() {
        return amps;
    }

    @Override
    public float readoutPower() {
        return Math.abs(watts);
    }

    @Override
    public float readoutFrequency() {
        return Math.abs(hertz);
    }
}
