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
 * follows on the baseband) is evaluated at {@value #SAMPLES} points across one cycle of
 * that real waveform. Its mean current goes to the baseband nodes and its fundamental to
 * the envelope pair, with the exact derivatives of both, so rectification, grid-leak
 * bias, an oscillator's limiting and a detector's square law all come out of the device
 * itself. Harmonics of the carrier (2f and up) are what the band leaves out.
 *
 * <p>Terminals: baseband nodes of each device terminal, then their in-phase nodes, then
 * their quadrature nodes.
 */
public class SampledDevice extends Element {
    public static final int SAMPLES = 16;
    /** Newton has settled once no node moves more than this between iterations (volts, fraction). */
    private static final double TOL = 1e-5, REL = 1e-4;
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
    /** 3n x 3n Jacobian, rows and columns ordered b0..bn-1, i0.., q0... */
    private final double[] jac;
    private final double[] wI = {1, 0, 0}, wV = {1, 0, 0};
    private double lastScale = -1;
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
        jac = new double[9 * n * n];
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
    protected void doStep(Stamper s, Iteration it) {
        int n3 = 3 * n;
        boolean moved = false;
        for (int t = 0; t < n; t++) {
            vb[t] = volts(t);
            vi[t] = volts(n + t);
            vq[t] = volts(2 * n + t);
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
        java.util.Arrays.fill(ib, 0);
        java.util.Arrays.fill(ii, 0);
        java.util.Arrays.fill(iq, 0);
        java.util.Arrays.fill(jac, 0);
        double p = 0;
        // current weights: mean -> 1, in-phase -> 2 cos, quadrature -> -2 sin
        // voltage weights: b -> 1, i -> cos, q -> -sin
        for (int m = 0; m < SAMPLES; m++) {
            double c = COS[m], sn = SIN[m];
            for (int t = 0; t < n; t++) {
                v[t] = vb[t] + vi[t] * c - vq[t] * sn;
            }
            law.evaluate(v, cur, g);
            wI[1] = 2 * c;
            wI[2] = -2 * sn;
            wV[1] = c;
            wV[2] = -sn;
            for (int t = 0; t < n; t++) {
                ib[t] += cur[t];
                ii[t] += 2 * c * cur[t];
                iq[t] += -2 * sn * cur[t];
                p += v[t] * cur[t];
                for (int u = 0; u < n; u++) {
                    double gtu = g[t * n + u];
                    if (gtu == 0) {
                        continue;
                    }
                    for (int X = 0; X < 3; X++) {
                        int row = (X * n + t) * n3;
                        double wx = wI[X] * gtu;
                        for (int Y = 0; Y < 3; Y++) {
                            jac[row + Y * n + u] += wx * wV[Y];
                        }
                    }
                }
            }
        }
        double inv = 1.0 / SAMPLES;
        for (int t = 0; t < n; t++) {
            ib[t] *= inv;
            ii[t] *= inv;
            iq[t] *= inv;
        }
        power = p * inv;
        double scale = 0;
        for (int k = 0; k < jac.length; k++) {
            jac[k] *= inv;
        }
        for (int r = 0; r < n3; r++) {
            scale += Math.abs(jac[r * n3 + r]);
        }
        if (lastScale >= 0 && Iteration.movedFar(lastScale + 1e-12, scale + 1e-12)) {
            it.jacobianMoved();
        }
        lastScale = scale;
        // Newton companion: I(x) ~ I(x0) + J (x - x0): stamp J, inject -(I(x0) - J x0)
        for (int r = 0; r < n3; r++) {
            int row = node(r);
            double i0 = r < n ? ib[r] : r < 2 * n ? ii[r - n] : iq[r - 2 * n];
            double jx = 0;
            for (int col = 0; col < n3; col++) {
                double a = jac[r * n3 + col];
                if (a != 0) {
                    s.stampMatrix(row, node(col), a);
                    jx += a * (col < n ? vb[col] : col < 2 * n ? vi[col - n] : vq[col - 2 * n]);
                }
            }
            s.stampRightSide(row, -(i0 - jx));
        }
    }

    /** Mean current into terminal {@code t} (baseband). */
    public double meanCurrent(int t) {
        return ib[t];
    }

    /** Envelope of the carrier current into terminal {@code t}: amplitude, peak amps. */
    public double carrierCurrent(int t) {
        return Math.hypot(ii[t], iq[t]);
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
        return ib[reported];
    }
}
