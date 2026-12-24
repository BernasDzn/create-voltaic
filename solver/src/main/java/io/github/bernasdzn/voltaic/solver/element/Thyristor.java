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
import java.util.function.DoubleSupplier;

/**
 * The main path of a silicon controlled rectifier or a triac: four layers of silicon that
 * block until something floods them with carriers and then hold themselves on, dropping about
 * a volt, until the current through them falls under the holding current. Terminals: anode
 * (MT2 of a triac), cathode (MT1).
 *
 * <p>The gate's junction is separate elements; what flows into it is read through
 * {@code gate}. More than the trigger current fires the device: an SCR forwards only and
 * from a positive gate only, a triac either way from either sign. So does more voltage than
 * the blocking rating (breakover). A fired triac carries current one way at a time: at the
 * mains' zero crossing it goes out, and needs its gate again.
 */
public class Thyristor extends Element {
    /** Knee and slope of the conducting path: about 0.9 V plus 30 m&Omega;. */
    public static final double KNEE_VOLTS = 0.9;
    public static final double ON_OHMS = 0.03;
    /** Off, the blocking junction leaks. */
    private static final double LEAK = 1e-8;
    /** Smoothing of the knee, volts. */
    private static final double SMOOTH = 0.03;
    /** Below this across it there is nothing to carry the latching current. */
    private static final double MIN_FIRE_VOLTS = 1.0;

    private final boolean bidirectional;
    private final double triggerAmps;
    private final double holdAmps;
    private final double breakoverVolts;
    private final DoubleSupplier gate;
    /** Which way it is conducting: 1 forwards, -1 backwards (a triac), 0 off. */
    private int fired;
    private int lastSide;
    private double current;

    public Thyristor(int anode, int cathode, boolean bidirectional, double triggerAmps, double holdAmps,
                     double breakoverVolts, DoubleSupplier gate) {
        super(anode, cathode);
        if (!(triggerAmps > 0) || !(holdAmps > 0) || !(breakoverVolts > 0)) {
            throw new IllegalArgumentException("bad thyristor");
        }
        this.bidirectional = bidirectional;
        this.triggerAmps = triggerAmps;
        this.holdAmps = holdAmps;
        this.breakoverVolts = breakoverVolts;
        this.gate = gate;
    }

    /** Whether it is latched on. */
    public boolean fired() {
        return fired != 0;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = volts(0) - volts(1);
        double i = LEAK * v, g = LEAK;
        int side = 0;
        if (fired != 0) {
            double u = (fired * v - KNEE_VOLTS) / SMOOTH;
            i += fired * SMOOTH * Linear.softplus(u) / ON_OHMS;
            g += Linear.logistic(u) / ON_OHMS;
            side = u > 0 ? 1 : -1;
        }
        if (side != lastSide) {
            it.jacobianMoved();
            lastSide = side;
        }
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
        current = i;
    }

    @Override
    protected void stepFinished(double dt) {
        double v = volts(0) - volts(1);
        if (fired == 0) {
            double ig = gate.getAsDouble();
            int way = 0;
            if (v > breakoverVolts || v > MIN_FIRE_VOLTS && (bidirectional ? Math.abs(ig) : ig) > triggerAmps) {
                way = 1;
            } else if (bidirectional && (v < -breakoverVolts || v < -MIN_FIRE_VOLTS && Math.abs(ig) > triggerAmps)) {
                way = -1;
            }
            if (way != 0) {
                fired = way;
                requestRestamp();
            }
        } else if (fired * current < holdAmps && Math.abs(gate.getAsDouble()) < triggerAmps) {
            fired = 0;
            requestRestamp();
        } else if (fired * v < 0) {
            fired = 0; // the current has reversed under it, gate or no gate
            requestRestamp();
        }
    }

    @Override
    public double current() {
        return current;
    }
}
