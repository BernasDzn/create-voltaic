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
package io.github.bernasdzn.voltaic.solver;

import java.util.Arrays;

/**
 * The elimination of a sparse matrix whose pattern and pivots are known (from {@link SparseLu#factor}), written
 * down as a few long lists of like steps, and the factors it leaves: {@code A = L D U}, L and U with ones on
 * their diagonals.
 *
 * <p>The columns of a circuit's factors hold two or three entries each. A loop over the entries of every
 * column is so short that the processor guesses its end wrong nearly every time, and those wrong guesses were
 * most of the cost, several times that of the arithmetic. So the pivots go level by level: those of a level have no entry between
 * them and can all be taken at once, first their inverses, then L's entries below them, then what they take
 * from the rest. A board has some fifteen levels.
 */
final class EliminationPlan {
    private final int n;
    /** L's entries off the diagonal by columns, U's off the diagonal by columns, and the pivots. */
    private final double[] v;
    private final int lows;
    private final int ups;
    /** Row and column of each entry of L and U, in the order of {@link #v}. */
    private final int[] row;
    private final int[] col;
    /** Where L's columns start; and U's entries by rows: row k's are at {@code acrossAt[acrossFrom[k]..acrossFrom[k+1])}. */
    private final int[] lowFrom;
    private final int[] acrossFrom;
    private final int[] acrossAt;
    private final double[] inverse;
    /** Where each entry of the matrix goes. */
    private final int[] place;
    /** The pivots, level by level, and L's entries in the order their pivots come. */
    private final int[] pivots;
    private final int[] scaled;
    private final int[] scaledBy;
    /** {@code v[to] -= v[of] * v[times]}. */
    private final int[] to;
    private final int[] of;
    private final int[] times;
    /** Up to where in each of the three lists each level goes. */
    private final int[] pivotEnd;
    private final int[] scaledEnd;
    private final int[] stepEnd;
    private final double[] y;

    /** For {@link #across}: two solutions, all zero between calls, the unknowns it has yet to get to, and those of the first it got to. */
    private double[] acrossL;
    private double[] acrossU;
    private long[] left;
    private int[] touched;

    /**
     * From factors by columns, with rows and columns in the order of the pivots: L's columns {@code li[lp[k]..lp[k+1])}
     * with the diagonal first, U's {@code ui[up[k]..up[k+1])} with the diagonal last. {@code q[k]} is the
     * column of the matrix taken k-th, {@code pinv[i]} when row i was the pivot's.
     */
    EliminationPlan(int n, int[] lp, int[] li, int[] up, int[] ui, int[] ap, int[] ai, int[] q, int[] pinv) {
        this.n = n;
        lows = lp[n] - n;
        ups = up[n] - n;
        int entries = lows + ups;
        v = new double[entries + n];
        row = new int[entries];
        col = new int[entries];
        lowFrom = new int[n + 1];
        int[] upFrom = new int[n + 1];
        acrossFrom = new int[n + 1];
        for (int k = 0, l = 0, u = lows; k < n; k++) {
            lowFrom[k] = l;
            upFrom[k] = u;
            for (int p = lp[k] + 1; p < lp[k + 1]; p++) {
                row[l] = li[p];
                col[l++] = k;
            }
            for (int p = up[k]; p < up[k + 1] - 1; p++) {
                acrossFrom[ui[p] + 1]++;
                row[u] = ui[p];
                col[u++] = k;
            }
        }
        lowFrom[n] = lows;
        upFrom[n] = entries;
        for (int k = 0; k < n; k++) {
            acrossFrom[k + 1] += acrossFrom[k];
        }
        acrossAt = new int[ups];
        int[] next = Arrays.copyOf(acrossFrom, n);
        for (int p = lows; p < entries; p++) {
            acrossAt[next[row[p]]++] = p;
        }

        // a pivot can go once all those with an entry in its row or its column have
        int[] level = new int[n];
        int levels = 0;
        for (int k = 0; k < n; k++) {
            int after = level[k] + 1;
            levels = Math.max(levels, after);
            for (int p = lowFrom[k]; p < lowFrom[k + 1]; p++) {
                level[row[p]] = Math.max(level[row[p]], after);
            }
            for (int p = acrossFrom[k]; p < acrossFrom[k + 1]; p++) {
                int j = col[acrossAt[p]];
                level[j] = Math.max(level[j], after);
            }
        }
        int[] pivotAt = new int[levels + 1], scaledAt = new int[levels + 1], stepAt = new int[levels + 1];
        for (int k = 0; k < n; k++) {
            int below = lowFrom[k + 1] - lowFrom[k];
            pivotAt[level[k] + 1]++;
            scaledAt[level[k] + 1] += below;
            stepAt[level[k] + 1] += below * (acrossFrom[k + 1] - acrossFrom[k]);
        }
        for (int t = 0; t < levels; t++) {
            pivotAt[t + 1] += pivotAt[t];
            scaledAt[t + 1] += scaledAt[t];
            stepAt[t + 1] += stepAt[t];
        }
        pivotEnd = Arrays.copyOfRange(pivotAt, 1, levels + 1);
        scaledEnd = Arrays.copyOfRange(scaledAt, 1, levels + 1);
        stepEnd = Arrays.copyOfRange(stepAt, 1, levels + 1);
        pivots = new int[n];
        scaled = new int[lows];
        scaledBy = new int[lows];
        int steps = stepAt[levels];
        to = new int[steps];
        of = new int[steps];
        times = new int[steps];
        place = new int[ap[n]];
        int[] at = new int[n]; // where each row of the column at hand is
        for (int k = 0; k < n; k++) {
            pivots[pivotAt[level[k]]++] = k;
            at[k] = entries + k;
            for (int p = lowFrom[k]; p < lowFrom[k + 1]; p++) {
                at[row[p]] = p;
                int s = scaledAt[level[k]]++;
                scaled[s] = p;
                scaledBy[s] = k;
            }
            for (int p = upFrom[k]; p < upFrom[k + 1]; p++) {
                at[row[p]] = p;
            }
            for (int p = ap[q[k]]; p < ap[q[k] + 1]; p++) {
                place[p] = at[pinv[ai[p]]];
            }
            for (int p = upFrom[k]; p < upFrom[k + 1]; p++) {
                int j = row[p];
                int s = stepAt[level[j]];
                for (int pp = lowFrom[j]; pp < lowFrom[j + 1]; pp++) {
                    to[s] = at[row[pp]];
                    of[s] = pp;
                    times[s++] = p;
                }
                stepAt[level[j]] = s;
            }
        }
        inverse = new double[n];
        y = new double[n];
    }

    /** Factors the matrix with these values. Returns false if a pivot is no good, or less than {@code least} parts of an entry below it. */
    boolean factor(double[] ax, double least) {
        double[] v = this.v, inverse = this.inverse;
        Arrays.fill(v, 0);
        int[] place = this.place;
        for (int e = 0; e < place.length; e++) {
            v[place[e]] += ax[e];
        }
        int[] pivots = this.pivots, scaled = this.scaled, scaledBy = this.scaledBy;
        int[] to = this.to, of = this.of, times = this.times;
        double most = 1 / least;
        int diagonal = lows + ups;
        int p = 0, l = 0, s = 0;
        boolean good = true;
        for (int t = 0; t < pivotEnd.length; t++) {
            for (int end = pivotEnd[t]; p < end; p++) {
                int k = pivots[p];
                double x = 1 / v[diagonal + k];
                double size = Math.abs(x);
                good &= size > 0 && size < SINGULAR;
                inverse[k] = x;
            }
            for (int end = scaledEnd[t]; l < end; l++) {
                double x = v[scaled[l]] * inverse[scaledBy[l]];
                good &= Math.abs(x) <= most;
                v[scaled[l]] = x;
            }
            for (int end = stepEnd[t]; s < end; s++) {
                v[to[s]] -= v[of[s]] * v[times[s]];
            }
        }
        int[] row = this.row;
        for (int u = lows; u < diagonal; u++) {
            v[u] *= inverse[row[u]];
        }
        return good;
    }

    /** One over the least a pivot can be. */
    private static final double SINGULAR = 1e300;

    /** Solves {@code A x = b}: b is overwritten with x. */
    void solve(double[] b, int[] pinv, int[] q) {
        double[] y = this.y, v = this.v, inverse = this.inverse;
        int[] row = this.row, col = this.col;
        for (int i = 0; i < y.length; i++) {
            y[pinv[i]] = b[i];
        }
        for (int p = 0; p < lows; p++) {
            y[row[p]] -= v[p] * y[col[p]];
        }
        for (int k = 0; k < y.length; k++) {
            y[k] *= inverse[k];
        }
        for (int p = lows + ups - 1; p >= lows; p--) {
            y[row[p]] -= v[p] * y[col[p]];
        }
        for (int k = 0; k < y.length; k++) {
            b[q[k]] = y[k];
        }
    }

    /**
     * What a unit current from {@code b} to {@code a} makes of {@code x[a] - x[b]}, each given as its row and its
     * column in the order of the pivots (-1: ground); see {@link SparseLu#across}.
     */
    double across(int rowA, int colA, int rowB, int colB) {
        if (acrossL == null) {
            acrossL = new double[n];
            acrossU = new double[n];
            left = new long[n + 63 >> 6];
            touched = new int[n];
        }
        // with A Q = P L D U and c = e_a - e_b: c' A^-1 c = (U^-T Q' c) . D^-1 (L^-1 P' c)
        double[] y = acrossL, w = acrossU;
        long[] left = this.left;
        int count = 0;
        if (rowA >= 0) {
            y[rowA] += 1;
            left[rowA >> 6] |= 1L << rowA;
        }
        if (rowB >= 0) {
            y[rowB] -= 1;
            left[rowB >> 6] |= 1L << rowB;
        }
        // what a column reaches lies after it, so the marks can be taken in order while more are made
        for (int g = 0; g < left.length; g++) {
            while (left[g] != 0) {
                int j = (g << 6) + Long.numberOfTrailingZeros(left[g]);
                left[g] &= left[g] - 1;
                touched[count++] = j;
                for (int p = lowFrom[j], end = lowFrom[j + 1]; p < end; p++) {
                    int i = row[p];
                    y[i] -= v[p] * y[j];
                    left[i >> 6] |= 1L << i;
                }
            }
        }
        if (colA >= 0) {
            w[colA] += 1;
            left[colA >> 6] |= 1L << colA;
        }
        if (colB >= 0) {
            w[colB] -= 1;
            left[colB >> 6] |= 1L << colB;
        }
        double sum = 0;
        for (int g = 0; g < left.length; g++) {
            while (left[g] != 0) {
                int k = (g << 6) + Long.numberOfTrailingZeros(left[g]);
                left[g] &= left[g] - 1;
                double wk = w[k];
                w[k] = 0;
                sum += wk * inverse[k] * y[k];
                for (int e = acrossFrom[k], end = acrossFrom[k + 1]; e < end; e++) {
                    int p = acrossAt[e];
                    int i = col[p];
                    w[i] -= v[p] * wk;
                    left[i >> 6] |= 1L << i;
                }
            }
        }
        for (int t = 0; t < count; t++) {
            y[touched[t]] = 0;
        }
        return sum;
    }

    int entries() {
        return v.length + n; // (with L's ones, as SparseLu counts)
    }
}
