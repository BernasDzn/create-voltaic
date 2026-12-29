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
 * The MNA matrix of a large circuit kept sparse. Stamps go into slots found by a hash
 * of (row, column); the first stamp at a new position grows the pattern, which then
 * gets a new compressed-column layout and fill-reducing order before the next
 * factorization. Nonlinear elements stamp the same positions every iteration, so after
 * the first one the pattern is fixed and each factorization only does arithmetic.
 */
final class SparseSystem {
    private int n;
    private int nodes;
    private long[] keys = new long[64];
    private int[] slotOf = new int[64];
    private int slotCount;
    private int[] slotRow = new int[64];
    private int[] slotCol = new int[64];
    private double[] val = new double[64];
    private double[] base = new double[64];
    /**
     * Stamps of bypassed elements (see Circuit's bypass), kept across iterations and
     * steps and changed only where an element is evaluated again; the matrix is
     * {@code val + held}.
     */
    private double[] held = new double[64];
    private int baseCount;
    private boolean patternChanged = true;

    // compressed-column layout of the pattern: entry e is slot e, once layout() has put the slots in that order
    private int[] ap;
    private int[] ai;
    /** The values last factored, and room for the next. */
    private double[] ax;
    private double[] axNext;
    private SparseLu lu;
    // the same slots by row, for residuals: row r holds slots rowSlot[rp[r]..rp[r+1])
    private int[] rp;
    private int[] rowSlot;
    private int[] rowCol;     // the column of rowSlot[p]
    private int[] rowNodes;   // where in the row the columns of nodes end: they come first

    // latency: unknowns frozen at known values and left out of the factorization
    private boolean[] frozen = new boolean[0];
    private int frozenCount;
    private boolean frozenChanged;
    private int m;            // unknowns still solved
    private int[] subOf;      // full index -> solved index, or -1 when frozen
    private int[] fullOf;     // solved index -> full index
    private int[] sap;
    private int[] sai;
    private int[] sSlot;
    private double[] sax;
    private double[] sb;
    private SparseLu subLu;
    /** The entries by which a frozen unknown bears on a solved one: its slot, the solved row, the frozen column. */
    private int[] tieSlot, tieRow, tieCol;
    /** The unknowns that are frozen for now, not {@linkplain #pin pinned}. */
    private int[] resting = {};
    /** The unknowns that aren't pinned; null until asked for. */
    private int[] unpinned;
    private long frozenHash;
    /**
     * The solved parts laid out for recent frozen sets, newest first. Nodes on a board wake
     * and freeze again over and over, so the same few sets come back, and each keeps its
     * layout and its factorization's pivots (a refactor, not a fresh pivot search).
     */
    private final SubLayout[] layouts = new SubLayout[8];

    private record SubLayout(long hash, boolean[] frozen, int m, int[] subOf, int[] fullOf, int[] sap, int[] sai,
                             int[] sSlot, double[] sax, double[] sb, SparseLu lu, int[] tieSlot, int[] tieRow,
                             int[] tieCol, int[] resting) {}

    private int generation;

    /** Empties it, for a circuit of {@code size} unknowns, the first {@code nodes} of them voltages. */
    void reset(int size, int nodes) {
        generation++;
        n = size;
        this.nodes = nodes;
        Arrays.fill(keys, -1L);
        slotCount = 0;
        baseCount = 0;
        Arrays.fill(held, 0);
        patternChanged = true;
        lu = null;
        factored = false;
        if (frozen.length != size) {
            frozen = new boolean[size];
        } else {
            Arrays.fill(frozen, false);
        }
        pinned = new boolean[size];
        pinnedCount = 0;
        unpinned = null;
        resting = new int[0];
        frozenCount = 0;
        frozenChanged = true;
        frozenHash = 0;
        Arrays.fill(layouts, null);
    }

    /** Zeroes every value but keeps the pattern, its layout and its column order. */
    void clearValues() {
        Arrays.fill(val, 0, slotCount, 0);
        baseCount = 0;
    }

    int size() {
        return n;
    }

    void add(int row, int col, double x) {
        int s = slot(row, col);
        val[s] += x;
    }

    void addAt(int s, double x) {
        val[s] += x;
    }

    /** Finds (or makes) the slot at a position without adding to it. */
    int slotAt(int row, int col) {
        return slot(row, col);
    }

    /** Whether slot {@code s} is the one at ({@code row}, {@code col}): a slot remembered from an earlier stamp. */
    boolean slotIs(int s, int row, int col) {
        return s < slotCount && slotRow[s] == row && slotCol[s] == col;
    }

    void addHeld(int s, double x) {
        held[s] += x;
    }

    /** Replaces the first {@code count} of the stamps {@code was}, held at {@code slots}, by those of {@code now} that {@code which} names. */
    void replaceHeld(int[] slots, double[] was, int count, double[] now, int[] which) {
        double[] held = this.held;
        for (int k = 0; k < count; k++) {
            double x = now[which[k]];
            held[slots[k]] += x - was[k];
            was[k] = x;
        }
    }

    void clearHeld() {
        Arrays.fill(held, 0, slotCount, 0);
    }

    /** Bumped whenever slots change their numbers, so that those kept from before can be told stale. */
    int generation() {
        return generation;
    }

    private int slot(int row, int col) {
        long key = (long) row * n + col;
        int mask = keys.length - 1;
        int h = mix(key) & mask;
        while (true) {
            long k = keys[h];
            if (k == key) {
                return slotOf[h];
            }
            if (k == -1L) {
                break;
            }
            h = (h + 1) & mask;
        }
        if (2 * (slotCount + 1) > keys.length) {
            growTable();
            return slot(row, col);
        }
        int s = slotCount++;
        if (s >= val.length) {
            int cap = val.length * 2;
            slotRow = Arrays.copyOf(slotRow, cap);
            slotCol = Arrays.copyOf(slotCol, cap);
            val = Arrays.copyOf(val, cap);
            base = Arrays.copyOf(base, cap);
            held = Arrays.copyOf(held, cap);
        }
        keys[h] = key;
        slotOf[h] = s;
        slotRow[s] = row;
        slotCol[s] = col;
        val[s] = 0;
        base[s] = 0;
        held[s] = 0;
        patternChanged = true;
        return s;
    }

    private void growTable() {
        long[] oldKeys = keys;
        int[] oldSlots = slotOf;
        keys = new long[oldKeys.length * 2];
        slotOf = new int[oldKeys.length * 2];
        Arrays.fill(keys, -1L);
        int mask = keys.length - 1;
        for (int i = 0; i < oldKeys.length; i++) {
            if (oldKeys[i] != -1L) {
                int h = mix(oldKeys[i]) & mask;
                while (keys[h] != -1L) {
                    h = (h + 1) & mask;
                }
                keys[h] = oldKeys[i];
                slotOf[h] = oldSlots[i];
            }
        }
    }

    private static int mix(long key) {
        long h = key * 0x9E3779B97F4A7C15L;
        return (int) (h ^ (h >>> 32));
    }

    /** Remembers the current values as the linear part of the matrix. */
    void saveBase() {
        System.arraycopy(val, 0, base, 0, slotCount);
        baseCount = slotCount;
    }

    /**
     * Adds to {@code target} what the matrix holds beyond its saved linear part: the
     * stamps nonlinear elements made at the last iteration (bypassed ones included).
     */
    void addNonlinearPartTo(SparseSystem target) {
        for (int s = 0; s < slotCount; s++) {
            double x = val[s] + held[s] - (s < baseCount ? base[s] : 0);
            if (x != 0) {
                target.add(slotRow[s], slotCol[s], x);
            }
        }
    }

    /** Remembers the current values as the part of the matrix that doesn't depend on the step. */
    void saveSteady() {
        if (steady.length < slotCount) {
            steady = new double[val.length];
        }
        System.arraycopy(val, 0, steady, 0, slotCount);
        steadyCount = slotCount;
    }

    /** Resets every value to the part last saved by {@link #saveSteady}. */
    void restoreSteady() {
        System.arraycopy(steady, 0, val, 0, steadyCount);
        Arrays.fill(val, steadyCount, slotCount, 0);
        baseCount = 0;
    }

    private double[] steady = new double[0];
    private int steadyCount;

    /** Resets every value to the saved linear part (positions added since then go to 0). */
    void restoreBase() {
        System.arraycopy(base, 0, val, 0, baseCount);
        Arrays.fill(val, baseCount, slotCount, 0);
    }

    // ---- latency ---------------------------------------------------------------

    boolean isFrozen(int i) {
        return frozen[i];
    }

    int frozenCount() {
        return frozenCount;
    }

    /** Leaves unknown {@code i} out of the next factorizations, held at a value given to {@link #solve}. */
    void freeze(int i) {
        if (!frozen[i]) {
            frozen[i] = true;
            frozenCount++;
            frozenChanged = true;
            frozenHash ^= zobrist(i);
        }
    }

    void thaw(int i) {
        if (frozen[i]) {
            frozen[i] = false;
            frozenCount--;
            frozenChanged = true;
            frozenHash ^= zobrist(i);
        }
    }

    void thawAll() {
        for (int i = 0; frozenCount > pinnedCount && i < n; i++) {
            if (!pinned[i]) {
                thaw(i);
            }
        }
    }

    /** Keeps unknown {@code i} out of the solve for good (until {@link #reset}): something else works it out. */
    void pin(int i) {
        if (!pinned[i]) {
            pinned[i] = true;
            pinnedCount++;
            unpinned = null;
            frozenChanged = true;
            Arrays.fill(layouts, null);
            freeze(i);
        }
    }

    boolean isPinned(int i) {
        return pinned[i];
    }

    /** The unknowns that aren't pinned, in order. */
    int[] unpinned() {
        if (unpinned == null) {
            unpinned = java.util.stream.IntStream.range(0, n).filter(i -> !pinned[i]).toArray();
        }
        return unpinned;
    }

    /** The unknowns that were frozen, but not pinned, as of the last {@link #factor}, in order. */
    int[] resting() {
        return frozenCount > pinnedCount ? resting : NONE;
    }

    private static final int[] NONE = {};

    int pinnedCount() {
        return pinnedCount;
    }

    private boolean[] pinned = new boolean[0];
    private int pinnedCount;

    /** Copies the frozen set into {@code into} (sized to the system). */
    void saveFrozen(boolean[] into) {
        System.arraycopy(frozen, 0, into, 0, n);
    }

    /** Puts back a frozen set saved by {@link #saveFrozen}. */
    void restoreFrozen(boolean[] from) {
        if (Arrays.equals(frozen, 0, n, from, 0, n)) {
            return;
        }
        System.arraycopy(from, 0, frozen, 0, n);
        frozenCount = 0;
        frozenHash = 0;
        for (int i = 0; i < n; i++) {
            if (frozen[i]) {
                frozenCount++;
                frozenHash ^= zobrist(i);
            }
        }
        frozenChanged = true;
    }

    /** A fixed pseudo-random 64-bit code for unknown {@code i}: the frozen set's hash is the XOR of its members'. */
    private static long zobrist(int i) {
        long h = (i + 1) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 29);
    }

    /** Rows with a stamp in any column from {@code firstCol} on (the nodes an ideal source touches). */
    boolean[] rowsTouchingColumnsFrom(int firstCol) {
        boolean[] touched = new boolean[n];
        for (int s = 0; s < slotCount; s++) {
            if (slotCol[s] >= firstCol && val[s] + held[s] != 0) {
                touched[slotRow[s]] = true;
            }
        }
        return touched;
    }

    /**
     * How far row {@code i}'s unknown would move for its equation to hold with the others
     * at {@code x}: the residual {@code b[i] - (A x)[i]} over the diagonal. For a frozen
     * unknown, this says whether the circuit around it has moved on.
     */
    double correction(int i, double[] x, double[] b) {
        double r = b[i];
        double diag = 0;
        for (int p = rp[i]; p < rp[i + 1]; p++) {
            int s = rowSlot[p];
            int c = slotCol[s];
            double a = val[s] + held[s];
            r -= a * x[c];
            if (c == i) {
                diag = a;
            }
        }
        return diag == 0 ? Double.POSITIVE_INFINITY : r / diag;
    }

    /**
     * Whether row {@code i} and another unknown are tied to each other by most of both their
     * diagonals (a pin's node behind its one-ohm output resistor and the net it serves): such
     * a pair moves as one, and holding either half pins the other, while each half's own
     * residual stays small, so neither would wake when the circuit around them moves on. A
     * node tied to something much stiffer than itself (a chip's output held up to the supply
     * by a transistor, a latch's gate behind the inverter that drives it) is not in that
     * trouble: the stiff side moves regardless, and the residual tells.
     */
    boolean tiedHard(int i) {
        double diag = 0;
        double most = 0;
        int other = -1;
        for (int p = rp[i]; p < rp[i + 1]; p++) {
            int s = rowSlot[p];
            int c = slotCol[s];
            double a = Math.abs(val[s] + held[s]);
            if (c == i) {
                diag = a;
            } else if (c < n && a > most) {
                most = a;
                other = c;
            }
        }
        if (other < 0 || most <= 0.5 * diag) {
            return false;
        }
        if (most > WIRE) {
            return true;
        }
        int s = slot(other, other);
        return most > MUTUAL * Math.abs(val[s] + held[s]);
    }

    /** A tie this good, siemens, is a piece of wire, whatever else hangs on its far end. */
    private static final double WIRE = 0.9;

    /** The part of the other side's diagonal a tie must be for the two to move as one. */
    private static final double MUTUAL = 0.6;

    /** Whether positions were added since the last factorization laid the pattern out. */
    boolean patternChanged() {
        return patternChanged;
    }

    /**
     * {@code out = b - A x} with the matrix as it stands (pattern laid out by {@link #factor}),
     * the currents between nodes taken from the voltages between them (see
     * {@link Circuit#setJacobianReuse}'s steps, which do the same for a dense matrix).
     */
    void residual(double[] x, double[] b, double[] out) {
        for (int i = 0; i < n; i++) {
            double r = b[i];
            int p = rp[i];
            if (i < nodes) {
                double xi = x[i];
                double sum = 0;
                for (int end = rowNodes[i]; p < end; p++) {
                    int s = rowSlot[p];
                    double g = val[s] + held[s];
                    sum += g;
                    r -= g * (x[rowCol[p]] - xi);
                }
                r -= sum * xi;
            }
            for (int end = rp[i + 1]; p < end; p++) {
                int s = rowSlot[p];
                r -= (val[s] + held[s]) * x[rowCol[p]];
            }
            out[i] = r;
        }
    }

    /**
     * Whether any value has moved since {@link #factor} last took them, by more than {@code rounding}
     * parts of itself (or it failed then): if not, its factors still serve. With a right-hand side
     * made of the same stamps it must not have moved at all: beside the siemens of a transformer's winding
     * the picosiemens that place it behind a shut rectifier are less than any rounding.
     */
    boolean moved(double rounding) {
        if (patternChanged || !factored) {
            return true;
        }
        for (int e = 0; e < ax.length; e++) {
            double was = ax[e];
            if (Math.abs(val[e] + held[e] - was) > rounding * Math.abs(was)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@link #ax} holds the values the factors were made of. */
    private boolean factored;

    /** Factors the matrix as it stands, unless no value in it has moved since. Returns false if it is singular. */
    boolean factor() {
        if (patternChanged) {
            layout();
            frozenChanged = true;
        }
        if (frozenCount > 0) {
            if (frozenChanged) {
                subLayout();
            }
            for (int e = 0; e < sax.length; e++) {
                int sl = sSlot[e];
                sax[e] = val[sl] + held[sl];
            }
            return subLu.refactor(sap, sai, sax) || subLu.factor(sap, sai, sax);
        }
        double[] was = ax, now = axNext;
        for (int e = 0; e < now.length; e++) {
            now[e] = val[e] + held[e];
        }
        if (factored && Arrays.equals(now, was)) {
            return true;
        }
        ax = now;
        axNext = was;
        // the pivots of the last factorization usually still serve: only redo the
        // search when one of them has become too small
        factored = lu.refactor(ap, ai, ax) || lu.factor(ap, ai, ax);
        return factored;
    }

    void solve(double[] b) {
        lu.solve(b);
    }

    /** The change in {@code x[a] - x[b]} for a unit into row {@code a} and out of {@code b} (-1: neither); see {@link SparseLu#across}. */
    double across(int a, int b) {
        return lu.across(a, b);
    }

    /** What a unit current from {@code b} to {@code a} makes of {@code x[c] - x[d]} (-1: ground). */
    double transfer(int a, int b, int c, int d) {
        double[] x = new double[n];
        if (a >= 0) {
            x[a] += 1;
        }
        if (b >= 0) {
            x[b] -= 1;
        }
        lu.solve(x);
        return (c < 0 ? 0 : x[c]) - (d < 0 ? 0 : x[d]);
    }

    /**
     * Solves after {@link #factor}; frozen unknowns keep {@code fixedValues[i]}, and their
     * columns move to the right-hand side. b is overwritten with the full solution.
     */
    void solve(double[] b, double[] fixedValues) {
        if (frozenCount == 0) {
            lu.solve(b);
            return;
        }
        for (int k = 0; k < m; k++) {
            sb[k] = b[fullOf[k]];
        }
        for (int k = 0; k < tieSlot.length; k++) {
            double xj = fixedValues[tieCol[k]];
            if (xj != 0) {
                int e = tieSlot[k];
                sb[tieRow[k]] -= (val[e] + held[e]) * xj;
            }
        }
        subLu.solve(sb);
        System.arraycopy(fixedValues, 0, b, 0, n);
        for (int k = 0; k < m; k++) {
            b[fullOf[k]] = sb[k];
        }
    }

    private void subLayout() {
        for (int k = 0; k < layouts.length; k++) {
            SubLayout c = layouts[k];
            if (c != null && c.hash == frozenHash && Arrays.equals(c.frozen, frozen)) {
                m = c.m;
                subOf = c.subOf;
                fullOf = c.fullOf;
                sap = c.sap;
                sai = c.sai;
                sSlot = c.sSlot;
                sax = c.sax;
                sb = c.sb;
                subLu = c.lu;
                tieSlot = c.tieSlot;
                tieRow = c.tieRow;
                tieCol = c.tieCol;
                resting = c.resting;
                System.arraycopy(layouts, 0, layouts, 1, k);
                layouts[0] = c;
                frozenChanged = false;
                return;
            }
        }
        newSubLayout();
        System.arraycopy(layouts, 0, layouts, 1, layouts.length - 1);
        layouts[0] = new SubLayout(frozenHash, frozen.clone(), m, subOf, fullOf, sap, sai, sSlot, sax, sb, subLu,
            tieSlot, tieRow, tieCol, resting);
    }

    private void newSubLayout() {
        m = n - frozenCount;
        subOf = new int[n];
        fullOf = new int[m];
        int k = 0;
        for (int i = 0; i < n; i++) {
            subOf[i] = frozen[i] ? -1 : k;
            if (!frozen[i]) {
                fullOf[k++] = i;
            }
        }
        resting = java.util.stream.IntStream.range(0, n).filter(i -> frozen[i] && !pinned[i]).toArray();
        int ties = 0;
        for (int round = 0; round < 2; round++) {
            if (round == 1) {
                tieSlot = new int[ties];
                tieRow = new int[ties];
                tieCol = new int[ties];
                ties = 0;
            }
            for (int j = 0; j < n; j++) {
                for (int e = ap[j]; frozen[j] && e < ap[j + 1]; e++) {
                    if (subOf[ai[e]] >= 0) {
                        if (round == 1) {
                            tieSlot[ties] = e;
                            tieRow[ties] = subOf[ai[e]];
                            tieCol[ties] = j;
                        }
                        ties++;
                    }
                }
            }
        }
        sap = new int[m + 1];
        int count = 0;
        for (int j = 0; j < n; j++) {
            if (!frozen[j]) {
                for (int e = ap[j]; e < ap[j + 1]; e++) {
                    if (!frozen[ai[e]]) {
                        count++;
                    }
                }
            }
        }
        sai = new int[count];
        sSlot = new int[count];
        sax = new double[count];
        sb = new double[m];
        int q = 0;
        for (int j = 0; j < n; j++) {
            if (frozen[j]) {
                continue;
            }
            for (int e = ap[j]; e < ap[j + 1]; e++) {
                int si = subOf[ai[e]];
                if (si >= 0) {
                    sai[q] = si;
                    sSlot[q] = e;
                    q++;
                }
            }
            sap[subOf[j] + 1] = q;
        }
        // the full matrix's fill-reducing order, with the frozen columns left out: its fill
        // on the remaining submatrix is no more than the full factorization's, and it
        // spares a minimum-degree search every time the frozen set changes
        int[] fullOrder = lu.columnOrder();
        int[] order = new int[m];
        int o = 0;
        for (int col : fullOrder) {
            if (!frozen[col]) {
                order[o++] = subOf[col];
            }
        }
        subLu = new SparseLu(m, order);
        frozenChanged = false;
    }

    /** Nonzeros in the factors, after the last {@link #factor}. */
    int factorNonzeros() {
        return lu == null ? 0 : lu.factorNonzeros();
    }

    int nonzeros() {
        return slotCount;
    }

    /** Moves every slot to a new number, {@code to[s]}. What remembers slots finds that they aren't what it takes them for. */
    private void renumber(int[] to) {
        double[] oldVal = val, oldBase = base, oldHeld = held, oldSteady = steady;
        int[] oldRow = slotRow, oldCol = slotCol;
        val = new double[oldVal.length];
        base = new double[oldVal.length];
        held = new double[oldVal.length];
        steady = new double[oldVal.length];
        slotRow = new int[oldVal.length];
        slotCol = new int[oldVal.length];
        for (int s = 0; s < slotCount; s++) {
            int e = to[s];
            val[e] = oldVal[s];
            base[e] = s < baseCount ? oldBase[s] : 0;
            held[e] = oldHeld[s];
            steady[e] = s < steadyCount ? oldSteady[s] : 0;
            slotRow[e] = oldRow[s];
            slotCol[e] = oldCol[s];
        }
        baseCount = steadyCount = slotCount;
        for (int h = 0; h < keys.length; h++) {
            if (keys[h] != -1L) {
                slotOf[h] = to[slotOf[h]];
            }
        }
        generation++;
    }

    private void layout() {
        ap = new int[n + 1];
        for (int s = 0; s < slotCount; s++) {
            ap[slotCol[s] + 1]++;
        }
        for (int j = 0; j < n; j++) {
            ap[j + 1] += ap[j];
        }
        int[] next = Arrays.copyOf(ap, n);
        int[] to = new int[slotCount];
        for (int s = 0; s < slotCount; s++) {
            to[s] = next[slotCol[s]]++;
        }
        renumber(to);
        ai = Arrays.copyOf(slotRow, slotCount);
        ax = new double[slotCount];
        axNext = new double[slotCount];
        factored = false;
        lu = new SparseLu(n, SparseLu.minimumDegree(n, ap, ai));
        Arrays.fill(layouts, null); // laid out for the old pattern
        rp = new int[n + 1];
        for (int s = 0; s < slotCount; s++) {
            rp[slotRow[s] + 1]++;
        }
        for (int r = 0; r < n; r++) {
            rp[r + 1] += rp[r];
        }
        int[] nextRow = Arrays.copyOf(rp, n);
        rowSlot = new int[slotCount];
        rowCol = new int[slotCount];
        for (int s = 0; s < slotCount; s++) {
            if (slotCol[s] < nodes) {
                int p = nextRow[slotRow[s]]++;
                rowSlot[p] = s;
                rowCol[p] = slotCol[s];
            }
        }
        rowNodes = nextRow.clone();
        for (int s = 0; s < slotCount; s++) {
            if (slotCol[s] >= nodes) {
                int p = nextRow[slotRow[s]]++;
                rowSlot[p] = s;
                rowCol[p] = slotCol[s];
            }
        }
        patternChanged = false;
    }
}
