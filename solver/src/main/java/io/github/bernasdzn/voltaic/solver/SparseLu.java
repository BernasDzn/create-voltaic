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
        return lp[n] + up[n];
    }

    /**
     * Factors the matrix given in compressed-column form (column j holds rows
     * {@code ai[ap[j]..ap[j+1])} with values {@code ax[...]}). Returns false if it is
     * singular.
     */
    public boolean factor(int[] ap, int[] ai, double[] ax) {
        factored = false;
        plan = null;
        planned = false;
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
        if (plan == null) {
            plan = new EliminationPlan(n, lp, li, up, ui, ap, ai, q, pinv);
        }
        planned = factored = plan.factor(ax, KEEP_TOLERANCE);
        return factored;
    }

    /** The elimination with the pivots of the last {@link #factor}, once {@link #refactor} has needed it, and whether the factors are there. */
    private EliminationPlan plan;
    private boolean planned;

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
        if (planned) {
            plan.solve(b, pinv, q);
            return;
        }
        double[] y = work;
        for (int i = 0; i < n; i++) {
            y[pinv[i]] = b[i];
        }
        for (int j = 0; j < n; j++) {
            double yj = y[j];
            if (yj == 0) {
                continue;
            }
            for (int p = lp[j] + 1; p < lp[j + 1]; p++) {
                y[li[p]] -= lx[p] * yj;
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
        if (!planned) {
            double[] x = new double[n];
            if (a >= 0) {
                x[a] += 1;
            }
            if (b >= 0) {
                x[b] -= 1;
            }
            solve(x);
            return (a < 0 ? 0 : x[a]) - (b < 0 ? 0 : x[b]);
        }
        if (qinv == null) {
            qinv = new int[n];
            for (int k = 0; k < n; k++) {
                qinv[q[k]] = k;
            }
        }
        return plan.across(a < 0 ? -1 : pinv[a], a < 0 ? -1 : qinv[a], b < 0 ? -1 : pinv[b], b < 0 ? -1 : qinv[b]);
    }

    private int[] qinv;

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
