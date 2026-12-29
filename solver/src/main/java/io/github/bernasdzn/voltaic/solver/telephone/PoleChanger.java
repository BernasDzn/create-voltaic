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
package io.github.bernasdzn.voltaic.solver.telephone;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * What rings a telephone from a battery: a vibrating relay that turns the battery's two poles round on the line and
 * back, 25 times a second. Between two rings it leaves them as they are, so that a handset that is lifted then is
 * noticed as well. Two resistances (they are the windings of the ring trip relay) keep a short circuit in bounds.
 */
final class PoleChanger extends Element {
    static final double HERTZ = 25;
    private static final double OHMS = 200;

    /** 0: not on the line. 1: as the battery stands. -1: turned round. */
    private int poles;

    PoleChanger(int plus, int minus, int a, int b) {
        super(plus, minus, a, b);
    }

    void set(int poles) {
        if (this.poles != poles) {
            this.poles = poles;
            requestRestamp();
        }
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        if (poles != 0) {
            s.stampResistor(node(0), node(poles > 0 ? 2 : 3), OHMS);
            s.stampResistor(node(1), node(poles > 0 ? 3 : 2), OHMS);
        }
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    /** The current that goes out on the line and comes back, A. */
    @Override
    public double current() {
        return poles == 0 ? 0 : 0.5 * (volts(0) - volts(poles > 0 ? 2 : 3) + volts(poles > 0 ? 3 : 2) - volts(1)) / OHMS;
    }
}
