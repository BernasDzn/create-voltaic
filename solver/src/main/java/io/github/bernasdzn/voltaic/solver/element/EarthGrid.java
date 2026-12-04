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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * The soil under a network's earth electrodes: a linear multiport from each electrode's node to
 * remote earth (the circuit's ground). Its resistance matrix holds every electrode's own
 * resistance on the diagonal and the mutual resistance of each pair off it, so the potential
 * of electrode i is {@code V_i = Σ R_ij I_j}; it is stamped as the inverse, a conductance
 * matrix. With one electrode it is just a resistor to ground.
 */
public class EarthGrid extends Element {
    private double[][] resistance;
    private double[][] conductance;

    public EarthGrid(int[] nodes, double[][] resistance) {
        super(nodes);
        setResistance(resistance);
    }

    /** Sets the resistance matrix (symmetric, ohms); the circuit restamps before its next step. */
    public void setResistance(double[][] r) {
        int n = terminalCount();
        if (r.length != n) {
            throw new IllegalArgumentException("need a " + n + "x" + n + " matrix");
        }
        double[][] copy = new double[n][];
        for (int i = 0; i < n; i++) {
            if (r[i].length != n || !(r[i][i] > 0) || !Double.isFinite(r[i][i])) {
                throw new IllegalArgumentException("bad earth resistance row " + i);
            }
            copy[i] = r[i].clone();
        }
        resistance = copy;
        conductance = invert(copy);
        requestRestamp();
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int n = terminalCount();
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                s.stampMatrix(node(i), node(j), conductance[i][j]);
            }
        }
    }

    /** Current leaving electrode {@code i} into the soil, amps. */
    public double current(int i) {
        double sum = 0;
        for (int j = 0; j < terminalCount(); j++) {
            sum += conductance[i][j] * volts(j);
        }
        return sum;
    }

    /** Total current into the soil from every electrode (zero unless something else is earthed). */
    @Override
    public double current() {
        double sum = 0;
        for (int i = 0; i < terminalCount(); i++) {
            sum += current(i);
        }
        return sum;
    }

    @Override
    public double voltageDiff() {
        return volts(0);
    }

    /** Electrode {@code i}'s own resistance to remote earth, ohms. */
    public double selfResistance(int i) {
        return resistance[i][i];
    }

    /**
     * Resistance to remote earth of all the electrodes joined together, ohms: one over the sum
     * of the conductance matrix's entries.
     */
    public double combinedResistance() {
        double g = 0;
        for (double[] row : conductance) {
            for (double x : row) {
                g += x;
            }
        }
        return 1 / g;
    }

    /** Inverse of a small symmetric positive-definite matrix, by Gauss-Jordan with pivoting. */
    static double[][] invert(double[][] a) {
        int n = a.length;
        double[][] m = new double[n][2 * n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(a[i], 0, m[i], 0, n);
            m[i][n + i] = 1;
        }
        for (int c = 0; c < n; c++) {
            int p = c;
            for (int r = c + 1; r < n; r++) {
                if (Math.abs(m[r][c]) > Math.abs(m[p][c])) {
                    p = r;
                }
            }
            if (!(Math.abs(m[p][c]) > 0)) {
                throw new IllegalArgumentException("singular earth resistance matrix");
            }
            double[] t = m[c];
            m[c] = m[p];
            m[p] = t;
            double d = m[c][c];
            for (int k = 0; k < 2 * n; k++) {
                m[c][k] /= d;
            }
            for (int r = 0; r < n; r++) {
                if (r != c && m[r][c] != 0) {
                    double f = m[r][c];
                    for (int k = 0; k < 2 * n; k++) {
                        m[r][k] -= f * m[c][k];
                    }
                }
            }
        }
        double[][] inv = new double[n][n];
        for (int i = 0; i < n; i++) {
            System.arraycopy(m[i], n, inv[i], 0, n);
        }
        return inv;
    }
}
