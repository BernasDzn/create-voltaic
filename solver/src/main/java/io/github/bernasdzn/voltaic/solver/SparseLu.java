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
 * Sparse LU factorization of a square matrix in compressed-column form, by the
 * left-looking Gilbert&ndash;Peierls algorithm with threshold partial pivoting: for
 * each column, a depth-first search finds which entries of L touch it, a sparse
 * triangular solve fills it in, and the largest candidate becomes the pivot, unless
 * the diagonal is within {@link #PIVOT_TOLERANCE} of it (keeping the diagonal keeps
 * fill low on nodal matrices). The work is proportional to the arithmetic actually
 * done, not to n&sup3; as with {@link LuDecomposition}.
 *
 * <p>Columns are taken in a fill-reducing order (minimum degree on the pattern of
 * A + A<sup>T</sup>, see {@link #minimumDegree}) computed once per sparsity pattern.
 *
 * <p>Factors {@code A Q = P L U}; {@link #solve} solves {@code A x = b} in place.
 * The algorithm follows the textbook description (Davis, <i>Direct Methods for Sparse
 * Linear Systems</i>, SIAM 2006, ch. 6), written fresh for this solver.
 */
public final class SparseLu {
    /** A candidate on the diagonal is kept if it is at least this fraction of the largest. */
    public static final double PIVOT_TOLERANCE = 0.1;
    /**
     * {@link #refactor} keeps a pivot down to this fraction of the largest. A pivot this small loses three
     * digits of sixteen; searching again whenever a transistor turned on or off cost far more than that is worth.
     */
    static final double KEEP_TOLERANCE = 1e-3;
    /** Pivots smaller than this (relative to the column's largest entry seen) count as singular. */
    private static final double SINGULAR = 1e-300;

    private final int n;
    private final int[] q;

    // factors: L unit lower (diagonal stored first), U upper (diagonal stored last)
    private int[] lp;
    private int[] li;
    private double[] lx;
    private int[] up;
    private int[] ui;
    private double[] ux;
    private final int[] pinv;

    // workspace
    private final double[] x;
    private final int[] xi;
    private final int[] stack;
    private final int[] pstack;
    private final int[] mark;
    private int markStamp;
    private final double[] work;
    private boolean factored;

    /** @param columnOrder the column permutation Q, e.g. from {@link #minimumDegree} */
    public SparseLu(int n, int[] columnOrder) {
        this.n = n;
        this.q = columnOrder.clone();
        pinv = new int[n];
        x = new double[n];
        xi = new int[n];
        stack = new int[n];
        pstack = new int[n];
        mark = new int[n];
        work = new double[n];
        lp = new int[n + 1];
        up = new int[n + 1];
        int cap = Math.max(16, 4 * n);
        li = new int[cap];
        lx = new double[cap];
        ui = new int[cap];
        ux = new double[cap];
    }

    /** The column order Q this factorization was made with (shared, do not change it). */
    int[] columnOrder() {
        return q;
    }

    public int size() {
        return n;
    }

    /** Nonzeros in L and U together, a measure of fill. */
    public int factorNonzeros() {
        return merged ? up[n] : lp[n] + up[n];
    }

    /**
     * Factors the matrix given in compressed-column form (column j holds rows
     * {@code ai[ap[j]..ap[j+1])} with values {@code ax[...]}). Returns false if it is
     * singular.
     */
    public boolean factor(int[] ap, int[] ai, double[] ax) {
        factored = false;
        if (merged) {
            li = ownLi;
            lx = ownLx;
            ui = ownUi;
            ux = ownUx;
            merged = false;
        }
        Arrays.fill(pinv, -1);
        int lnz = 0;
        int unz = 0;
        for (int k = 0; k < n; k++) {
            lp[k] = lnz;
            up[k] = unz;
            if (lnz + n > li.length) {
                int cap = 2 * li.length + n;
                li = Arrays.copyOf(li, cap);
                lx = Arrays.copyOf(lx, cap);
            }
            if (unz + n > ui.length) {
                int cap = 2 * ui.length + n;
                ui = Arrays.copyOf(ui, cap);
                ux = Arrays.copyOf(ux, cap);
            }
            int col = q[k];
            int top = lowerSolve(ap, ai, ax, col);
            int ipiv = -1;
            double a = -1;
            for (int p = top; p < n; p++) {
                int i = xi[p];
                if (pinv[i] < 0) {
                    double t = Math.abs(x[i]);
                    if (t > a) {
                        a = t;
                        ipiv = i;
                    }
                } else {
                    ui[unz] = pinv[i];
                    ux[unz] = x[i];
                    unz++;
                }
            }
            if (ipiv == -1 || !(a > SINGULAR) || !Double.isFinite(a)) {
                clearWork(top);
                return false;
            }
            if (pinv[col] < 0 && Math.abs(x[col]) >= a * PIVOT_TOLERANCE) {
                ipiv = col;
            }
            double pivot = x[ipiv];
            ui[unz] = k;
            ux[unz] = pivot;
            unz++;
            pinv[ipiv] = k;
            li[lnz] = ipiv;
            lx[lnz] = 1;
            lnz++;
            for (int p = top; p < n; p++) {
                int i = xi[p];
                if (pinv[i] < 0) {
                    li[lnz] = i;
                    lx[lnz] = x[i] / pivot;
                    lnz++;
                }
                x[i] = 0;
            }
        }
        lp[n] = lnz;
        up[n] = unz;
        for (int p = 0; p < lnz; p++) {
            li[p] = pinv[li[p]];
        }
        structure++;
        factored = true;
        return true;
    }

    /**
     * Factors a matrix with the same pattern as the last successful {@link #factor},
     * reusing its pivot sequence and the structure of L and U: no graph search and no
     * pivot search, only the arithmetic. Returns false (and leaves the factors
     * unusable until the next {@link #factor}) if a reused pivot has become too small
     * next to the rest of its column, which the caller answers by factoring afresh.
     */
    public boolean refactor(int[] ap, int[] ai, double[] ax) {
        if (!factored) {
            return false;
        }
        if (!merged) {
            layOutSteps(ap, ai);
        }
        double[] v = lx; // L and then U, both in the one array
        System.arraycopy(blank, 0, v, 0, blank.length);
        int[] place = this.place;
        for (int e = 0; e < place.length; e++) {
            v[place[e]] += ax[e];
        }
        int[] to = stepTo, of = stepOf, times = stepTimes, ends = stepEnd;
        int s = 0;
        for (int k = 0; k < n; k++) {
            for (int end = ends[k]; s < end; s++) {
                v[to[s]] -= v[of[s]] * v[times[s]];
            }
            double pivot = v[up[k + 1] - 1];
            double largest = 0;
            for (int p = lp[k] + 1, end = lp[k + 1]; p < end; p++) {
                double y = v[p];
                largest = Math.max(largest, Math.abs(y));
                v[p] = y / pivot;
            }
            if (!(Math.abs(pivot) > SINGULAR) || !Double.isFinite(pivot)
                || Math.abs(pivot) < KEEP_TOLERANCE * largest) {
                factored = false;
                return false;
            }
        }
        return true;
    }

    /** Whether L and U share one array (see {@link #layOutSteps}): then {@code lx == ux}, and {@link #up} counts on from L's end. */
    private boolean merged;
    // what factor() fills, put aside while they are merged
    private int[] ownLi, ownUi;
    private double[] ownLx, ownUx;
    /** The factors before any arithmetic: zeros, and L's unit diagonal. */
    private double[] blank;
    /** Where each entry of the matrix goes in the factors. */
    private int[] place;
    /** The arithmetic, in order: {@code v[stepTo] -= v[stepOf] * v[stepTimes]}, column k's up to {@code stepEnd[k]}. */
    private int[] stepTo, stepOf, stepTimes, stepEnd;
    /** L off its diagonal, column by column: {@code y[downTo] -= v[downAt] * y[downFrom]} solves with it. */
    private int[] downTo, downFrom, downAt;

    /**
     * Writes down every step of the elimination for the pattern as last factored, so that {@link #refactor}
     * runs through them in one go. Most columns of a circuit's factors hold two or three
     * entries: finding the way through them cost several times the arithmetic.
     */
    private void layOutSteps(int[] ap, int[] ai) {
        int lnz = lp[n];
        int unz = up[n];
        int[] at = new int[lnz + unz];
        double[] v = new double[lnz + unz];
        System.arraycopy(li, 0, at, 0, lnz);
        System.arraycopy(ui, 0, at, lnz, unz);
        ownLi = li;
        ownLx = lx;
        ownUi = ui;
        ownUx = ux;
        li = at;
        ui = at;
        lx = v;
        ux = v;
        for (int k = 0; k <= n; k++) {
            up[k] += lnz;
        }
        rowsOf = -1; // U's entries have moved
        blank = new double[lnz + unz];
        int count = 0;
        for (int k = 0; k < n; k++) {
            blank[lp[k]] = 1;
            for (int p = up[k]; p < up[k + 1] - 1; p++) {
                count += lp[at[p] + 1] - lp[at[p]] - 1;
            }
        }
        stepTo = new int[count];
        stepOf = new int[count];
        stepTimes = new int[count];
        stepEnd = new int[n];
        place = new int[ap[n]];
        int[] slot = new int[n]; // of each row in the column at hand
        int s = 0;
        for (int k = 0; k < n; k++) {
            for (int p = lp[k]; p < lp[k + 1]; p++) {
                slot[at[p]] = p;
            }
            for (int p = up[k]; p < up[k + 1]; p++) {
                slot[at[p]] = p; // (the pivot's, over L's one)
            }
            int col = q[k];
            for (int p = ap[col]; p < ap[col + 1]; p++) {
                place[p] = slot[pinv[ai[p]]];
            }
            for (int p = up[k]; p < up[k + 1] - 1; p++) {
                int j = at[p];
                for (int pp = lp[j] + 1; pp < lp[j + 1]; pp++) {
                    stepTo[s] = slot[at[pp]];
                    stepOf[s] = pp;
                    stepTimes[s++] = p;
                }
            }
            stepEnd[k] = s;
        }
        downTo = new int[lnz - n];
        downFrom = new int[lnz - n];
        downAt = new int[lnz - n];
        s = 0;
        for (int k = 0; k < n; k++) {
            for (int p = lp[k] + 1; p < lp[k + 1]; p++) {
                downTo[s] = at[p];
                downFrom[s] = k;
                downAt[s++] = p;
            }
        }
        merged = true;
    }

    private void clearWork(int top) {
        for (int p = top; p < n; p++) {
            x[xi[p]] = 0;
        }
    }

    /**
     * Solves L x = A(:, col) for the columns of L finished so far (original row
     * numbering). Returns top: the nonzero pattern of x is {@code xi[top..n)}.
     */
    private int lowerSolve(int[] ap, int[] ai, double[] ax, int col) {
        int top = reach(ap, ai, col);
        for (int p = top; p < n; p++) {
            x[xi[p]] = 0;
        }
        for (int p = ap[col]; p < ap[col + 1]; p++) {
            x[ai[p]] += ax[p];
        }
        for (int px = top; px < n; px++) {
            int j = xi[px];
            int jj = pinv[j];
            if (jj < 0) {
                continue;
            }
            double xj = x[j]; // L has a unit diagonal
            int end = lp[jj + 1];
            for (int p = lp[jj] + 1; p < end; p++) {
                x[li[p]] -= lx[p] * xj;
            }
        }
        return top;
    }

    /** Depth-first search from the nonzeros of A(:, col) through the graph of L. */
    private int reach(int[] ap, int[] ai, int col) {
        int top = n;
        markStamp++;
        if (markStamp == Integer.MAX_VALUE) {
            Arrays.fill(mark, 0);
            markStamp = 1;
        }
        for (int p = ap[col]; p < ap[col + 1]; p++) {
            int j = ai[p];
            if (mark[j] != markStamp) {
                top = dfs(j, top);
            }
        }
        return top;
    }

    private int dfs(int start, int top) {
        int head = 0;
        stack[0] = start;
        while (head >= 0) {
            int j = stack[head];
            int jnew = pinv[j];
            if (mark[j] != markStamp) {
                mark[j] = markStamp;
                pstack[head] = jnew < 0 ? 0 : lp[jnew];
            }
            boolean done = true;
            int p2 = jnew < 0 ? 0 : lp[jnew + 1];
            for (int p = pstack[head]; p < p2; p++) {
                int i = li[p];
                if (mark[i] == markStamp) {
                    continue;
                }
                pstack[head] = p;
                stack[++head] = i;
                done = false;
                break;
            }
            if (done) {
                head--;
                xi[--top] = j;
            }
        }
        return top;
    }

    /** Solves A x = b after a successful {@link #factor}; b is overwritten with x. */
    public void solve(double[] b) {
        double[] y = work;
        for (int i = 0; i < n; i++) {
            y[pinv[i]] = b[i];
        }
        if (merged) {
            // (L as one run of entries: most of its columns are two or three long)
            double[] v = lx;
            int[] to = downTo, from = downFrom, at = downAt;
            for (int s = 0; s < to.length; s++) {
                y[to[s]] -= v[at[s]] * y[from[s]];
            }
        } else {
            for (int j = 0; j < n; j++) {
                double yj = y[j];
                if (yj == 0) {
                    continue;
                }
                for (int p = lp[j] + 1; p < lp[j + 1]; p++) {
                    y[li[p]] -= lx[p] * yj;
                }
            }
        }
        for (int j = n - 1; j >= 0; j--) {
            int diag = up[j + 1] - 1;
            y[j] /= ux[diag];
            double yj = y[j];
            if (yj == 0) {
                continue;
            }
            for (int p = up[j]; p < diag; p++) {
                y[ui[p]] -= ux[p] * yj;
            }
        }
        for (int k = 0; k < n; k++) {
            b[q[k]] = y[k];
        }
    }

    /**
     * What a unit current from {@code b} to {@code a} makes of {@code x[a] - x[b]}: for the matrix of
     * a circuit, the resistance across the two (-1: ground). The same as a {@link #solve} for that
     * current, but it goes only through the columns the two ends reach, a few dozen of a
     * thousand, which counts when a network is asked at every pin of every board on it.
     */
    double across(int a, int b) {
        if (rowsOf != structure) {
            layOutRows();
        }
        // with A Q = P L U and c = e_a - e_b: c' A^-1 c = (U^-T Q' c) . (L^-1 P' c)
        double[] y = acrossL, v = acrossU;
        long[] left = acrossLeft;
        int touched = 0;
        if (a >= 0) {
            y[pinv[a]] += 1;
            left[pinv[a] >> 6] |= 1L << pinv[a];
        }
        if (b >= 0) {
            y[pinv[b]] -= 1;
            left[pinv[b] >> 6] |= 1L << pinv[b];
        }
        // what a column reaches lies after it, so the marks can be taken in order while more are made
        for (int w = 0; w < left.length; w++) {
            while (left[w] != 0) {
                int j = (w << 6) + Long.numberOfTrailingZeros(left[w]);
                left[w] &= left[w] - 1;
                acrossTouched[touched++] = j;
                double yj = y[j];
                for (int p = lp[j] + 1, end = lp[j + 1]; p < end; p++) {
                    int i = li[p];
                    y[i] -= lx[p] * yj;
                    left[i >> 6] |= 1L << i;
                }
            }
        }
        if (a >= 0) {
            v[qinv[a]] += 1;
            left[qinv[a] >> 6] |= 1L << qinv[a];
        }
        if (b >= 0) {
            v[qinv[b]] -= 1;
            left[qinv[b] >> 6] |= 1L << qinv[b];
        }
        double sum = 0;
        for (int w = 0; w < left.length; w++) {
            while (left[w] != 0) {
                int k = (w << 6) + Long.numberOfTrailingZeros(left[w]);
                left[w] &= left[w] - 1;
                double vk = v[k] / ux[up[k + 1] - 1];
                v[k] = 0;
                sum += vk * y[k];
                for (int p = urp[k], end = urp[k + 1]; p < end; p++) {
                    int i = urj[p];
                    v[i] -= ux[urx[p]] * vk;
                    left[i >> 6] |= 1L << i;
                }
            }
        }
        for (int t = 0; t < touched; t++) {
            y[acrossTouched[t]] = 0;
        }
        return sum;
    }

    /** Counts the times {@link #factor} laid the factors out anew, and which of them {@link #urp} is of. */
    private int structure;
    private int rowsOf = -1;
    /** U off its diagonal, by rows: row k has columns {@code urj[urp[k]..urp[k+1])}, values at {@code ux[urx[..]]}. */
    private int[] urp;
    private int[] urj;
    private int[] urx;
    private int[] qinv;
    /** {@link #across}'s two solutions, all zero between calls, the unknowns it has yet to get to, and those of the first it got to. */
    private double[] acrossL, acrossU;
    private long[] acrossLeft;
    private int[] acrossTouched;

    private void layOutRows() {
        if (qinv == null) {
            qinv = new int[n];
            for (int k = 0; k < n; k++) {
                qinv[q[k]] = k;
            }
            acrossL = new double[n];
            acrossU = new double[n];
            acrossLeft = new long[n + 63 >> 6];
            acrossTouched = new int[n];
        }
        urp = new int[n + 1];
        for (int k = 0; k < n; k++) {
            for (int p = up[k]; p < up[k + 1] - 1; p++) {
                urp[ui[p] + 1]++;
            }
        }
        for (int k = 0; k < n; k++) {
            urp[k + 1] += urp[k];
        }
        urj = new int[urp[n]];
        urx = new int[urp[n]];
        int[] next = Arrays.copyOf(urp, n);
        for (int k = 0; k < n; k++) {
            for (int p = up[k]; p < up[k + 1] - 1; p++) {
                int e = next[ui[p]]++;
                urj[e] = k;
                urx[e] = p;
            }
        }
        rowsOf = structure;
    }

    /**
     * A fill-reducing column order: minimum degree on the graph of A + A<sup>T</sup>
     * (column j holds rows {@code ai[ap[j]..ap[j+1])}). Eliminating a vertex joins its
     * neighbours into a clique; the vertex of least degree goes next.
     */
    public static int[] minimumDegree(int n, int[] ap, int[] ai) {
        IntSet[] adj = new IntSet[n];
        for (int i = 0; i < n; i++) {
            adj[i] = new IntSet();
        }
        for (int j = 0; j < n; j++) {
            for (int p = ap[j]; p < ap[j + 1]; p++) {
                int i = ai[p];
                if (i != j) {
                    adj[i].add(j);
                    adj[j].add(i);
                }
            }
        }
        // degree buckets with lazy deletion
        int[] degree = new int[n];
        boolean[] eliminated = new boolean[n];
        java.util.PriorityQueue<long[]> heap = new java.util.PriorityQueue<>((a, b) -> a[0] != b[0]
            ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        for (int i = 0; i < n; i++) {
            degree[i] = adj[i].size();
            heap.add(new long[] {degree[i], i});
        }
        int[] order = new int[n];
        int k = 0;
        int[] nbrs = new int[16];
        while (k < n) {
            long[] top = heap.poll();
            int v = (int) top[1];
            if (eliminated[v] || top[0] != degree[v]) {
                continue;
            }
            eliminated[v] = true;
            order[k++] = v;
            int m = adj[v].size();
            if (nbrs.length < m) {
                nbrs = new int[Math.max(m, 2 * nbrs.length)];
            }
            adj[v].toArray(nbrs);
            for (int a = 0; a < m; a++) {
                int u = nbrs[a];
                adj[u].remove(v);
                for (int b = 0; b < m; b++) {
                    int w = nbrs[b];
                    if (w != u) {
                        adj[u].add(w);
                    }
                }
            }
            for (int a = 0; a < m; a++) {
                int u = nbrs[a];
                if (adj[u].size() != degree[u]) {
                    degree[u] = adj[u].size();
                    heap.add(new long[] {degree[u], u});
                }
            }
            adj[v] = null;
        }
        return order;
    }

    /** A small open-addressing set of non-negative ints. */
    static final class IntSet {
        private int[] keys = new int[8];
        private int size;

        IntSet() {
            Arrays.fill(keys, -1);
        }

        int size() {
            return size;
        }

        void add(int k) {
            if (2 * (size + 1) > keys.length) {
                grow();
            }
            int mask = keys.length - 1;
            int h = mix(k) & mask;
            while (keys[h] != -1) {
                if (keys[h] == k) {
                    return;
                }
                h = (h + 1) & mask;
            }
            keys[h] = k;
            size++;
        }

        void remove(int k) {
            int mask = keys.length - 1;
            int h = mix(k) & mask;
            while (keys[h] != -1) {
                if (keys[h] == k) {
                    keys[h] = -1;
                    size--;
                    // re-insert the rest of the cluster
                    int j = (h + 1) & mask;
                    while (keys[j] != -1) {
                        int r = keys[j];
                        keys[j] = -1;
                        size--;
                        add(r);
                        j = (j + 1) & mask;
                    }
                    return;
                }
                h = (h + 1) & mask;
            }
        }

        void toArray(int[] out) {
            int c = 0;
            for (int key : keys) {
                if (key != -1) {
                    out[c++] = key;
                }
            }
        }

        private void grow() {
            int[] old = keys;
            keys = new int[old.length * 2];
            Arrays.fill(keys, -1);
            size = 0;
            for (int key : old) {
                if (key != -1) {
                    add(key);
                }
            }
        }

        private static int mix(int k) {
            int h = k * 0x9E3779B9;
            return h ^ (h >>> 16);
        }
    }
}
