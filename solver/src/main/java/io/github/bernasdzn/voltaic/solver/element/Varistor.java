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
 * A metal-oxide varistor: {@code I = 1 mA (V / Vn)^alpha} either way, so it barely leaks
 * below its varistor voltage {@code Vn} and clamps hard above it (a 20 % rise is a
 * hundredfold the current). Newton steps on the steep law are taken in ratio, at most
 * {@link #STEP_RATIO} a time, once past where it starts to conduct. Failed, a varistor
 * goes short, as real ones do.
 */
public class Varistor extends Element {
    public static final double ALPHA = 25;
    public static final double REFERENCE_CURRENT = 1e-3;
    private static final double STEP_RATIO = 1.08;
    private static final double LEAK = 1e-9;
    public static final double SHORTED = 0.5;

    private final double vn;
    private double lastV;
    private double lastG = LEAK;
    private double current;
    private boolean shorted;
    private boolean cut;

    public Varistor(int a, int b, double varistorVoltage) {
        super(a, b);
        if (!(varistorVoltage > 0)) {
            throw new IllegalArgumentException("bad varistor");
        }
        this.vn = varistorVoltage;
    }

    public boolean isShorted() {
        return shorted;
    }

    /** Fails it short for good. */
    public void shortOut() {
        shorted = true;
        requestRestamp();
    }

    /** Takes it out of the circuit for good (an arrester whose disconnector has blown). */
    public void cutOut() {
        cut = true;
        requestRestamp();
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean bypassable() {
        return true;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = volts(0) - volts(1);
        if (cut) {
            s.stampConductance(node(0), node(1), LEAK);
            current = LEAK * v;
            return;
        }
        if (shorted) {
            s.stampResistor(node(0), node(1), SHORTED);
            current = v / SHORTED;
            return;
        }
        if (Math.abs(v - lastV) > 1e-3 * Math.max(1, vn)) {
            it.notConverged();
        }
        // limit growth past the knee to a ratio a step, as a diode's is limited in log
        double knee = 0.8 * vn;
        double a = Math.abs(v), old = Math.abs(lastV);
        if (a > knee && a > old * STEP_RATIO) {
            a = Math.max(knee, old * STEP_RATIO);
            v = Math.signum(v) * a;
            it.notConverged();
        }
        lastV = v;
        double x = a / vn;
        double pow = Math.pow(x, ALPHA - 1);
        double i = Math.signum(v) * REFERENCE_CURRENT * pow * x + LEAK * v;
        double g = REFERENCE_CURRENT * ALPHA * pow / vn + LEAK;
        if (Iteration.movedFar(lastG, g)) {
            it.jacobianMoved();
        }
        lastG = g;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
        current = i;
    }

    @Override
    public double current() {
        return current;
    }
}
