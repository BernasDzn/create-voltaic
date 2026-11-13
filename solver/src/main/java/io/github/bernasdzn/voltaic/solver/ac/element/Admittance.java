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

/** A two-terminal admittance set directly, for loads modelled by their owner (e.g. a rectifier). */
public class Admittance extends AcElement {
    private Complex admittance;
    private Complex current = Complex.ZERO;

    public Admittance(int a, int b, Complex admittance) {
        super(a, b);
        this.admittance = admittance;
    }

    public Complex admittance() {
        return admittance;
    }

    public void setAdmittance(Complex y) {
        admittance = y;
    }

    @Override
    protected void stamp(AcStamper s) {
        s.admittance(node(0), node(1), admittance);
    }

    @Override
    protected void stepFinished(double dt) {
        current = voltageDiff().times(admittance);
    }

    @Override
    public Complex current() {
        return current;
    }
}
