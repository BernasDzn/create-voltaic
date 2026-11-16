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
package io.github.bernasdzn.voltaic.solver.rf;

import java.util.ArrayList;
import java.util.List;

/**
 * The shape of an aerial in the world, and what follows from it: its own impedance (the
 * lumped series inductance, capacitance and radiation resistance an {@link Aerial} uses)
 * and how strongly it couples to any other aerial.
 *
 * <p>An aerial is wire: straight segments in metres (one block is a metre), joined end to
 * end into a tree, fed at one point (the post on the board, where the lead-in starts),
 * over a flat, perfectly conducting earth at height {@code ground}. Aerials in the game
 * are short against the wavelength (500 m at 600 kHz), so the current along the wire is
 * that of a short aerial: at each point, the current charging the wire beyond it, with
 * the voltage along the wire nearly the same everywhere. The wire is cut into pieces;
 * each piece is a short current element. Fields are the exact fields of those elements
 * (near, induction and radiation terms) and of their images in the earth: instant in
 * time, as the radio plan decided, but with each element's phase across space kept.
 */
public final class AerialGeometry {
    public static final double EPS0 = 8.8541878128e-12;
    public static final double MU0 = 4e-7 * Math.PI;
    public static final double LIGHT = 299_792_458;
    public static final double ETA0 = MU0 * LIGHT;
    /** Conductivity of copper, S/m. */
    public static final double COPPER = 5.8e7;
    /** Most pieces an aerial is cut into. */
    private static final int MAX_PIECES = 240;
    /** Lowest height above the earth a piece counts at, m (a wire lying on the ground is not at zero). */
    private static final double MIN_HEIGHT = 0.2;
    /** Endpoints closer than this, m, are the same joint. */
    private static final double JOIN = 0.05;

    private final double feedX, feedY, feedZ;
    private final double ground;
    private final double radius;
    /** Piece midpoints, m. */
    private final double[] mx, my, mz;
    /** Piece vectors along the current (away from the feed), m. */
    private final double[] ux, uy, uz;
    /** Current in each piece per ampere at the feed (in phase with it). */
    private final double[] w;
    private final double capacitance;
    private final double inductance;
    /** Sum of piece length times the square of its relative current: for the wire's own loss. */
    private final double lossLength;
    private final double length;

    private AerialGeometry(Builder b) {
        this.feedX = b.fx;
        this.feedY = b.fy;
        this.feedZ = b.fz;
        this.ground = b.ground;
        this.radius = b.radius;

        // joints, and segments as edges between them
        List<double[]> joints = new ArrayList<>();
        joint(joints, b.fx, b.fy, b.fz);
        int n = b.segments.size();
        int[] ea = new int[n], eb = new int[n];
        for (int s = 0; s < n; s++) {
            double[] g = b.segments.get(s);
            ea[s] = joint(joints, g[0], g[1], g[2]);
            eb[s] = joint(joints, g[3], g[4], g[5]);
        }
        // walk out from the feed: orient each edge away from it (a closed loop of wire keeps
        // the orientation it is met in; wire that doesn't reach the feed isn't this aerial)
        int nj = joints.size();
        boolean[] seen = new boolean[nj];
        boolean[] used = new boolean[n];
        int[] from = new int[n], to = new int[n];
        int[] order = new int[n];
        int count = 0;
        List<Integer> queue = new ArrayList<>();
        queue.add(0);
        seen[0] = true;
        for (int qi = 0; qi < queue.size(); qi++) {
            int j = queue.get(qi);
            for (int s = 0; s < n; s++) {
                if (used[s] || (ea[s] != j && eb[s] != j) || ea[s] == eb[s]) {
                    continue;
                }
                used[s] = true;
                from[s] = j;
                to[s] = ea[s] == j ? eb[s] : ea[s];
                order[count++] = s;
                if (!seen[to[s]]) {
                    seen[to[s]] = true;
                    queue.add(to[s]);
                }
            }
        }
        double total = 0;
        for (int k = 0; k < count; k++) {
            int s = order[k];
            total += dist(joints.get(from[s]), joints.get(to[s]));
        }
        length = total;
        double maxPiece = Math.max(0.5, total / MAX_PIECES);
        int[] pieces = new int[n];
        int np = 0;
        for (int k = 0; k < count; k++) {
            int s = order[k];
            pieces[s] = Math.max(1, (int) Math.ceil(dist(joints.get(from[s]), joints.get(to[s])) / maxPiece));
            np += pieces[s];
        }
        mx = new double[np];
        my = new double[np];
        mz = new double[np];
        ux = new double[np];
        uy = new double[np];
        uz = new double[np];
        w = new double[np];
        double[] cap = new double[np];
        double[] lPer = new double[np];
        int[] first = new int[n];
        int p = 0;
        for (int k = 0; k < count; k++) {
            int s = order[k];
            double[] a = joints.get(from[s]), c = joints.get(to[s]);
            first[s] = p;
            int m = pieces[s];
            for (int i = 0; i < m; i++) {
                double t = (i + 0.5) / m;
                mx[p] = a[0] + (c[0] - a[0]) * t;
                my[p] = a[1] + (c[1] - a[1]) * t;
                mz[p] = a[2] + (c[2] - a[2]) * t;
                ux[p] = (c[0] - a[0]) / m;
                uy[p] = (c[1] - a[1]) / m;
                uz[p] = (c[2] - a[2]) / m;
                double len = Math.sqrt(ux[p] * ux[p] + uy[p] * uy[p] + uz[p] * uz[p]);
                // a wire low over the earth sees it at twice its height; a short aerial's own
                // length sets the scale of its field however high it reaches (ln(l/a) for a
                // vertical), so the charge spreads evenly along a short vertical
                double h = Math.max(Math.max(MIN_HEIGHT, my[p] - ground), total / 2);
                double log = Math.log(Math.max(2 * h / radius, 2));
                cap[p] = 2 * Math.PI * EPS0 * len / log;
                lPer[p] = MU0 / (2 * Math.PI) * log * len;
                p++;
            }
        }
        // capacitance beyond each joint, summed from the far ends inwards
        double[] beyond = new double[nj];
        for (int k = count - 1; k >= 0; k--) {
            int s = order[k];
            double sum = beyond[to[s]];
            for (int i = 0; i < pieces[s]; i++) {
                sum += cap[first[s] + i];
            }
            beyond[from[s]] += sum;
        }
        double cTotal = beyond[0];
        capacitance = cTotal;
        double lEff = 0, loss = 0;
        for (int k = 0; k < count; k++) {
            int s = order[k];
            double down = beyond[to[s]];
            for (int i = pieces[s] - 1; i >= 0; i--) {
                int q = first[s] + i;
                w[q] = cTotal > 0 ? (down + cap[q] / 2) / cTotal : 0;
                down += cap[q];
                lEff += lPer[q] * w[q] * w[q];
                double len = Math.sqrt(ux[q] * ux[q] + uy[q] * uy[q] + uz[q] * uz[q]);
                loss += len * w[q] * w[q];
            }
        }
        inductance = lEff;
        lossLength = loss;
    }

    /** Longest piece of a loop, m: short beside the spacing of its turns. */
    private static final double LOOP_PIECE = 0.05;

    /**
     * A loop: wire from the feed along {@code path} (points in metres, in order) to the
     * return end, which goes straight back to the board, so the same current flows all the
     * way round. It has no capacitance in series (its {@link #capacitance} is infinite) and
     * its inductance is the wire's own, by Neumann's formula over its pieces.
     */
    private AerialGeometry(List<double[]> path, double ground, double radius) {
        double[] start = path.get(0);
        this.feedX = start[0];
        this.feedY = start[1];
        this.feedZ = start[2];
        this.ground = ground;
        this.radius = radius;
        int np = 0;
        double total = 0;
        int[] cuts = new int[path.size() - 1];
        for (int s = 0; s + 1 < path.size(); s++) {
            double d = dist(path.get(s), path.get(s + 1));
            total += d;
            cuts[s] = d > 0 ? Math.max(1, (int) Math.ceil(d / LOOP_PIECE)) : 0;
            np += cuts[s];
        }
        length = total;
        mx = new double[np];
        my = new double[np];
        mz = new double[np];
        ux = new double[np];
        uy = new double[np];
        uz = new double[np];
        w = new double[np];
        int p = 0;
        for (int s = 0; s + 1 < path.size(); s++) {
            double[] a = path.get(s), c = path.get(s + 1);
            int m = cuts[s];
            for (int i = 0; i < m; i++) {
                double t = (i + 0.5) / m;
                mx[p] = a[0] + (c[0] - a[0]) * t;
                my[p] = a[1] + (c[1] - a[1]) * t;
                mz[p] = a[2] + (c[2] - a[2]) * t;
                ux[p] = (c[0] - a[0]) / m;
                uy[p] = (c[1] - a[1]) / m;
                uz[p] = (c[2] - a[2]) / m;
                w[p] = 1;
                p++;
            }
        }
        // Neumann: L = mu0/4pi sum_ij (dl_i . dl_j) / r_ij, each piece's own part from a
        // straight wire's self inductance, mu0 l / 2pi (ln(2l/a) - 1)
        double l = 0;
        for (int i = 0; i < np; i++) {
            double li = Math.sqrt(ux[i] * ux[i] + uy[i] * uy[i] + uz[i] * uz[i]);
            l += MU0 / (2 * Math.PI) * li * (Math.log(2 * li / radius) - 1);
            for (int j = i + 1; j < np; j++) {
                double dx = mx[i] - mx[j], dy = my[i] - my[j], dz = mz[i] - mz[j];
                double r = Math.max(Math.sqrt(dx * dx + dy * dy + dz * dz), radius);
                double dot = ux[i] * ux[j] + uy[i] * uy[j] + uz[i] * uz[j];
                l += 2 * MU0 / (4 * Math.PI) * dot / r;
            }
        }
        inductance = Math.max(l, 1e-9);
        capacitance = Double.POSITIVE_INFINITY;
        lossLength = total;
    }

    /**
     * A loop aerial: the current goes from the feed (the first point) along the wire through
     * every later point to the last, whence a wire leads it back to the board.
     */
    public static AerialGeometry loop(List<double[]> path, double ground, double radius) {
        if (path.size() < 2) {
            throw new IllegalArgumentException("a loop needs wire");
        }
        return new AerialGeometry(path, ground, Math.max(1e-4, radius));
    }

    /** Whether this is a loop (a closed path for current, no capacitance in series). */
    public boolean isLoop() {
        return Double.isInfinite(capacitance);
    }

    private static int joint(List<double[]> joints, double x, double y, double z) {
        for (int i = 0; i < joints.size(); i++) {
            double[] j = joints.get(i);
            if (Math.abs(j[0] - x) < JOIN && Math.abs(j[1] - y) < JOIN && Math.abs(j[2] - z) < JOIN) {
                return i;
            }
        }
        joints.add(new double[] {x, y, z});
        return joints.size() - 1;
    }

    private static double dist(double[] a, double[] b) {
        return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }

    /** An aerial fed at (x, y, z), over earth at height {@code ground}, of wire of {@code radius} m. */
    public static Builder fedAt(double x, double y, double z, double ground, double radius) {
        return new Builder(x, y, z, ground, radius);
    }

    public static final class Builder {
        private final double fx, fy, fz, ground, radius;
        private final List<double[]> segments = new ArrayList<>();

        private Builder(double fx, double fy, double fz, double ground, double radius) {
            this.fx = fx;
            this.fy = fy;
            this.fz = fz;
            this.ground = ground;
            this.radius = Math.max(1e-4, radius);
        }

        /** A straight run of wire from one point to another, m. */
        public Builder wire(double x1, double y1, double z1, double x2, double y2, double z2) {
            segments.add(new double[] {x1, y1, z1, x2, y2, z2});
            return this;
        }

        public AerialGeometry build() {
            return new AerialGeometry(this);
        }
    }

    // ---- its own impedance -----------------------------------------------------------

    /** Wire reaching the feed, m. */
    public double length() {
        return length;
    }

    /** Pieces it is cut into. */
    public int pieces() {
        return w.length;
    }

    /** Capacitance of the wire to earth, F (infinite for a {@linkplain #loop loop}). */
    public double capacitance() {
        return capacitance;
    }

    /** Series inductance standing for the wire (weighted by where its current flows), H. */
    public double inductance() {
        return inductance;
    }

    public double ground() {
        return ground;
    }

    public double feedX() {
        return feedX;
    }

    public double feedY() {
        return feedY;
    }

    public double feedZ() {
        return feedZ;
    }

    /** Loss in the copper at {@code f} Hz (skin effect), as a series resistance at the feed, ohms. */
    public double wireResistance(double f) {
        double delta = Math.sqrt(2 / (2 * Math.PI * Math.max(1, f) * MU0 * COPPER));
        double perMetre = 1 / (2 * Math.PI * radius * Math.min(delta, radius) * COPPER);
        return perMetre * lossLength;
    }

    /**
     * Radiation resistance at {@code f} Hz, ohms: twice the power the aerial and its image
     * radiate into the sky per ampere squared at the feed, integrated over the upper
     * half-space from the far field of every piece.
     */
    public double radiationResistance(double f) {
        double k = 2 * Math.PI * f / LIGHT;
        int nt = 16, nf = 32;
        double sum = 0;
        for (int it = 0; it < nt; it++) {
            double theta = (it + 0.5) * (Math.PI / 2) / nt;
            double st = Math.sin(theta), ct = Math.cos(theta);
            double dOmega = st * (Math.PI / 2 / nt) * (2 * Math.PI / nf);
            for (int ip = 0; ip < nf; ip++) {
                double phi = (ip + 0.5) * 2 * Math.PI / nf;
                double rx = st * Math.cos(phi), ry = ct, rz = st * Math.sin(phi);
                double[] f3 = new double[6];
                for (int q = 0; q < w.length; q++) {
                    farAdd(f3, rx, ry, rz, k, mx[q], my[q], mz[q], ux[q], uy[q], uz[q], w[q]);
                    // image in the earth: horizontal current reversed, vertical kept
                    farAdd(f3, rx, ry, rz, k, mx[q], 2 * ground - my[q], mz[q], -ux[q], uy[q], -uz[q], w[q]);
                }
                double mag = 0;
                for (double v : f3) {
                    mag += v * v;
                }
                sum += mag * dOmega;
            }
        }
        double omega = 2 * Math.PI * f;
        double c = omega * MU0 / (4 * Math.PI);
        return c * c / ETA0 * sum;
    }

    /** Adds one element's far-field pattern (the part across the direction) at direction r. */
    private static void farAdd(double[] out, double rx, double ry, double rz, double k,
                               double x, double y, double z, double px, double py, double pz, double wt) {
        double phase = k * (rx * x + ry * y + rz * z);
        double c = Math.cos(phase) * wt, s = Math.sin(phase) * wt;
        double dot = px * rx + py * ry + pz * rz;
        double tx = px - dot * rx, ty = py - dot * ry, tz = pz - dot * rz;
        out[0] += c * tx;
        out[1] += s * tx;
        out[2] += c * ty;
        out[3] += s * ty;
        out[4] += c * tz;
        out[5] += s * tz;
    }

    /** Effective height at {@code f} Hz, m: the height of a short vertical with the same radiation resistance. */
    public double effectiveHeight(double f) {
        double lambda = LIGHT / f;
        return lambda / Math.PI * Math.sqrt(radiationResistance(f) / 160);
    }

    // ---- coupling --------------------------------------------------------------------

    /**
     * Mutual impedance at {@code f} Hz from aerial {@code tx} to aerial {@code rx}: the
     * open-circuit EMF at rx's feed (post positive) per ampere flowing into tx at its feed,
     * as {re, im} ohms. It is reciprocal, apart from each aerial using its own earth plane
     * for the images: {@code tx}'s here.
     */
    public static double[] mutual(AerialGeometry tx, AerialGeometry rx, double f) {
        double omega = 2 * Math.PI * f, k = omega / LIGHT;
        double scale = omega * MU0 / (4 * Math.PI);
        double re = 0, im = 0;
        double[] e = new double[6];
        for (int m = 0; m < rx.w.length; m++) {
            java.util.Arrays.fill(e, 0);
            for (int q = 0; q < tx.w.length; q++) {
                field(e, rx.mx[m], rx.my[m], rx.mz[m], tx.mx[q], tx.my[q], tx.mz[q], tx.ux[q], tx.uy[q], tx.uz[q],
                    tx.w[q], k);
                field(e, rx.mx[m], rx.my[m], rx.mz[m], tx.mx[q], 2 * tx.ground - tx.my[q], tx.mz[q],
                    -tx.ux[q], tx.uy[q], -tx.uz[q], tx.w[q], k);
            }
            double wm = rx.w[m];
            re += wm * (e[0] * rx.ux[m] + e[2] * rx.uy[m] + e[4] * rx.uz[m]);
            im += wm * (e[1] * rx.ux[m] + e[3] * rx.uy[m] + e[5] * rx.uz[m]);
        }
        // E carries -j omega mu0 / 4pi; the EMF is minus the line integral
        // -( -j s (re + j im) ) = j s re - s im
        return new double[] {-scale * im, scale * re};
    }

    /**
     * Adds the field at (x, y, z) of a current element {@code wt} times vector p at (sx, sy,
     * sz), without its factor -j omega mu0 / 4 pi: e^{-jkR}/R ([1 + 1/(jkR) - 1/(kR)^2] p -
     * [1 + 3/(jkR) - 3/(kR)^2] (R.p) R), as {re x, im x, re y, im y, re z, im z}.
     */
    private static void field(double[] out, double x, double y, double z, double sx, double sy, double sz,
                              double px, double py, double pz, double wt, double k) {
        double dx = x - sx, dy = y - sy, dz = z - sz;
        double r = Math.sqrt(dx * dx + dy * dy + dz * dz);
        r = Math.max(r, 0.1);
        double kr = k * r;
        double nx = dx / r, ny = dy / r, nz = dz / r;
        double dot = px * nx + py * ny + pz * nz;
        // a = 1 + 1/(jkr) - 1/(kr)^2 = (1 - 1/kr^2) - j/kr; b = (1 - 3/kr^2) - 3j/kr
        double ar = 1 - 1 / (kr * kr), ai = -1 / kr;
        double br = 1 - 3 / (kr * kr), bi = -3 / kr;
        // e^{-jkr}/r
        double cr = Math.cos(kr) / r * wt, ci = -Math.sin(kr) / r * wt;
        double fr = cr * ar - ci * ai, fi = cr * ai + ci * ar; // (e^{-jkr}/r) a
        double gr = cr * br - ci * bi, gi = cr * bi + ci * br; // (e^{-jkr}/r) b
        out[0] += fr * px - gr * dot * nx;
        out[1] += fi * px - gi * dot * nx;
        out[2] += fr * py - gr * dot * ny;
        out[3] += fi * py - gi * dot * ny;
        out[4] += fr * pz - gr * dot * nz;
        out[5] += fi * pz - gi * dot * nz;
    }
}
