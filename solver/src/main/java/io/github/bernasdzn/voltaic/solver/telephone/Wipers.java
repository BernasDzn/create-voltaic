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
 * A selector's two speaking wipers on the bank: once its switching relay has cut them through, they join the line they
 * stand on. The bank's contacts are the terminals of all the lines of the exchange.
 */
final class Wipers extends Element {
    private static final double CONTACT_OHMS = 0.1;

    private int line = -1;

    /** @param nodes the wipers a and b, then a and b of each line */
    Wipers(int[] nodes) {
        super(nodes);
    }

    /** Joins them to a line, by its place in the bank, or to none (-1). */
    void on(int line) {
        if (this.line != line) {
            this.line = line;
            requestRestamp();
        }
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        if (line >= 0) {
            s.stampResistor(node(0), node(2 + 2 * line), CONTACT_OHMS);
            s.stampResistor(node(1), node(3 + 2 * line), CONTACT_OHMS);
        }
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    public double current() {
        return line < 0 ? 0 : (volts(0) - volts(2 + 2 * line)) / CONTACT_OHMS;
    }
}
