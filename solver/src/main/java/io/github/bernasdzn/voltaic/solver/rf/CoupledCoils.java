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
package io.github.bernasdzn.voltaic.solver.rf;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * Two magnetically coupled windings (a loose coupler, a tickler coil, an RF
 * transformer), with self inductances L1, L2 and mutual inductance {@code k sqrt(L1 L2)},
 * on the baseband: {@code V = L dI/dt} with L the 2&times;2 inductance matrix. Terminals:
 * winding 1 a, b, winding 2 a, b; dots on the a ends. See {@link EnvCoupledCoils} for the
 * carrier band.
 */
public class CoupledCoils extends Element {
    private final double[] l = new double[4];
    private final double[] gamma = new double[4];
    private boolean trap;
    private final Boolean trapezoidal;
    private double r;
    private final double[] v = new double[2], i = new double[2], cv = new double[2], ci = new double[2];
    private final double[] j = new double[2];

    public CoupledCoils(int a1, int b1, int a2, int b2, double l1, double l2, double k) {
        this(a1, b1, a2, b2, l1, l2, k, null);
    }

    /** {@code trapezoidal}: TRUE or FALSE to fix the rule, null to follow the circuit. */
    public CoupledCoils(int a1, int b1, int a2, int b2, double l1, double l2, double k, Boolean trapezoidal) {
        super(a1, b1, a2, b2);
        set(l, gamma, l1, l2, k);
        this.trapezoidal = trapezoidal;
    }

    /** Fills the inductance matrix and its inverse. */
    static void set(double[] l, double[] gamma, double l1, double l2, double k) {
        if (!(l1 > 0) || !(l2 > 0)) {
            throw new IllegalArgumentException("bad inductances");
        }
        k = Math.max(-0.999, Math.min(0.999, k));
        double m = k * Math.sqrt(l1 * l2);
        l[0] = l1;
        l[1] = m;
        l[2] = m;
        l[3] = l2;
        double det = l1 * l2 - m * m;
        gamma[0] = l2 / det;
        gamma[1] = -m / det;
        gamma[2] = -m / det;
        gamma[3] = l1 / det;
    }

    /** Changes the coupling or the windings (a variometer, a coupler's slide). Only between advances. */
    public void setInductances(double l1, double l2, double k) {
        set(l, gamma, l1, l2, k);
        requestRestamp();
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        trap = trapezoidal != null ? trapezoidal : trapezoidalStep();
        r = (trap ? 2 : 1) / dt;
        for (int a = 0; a < 2; a++) {
            for (int b = 0; b < 2; b++) {
                double y = gamma[2 * a + b] / r;
                s.stampMatrix(node(2 * a), node(2 * b), y);
                s.stampMatrix(node(2 * a), node(2 * b + 1), -y);
                s.stampMatrix(node(2 * a + 1), node(2 * b), -y);
                s.stampMatrix(node(2 * a + 1), node(2 * b + 1), y);
            }
        }
    }

    @Override
    protected void startIteration(double dt) {
        // backward Euler: I_n = Y V_n + I_{n-1}; trapezoidal: I_n = Y V_n + I_{n-1} + Y V_{n-1}
        for (int a = 0; a < 2; a++) {
            double h = i[a];
            if (trap) {
                h += (gamma[2 * a] * v[0] + gamma[2 * a + 1] * v[1]) / r;
            }
            j[a] = h;
        }
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampCurrentSource(node(0), node(1), j[0]);
        s.stampCurrentSource(node(2), node(3), j[1]);
    }

    @Override
    protected void calculateCurrent() {
        v[0] = volts(0) - volts(1);
        v[1] = volts(2) - volts(3);
        for (int a = 0; a < 2; a++) {
            i[a] = (gamma[2 * a] * v[0] + gamma[2 * a + 1] * v[1]) / r + j[a];
        }
    }

    @Override
    protected void stepFinished(double dt) {
        System.arraycopy(v, 0, cv, 0, 2);
        System.arraycopy(i, 0, ci, 0, 2);
    }

    @Override
    protected void rollback() {
        System.arraycopy(cv, 0, v, 0, 2);
        System.arraycopy(ci, 0, i, 0, 2);
    }

    @Override
    public double current() {
        return i[0];
    }

    /** Current in winding 2, a to b. */
    public double current2() {
        return i[1];
    }
}
