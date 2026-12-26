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

/**
 * A tick of an aerial's current, as a complex envelope on a plain carrier at
 * {@code frequency}: the real current at game time T is Re{I(T) e^{j 2 pi f (T - start)}},
 * with I(start + k dt) = (re[k], im[k]).
 */
public record CarrierRecord(double frequency, double start, double dt, double[] re, double[] im, boolean silent) {
    /** Peak aerial current below which a record carries nothing worth sending, A. */
    public static final double SILENT = 1e-9;

    public double end() {
        return start + dt * (re.length - 1);
    }

    /** I at game time T (linear between samples; zero outside the record), into {@code out}. */
    public void at(double time, double[] out) {
        double x = (time - start) / dt;
        // a sample's width of slack at each end: tick boundaries land there, give or take rounding
        if (silent || !(x >= -1) || x > re.length) {
            out[0] = 0;
            out[1] = 0;
            return;
        }
        x = Math.max(0, Math.min(re.length - 1, x));
        int i = Math.min(re.length - 2, (int) x);
        double w = x - i;
        out[0] = re[i] + (re[i + 1] - re[i]) * w;
        out[1] = im[i] + (im[i + 1] - im[i]) * w;
    }

    /**
     * The samples the envelope jumps to from the one before by more than a fifth of its
     * peak: a key closing or a spark's burst, rather than a smooth stretch. A receiver must
     * land a step on each side of such a jump, or it could step over a whole burst.
     * Fills {@code out} with their indices and returns how many (at most out.length).
     */
    public int jumps(int[] out) {
        if (silent) {
            return 0;
        }
        double limit = 0.2 * peak();
        int n = 0;
        for (int i = 1; i < re.length && n < out.length; i++) {
            if (Math.hypot(re[i] - re[i - 1], im[i] - im[i - 1]) > limit) {
                out[n++] = i;
            }
        }
        return n;
    }

    /** Turns of the amplitude in a record from which on they are a sound, and not a key going down or up. */
    private static final int TURNS = 4;

    /**
     * Whether sound rides on it: its amplitude goes up and down by more than {@code swing} amps again and again. A
     * receiver that rests on a steady carrier takes steps of a whole tick, and would step over the first words.
     */
    public boolean sounds(double swing) {
        if (silent) {
            return false;
        }
        int turns = 0;
        boolean rising = false;
        double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < re.length && turns < TURNS; i++) {
            double a = Math.hypot(re[i], im[i]);
            low = Math.min(low, a);
            high = Math.max(high, a);
            if (rising ? a < high - swing : a > low + swing) {
                turns++;
                rising = !rising;
                low = high = a;
            }
        }
        return turns >= TURNS;
    }

    /** Peak |I| over the record. */
    public double peak() {
        double p = 0;
        for (int i = 0; i < re.length; i++) {
            p = Math.max(p, Math.hypot(re[i], im[i]));
        }
        return p;
    }
}
