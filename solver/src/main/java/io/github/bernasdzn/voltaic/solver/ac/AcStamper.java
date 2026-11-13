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
package io.github.bernasdzn.voltaic.solver.ac;

/**
 * Writes an element's contribution into the complex MNA system. Node 0 is ground
 * and is skipped. Voltage-source rows are addressed with {@link #voltageSourceRow}.
 */
public interface AcStamper {
    void stampMatrix(int row, int col, Complex x);

    void stampRightSide(int row, Complex x);

    /** Matrix row/column of voltage source {@code vs}, for use with the other methods. */
    int voltageSourceRow(int vs);

    /** An admittance {@code y} between nodes {@code a} and {@code b}. */
    default void admittance(int a, int b, Complex y) {
        stampMatrix(a, a, y);
        stampMatrix(b, b, y);
        stampMatrix(a, b, y.negate());
        stampMatrix(b, a, y.negate());
    }

    /** An impedance {@code z} between nodes {@code a} and {@code b}. */
    default void impedance(int a, int b, Complex z) {
        admittance(a, b, z.reciprocal());
    }

    /** An ideal source holding V(a) - V(b) = {@code v}. Its solved current flows from a to b through the source. */
    default void voltageSource(int a, int b, int vs, Complex v) {
        int r = voltageSourceRow(vs);
        stampMatrix(r, a, Complex.ONE);
        stampMatrix(r, b, Complex.ONE.negate());
        stampMatrix(a, r, Complex.ONE);
        stampMatrix(b, r, Complex.ONE.negate());
        stampRightSide(r, v);
    }

    /** A current {@code i} flowing from node a, through the source, into node b. */
    default void currentSource(int a, int b, Complex i) {
        stampRightSide(a, i.negate());
        stampRightSide(b, i);
    }
}
