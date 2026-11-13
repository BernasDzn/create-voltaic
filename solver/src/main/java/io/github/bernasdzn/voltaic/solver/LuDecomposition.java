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
 * Dense LU factorization with partial pivoting (Crout's method), ported from
 * CircuitJS1's {@code CirSim.lu_factor} / {@code CirSim.lu_solve}.
 *
 * <p>Dense is fine for the network sizes of Phase 1 (lumped wire runs keep
 * matrices small). A sparse solver can replace this behind the same calls.
 */
public final class LuDecomposition {
    private LuDecomposition() {}

    /**
     * Factors {@code a} in place. Returns {@code false} if the matrix is
     * obviously singular (a row of all zeroes).
     */
    public static boolean factor(double[][] a, int n, int[] ipvt) {
        // check for a possible singular matrix by scanning for rows that are all zeroes
        for (int i = 0; i != n; i++) {
            boolean rowAllZeros = true;
            for (int j = 0; j != n; j++) {
                if (a[i][j] != 0) {
                    rowAllZeros = false;
                    break;
                }
            }
            if (rowAllZeros) {
                return false;
            }
        }

        // use Crout's method; loop through the columns
        for (int j = 0; j != n; j++) {
            // calculate upper triangular elements for this column
            for (int i = 0; i != j; i++) {
                double q = a[i][j];
                for (int k = 0; k != i; k++) {
                    q -= a[i][k] * a[k][j];
                }
                a[i][j] = q;
            }

            // calculate lower triangular elements for this column
            double largest = 0;
            int largestRow = -1;
            for (int i = j; i != n; i++) {
                double q = a[i][j];
                for (int k = 0; k != j; k++) {
                    q -= a[i][k] * a[k][j];
                }
                a[i][j] = q;
                double x = Math.abs(q);
                if (x >= largest) {
                    largest = x;
                    largestRow = i;
                }
            }
            if (largestRow < 0) {
                // NaN in the column; treat as singular
                return false;
            }

            // pivoting
            if (j != largestRow) {
                double[] tmp = a[largestRow];
                a[largestRow] = a[j];
                a[j] = tmp;
            }

            // keep track of row interchanges
            ipvt[j] = largestRow;

            // CircuitJS1 patches an exact zero pivot with 1e-18 and carries on. With
            // partial pivoting an exact zero means the rest of the column is zero, so
            // the matrix is singular (e.g. two ideal sources in parallel); report it.
            if (a[j][j] == 0.0) {
                return false;
            }

            if (j != n - 1) {
                double mult = 1.0 / a[j][j];
                for (int i = j + 1; i != n; i++) {
                    a[i][j] *= mult;
                }
            }
        }
        return true;
    }

    /**
     * Solves {@code a x = b} using a factorization from {@link #factor}.
     * On return {@code b} holds the solution.
     */
    public static void solve(double[][] a, int n, int[] ipvt, double[] b) {
        int i;

        // find first nonzero b element
        for (i = 0; i != n; i++) {
            int row = ipvt[i];
            double swap = b[row];
            b[row] = b[i];
            b[i] = swap;
            if (swap != 0) {
                break;
            }
        }

        int bi = i++;
        for (; i < n; i++) {
            int row = ipvt[i];
            double tot = b[row];
            b[row] = b[i];
            // forward substitution using the lower triangular matrix
            for (int j = bi; j < i; j++) {
                tot -= a[i][j] * b[j];
            }
            b[i] = tot;
        }
        for (i = n - 1; i >= 0; i--) {
            double tot = b[i];
            // back-substitution using the upper triangular matrix
            for (int j = i + 1; j != n; j++) {
                tot -= a[i][j] * b[j];
            }
            b[i] = tot / a[i][i];
        }
    }
}
