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
 * An EMF behind a series impedance R + j&omega;L: the Thevenin model of a
 * synchronous alternator (L is its synchronous inductance) or of a supply.
 * Terminal 0 is the positive (live) side.
 */
public class AcSource extends AcElement {
    private Complex emf;
    private double resistance;
    private double inductance;
    private Complex current = Complex.ZERO;

    public AcSource(int pos, int neg, Complex emf, double resistance, double inductance) {
        super(pos, neg);
        this.emf = emf;
        this.resistance = resistance;
        this.inductance = inductance;
    }

    @Override
    protected int internalNodeCount() {
        return 1;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    public Complex emf() {
        return emf;
    }

    public void setEmf(Complex emf) {
        this.emf = emf;
    }

    public Complex impedance() {
        Complex z = new Complex(resistance, omega() * inductance);
        return z.abs() < RlcBranch.MIN_IMPEDANCE ? Complex.real(RlcBranch.MIN_IMPEDANCE) : z;
    }

    @Override
    protected void stamp(AcStamper s) {
        Complex z = new Complex(resistance, omega() * inductance);
        if (z.abs() < RlcBranch.MIN_IMPEDANCE) {
            // an ideal source: the internal node is unused (GMIN holds it)
            s.voltageSource(node(0), node(1), vs(0), emf);
            return;
        }
        // terminal 0 -- Z -- internal ==(EMF, + at internal)== terminal 1
        s.admittance(node(0), node(2), z.reciprocal());
        s.voltageSource(node(2), node(1), vs(0), emf);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, Complex i) {
        current = i;
    }

    /** Current from terminal 0 through the source to terminal 1 (negative real power when delivering). */
    @Override
    public Complex current() {
        return current;
    }
}
