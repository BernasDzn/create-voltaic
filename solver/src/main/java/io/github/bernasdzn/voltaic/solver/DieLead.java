/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
package io.github.bernasdzn.voltaic.solver;

/**
 * A node that the inside of a big chip sets ({@link Die}), for while the circuit solves everything in one matrix
 * and the die stands still: held where the die left it, through about what a transistor on it has.
 */
final class DieLead extends Element {
    private static final double SIEMENS = 5e-3;
    private boolean high;

    DieLead(int node, int supply) {
        super(node, supply);
    }

    void set(boolean high) {
        if (high != this.high) {
            this.high = high;
            requestRestamp();
        }
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        if (high) {
            s.stampResistor(node(0), node(1), 1 / SIEMENS);
        } else {
            s.stampResistor(node(0), Circuit.GROUND, 1 / SIEMENS);
        }
    }

    @Override
    public double current() {
        return SIEMENS * (high ? voltageDiff() : volts(0));
    }
}
