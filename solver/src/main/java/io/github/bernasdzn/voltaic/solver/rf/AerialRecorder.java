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
                double rot = phase[k] - 2 * Math.PI * f * g;
                double c = Math.cos(rot), s = Math.sin(rot);
                ar[k] = ire[k] * c - iim[k] * s;
                ai[k] = ire[k] * s + iim[k] * c;
            }
            int k = 0;
            for (int i = 0; i < n; i++) {
                double g = i * dt;
                while (k < count - 2 && gameT[k + 1] < g) {
                    k++;
                }
                if (count == 1) {
                    re[i] = ar[0];
                    im[i] = ai[0];
                    continue;
                }
                double w = gameT[k + 1] > gameT[k] ? (g - gameT[k]) / (gameT[k + 1] - gameT[k]) : 1;
                w = Math.max(0, Math.min(1, w));
                re[i] = ar[k] + (ar[k + 1] - ar[k]) * w;
                im[i] = ai[k] + (ai[k + 1] - ai[k]) * w;
            }
        }
        // the next tick starts from this one's last point
        t[0] = t[count - 1];
        ire[0] = ire[count - 1];
        iim[0] = iim[count - 1];
        phase[0] = phase[count - 1];
        count = 1;
        peak = Math.hypot(ire[0], iim[0]);
        return new CarrierRecord(f, t0, dt, re, im, silent);
    }
}
