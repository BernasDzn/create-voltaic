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

import java.util.Arrays;

/**
 * Everything the oscilloscope has recorded, in two layers.
 *
 * <p><b>Raw samples:</b> every sub-step the solver took, (time, value) per channel, for
 * the last {@link #RAW} samples (a few seconds of a 50 Hz network). Fast timebases draw
 * these directly, so you see the real waveform with its harmonics, switching edges and
 * transients, not a sine rebuilt from a phasor.
 *
 * <p><b>Tick summaries:</b> per game tick and channel, the minimum, maximum, time-weighted
 * mean and true RMS, for five minutes. Slow timebases draw these: an AC signal becomes an
 * envelope between its peaks, as on a digital scope.
 *
 * <p>Times are the grid's simulated time in seconds. The server fills this from solver
 * taps; a client fills it from the packets it receives while the screen is open.
 */
public final class ScopeHistory {
    /** Five minutes of game ticks: the slowest timebase shows exactly this much. */
    public static final int CAPACITY = 6000;
    /** Raw samples kept per channel. */
    public static final int RAW = 16384;
    public static final int CHANNELS = 4;
    /** Seconds per game tick. */
    public static final double DT = 0.05;
    /** Raw samples further apart than this are a gap (the probe had no circuit). */
    static final double GAP = 0.2;

    // ---- tick summaries (one ring shared by all channels) ----
    private final double[] tickEnd = new double[CAPACITY];
    private final float[][] tMin = new float[CHANNELS][CAPACITY];
    private final float[][] tMax = new float[CHANNELS][CAPACITY];
    /** NaN = no reading that tick. */
    private final float[][] tMean = new float[CHANNELS][CAPACITY];
    private final float[][] tRms = new float[CHANNELS][CAPACITY];
    private long nextTick;
    private long firstTick;

    // ---- raw samples, a ring per channel ----
    private final double[][] rt = new double[CHANNELS][RAW];
    private final float[][] rv = new float[CHANNELS][RAW];
    private final long[] rNext = new long[CHANNELS];
    private final long[] rFirst = new long[CHANNELS];

    public ScopeHistory() {
        clear(0);
    }

    public void clear(long tick) {
        nextTick = tick;
        firstTick = tick;
        Arrays.fill(rNext, 0);
        Arrays.fill(rFirst, 0);
    }

    // ---- writing ---------------------------------------------------------------------

    /** Appends a raw sample; samples that do not move time forward are dropped. */
    public void addRaw(int c, double t, float v) {
        long n = rNext[c];
        if (n > rFirst[c] && t <= rt[c][rslot(n - 1)]) {
            return;
        }
        int s = rslot(n);
        rt[c][s] = t;
        rv[c][s] = v;
        rNext[c] = n + 1;
        rFirst[c] = Math.max(rFirst[c], rNext[c] - RAW);
    }

    /** Records tick {@code k}, which ends at time {@code end}; channel stats are set with {@link #putStats}. */
    public void putTick(long k, double end) {
        if (k < nextTick) {
            if (k < firstTick) {
                return;
            }
        } else {
            if (k - nextTick >= CAPACITY) {
                firstTick = k;
                nextTick = k;
            }
            for (long i = nextTick; i <= k; i++) {
                int s = slot(i);
                tickEnd[s] = end;
                for (int c = 0; c < CHANNELS; c++) {
                    tMean[c][s] = Float.NaN;
                }
            }
            nextTick = k + 1;
            firstTick = Math.max(firstTick, nextTick - CAPACITY);
        }
        tickEnd[slot(k)] = end;
    }

    public void putStats(long k, int c, float min, float max, float mean, float rms) {
        if (k < firstTick || k >= nextTick) {
            return;
        }
        int s = slot(k);
        tMin[c][s] = min;
        tMax[c][s] = max;
        tMean[c][s] = mean;
        tRms[c][s] = rms;
    }

    /**
     * Works out channel {@code c}'s stats for tick {@code k} from its raw samples in
     * (start, end] and stores them (NaN mean if there were none).
     */
    public void summarise(long k, int c, double start, double end) {
        long i0 = rawAfter(c, start);
        double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY, sw = 0, sx = 0, sxx = 0;
        double prevT = start;
        for (long i = i0; i < rNext[c]; i++) {
            int s = rslot(i);
            double t = rt[c][s];
            if (t > end) {
                break;
            }
            double v = rv[c][s];
            double w = Math.max(1e-9, Math.min(t - prevT, GAP));
            min = Math.min(min, v);
            max = Math.max(max, v);
            sw += w;
            sx += v * w;
            sxx += v * v * w;
            prevT = t;
        }
        if (sw == 0) {
            putStats(k, c, 0, 0, Float.NaN, 0);
        } else {
            putStats(k, c, (float) min, (float) max, (float) (sx / sw), (float) Math.sqrt(sxx / sw));
        }
    }

    // ---- ticks -----------------------------------------------------------------------

    private static int slot(long k) {
        return (int) Math.floorMod(k, (long) CAPACITY);
    }

    private static int rslot(long i) {
        return (int) Math.floorMod(i, (long) RAW);
    }

    public long nextTick() {
        return nextTick;
    }

    public long firstTick() {
        return firstTick;
    }

    /** End time of the newest tick (0 if none). */
    public double endTime() {
        return nextTick > firstTick ? tickEnd[slot(nextTick - 1)] : 0;
    }

    public double tickEnd(long k) {
        return tickEnd[slot(k)];
    }

    public double tickStart(long k) {
        return k > firstTick ? tickEnd[slot(k - 1)] : tickEnd[slot(k)] - DT;
    }

    public boolean hasTick(long k) {
        return k >= firstTick && k < nextTick;
    }

    public float tickMin(int c, long k) {
        return tMin[c][slot(k)];
    }

    public float tickMax(int c, long k) {
        return tMax[c][slot(k)];
    }

    /** Tick mean, NaN when there was no reading. */
    public float tickMean(int c, long k) {
        return hasTick(k) ? tMean[c][slot(k)] : Float.NaN;
    }

    public float tickRms(int c, long k) {
        return tRms[c][slot(k)];
    }

    /**
     * What a meter on auto would show for the tick: the mean when the signal is steady,
     * the true RMS when it alternates. NaN if no reading.
     */
    public double tickReading(int c, long k) {
        float mean = tickMean(c, k);
        if (Float.isNaN(mean)) {
            return Double.NaN;
        }
        float rms = tRms[c][slot(k)];
        double ac = Math.sqrt(Math.max(0, (double) rms * rms - (double) mean * mean));
        return ac < 0.5 * Math.abs(mean) ? mean : rms;
    }

    /** The tick whose span holds time {@code t}, or -1 if it is outside the history. */
    public long tickAt(double t) {
        if (nextTick <= firstTick || t > endTime() || t <= tickStart(firstTick)) {
            return -1;
        }
        long lo = firstTick, hi = nextTick - 1;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (tickEnd(mid) < t) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    // ---- raw -------------------------------------------------------------------------

    public long rawFirst(int c) {
        return rFirst[c];
    }

    public long rawNext(int c) {
        return rNext[c];
    }

    public double rawTime(int c, long i) {
        return rt[c][rslot(i)];
    }

    public float rawValue(int c, long i) {
        return rv[c][rslot(i)];
    }

    /** Time of the oldest raw sample held, or +inf if none. */
    public double rawStart(int c) {
        return rNext[c] > rFirst[c] ? rt[c][rslot(rFirst[c])] : Double.POSITIVE_INFINITY;
    }

    /** Index of the first raw sample with time > t (rawNext if none). */
    public long rawAfter(int c, double t) {
        long lo = rFirst[c], hi = rNext[c];
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (rt[c][rslot(mid)] <= t) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** Whether time {@code t} lies within the raw record of channel {@code c}. */
    public boolean rawCovers(int c, double t) {
        return t >= rawStart(c) && rNext[c] > rFirst[c];
    }

    /** The raw waveform at time {@code t}, linearly interpolated; NaN outside the record or in a gap. */
    public double rawAt(int c, double t) {
        if (!rawCovers(c, t)) {
            return Double.NaN;
        }
        long i = rawAfter(c, t);
        if (i >= rNext[c]) {
            // after the newest sample: hold it for a moment (the solve for this tick is still to come)
            double tl = rawTime(c, i - 1);
            return t - tl <= DT * 1.5 ? rawValue(c, i - 1) : Double.NaN;
        }
        if (i == rFirst[c]) {
            return Double.NaN;
        }
        double t0 = rawTime(c, i - 1), t1 = rawTime(c, i);
        if (t1 - t0 > GAP) {
            return Double.NaN;
        }
        double v0 = rawValue(c, i - 1), v1 = rawValue(c, i);
        return v0 + (v1 - v0) * (t - t0) / (t1 - t0);
    }
}
