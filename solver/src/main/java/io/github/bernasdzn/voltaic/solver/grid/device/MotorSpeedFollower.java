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

/**
 * Finds the running speed of a DC motor whose shaft speed is imposed from outside,
 * as in Create, where generators announce a speed instead of integrating torque.
 * <p>
 * Each tick, given how loaded the shaft is, it moves its target towards the speed at
 * which the motor's back-EMF lets exactly the load current through. Feeding the
 * target back as the machine's speed converges on the real operating point,
 * including the sag of a weak supply.
 */
public final class MotorSpeedFollower {
    /** Fraction of the remaining error closed per tick. */
    public static final double SMOOTHING = 0.25;

    private final DcDrive motor;
    private final double ratedCurrent;
    private final double noLoadFraction;
    private double target;

    public MotorSpeedFollower(DcDrive motor, double ratedCurrent, double noLoadFraction) {
        this.motor = motor;
        this.ratedCurrent = ratedCurrent;
        this.noLoadFraction = noLoadFraction;
    }

    /**
     * @param loadFraction stress over capacity on the motor's kinetic network, 0 to 1
     * @return the new target speed in RPM; its sign follows the supply polarity
     */
    public double update(double loadFraction) {
        double load = noLoadFraction + Math.max(0, Math.min(1, loadFraction));
        // the load is a torque: a weak field needs more armature current to carry it
        double flux = Math.max(0.05, Math.abs(motor.fluxPu()));
        double steady = motor.steadyRpm(motor.drivingVoltage(), load * ratedCurrent / flux);
        target += (steady - target) * SMOOTHING;
        if (Math.abs(target) < 1e-3) {
            target = 0;
        }
        return target;
    }

    public double target() {
        return target;
    }

    /** Restores the target, e.g. after loading. */
    public void setTarget(double rpm) {
        this.target = rpm;
    }
}
