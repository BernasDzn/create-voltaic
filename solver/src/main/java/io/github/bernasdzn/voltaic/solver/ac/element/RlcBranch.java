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
package io.github.bernasdzn.voltaic.solver.ac.element;

import io.github.bernasdzn.voltaic.solver.ac.AcElement;
import io.github.bernasdzn.voltaic.solver.ac.AcStamper;
import io.github.bernasdzn.voltaic.solver.ac.Complex;

/**
 * A series resistance, inductance and capacitance between two nodes. Leave
 * {@code capacitance} at 0 for no capacitor. Reactances follow the circuit
 * frequency, so a coil passes DC freely and a capacitor blocks it.
 */
public class RlcBranch extends AcElement {
    /** Smallest impedance magnitude stamped, to keep the matrix well conditioned. */
    public static final double MIN_IMPEDANCE = 1e-6;

    private double resistance;
    private double inductance;
    private double capacitance;
    private Complex current = Complex.ZERO;

    public RlcBranch(int a, int b, double resistance, double inductance, double capacitance) {
        super(a, b);
        this.resistance = resistance;
        this.inductance = inductance;
        this.capacitance = capacitance;
    }

    public static RlcBranch resistor(int a, int b, double r) {
        return new RlcBranch(a, b, r, 0, 0);
    }

    public double resistance() {
        return resistance;
    }

    public void setResistance(double r) {
        resistance = r;
    }

    public double inductance() {
        return inductance;
    }

    public void setInductance(double l) {
        inductance = l;
    }

    public double capacitance() {
        return capacitance;
    }

    /** Series capacitance in farads; 0 means none (a plain R-L branch). */
    public void setCapacitance(double c) {
        capacitance = c;
    }

    /** Admittance at the current frequency; zero for an open (a capacitor at DC). */
    public Complex admittance() {
        double w = omega();
        double x = w * inductance;
        if (capacitance > 0) {
            if (w == 0) {
                return Complex.ZERO;
            }
            x -= 1 / (w * capacitance);
        }
        Complex z = new Complex(resistance, x);
        if (z.abs() < MIN_IMPEDANCE) {
            z = Complex.real(MIN_IMPEDANCE);
        }
        return z.reciprocal();
    }

    @Override
    protected void stamp(AcStamper s) {
        s.admittance(node(0), node(1), admittance());
    }

    @Override
    protected void stepFinished(double dt) {
        current = voltageDiff().times(admittance());
    }

    @Override
    public Complex current() {
        return current;
    }
}
