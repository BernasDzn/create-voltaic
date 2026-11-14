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
 * Everything the oscilloscope samples, kept tick by tick for {@link #CAPACITY} ticks.
 *
 * <p>One sample per channel per game tick. A DC sample is just its value. An AC sample
 * is the solver's phasor (RMS, at the network's reference phase), the network frequency
 * and the phase {@code theta} the reference had at the start of the tick, so the true
 * waveform inside the tick can be rebuilt: {@code v(t) = sqrt2 * Re(P * e^(j(theta + 2 pi f t)))}.
 * Both sides use this class: the server fills it from the grid, a client fills it from
 * the packets it receives while the scope screen is open.
 */
public final class ScopeHistory {
    /** Five minutes of game ticks: the slowest timebase shows exactly this much. */
    public static final int CAPACITY = 6000;
    public static final int CHANNELS = 4;
    /** Seconds per sample (one game tick). */
    public static final double DT = 0.05;
    static final double SQRT2 = Math.sqrt(2);

    /** Per channel, per slot: value or phasor real part (NaN = no reading), imaginary part, frequency (negative = DC), theta. */
    private final float[][] re = new float[CHANNELS][CAPACITY];
    private final float[][] im = new float[CHANNELS][CAPACITY];
    private final float[][] freq = new float[CHANNELS][CAPACITY];
    private final float[][] theta = new float[CHANNELS][CAPACITY];
    /** Index of the next sample to be written; sample k covers time [k*DT, (k+1)*DT). */
    private long next;
    /** Oldest index still held. */
    private long first;

    public ScopeHistory() {
        clear(0);
    }

    /** Forgets everything; the next sample written will be {@code index}. */
    public void clear(long index) {
        next = index;
        first = index;
        for (int c = 0; c < CHANNELS; c++) {
            java.util.Arrays.fill(re[c], Float.NaN);
        }
    }

    public long next() {
        return next;
    }

    public long first() {
        return first;
    }

    /** Time at the end of the newest sample, in seconds. */
    public double endTime() {
        return next * DT;
    }

    /**
     * Writes sample {@code index} of {@code channel}. Samples arrive in order; a jump
     * forward leaves the skipped ticks empty, and an index older than the newest is
     * written in place if it is still held.
     */
    public void put(long index, int channel, float vRe, float vIm, float f, float th) {
        if (!ensure(index)) {
            return;
        }
        int s = slot(index);
        re[channel][s] = vRe;
        im[channel][s] = vIm;
        freq[channel][s] = f;
        theta[channel][s] = th;
    }

    /** Makes room for sample {@code index} (empty until written); false if it is too old to keep. */
    public boolean ensure(long index) {
        if (index >= next) {
            if (index - next >= CAPACITY) {
                clear(index);
            }
            for (long k = next; k <= index; k++) {
                int s = slot(k);
                for (int c = 0; c < CHANNELS; c++) {
                    re[c][s] = Float.NaN;
                }
            }
            next = index + 1;
            first = Math.max(first, next - CAPACITY);
            return true;
        }
        return index >= first;
    }

    private static int slot(long index) {
        return (int) Math.floorMod(index, (long) CAPACITY);
    }

    public boolean has(long index) {
        return index >= first && index < next;
    }

    public float re(int c, long k) {
        return has(k) ? re[c][slot(k)] : Float.NaN;
    }

    public float im(int c, long k) {
        return im[c][slot(k)];
    }

    public float freq(int c, long k) {
        return freq[c][slot(k)];
    }

    public float theta(int c, long k) {
        return theta[c][slot(k)];
    }

    /** Whether sample {@code k} of channel {@code c} came from an AC network. */
    public boolean isAc(int c, long k) {
        return has(k) && freq[c][slot(k)] >= 0;
    }

    /** The newest index at or before {@code k} where channel {@code c} has a reading, or -1. */
    public long lastValid(int c, long k) {
        for (long i = Math.min(k, next - 1); i >= first && i > k - 200; i--) {
            if (!Float.isNaN(re[c][slot(i)])) {
                return i;
            }
        }
        return -1;
    }

    /**
     * What the channel reads at time {@code t} (seconds): the instantaneous value in
     * {@code wave} mode, else the DC value or the AC RMS magnitude. NaN if unknown.
     */
    public double value(int c, double t, boolean wave) {
        long k = (long) Math.floor(t / DT);
        float r = re(c, k);
        if (Float.isNaN(r)) {
            return Double.NaN;
        }
        int s = slot(k);
        float f = freq[c][s];
        if (f < 0) {
            return r;
        }
        if (!wave) {
            return Math.hypot(r, im[c][s]);
        }
        double th = theta[c][s] + 2 * Math.PI * f * (t - k * DT);
        return SQRT2 * (r * Math.cos(th) - im[c][s] * Math.sin(th));
    }

    /** Peak value of channel {@code c} in sample {@code k}: |v| for DC, sqrt2*RMS for AC (NaN if unknown). */
    public double peak(int c, long k) {
        float r = re(c, k);
        if (Float.isNaN(r)) {
            return Double.NaN;
        }
        int s = slot(k);
        return freq[c][s] < 0 ? Math.abs(r) : SQRT2 * Math.hypot(r, im[c][s]);
    }
}
