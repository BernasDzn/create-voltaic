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
package io.github.bernasdzn.voltaic.solver.grid.device;

/** What {@link MotorSpeedFollower} needs from a DC motor. */
public interface DcDrive {
    /** Armature voltage over the last tick. */
    double voltage();

    /**
     * What of {@link #voltage} there is to turn it: without what the armature's inductance makes while the current changes. A
     * motor that is cut off with current in it has kilovolts at its terminals for a moment, and doesn't run any faster for it.
     */
    default double drivingVoltage() {
        return voltage();
    }

    /** Armature current over the last tick, positive while motoring. */
    double current();

    /** Flux per unit of rated (1 for a permanent magnet; negative if the field is reversed). */
    default double fluxPu() {
        return 1;
    }

    /** Steady speed, RPM, fed {@code terminalVoltage} while drawing {@code current}. */
    double steadyRpm(double terminalVoltage, double current);
}
