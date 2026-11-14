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
package io.github.bernasdzn.voltaic.content.scope;

/**
 * What the screen shows, worked out from a {@link ScopeHistory}: the traces column by
 * column, where the trigger fires, and the readouts. Shared by the server (which finds
 * the trigger and draws the small trace on the block's face) and the client screen.
 */
public final class ScopeMath {
    /** Source index of the math trace (after the four channels). */
    public static final int MATH = ScopeHistory.CHANNELS;
    /** At most this many points are tested when looking for a trigger. */
    private static final int TRIGGER_STEPS = 2400;

    private ScopeMath() {}

    /** Value of source {@code src} (a channel, or {@link #MATH}) at time {@code t}; NaN if unknown. */
    public static double value(ScopeHistory h, ScopeSettings s, int src, double t) {
        if (src < MATH) {
            return h.value(src, t, s.wave);
        }
        if (s.math == ScopeSettings.MathMode.OFF) {
            return Double.NaN;
        }
        if (s.wave) {
            return h.value(s.math.a, t, true) * h.value(s.math.b, t, true);
        }
        long k = (long) Math.floor(t / ScopeHistory.DT);
        return realProduct(h, s.math.a, s.math.b, k);
    }

    /**
     * Mean of the product of two channels over a tick: VI for DC, Re(V conj I) for AC,
     * which is the real power when the pair is a voltage and a current.
     */
    public static double realProduct(ScopeHistory h, int a, int b, long k) {
        float ra = h.re(a, k), rb = h.re(b, k);
        if (Float.isNaN(ra) || Float.isNaN(rb)) {
            return Double.NaN;
        }
        boolean acA = h.isAc(a, k), acB = h.isAc(b, k);
        if (!acA && !acB) {
            return (double) ra * rb;
        }
        if (acA != acB) {
            return 0; // a DC and an AC signal average to nothing
        }
        return (double) ra * rb + (double) h.im(a, k) * h.im(b, k);
    }

    public static double scale(ScopeSettings s, int src) {
        return ScopeSettings.scaleValue(src < MATH ? s.scale[src] : s.mathScale);
    }

    public static double offsetDivs(ScopeSettings s, int src) {
        return src < MATH ? s.offset[src] / 4.0 : 0;
    }

    public static boolean enabled(ScopeSettings s, int src, boolean[] hasProbe) {
        return src < MATH ? s.on[src] && hasProbe[src] : s.math != ScopeSettings.MathMode.OFF
            && hasProbe[s.math.a] && hasProbe[s.math.b];
    }

    /**
     * The trace of {@code src} over the window ending at {@code end}, as {@code columns}
     * (min, max) pairs in divisions from the centre line. A column where the waveform
     * goes through many cycles is drawn as its envelope, as a digital scope does. NaN
     * marks columns with no reading.
     */
    public static float[] trace(ScopeHistory h, ScopeSettings s, int src, double end, int columns) {
        return trace(h, s, src, end, columns, null);
    }

    /** As {@link #trace(ScopeHistory, ScopeSettings, int, double, int)}, marking envelope columns in {@code envelope}. */
    public static float[] trace(ScopeHistory h, ScopeSettings s, int src, double end, int columns,
                                boolean[] envelope) {
        float[] out = new float[columns * 2];
        double window = s.window();
        double t0 = end - window;
        double colDt = window / columns;
        double sc = scale(s, src), off = offsetDivs(s, src);
        double prev = Double.NaN;
        for (int col = 0; col < columns; col++) {
            double a = t0 + col * colDt;
            double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
            long k = (long) Math.floor((a + colDt * 0.5) / ScopeHistory.DT);
            double[] env = s.wave ? envelope(h, s, src, k, colDt) : null;
            if (envelope != null) {
                envelope[col] = env != null;
            }
            if (env != null) {
                min = env[0];
                max = env[1];
                prev = Double.NaN;
            } else {
                if (!Double.isNaN(prev)) {
                    min = max = prev;
                }
                for (int i = 1; i <= 4; i++) {
                    double v = value(h, s, src, a + colDt * i / 4.0);
                    if (!Double.isNaN(v)) {
                        min = Math.min(min, v);
                        max = Math.max(max, v);
                    }
                    if (i == 4) {
                        prev = v;
                    }
                }
            }
            if (min > max) {
                out[col * 2] = out[col * 2 + 1] = Float.NaN;
            } else {
                out[col * 2] = (float) (min / sc + off);
                out[col * 2 + 1] = (float) (max / sc + off);
            }
        }
        return out;
    }

    /** [min, max] of the waveform when a column spans more than a quarter cycle, else null. */
    private static double[] envelope(ScopeHistory h, ScopeSettings s, int src, long k, double colDt) {
        if (src < MATH) {
            if (!h.isAc(src, k) || h.freq(src, k) * colDt < 0.25) {
                return null;
            }
            double pk = h.peak(src, k);
            return new double[] {-pk, pk};
        }
        int a = s.math.a, b = s.math.b;
        if (s.math == ScopeSettings.MathMode.OFF || !h.isAc(a, k) || !h.isAc(b, k)
            || h.freq(a, k) * colDt < 0.125) {
            return null;
        }
        // p(t) = |V||I| (cos phi + cos(2wt + ...)) with RMS phasors
        double vi = Math.hypot(h.re(a, k), h.im(a, k)) * Math.hypot(h.re(b, k), h.im(b, k));
        double p = realProduct(h, a, b, k);
        return new double[] {p - vi, p + vi};
    }

    /**
     * Time of the latest trigger crossing that still leaves half a window after it,
     * searching back at most one window. NaN if there is none.
     */
    public static double findTrigger(ScopeHistory h, ScopeSettings s, double end) {
        int src = s.trigSource;
        if (src < 0) {
            return Double.NaN;
        }
        double window = s.window();
        double latest = end - window / 2;
        double earliest = latest - Math.max(window, ScopeHistory.DT * 2);
        double step = Math.max((latest - earliest) / TRIGGER_STEPS, 1e-5);
        // a steady AC wave needs a fine step to catch every crossing near the peak
        long kLatest = (long) Math.floor(latest / ScopeHistory.DT);
        if (s.wave && h.isAc(src, kLatest) && h.freq(src, kLatest) > 0) {
            step = Math.min(step, 1 / (h.freq(src, kLatest) * 64));
            earliest = Math.max(earliest, latest - step * TRIGGER_STEPS);
        }
        double level = s.trigLevel;
        double after = h.value(src, latest, s.wave);
        for (double t = latest - step; t >= earliest; t -= step) {
            double before = h.value(src, t, s.wave);
            if (!Double.isNaN(before) && !Double.isNaN(after)) {
                boolean hit = s.trigFalling ? before > level && after <= level : before < level && after >= level;
                if (hit) {
                    double frac = (level - before) / (after - before);
                    return t + step * Math.max(0, Math.min(1, frac));
                }
            }
            after = before;
        }
        return Double.NaN;
    }

    /** Readouts for one channel over the samples in a window. */
    public record Measure(boolean valid, boolean ac, double mean, double min, double max, double rms, double freq,
                          double phaseDeg) {
        static final Measure NONE = new Measure(false, false, 0, 0, 0, 0, 0, Double.NaN);
    }

    /**
     * Readouts for channel {@code c} over the window ending at {@code end}. AC readings
     * (RMS, frequency) come from the newest sample in the window; the phase is measured
     * against {@code ref} when both are on the same AC network, else NaN.
     */
    public static Measure measure(ScopeHistory h, ScopeSettings s, int c, int ref, double end) {
        long k1 = (long) Math.ceil(end / ScopeHistory.DT) - 1;
        long k0 = (long) Math.floor((end - s.window()) / ScopeHistory.DT);
        long last = h.lastValid(c, k1);
        if (last < 0 || last < k0 - 1) {
            return Measure.NONE;
        }
        if (h.isAc(c, last)) {
            double rms = Math.hypot(h.re(c, last), h.im(c, last));
            double phase = Double.NaN;
            if (ref >= 0 && ref != c && h.isAc(ref, last) && h.freq(ref, last) == h.freq(c, last)
                && h.theta(ref, last) == h.theta(c, last)) {
                double d = Math.atan2(h.im(c, last), h.re(c, last)) - Math.atan2(h.im(ref, last), h.re(ref, last));
                phase = Math.toDegrees(Math.IEEEremainder(d, 2 * Math.PI));
            }
            return new Measure(true, true, 0, -rms * ScopeHistory.SQRT2, rms * ScopeHistory.SQRT2, rms,
                h.freq(c, last), phase);
        }
        double sum = 0, sq = 0, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        int n = 0;
        for (long k = Math.max(k0, h.first()); k <= k1 && k < h.next(); k++) {
            float v = h.re(c, k);
            if (!Float.isNaN(v) && !h.isAc(c, k)) {
                sum += v;
                sq += (double) v * v;
                min = Math.min(min, v);
                max = Math.max(max, v);
                n++;
            }
        }
        if (n == 0) {
            return Measure.NONE;
        }
        return new Measure(true, false, sum / n, min, max, Math.sqrt(sq / n), 0, Double.NaN);
    }

    /** Mean real product (power) of the math pair over the window, or NaN. */
    public static double meanPower(ScopeHistory h, ScopeSettings s, double end) {
        if (s.math == ScopeSettings.MathMode.OFF) {
            return Double.NaN;
        }
        long k1 = (long) Math.ceil(end / ScopeHistory.DT) - 1;
        long k0 = (long) Math.floor((end - s.window()) / ScopeHistory.DT);
        double sum = 0;
        int n = 0;
        for (long k = Math.max(k0, h.first()); k <= k1 && k < h.next(); k++) {
            double p = realProduct(h, s.math.a, s.math.b, k);
            if (!Double.isNaN(p)) {
                sum += p;
                n++;
            }
        }
        return n == 0 ? Double.NaN : sum / n;
    }

    /** Apparent power |V||I| of the math pair in the newest sample of the window (AC), or NaN. */
    public static double apparentPower(ScopeHistory h, ScopeSettings s, double end) {
        if (s.math == ScopeSettings.MathMode.OFF) {
            return Double.NaN;
        }
        long k = h.lastValid(s.math.a, (long) Math.ceil(end / ScopeHistory.DT) - 1);
        if (k < 0 || !h.isAc(s.math.a, k) || !h.isAc(s.math.b, k)) {
            return Double.NaN;
        }
        return Math.hypot(h.re(s.math.a, k), h.im(s.math.a, k)) * Math.hypot(h.re(s.math.b, k), h.im(s.math.b, k));
    }
}
