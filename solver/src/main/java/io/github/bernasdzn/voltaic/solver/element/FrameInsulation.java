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
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A machine's metal frame as the circuit sees it: the insulation between each of its
 * conductors and the frame (a conductance per conductor, zero while it is sound and dry),
 * and the frame's own paths to earth (the ground it stands on, and a body touching it).
 * Terminals: the conductors, then the frame. Everything is linear; any change restamps.
 */
public class FrameInsulation extends Element {
    private final double[] leak;
    private double toEarth;

    public FrameInsulation(int[] conductors, int frame) {
        super(join(conductors, frame));
        leak = new double[conductors.length];
    }

    private static int[] join(int[] conductors, int frame) {
        int[] t = new int[conductors.length + 1];
        System.arraycopy(conductors, 0, t, 0, conductors.length);
        t[conductors.length] = frame;
        return t;
    }

    public int conductors() {
        return leak.length;
    }

    /** Conductance from conductor {@code i} to the frame, siemens. */
    public void setLeak(int i, double g) {
        if (!(g >= 0) || !Double.isFinite(g)) {
            throw new IllegalArgumentException("bad leak conductance " + g);
        }
        if (g != leak[i]) {
            leak[i] = g;
            requestRestamp();
        }
    }

    public double leak(int i) {
        return leak[i];
    }

    /** Conductance from the frame to earth (its footing and anyone touching it), siemens. */
    public void setToEarth(double g) {
        if (!(g >= 0) || !Double.isFinite(g)) {
            throw new IllegalArgumentException("bad earth conductance " + g);
        }
        if (g != toEarth) {
            toEarth = g;
            requestRestamp();
        }
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int f = node(leak.length);
        for (int i = 0; i < leak.length; i++) {
            if (leak[i] > 0) {
                s.stampConductance(node(i), f, leak[i]);
            }
        }
        if (toEarth > 0) {
            s.stampMatrix(f, f, toEarth);
        }
    }

    /** Voltage of the frame over remote earth, volts. */
    public double frameVoltage() {
        return volts(leak.length);
    }

    /** Voltage across conductor {@code i}'s insulation (conductor minus frame), volts. */
    public double stress(int i) {
        return volts(i) - volts(leak.length);
    }

    /** Current leaking from the conductors into the frame, amps. */
    @Override
    public double current() {
        double sum = 0;
        for (int i = 0; i < leak.length; i++) {
            sum += leak[i] * stress(i);
        }
        return sum;
    }

    /** Power dissipated in the insulation itself, watts. */
    public double insulationPower() {
        double p = 0;
        for (int i = 0; i < leak.length; i++) {
            double v = stress(i);
            p += leak[i] * v * v;
        }
        return p;
    }
}
