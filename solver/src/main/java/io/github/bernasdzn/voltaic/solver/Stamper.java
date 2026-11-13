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
 * Write access to the MNA system, handed to elements while they stamp.
 *
 * <p>Node indices are circuit-global and {@link Circuit#GROUND} (0) is
 * ignored, as in CircuitJS1. Voltage sources are addressed by their
 * circuit-global voltage-source number.
 *
 * <p>The stamp helpers mirror CircuitJS1's {@code CirSim.stamp*} methods.
 */
public interface Stamper {
    /**
     * Adds {@code x} to the matrix at (row, col): a voltage change of dv at
     * {@code col} increases the current into {@code row} by x&middot;dv.
     * Rows/columns are MNA indices: nodes, or {@link #voltageSourceIndex}.
     */
    void stampMatrix(int row, int col, double x);

    /** Adds {@code x} to the right-hand side: a current {@code x} injected into {@code row}. */
    void stampRightSide(int row, double x);

    /** MNA index of voltage source number {@code vs}, usable as a row or column. */
    int voltageSourceIndex(int vs);

    default void stampConductance(int n1, int n2, double g) {
        stampMatrix(n1, n1, g);
        stampMatrix(n2, n2, g);
        stampMatrix(n1, n2, -g);
        stampMatrix(n2, n1, -g);
    }

    default void stampResistor(int n1, int n2, double r) {
        double g = 1 / r;
        if (Double.isNaN(g) || Double.isInfinite(g)) {
            throw new IllegalArgumentException("bad resistance " + r);
        }
        stampConductance(n1, n2, g);
    }

    /** A current source pushing {@code i} amps from {@code n1}, through the source, into {@code n2}. */
    default void stampCurrentSource(int n1, int n2, double i) {
        stampRightSide(n1, -i);
        stampRightSide(n2, i);
    }

    /**
     * Matrix part of an ideal voltage source with V(n2) - V(n1) = value.
     * The value itself goes in with {@link #updateVoltageSource}.
     */
    default void stampVoltageSource(int n1, int n2, int vs) {
        int vn = voltageSourceIndex(vs);
        stampMatrix(vn, n1, -1);
        stampMatrix(vn, n2, 1);
        stampMatrix(n1, vn, 1);
        stampMatrix(n2, vn, -1);
    }

    /** Right-hand side of a voltage source stamped with {@link #stampVoltageSource}. */
    default void updateVoltageSource(int vs, double v) {
        stampRightSide(voltageSourceIndex(vs), v);
    }
}
