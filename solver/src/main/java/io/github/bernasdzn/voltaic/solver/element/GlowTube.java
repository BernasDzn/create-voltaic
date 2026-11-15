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
 * A cold-cathode glow discharge: a neon lamp or a voltage regulator tube. Dark, it
 * passes only leakage until the voltage across it reaches the striking voltage; then the
 * gas glows and holds the voltage near its maintaining voltage, the current rising
 * through a small dynamic resistance, until the current falls below the holding current
 * and it goes out. So it has hysteresis: the strike-and-quench that makes neon
 * relaxation oscillators blink, and a regulator tube's need for a starting margin.
 *
 * <p>A neon lamp conducts either way (the glow sits on whichever electrode is the
 * cathode); a regulator tube only from anode (terminal 0) to cathode.
 */
public class GlowTube extends Element {
    private static final double LEAK = 1e-10;
    /** Smoothing of the glow's knee, in volts. */
    private static final double KNEE = 0.2;

    private final double strike;
    private final double maintain;
    private final double resistance;
    private final double hold;
    private final boolean bipolar;
    private boolean lit;
    private boolean broken;
    private double current;
    private int lastRegion;

    public GlowTube(int a, int b, double strike, double maintain, double dynamicResistance, double holdCurrent,
                    boolean bipolar) {
        super(a, b);
        if (!(strike >= maintain) || !(maintain > 0) || !(dynamicResistance > 0) || !(holdCurrent > 0)) {
            throw new IllegalArgumentException("bad glow tube");
        }
        this.strike = strike;
        this.maintain = maintain;
        this.resistance = dynamicResistance;
        this.hold = holdCurrent;
        this.bipolar = bipolar;
    }

    /** A neon indicator lamp striking at {@code strike} volts. */
    public static GlowTube neon(int a, int b, double strike) {
        return new GlowTube(a, b, strike, 0.68 * strike, 2000, 5e-5, true);
    }

    /** A regulator tube holding {@code volts} (an OA2 holds 150 V from 5 to 30 mA). */
    public static GlowTube regulator(int anode, int cathode, double volts) {
        return new GlowTube(anode, cathode, 1.25 * volts, volts, 80, 1e-3, false);
    }

    public boolean lit() {
        return lit;
    }

    public double maintainingVoltage() {
        return maintain;
    }

    /** Breaks it for good (the gas gone, an electrode sputtered away): from now on it never strikes. */
    public void breakDown() {
        broken = true;
        if (lit) {
            lit = false;
            requestRestamp();
        }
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
        double i = LEAK * v, g = LEAK;
        int region = 0;
        if (lit) {
            double u = (v - maintain) / KNEE;
            i += KNEE * Linear.softplus(u) / resistance;
            g += Linear.logistic(u) / resistance;
            region = u > 0 ? 1 : 0;
            if (bipolar) {
                double w = (-v - maintain) / KNEE;
                i -= KNEE * Linear.softplus(w) / resistance;
                g += Linear.logistic(w) / resistance;
                region = w > 0 ? -1 : region;
            }
        }
        if (region != lastRegion) {
            it.jacobianMoved();
        }
        lastRegion = region;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
        current = i;
    }

    @Override
    protected void stepFinished(double dt) {
        double v = volts(0) - volts(1);
        if (!lit) {
            if (!broken && (v > strike || bipolar && -v > strike)) {
                lit = true;
                requestRestamp();
            }
        } else if (Math.abs(current) < hold || !bipolar && current < 0) {
            lit = false;
            requestRestamp();
        }
    }

    @Override
    public double current() {
        return current;
    }
}
