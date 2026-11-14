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
 *
 * <p>Where the raw sub-step samples reach, everything is measured from them: the true
 * waveform, its RMS, frequency from zero crossings, phase from the time between two
 * channels' crossings, real power as the mean of v times i. Further back only the
 * per-tick summaries remain, drawn as min-max envelopes.
 */
public final class ScopeMath {
    /** Source index of the math trace (after the four channels). */
    public static final int MATH = ScopeHistory.CHANNELS;

    private ScopeMath() {}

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

    /** Instantaneous value of a source at {@code t} from the raw record (NaN where there is none). */
    public static double instant(ScopeHistory h, ScopeSettings s, int src, double t) {
        if (src < MATH) {
            return h.rawAt(src, t);
        }
        return h.rawAt(s.math.a, t) * h.rawAt(s.math.b, t);
    }

    /** The per-tick value of a source in RMS mode: the meter reading (math: product of readings). */
    private static double tickValue(ScopeHistory h, ScopeSettings s, int src, long k) {
        if (src < MATH) {
            return h.tickReading(src, k);
        }
        return h.tickReading(s.math.a, k) * h.tickReading(s.math.b, k);
    }

    private static boolean rawCovers(ScopeHistory h, ScopeSettings s, int src, double t) {
        return src < MATH ? h.rawCovers(src, t) : h.rawCovers(s.math.a, t) && h.rawCovers(s.math.b, t);
    }

    public static float[] trace(ScopeHistory h, ScopeSettings s, int src, double end, int columns) {
        return trace(h, s, src, end, columns, null);
    }

    /**
     * The trace of {@code src} over the window ending at {@code end}, as {@code columns}
     * (min, max) pairs in divisions from the centre line. NaN marks columns with no
     * reading. Columns drawn from tick summaries rather than raw samples are flagged in
     * {@code envelope} (if given), so they can be drawn as a band.
     */
    public static float[] trace(ScopeHistory h, ScopeSettings s, int src, double end, int columns,
                                boolean[] envelope) {
        float[] out = new float[columns * 2];
        double window = s.window();
        double t0 = end - window;
        double colDt = window / columns;
        double sc = scale(s, src), off = offsetDivs(s, src);
        for (int col = 0; col < columns; col++) {
            double a = t0 + col * colDt, b = a + colDt;
            double[] mm = {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
            boolean env = false;
            if (s.wave && rawCovers(h, s, src, a)) {
                rawColumn(h, s, src, a, b, mm);
                env = colDt >= 0.02 && mm[1] > mm[0]; // a cycle or more of 50 Hz per column: a band
            } else if (s.wave) {
                env = tickColumn(h, s, src, a, b, mm, true);
            } else {
                tickColumn(h, s, src, a, b, mm, false);
            }
            if (envelope != null) {
                envelope[col] = env;
            }
            if (mm[0] > mm[1]) {
                out[col * 2] = out[col * 2 + 1] = Float.NaN;
            } else {
                out[col * 2] = (float) (mm[0] / sc + off);
                out[col * 2 + 1] = (float) (mm[1] / sc + off);
            }
        }
        return out;
    }

    private static void include(double[] mm, double v) {
        if (!Double.isNaN(v)) {
            mm[0] = Math.min(mm[0], v);
            mm[1] = Math.max(mm[1], v);
        }
    }

    /** Min and max of the raw waveform over [a, b]: both ends plus every sample between. */
    private static void rawColumn(ScopeHistory h, ScopeSettings s, int src, double a, double b, double[] mm) {
        include(mm, instant(h, s, src, a));
        include(mm, instant(h, s, src, b));
        int c = src < MATH ? src : s.math.a;
        for (long i = h.rawAfter(c, a); i < h.rawNext(c); i++) {
            double t = h.rawTime(c, i);
            if (t > b) {
                break;
            }
            include(mm, src < MATH ? h.rawValue(c, i) : h.rawValue(c, i) * h.rawAt(s.math.b, t));
        }
    }

    /** Min and max over the ticks that overlap [a, b]; true if it spans a real range (an envelope). */
    private static boolean tickColumn(ScopeHistory h, ScopeSettings s, int src, double a, double b, double[] mm,
                                      boolean wave) {
        long k0 = h.tickAt(Math.max(a, h.tickStart(h.firstTick()) + 1e-9));
        long k1 = h.tickAt(Math.min(b, h.endTime()));
        if (k0 < 0 || k1 < 0 || b <= h.tickStart(h.firstTick()) || a > h.endTime()) {
            return false;
        }
        for (long k = k0; k <= k1; k++) {
            if (!wave) {
                include(mm, tickValue(h, s, src, k));
            } else if (src < MATH) {
                if (!Float.isNaN(h.tickMean(src, k))) {
                    include(mm, h.tickMin(src, k));
                    include(mm, h.tickMax(src, k));
                }
            } else {
                int ca = s.math.a, cb = s.math.b;
                if (!Float.isNaN(h.tickMean(ca, k)) && !Float.isNaN(h.tickMean(cb, k))) {
                    double[] xa = {h.tickMin(ca, k), h.tickMax(ca, k)}, xb = {h.tickMin(cb, k), h.tickMax(cb, k)};
                    for (double x : xa) {
                        for (double y : xb) {
                            include(mm, x * y);
                        }
                    }
                }
            }
        }
        return wave && mm[1] > mm[0];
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
        double level = s.trigLevel;
        if (s.wave && h.rawCovers(src, Math.min(latest, h.rawTime(src, h.rawNext(src) - 1)))) {
            long i = h.rawAfter(src, latest);
            double tAfter = latest, after = h.rawAt(src, latest);
            for (long j = i - 1; j > h.rawFirst(src); j--) {
                double t = h.rawTime(src, j);
                if (t < earliest) {
                    break;
                }
                double before = h.rawValue(src, j);
                if (crosses(s, before, after) && tAfter - t <= ScopeHistory.GAP) {
                    return t + (tAfter - t) * frac(level, before, after);
                }
                tAfter = t;
                after = before;
            }
            return Double.NaN;
        }
        long k = h.tickAt(latest);
        if (k < 0) {
            return Double.NaN;
        }
        double after = tickValue(h, s, src, k);
        for (long j = k - 1; j >= h.firstTick() && h.tickEnd(j) >= earliest; j--) {
            double before = tickValue(h, s, src, j);
            if (crosses(s, before, after)) {
                return h.tickEnd(j);
            }
            after = before;
        }
        return Double.NaN;
    }

    private static boolean crosses(ScopeSettings s, double before, double after) {
        if (Double.isNaN(before) || Double.isNaN(after)) {
            return false;
        }
        double level = s.trigLevel;
        return s.trigFalling ? before > level && after <= level : before < level && after >= level;
    }

    private static double frac(double level, double before, double after) {
        return after == before ? 0 : Math.max(0, Math.min(1, (level - before) / (after - before)));
    }

    /**
     * Readouts for one channel over a window. {@code lastCross} is the time of its last
     * rising zero crossing (through its mean), for phase comparisons; NaN if none.
     */
    public record Measure(boolean valid, boolean ac, double mean, double min, double max, double rms, double freq,
                          double lastCross) {
        static final Measure NONE = new Measure(false, false, 0, 0, 0, 0, 0, Double.NaN);

        /** What a meter on auto shows: the mean when steady, the true RMS when alternating. */
        public double reading() {
            return ac ? rms : mean;
        }
    }

    /** Readouts for channel {@code c} over the window ending at {@code end}. */
    public static Measure measure(ScopeHistory h, ScopeSettings s, int c, double end) {
        double t0 = end - s.window();
        if (h.rawCovers(c, t0) || (h.rawStart(c) < end && s.window() >= 0.5 && h.rawStart(c) < end - 0.2)) {
            Measure m = measureRaw(h, c, Math.max(t0, h.rawStart(c)), end);
            if (m.valid()) {
                return m;
            }
        }
        return measureTicks(h, c, t0, end);
    }

    private static Measure measureRaw(ScopeHistory h, int c, double t0, double t1) {
        double sw = 0, sx = 0, sxx = 0, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        long i0 = h.rawAfter(c, t0);
        double prevT = Double.NaN;
        for (long i = i0; i < h.rawNext(c); i++) {
            double t = h.rawTime(c, i);
            if (t > t1) {
                break;
            }
            double v = h.rawValue(c, i);
            double w = Double.isNaN(prevT) ? 0 : Math.min(t - prevT, ScopeHistory.GAP);
            sw += w;
            sx += v * w;
            sxx += v * v * w;
            min = Math.min(min, v);
            max = Math.max(max, v);
            prevT = t;
        }
        if (min > max) {
            return Measure.NONE;
        }
        double mean = sw > 0 ? sx / sw : min;
        double rms = sw > 0 ? Math.sqrt(sxx / sw) : Math.abs(min);
        double acRms = Math.sqrt(Math.max(0, rms * rms - mean * mean));
        boolean ac = acRms >= 0.5 * Math.abs(mean) && max - min > 1e-6;
        // frequency from rising crossings through the mean, with 10 % hysteresis
        double hyst = (max - min) * 0.1;
        boolean armed = false;
        int n = 0;
        double first = Double.NaN, last = Double.NaN, pt = Double.NaN, pv = Double.NaN;
        if (ac) {
            for (long i = i0; i < h.rawNext(c); i++) {
                double t = h.rawTime(c, i);
                if (t > t1) {
                    break;
                }
                double v = h.rawValue(c, i);
                if (v < mean - hyst) {
                    armed = true;
                }
                if (armed && !Double.isNaN(pv) && pv < mean && v >= mean) {
                    double tc = pt + (t - pt) * frac(mean, pv, v);
                    if (n == 0) {
                        first = tc;
                    }
                    last = tc;
                    n++;
                    armed = false;
                }
                pt = t;
                pv = v;
            }
        }
        double freq = n >= 2 && last > first ? (n - 1) / (last - first) : 0;
        return new Measure(true, ac, mean, min, max, rms, freq, last);
    }

    private static Measure measureTicks(ScopeHistory h, int c, double t0, double t1) {
        long k0 = h.tickAt(Math.max(t0, h.tickStart(h.firstTick()) + 1e-9));
        long k1 = h.tickAt(Math.min(t1, h.endTime()));
        if (k0 < 0 || k1 < 0) {
            return Measure.NONE;
        }
        double sum = 0, sq = 0, min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        int n = 0;
        for (long k = k0; k <= k1; k++) {
            float mean = h.tickMean(c, k);
            if (Float.isNaN(mean)) {
                continue;
            }
            float rms = h.tickRms(c, k);
            sum += mean;
            sq += (double) rms * rms;
            min = Math.min(min, h.tickMin(c, k));
            max = Math.max(max, h.tickMax(c, k));
            n++;
        }
        if (n == 0) {
            return Measure.NONE;
        }
        double mean = sum / n, rms = Math.sqrt(sq / n);
        boolean ac = Math.sqrt(Math.max(0, rms * rms - mean * mean)) >= 0.5 * Math.abs(mean) && max > min;
        return new Measure(true, ac, mean, min, max, rms, 0, Double.NaN);
    }

    /** Phase of {@code m} relative to {@code ref} in degrees (negative = lagging), or NaN. */
    public static double phase(Measure m, Measure ref) {
        if (!m.ac() || !ref.ac() || m.freq() <= 0 || ref.freq() <= 0 || Double.isNaN(m.lastCross())
            || Double.isNaN(ref.lastCross()) || Math.abs(m.freq() - ref.freq()) > 0.02 * ref.freq()) {
            return Double.NaN;
        }
        double deg = (ref.lastCross() - m.lastCross()) * ref.freq() * 360;
        return Math.IEEEremainder(deg, 360);
    }

    /** Mean of the math product over the window: real power when the pair is a voltage and a current. NaN if unknown. */
    public static double meanPower(ScopeHistory h, ScopeSettings s, double end) {
        if (s.math == ScopeSettings.MathMode.OFF) {
            return Double.NaN;
        }
        int a = s.math.a, b = s.math.b;
        double t0 = end - s.window();
        double start = Math.max(t0, Math.max(h.rawStart(a), h.rawStart(b)));
        if (start < end - Math.min(s.window(), 0.1) * 0.5) {
            double sw = 0, sx = 0, prevT = Double.NaN;
            for (long i = h.rawAfter(a, start); i < h.rawNext(a); i++) {
                double t = h.rawTime(a, i);
                if (t > end) {
                    break;
                }
                double p = h.rawValue(a, i) * h.rawAt(b, t);
                if (!Double.isNaN(p) && !Double.isNaN(prevT)) {
                    double w = Math.min(t - prevT, ScopeHistory.GAP);
                    sw += w;
                    sx += p * w;
                }
                prevT = t;
            }
            if (sw > 0) {
                return sx / sw;
            }
        }
        // only tick summaries: exact for DC, unknown for AC (the phase is gone)
        Measure ma = measureTicks(h, a, t0, end), mb = measureTicks(h, b, t0, end);
        if (!ma.valid() || !mb.valid() || ma.ac() || mb.ac()) {
            return Double.NaN;
        }
        return ma.mean() * mb.mean();
    }
}
