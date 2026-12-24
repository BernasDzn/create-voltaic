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
import io.github.bernasdzn.voltaic.solver.Stamper;

/** Linear resistor. Ported from CircuitJS1's {@code ResistorElm}. */
public class Resistor extends Element {
    private double resistance;
    /** What it was when the circuit was last solved: the voltages across it belong to this one. */
    private double solved;

    public Resistor(int a, int b, double resistance) {
        super(a, b);
        checkResistance(resistance);
        this.resistance = solved = resistance;
    }

    static void checkResistance(double r) {
        if (!(r > 0) || Double.isInfinite(r)) {
            throw new IllegalArgumentException("resistance must be positive and finite: " + r);
        }
    }

    public double resistance() {
        return resistance;
    }

    /** Changes the resistance; the circuit restamps before its next step. */
    public void setResistance(double resistance) {
        checkResistance(resistance);
        if (resistance != this.resistance) {
            this.resistance = resistance;
            requestRestamp();
        }
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        solved = resistance;
        s.stampResistor(node(0), node(1), resistance);
    }

    /**
     * The current of the last step solved. A contact that has just closed still has the open one's
     * voltage across it, and no current until the next step: 120 V over its 50 milliohms is none it has.
     */
    @Override
    public double current() {
        return voltageDiff() / solved;
    }
}
