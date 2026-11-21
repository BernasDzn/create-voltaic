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

import io.github.bernasdzn.voltaic.solver.Circuit;
import java.util.Arrays;

/**
 * Writes down the current an aerial carries, step by step, so it can be passed to every
 * other aerial in the world once a tick.
 *
 * <p>The board knows the current as an envelope on its own band; other boards have their
 * own bands. So the record is written against a plain carrier at frequency {@code f} and
 * in game time: the real current at game time T is Re{I(T) e^{j 2 pi f (T - T0)}}, T0
 * being the record's start.
 */
public final class AerialRecorder implements Circuit.StepListener {
    /** Samples a second in a record. */
    public static final int RATE = 16_000;

    private final Circuit circuit;
    private final Band band;
    private final Aerial aerial;
    private double[] t = new double[64];
    private double[] ire = new double[64];
    private double[] iim = new double[64];
    private double[] phase = new double[64];
    private int count;
    private double peak;
    /** The frame's turn carried from record to record, radians (see {@link #publish}). */
    private double slip;

    public AerialRecorder(Circuit circuit, Band band, Aerial aerial) {
        this.circuit = circuit;
        this.band = band;
        this.aerial = aerial;
        circuit.addStepListener(this);
        mark(circuit.time());
    }

    @Override
    public void stepped(double time, double dt) {
        mark(time);
    }

    private void mark(double time) {
        if (count == t.length) {
            int n = count * 2;
            t = Arrays.copyOf(t, n);
            ire = Arrays.copyOf(ire, n);
            iim = Arrays.copyOf(iim, n);
            phase = Arrays.copyOf(phase, n);
        }
        double a = aerial.currentI(), b = aerial.currentQ();
        t[count] = time;
        ire[count] = a;
        iim[count] = b;
        phase[count] = band.phase(time);
        peak = Math.max(peak, Math.hypot(a, b));
        count++;
    }

    /**
     * Ends a tick: the steps since the last call, which covered game time {@code [end -
     * tick, end]}, as a record at the band's frequency now. Then starts the next tick
     * where this one ended.
     */
    public CarrierRecord publish(double end, double tick) {
        double f = band.frequency();
        double t0 = end - tick;
        int n = (int) Math.round(tick * RATE) + 1;
        double dt = tick / (n - 1);
        double[] re = new double[n], im = new double[n];
        double bStart = t[0], bEnd = t[count - 1];
        double span = bEnd - bStart;
        boolean silent = peak < CarrierRecord.SILENT;
        if (!silent) {
            // I(T) at each step end, then straight lines between them
            double[] ar = new double[count], ai = new double[count], gameT = new double[count];
            for (int k = 0; k < count; k++) {
                double g = span > 0 ? (t[k] - bStart) / span * tick : tick;
                gameT[k] = g;
                // the carrier turns with the board's own time, not the game's: a board that
                // fell behind covers part of the tick, and its record is stretched over all of
                // it. Taking the carrier off at game time left the envelope turning at what the
                // board missed, f (1 - covered/tick), hundreds of kilohertz: a receiver heard a
                // jumble that jumped every sample, stepped at each jump, fell behind as well,
                // and the carrier it passed on chopped. (slip keeps record to record seamless.)
                double rot = phase[k] - 2 * Math.PI * f * (t[k] - bStart) + slip;
                double c = Math.cos(rot), s = Math.sin(rot);
                ar[k] = ire[k] * c - iim[k] * s;
                ai[k] = ire[k] * s + iim[k] * c;
            }
            if (count == 1) {
                Arrays.fill(re, ar[0]);
                Arrays.fill(im, ai[0]);
            } else {
                // each sample is the mean over its own 1/RATE slot, not the value at its centre:
                // a spark's ring lasts tens of microseconds and its envelope turns fast, so a
                // point sample would miss it or alias it; the mean keeps what lies near f
                double[] sr = new double[count], si = new double[count];
                for (int j = 1; j < count; j++) {
                    double w = gameT[j] - gameT[j - 1];
                    sr[j] = sr[j - 1] + 0.5 * w * (ar[j] + ar[j - 1]);
                    si[j] = si[j - 1] + 0.5 * w * (ai[j] + ai[j - 1]);
                }
                int[] seg = {0};
                double lo = 0, loR = 0, loI = 0;
                double[] at = new double[2];
                for (int i = 0; i < n; i++) {
                    double hi = Math.min(tick, (i + 0.5) * dt);
                    integral(gameT, ar, ai, sr, si, hi, seg, at);
                    double w = hi - lo;
                    if (w > 0) {
                        re[i] = (at[0] - loR) / w;
                        im[i] = (at[1] - loI) / w;
                    } else {
                        re[i] = ar[count - 1];
                        im[i] = ai[count - 1];
                    }
                    lo = hi;
                    loR = at[0];
                    loI = at[1];
                }
            }
        }
        // what the board's carrier fell short of the game's over the tick, as a turn of the frame
        slip = Math.IEEEremainder(slip + 2 * Math.PI * f * (tick - span), 2 * Math.PI);
        // the next tick starts from this one's last point
        t[0] = t[count - 1];
        ire[0] = ire[count - 1];
        iim[0] = iim[count - 1];
        phase[0] = phase[count - 1];
        count = 1;
        peak = Math.hypot(ire[0], iim[0]);
        return new CarrierRecord(f, t0, dt, re, im, silent);
    }
    /**
     * The integral of the piecewise straight record from its start to {@code x} (game time),
     * into {@code out}; {@code seg[0]} is the segment to search from, moved forward.
     */
    private void integral(double[] g, double[] ar, double[] ai, double[] sr, double[] si, double x, int[] seg,
                          double[] out) {
        int k = seg[0];
        while (k < count - 2 && g[k + 1] < x) {
            k++;
        }
        seg[0] = k;
        double span = g[k + 1] - g[k];
        double u = Math.max(0, Math.min(x - g[k], span));
        double fr = span > 0 ? u / span : 0;
        double r1 = ar[k] + (ar[k + 1] - ar[k]) * fr, i1 = ai[k] + (ai[k + 1] - ai[k]) * fr;
        out[0] = sr[k] + 0.5 * u * (ar[k] + r1);
        out[1] = si[k] + 0.5 * u * (ai[k] + i1);
        if (x > g[k + 1]) {
            // past the last step: hold its value
            out[0] += (x - g[k + 1]) * ar[k + 1];
            out[1] += (x - g[k + 1]) * ai[k + 1];
        }
    }
}
