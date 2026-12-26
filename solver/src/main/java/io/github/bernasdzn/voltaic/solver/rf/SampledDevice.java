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

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A nonlinear device on a circuit with a carrier band. Each terminal has three nodes:
 * baseband b, and the envelope pair i, q, so the terminal's real voltage is
 * {@code v(theta) = b + i cos theta - q sin theta} across a carrier cycle.
 *
 * <p>Every Newton iteration the device's own {@link Characteristic} (the same law it
 * follows on the baseband) is evaluated at up to {@value #SAMPLES} points across one cycle of
 * that real waveform. Its mean current goes to the baseband nodes and its fundamental to
 * the envelope pair, with the exact derivatives of both, so rectification, grid-leak
 * bias, an oscillator's limiting and a detector's square law all come out of the device
 * itself. Harmonics of the carrier (2f and up) are what the band leaves out.
 *
 * <p>The points stand still against the device's own carrier, not against the band's reference: which part of the cycle
 * they hit must not depend on the phase the carrier happens to have. A valve whose grid conducts for a tenth of the cycle
 * else gets another current at another phase, and an oscillator came to rest at the phase where that made up for being off
 * its frequency: up to 15 Hz of it, another one each time it was keyed.
 *
 * <p>Terminals: baseband nodes of each device terminal, then their in-phase nodes, then
 * their quadrature nodes.
 */
public class SampledDevice extends Element {
    public static final int SAMPLES = 32;
    /** Newton has settled once no node moves more than this between iterations (volts, fraction). */
    private static final double TOL = 1e-4, REL = 1e-4;
    /**
     * Volts between two terminals, mean or carrier, over which the lines drawn at the last evaluation still hold: on an
     * exponential junction they are then off by a few millionths of its current. A transistor that amplifies microvolts
     * is drawn once and for all.
     */
    private static final double HOLD = 1e-4;
    private static final double[] COS = new double[SAMPLES];
    private static final double[] SIN = new double[SAMPLES];

    static {
        for (int m = 0; m < SAMPLES; m++) {
            COS[m] = Math.cos(2 * Math.PI * m / SAMPLES);
            SIN[m] = Math.sin(2 * Math.PI * m / SAMPLES);
        }
    }

    private final Characteristic law;
    private final int n;
    private final double[] vb, vi, vq, last;
    private final double[] v, cur, g;
    /** Mean (baseband) and fundamental current into each terminal. */
    private final double[] ib, ii, iq;
    /** The same at the end of the step, and how far the volts are from where those were worked out. */
    private final double[] nowB, nowI, nowQ, off;
    /** 3n x 3n Jacobian, rows and columns ordered b0..bn-1, i0.., q0... */
    private final double[] jac;
    /**
     * Its sums over the cycle of g, g cos, g sin, g cos^2, g cos sin, g sin^2, per conductance among the terminals from the
     * second on. What goes for the first follows: the currents add up to nothing, and only differences of volts count.
     */
    private final double[] mom;
    /** Its nodes, and which entries of the Jacobian ever were anything, between nodes that aren't the ground. */
    private int[] rows, filled = new int[0];
    private final boolean[] seen;
    private double lastScale = -1;
    /** From one sample to the next: 1, 2, 4 or 8 of the 32. */
    private int stride = 1;
    /** Where in the band's cycle its points begin, as a cosine and a sine: at a crest of its carrier. */
    private double startC = 1, startS;
    /** The part of the way to the crest that they go in one step. */
    private static final double HASTE = 0.5;
    /** Whether it was {@linkplain Characteristic#shut shut} at the last evaluation. */
    private boolean shut;
    private double power;

    public SampledDevice(Characteristic law, int[] baseband, int[] inPhase, int[] quadrature) {
        super(concat(baseband, inPhase, quadrature));
        this.law = law;
        this.n = law.terminals();
        if (baseband.length != n || inPhase.length != n || quadrature.length != n) {
            throw new IllegalArgumentException("terminal count does not match the law");
        }
        vb = new double[n];
        vi = new double[n];
        vq = new double[n];
        last = new double[3 * n];
        v = new double[n];
        cur = new double[n];
        g = new double[n * n];
        ib = new double[n];
        ii = new double[n];
        iq = new double[n];
        nowB = new double[n];
        nowI = new double[n];
        nowQ = new double[n];
        off = new double[3 * n];
        jac = new double[9 * n * n];
        mom = new double[6 * (n - 1) * (n - 1)];
        seen = new boolean[9 * n * n];
    }

    private static int[] concat(int[] a, int[] b, int[] c) {
        int[] out = new int[a.length + b.length + c.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        System.arraycopy(c, 0, out, a.length + b.length, c.length);
        return out;
    }

    public Characteristic law() {
        return law;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean bypassable() {
        return true;
    }

    @Override
    protected boolean stillLinear() {
        if (shut) {
            readVolts();
            return law.shut(vb, vi, vq);
        }
        for (int k = 0; k < 3; k++) {
            double first = volts(k * n) - last[k * n];
            for (int t = 1; t < n; t++) {
                if (!(Math.abs(volts(k * n + t) - last[k * n + t] - first) <= HOLD)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void readVolts() {
        for (int t = 0; t < n; t++) {
            vb[t] = volts(t);
            vi[t] = volts(n + t);
            vq[t] = volts(2 * n + t);
        }
    }

    /** The currents along the lines drawn at the last evaluation, at the volts now. */
    @Override
    protected void calculateCurrent() {
        boolean moved = false;
        for (int c = 0; c < 3 * n; c++) {
            off[c] = volts(c) - last[c];
            moved |= off[c] != 0;
        }
        System.arraycopy(ib, 0, nowB, 0, n);
        System.arraycopy(ii, 0, nowI, 0, n);
        System.arraycopy(iq, 0, nowQ, 0, n);
        if (moved) {
            along(off, 1, nowB, nowI, nowQ);
        }
    }

    /** Adds {@code times} what the Jacobian makes of the volts {@code x} to the currents. */
    private void along(double[] x, double times, double[] toB, double[] toI, double[] toQ) {
        int n3 = 3 * n;
        double b0 = x[0], i0 = x[n], q0 = x[2 * n], sumB = 0, sumI = 0, sumQ = 0;
        for (int t = 1; t < n; t++) {
            double b = 0, i = 0, q = 0;
            int rb = t * n3, ri = (n + t) * n3, rq = (2 * n + t) * n3;
            for (int u = 1; u < n; u++) {
                double xb = x[u] - b0, xi = x[n + u] - i0, xq = x[2 * n + u] - q0;
                b += jac[rb + u] * xb + jac[rb + n + u] * xi + jac[rb + 2 * n + u] * xq;
                i += jac[ri + u] * xb + jac[ri + n + u] * xi + jac[ri + 2 * n + u] * xq;
                q += jac[rq + u] * xb + jac[rq + n + u] * xi + jac[rq + 2 * n + u] * xq;
            }
            toB[t] += times * b;
            toI[t] += times * i;
            toQ[t] += times * q;
            sumB += b;
            sumI += i;
            sumQ += q;
        }
        toB[0] -= times * sumB;
        toI[0] -= times * sumI;
        toQ[0] -= times * sumQ;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        int n3 = 3 * n;
        boolean moved = false;
        readVolts();
        shut = law.shut(vb, vi, vq);
        for (int t = 0; t < n; t++) {
            moved |= Math.abs(vb[t] - last[t]) > TOL + REL * Math.abs(vb[t])
                || Math.abs(vi[t] - last[n + t]) > TOL + REL * Math.abs(vi[t])
                || Math.abs(vq[t] - last[2 * n + t]) > TOL + REL * Math.abs(vq[t]);
            last[t] = vb[t];
            last[n + t] = vi[t];
            last[2 * n + t] = vq[t];
        }
        if (moved) {
            it.notConverged();
        }
        // within a step only ever more of them, so that Newton doesn't chase a law that changes to and fro
        int fits = SAMPLES / law.points(vb, vi, vq);
        stride = it.index() == 0 ? fits : Math.min(stride, fits);
        if (it.index() == 0) {
            align(); // (once a step: a law that moves with every iteration has no exact derivatives)
        }
        java.util.Arrays.fill(ib, 0);
        java.util.Arrays.fill(ii, 0);
        java.util.Arrays.fill(iq, 0);
        java.util.Arrays.fill(mom, 0);
        double p = 0;
        // current weights: mean -> 1, in-phase -> 2 cos, quadrature -> -2 sin
        // voltage weights: b -> 1, i -> cos, q -> -sin
        // so every Jacobian entry is a weighted mean of g over the cycle: of g, g cos,
        // g sin, g cos^2, g cos sin and g sin^2 (accumulated here, spread out below)
        for (int m = 0; m < SAMPLES; m += stride) {
            double c = COS[m] * startC - SIN[m] * startS, sn = SIN[m] * startC + COS[m] * startS;
            for (int t = 0; t < n; t++) {
                v[t] = vb[t] + vi[t] * c - vq[t] * sn;
            }
            law.evaluate(v, cur, g);
            double cc = c * c, cs = c * sn, ss = sn * sn;
            for (int t = 1; t < n; t++) {
                double ct = cur[t];
                ib[t] += ct;
                ii[t] += 2 * c * ct;
                iq[t] -= 2 * sn * ct;
                p += (v[t] - v[0]) * ct;
            }
            for (int t = 1, o = 0; t < n; t++) {
                for (int u = 1; u < n; u++, o += 6) {
                    double gk = g[t * n + u];
                    mom[o] += gk;
                    mom[o + 1] += gk * c;
                    mom[o + 2] += gk * sn;
                    mom[o + 3] += gk * cc;
                    mom[o + 4] += gk * cs;
                    mom[o + 5] += gk * ss;
                }
            }
        }
        double inv = (double) stride / SAMPLES;
        for (int t = 1, o = 0; t < n; t++) {
            for (int u = 1; u < n; u++, o += 6) {
                double g0 = inv * mom[o], gc = inv * mom[o + 1], gs = inv * mom[o + 2], gcc = 2 * inv * mom[o + 3],
                    gcs = 2 * inv * mom[o + 4], gss = 2 * inv * mom[o + 5];
                // rows (b, i, q) by columns (b, i, q): current weight x voltage weight x g
                int rb = t * n3, ri = (n + t) * n3, rq = (2 * n + t) * n3;
                jac[rb + u] = g0;
                jac[rb + n + u] = gc;
                jac[rb + 2 * n + u] = -gs;
                jac[ri + u] = 2 * gc;
                jac[ri + n + u] = gcc;
                jac[ri + 2 * n + u] = -gcs;
                jac[rq + u] = -2 * gs;
                jac[rq + n + u] = -gcs;
                jac[rq + 2 * n + u] = gss;
            }
        }
        // the first terminal's: its column makes each row come to nothing, its row each column
        for (int k = 0; k < n3; k += n) {
            for (int j = 0; j < n3; j += n) {
                int corner = k * n3 + j;
                double all = 0;
                for (int u = 1; u < n; u++) {
                    jac[corner + u] = 0;
                }
                for (int t = 1; t < n; t++) {
                    int row = corner + t * n3;
                    double sum = 0;
                    for (int u = 1; u < n; u++) {
                        double x = jac[row + u];
                        sum += x;
                        jac[corner + u] -= x;
                    }
                    jac[row] = -sum;
                    all += sum;
                }
                jac[corner] = all;
            }
        }
        for (int t = 1; t < n; t++) {
            ib[0] -= ib[t] *= inv;
            ii[0] -= ii[t] *= inv;
            iq[0] -= iq[t] *= inv;
        }
        power = p * inv;
        double scale = 0;
        for (int r = 0; r < n3; r++) {
            scale += Math.abs(jac[r * n3 + r]);
        }
        if (lastScale >= 0 && Iteration.movedFar(lastScale + 1e-12, scale + 1e-12)) {
            it.jacobianMoved();
        }
        lastScale = scale;
        // Newton companion: I(x) ~ I(x0) + J (x - x0): stamp J, inject -(I(x0) - J x0)
        s.stampBlock(rows(), jac, filled());
        System.arraycopy(ib, 0, nowB, 0, n);
        System.arraycopy(ii, 0, nowI, 0, n);
        System.arraycopy(iq, 0, nowQ, 0, n);
        along(last, -1, nowB, nowI, nowQ);
        for (int t = 0; t < n; t++) {
            s.stampRightSide(rows[t], -nowB[t]);
            s.stampRightSide(rows[n + t], -nowI[t]);
            s.stampRightSide(rows[2 * n + t], -nowQ[t]);
        }
    }

    /**
     * Has the points begin at the crest of the carrier that works it. Not at that of another terminal, a collector's say,
     * which itself follows from the currents: those then were a little different ones at each step, back and forth, and the
     * circuit went on by nanoseconds. A base's volts follow from them a little, too, so it goes there by {@link #HASTE}.
     */
    private void align() {
        int g = law.gate();
        double di = vi[g] - vi[n - 1], dq = vq[g] - vq[n - 1], size = Math.sqrt(di * di + dq * dq);
        if (size > 0) {
            // i cos x - q sin x is largest where x = -arg(i + jq)
            startC += HASTE * (di / size - startC);
            startS += HASTE * (-dq / size - startS);
            double k = Math.sqrt(startC * startC + startS * startS);
            startC = k > 0 ? startC / k : 1;
            startS = k > 0 ? startS / k : 0;
        }
    }

    private int[] rows() {
        boolean same = rows != null;
        for (int r = 0; same && r < rows.length; r++) {
            same = rows[r] == node(r);
        }
        if (!same) {
            rows = java.util.stream.IntStream.range(0, 3 * n).map(this::node).toArray();
            java.util.Arrays.fill(seen, false);
            filled = new int[0];
        }
        return rows;
    }

    /** The entries of the Jacobian to stamp: a list of its own whenever there are more. */
    private int[] filled() {
        boolean more = false;
        for (int k = 0; k < jac.length; k++) {
            if (jac[k] != 0 && !seen[k]) {
                seen[k] = more = true;
            }
        }
        if (more) {
            int n3 = 3 * n;
            filled = java.util.stream.IntStream.range(0, jac.length).filter(k -> seen[k] && rows[k / n3] > 0 && rows[k % n3] > 0).toArray();
        }
        return filled;
    }

    /** Mean current into terminal {@code t} (baseband). */
    public double meanCurrent(int t) {
        return nowB[t];
    }

    /** Envelope of the carrier current into terminal {@code t}: amplitude, peak amps. */
    public double carrierCurrent(int t) {
        return Math.hypot(nowI[t], nowQ[t]);
    }

    /** Mean power the device takes over a carrier cycle, watts. */
    @Override
    public double power() {
        return power;
    }

    private int reported;

    /** Which terminal's mean current {@link #current()} reports (the collector or drain of a transistor). */
    public SampledDevice reporting(int terminal) {
        reported = terminal;
        return this;
    }

    @Override
    public double current() {
        return nowB[reported];
    }
}
