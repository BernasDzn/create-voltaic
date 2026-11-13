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
package io.github.bernasdzn.voltaic.solver.ac.element;

import io.github.bernasdzn.voltaic.solver.ac.Complex;

/**
 * An induction motor by its per-phase equivalent circuit:
 * R1 + jX1 in series with jXm in parallel with R2/s + jX2, where s is the slip.
 * The owner sets the slip from the shaft speed every tick; the motor's current,
 * power factor and torque follow. Negative slip (driven above synchronous speed)
 * makes it an induction generator.
 */
public class InductionMotor extends RlcBranch {
    // per-unit parameters of a mid-sized squirrel-cage motor
    private static final double R1 = 0.03, X1 = 0.08, XM = 2.5, R2 = 0.03, X2 = 0.08;

    private final double r1, l1, lm, r2, l2;
    private double slip = 1;
    private Complex rotorCurrent = Complex.ZERO;

    /** @param ratedVa apparent power base; rated shaft power is roughly 0.8 of it */
    public InductionMotor(int a, int b, double ratedVolts, double ratedVa, double ratedHz) {
        super(a, b, 1, 0, 0);
        double zb = ratedVolts * ratedVolts / ratedVa;
        double w = 2 * Math.PI * ratedHz;
        r1 = R1 * zb;
        l1 = X1 * zb / w;
        lm = XM * zb / w;
        r2 = R2 * zb;
        l2 = X2 * zb / w;
    }

    public double slip() {
        return slip;
    }

    /** Sets the slip, (n<sub>sync</sub> - n) / n<sub>sync</sub>: 1 at standstill, near 0 at no load. */
    public void setSlip(double slip) {
        this.slip = slip;
    }

    private Complex rotorBranch(double w) {
        double s = Math.abs(slip) < 1e-6 ? Math.copySign(1e-6, slip == 0 ? 1 : slip) : slip;
        return new Complex(r2 / s, w * l2);
    }

    @Override
    public Complex admittance() {
        double w = omega();
        if (w == 0) {
            return Complex.real(1 / r1); // stator winding resistance on DC
        }
        Complex zm = new Complex(0, w * lm);
        Complex zr = rotorBranch(w);
        Complex parallel = zm.times(zr).div(zm.plus(zr));
        return new Complex(r1, w * l1).plus(parallel).reciprocal();
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        double w = omega();
        if (w == 0) {
            rotorCurrent = Complex.ZERO;
            return;
        }
        Complex zm = new Complex(0, w * lm);
        Complex zr = rotorBranch(w);
        // current divider between the magnetising and rotor branches
        rotorCurrent = current().times(zm).div(zm.plus(zr));
    }

    /** Power crossing the air gap into the rotor, in watts (negative when generating). */
    public double airGapPower() {
        double s = Math.abs(slip) < 1e-6 ? 1e-6 : slip;
        return rotorCurrent.abs2() * r2 / s;
    }

    /** Mechanical power delivered to the shaft, P<sub>ag</sub>(1 - s). */
    public double shaftPower() {
        return airGapPower() * (1 - slip);
    }
}
