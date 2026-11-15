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
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A resistance on the carrier band (both planes). Terminals: a and b on the in-phase
 * plane, then a and b on the quadrature plane. Resistive parts of a board (resistors,
 * pots, switch contacts, lamp filaments) are mirrored onto the band with one of these.
 */
public class EnvResistor extends Element {
    private double resistance;

    public EnvResistor(int ai, int bi, int aq, int bq, double resistance) {
        super(ai, bi, aq, bq);
        this.resistance = check(resistance);
    }

    private static double check(double r) {
        if (!(r > 0) || !Double.isFinite(r)) {
            throw new IllegalArgumentException("bad resistance " + r);
        }
        return r;
    }

    public double resistance() {
        return resistance;
    }

    /** Only between advances, or from a step listener. */
    public void setResistance(double r) {
        r = check(r);
        if (r != resistance) {
            resistance = r;
            requestRestamp();
        }
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        Envelope.admittance(s, node(0), node(1), node(2), node(3), 1 / resistance, 0);
    }

    /** Envelope amplitude of the current through it (peak amps). */
    public double currentAmplitude() {
        return Math.hypot(volts(0) - volts(1), volts(2) - volts(3)) / resistance;
    }

    /** Mean power the carrier dissipates in it, watts (half the peak product). */
    public double carrierPower() {
        double a = currentAmplitude();
        return 0.5 * a * a * resistance;
    }

    @Override
    public double current() {
        return (volts(0) - volts(1)) / resistance;
    }
}
