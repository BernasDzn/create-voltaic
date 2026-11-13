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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * Permanent-magnet (or separately excited) DC machine: a back-EMF of
 * {@code k&omega;} behind the armature resistance. The same element works as a
 * motor or a generator; the shaft speed is set from outside (by Create) and
 * the element reports the electromagnetic torque back.
 *
 * <p>Terminal 0 is positive, terminal 1 is negative. {@link #current()} is
 * positive while motoring (current flows in at the positive terminal).
 * {@link #torque()} is positive when it drives the shaft forward and negative
 * when it brakes it (generating).
 */
public class DcMachine extends Element {
    private final double armatureResistance;
    private final double torqueConstant; // k: V per rad/s, equal to N·m per A
    private double angularVelocity;      // rad/s
    private double sourceCurrent;        // through the EMF from negative to the internal node

    public DcMachine(int positive, int negative, double armatureResistance, double torqueConstant) {
        super(positive, negative);
        if (!(armatureResistance > 0) || !(torqueConstant > 0)) {
            throw new IllegalArgumentException("bad machine parameters");
        }
        this.armatureResistance = armatureResistance;
        this.torqueConstant = torqueConstant;
    }

    /**
     * Sizes a machine from a nameplate: it generates {@code ratedVoltage} at
     * {@code ratedRpm} with no load, and its armature resistance drops
     * {@code copperLossFraction} of the rated voltage at {@code ratedCurrent}.
     */
    public static DcMachine fromRating(int positive, int negative, double ratedVoltage, double ratedRpm,
                                       double ratedCurrent, double copperLossFraction) {
        double k = ratedVoltage / rpmToRadPerSec(ratedRpm);
        double r = copperLossFraction * ratedVoltage / ratedCurrent;
        return new DcMachine(positive, negative, r, k);
    }

    public static double rpmToRadPerSec(double rpm) {
        return rpm * 2 * Math.PI / 60;
    }

    public double armatureResistance() {
        return armatureResistance;
    }

    public double torqueConstant() {
        return torqueConstant;
    }

    public double angularVelocity() {
        return angularVelocity;
    }

    /** Sets the shaft speed in rad/s (negative for reverse). */
    public void setAngularVelocity(double omega) {
        this.angularVelocity = omega;
    }

    public void setRpm(double rpm) {
        setAngularVelocity(rpmToRadPerSec(rpm));
    }

    /** Back-EMF in volts. */
    public double emf() {
        return torqueConstant * angularVelocity;
    }

    /** Electromagnetic torque on the shaft in N·m: positive drives it, negative brakes it. */
    public double torque() {
        return torqueConstant * current();
    }

    /** Mechanical power delivered to the shaft in watts (negative while generating). */
    public double mechanicalPower() {
        return torque() * angularVelocity;
    }

    @Override
    protected int internalNodeCount() {
        return 1;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        // positive -> [Ra] -> internal -> [EMF] -> negative
        s.stampResistor(node(0), node(2), armatureResistance);
        s.stampVoltageSource(node(1), node(2), vs(0));
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.updateVoltageSource(vs(0), emf());
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.sourceCurrent = current;
    }

    /** Positive while motoring. */
    @Override
    public double current() {
        return -sourceCurrent;
    }
}
