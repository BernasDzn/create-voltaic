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
package io.github.bernasdzn.voltaic.grid;

import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

/**
 * What a player set on a machine that only its electrical device knows: a breaker's rating, a
 * field rheostat's notch, a regulator's set point. A schematic copies the block and not the
 * device, so {@link WireMemory} carries these along with the wires.
 */
final class DeviceSettings {
    private static final String RATING = "Rating";
    private static final String SENSITIVITY = "Sensitivity";
    private static final String RHEOSTAT = "Rheostat";
    private static final String EXCITATION = "Excitation";
    private static final String SETPOINT = "Setpoint";
    private static final String NUMBER = "Number";

    private DeviceSettings() {}

    /** The device's settings, or null if it has none worth copying. */
    @Nullable
    static CompoundTag save(@Nullable Device device) {
        CompoundTag t = new CompoundTag();
        if (device instanceof FuseDevice d) {
            t.putDouble(RATING, d.rating());
        } else if (device instanceof BreakerDevice d) {
            t.putDouble(RATING, d.rating());
        } else if (device instanceof EarthLeakageBreakerDevice d) {
            t.putDouble(SENSITIVITY, d.sensitivity());
        } else if (device instanceof ArresterDevice d) {
            t.putDouble(RATING, d.rating());
        } else if (device instanceof WoundDcMachineDevice d) {
            t.putDouble(RHEOSTAT, d.rheostat());
        } else if (device instanceof AlternatorDevice d) {
            t.putDouble(EXCITATION, d.excitation());
        } else if (device instanceof VoltageRegulatorDevice d) {
            t.putDouble(SETPOINT, d.setpoint());
        } else if (device instanceof LineSelectorDevice d) {
            t.putInt(NUMBER, d.number());
        }
        return t.isEmpty() ? null : t;
    }

    /** Puts copied settings on the device at {@code pos}. Settings that don't fit it are ignored. */
    static void apply(LevelGrid grid, BlockPos pos, CompoundTag t) {
        Device device = grid.device(pos);
        if (device instanceof FuseDevice d && fits(t, RATING, d.rating())) {
            FuseDevice fresh = new FuseDevice(d.id(), t.getDouble(RATING), true);
            fresh.restore(0, d.isBlown());
            grid.replaceDevice(fresh);
        } else if (device instanceof BreakerDevice d && fits(t, RATING, d.rating())) {
            BreakerDevice fresh = new BreakerDevice(d.id(), t.getDouble(RATING), d.isClosed());
            fresh.restore(d.isClosed(), d.isTripped(), 0);
            grid.replaceDevice(fresh);
        } else if (device instanceof EarthLeakageBreakerDevice d && fits(t, SENSITIVITY, d.sensitivity())) {
            EarthLeakageBreakerDevice fresh = new EarthLeakageBreakerDevice(d.id(), d.ratedVolts(),
                t.getDouble(SENSITIVITY), d.isClosed());
            fresh.restore(d.isClosed(), d.isTripped());
            grid.replaceDevice(fresh);
        } else if (device instanceof ArresterDevice d && fits(t, RATING, d.rating())) {
            grid.replaceDevice(io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlock.setFor(d, t.getDouble(RATING)));
        } else if (device instanceof WoundDcMachineDevice d && fits(t, RHEOSTAT, d.rheostat())) {
            d.setRheostat(t.getDouble(RHEOSTAT));
        } else if (device instanceof AlternatorDevice d && fits(t, EXCITATION, d.excitation())) {
            d.setExcitation(t.getDouble(EXCITATION));
        } else if (device instanceof VoltageRegulatorDevice d && fits(t, SETPOINT, d.setpoint())) {
            d.setSetpoint(t.getDouble(SETPOINT));
        } else if (device instanceof LineSelectorDevice d && t.contains(NUMBER)) {
            Exchanges.setNumber(d, t.getInt(NUMBER));
        }
    }

    private static boolean fits(CompoundTag t, String key, double now) {
        double v = t.getDouble(key);
        return v > 0 && Double.isFinite(v) && v != now;
    }
}
