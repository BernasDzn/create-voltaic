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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * Ideal DC current source pushing {@code current} amps from {@code from}, through
 * the source, out into {@code to}. Ported from CircuitJS1's {@code CurrentElm}.
 */
public class CurrentSource extends Element {
    private double current;

    public CurrentSource(int from, int to, double current) {
        super(from, to);
        this.current = current;
    }

    public void setCurrent(double current) {
        this.current = current;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampCurrentSource(node(0), node(1), current);
    }

    @Override
    public double current() {
        return current;
    }
}
