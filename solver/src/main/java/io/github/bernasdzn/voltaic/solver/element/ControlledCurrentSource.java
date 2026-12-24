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
 * A current from {@code from}, through the element, to {@code to}, in proportion to a
 * voltage elsewhere: {@code gm (V(xp) - V(xn))}. An optocoupler's light is one: the LED's
 * current, read across its own bulk resistance, frees that share of carriers in the
 * phototransistor's base on the far side of the gap.
 */
public class ControlledCurrentSource extends Element {
    private double gm;

    public ControlledCurrentSource(int from, int to, int xp, int xn, double gm) {
        super(from, to, xp, xn);
        this.gm = gm;
    }

    /** Changes the gain (0 cuts the link); the circuit restamps. */
    public void setGain(double gm) {
        if (gm != this.gm) {
            this.gm = gm;
            requestRestamp();
        }
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        Linear.vccs(s, node(0), node(1), node(2), node(3), gm);
    }

    @Override
    public double current() {
        return gm * (volts(2) - volts(3));
    }
}
