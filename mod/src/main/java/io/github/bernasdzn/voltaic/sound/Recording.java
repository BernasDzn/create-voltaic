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
package io.github.bernasdzn.voltaic.sound;

import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import java.util.ArrayList;
import java.util.List;

/** The samples of a sound file, one channel, which may still be coming in; and what they sound like at another speed. */
public final class Recording {
    private static final int PART = 1 << 14;
    /** The filter reaches this many of its zero crossings to each side. */
    private static final int REACH = 8;
    private static final int STEPS = 256;
    /** A windowed sinc, by the {@link #STEPS}th of a zero crossing: passes up to 3.6 kHz of the 4 there is room for. */
    private static final float[] SINC = new float[REACH * STEPS + 2];
    private static final double PASS = 0.92;

    static {
        for (int i = 0; i <= REACH * STEPS; i++) {
            double x = (double) i / STEPS, w = Math.PI * x / REACH;
            double window = 0.42 + 0.5 * Math.cos(w) + 0.08 * Math.cos(2 * w);
            SINC[i] = (float) (window * (x == 0 ? 1 : Math.sin(Math.PI * x) / (Math.PI * x)));
        }
    }

    private final List<short[]> parts = new ArrayList<>();
    private int written;
    /** Mean of the last few samples, as many as one of a microphone's takes, and the furthest it went from 0. */
    private float smooth, highest;
    /** Samples there are to read, and whether that is all: set after what they speak of. */
    private volatile int count;
    private volatile short[][] shown = new short[0][];
    private volatile boolean whole;
    private volatile int rate;
    private volatile float peak;

    /** Samples a second. Before the first {@link #add}. */
    public void setRate(int rate) {
        this.rate = rate;
    }

    /** One more sample, -1 to 1. Only from the one thread that reads the file. */
    public void add(float sample) {
        if (written % PART == 0) {
            show();
            parts.add(new short[PART]);
        }
        smooth += (sample - smooth) * Math.min(1, 2f * CarbonMicrophone.RATE / rate);
        highest = Math.max(highest, Math.abs(smooth));
        parts.get(parts.size() - 1)[written++ % PART] = (short) (Math.max(-1, Math.min(1, sample)) * 32767);
    }

    private void show() {
        shown = parts.toArray(new short[0][]);
        peak = highest;
        count = written;
    }

    /** That was all of it. */
    public void finish() {
        show();
        whole = true;
    }

    public boolean isWhole() {
        return whole;
    }

    /** How far from 0 it goes so far, of 1, without what is too high for a microphone, such as most of a step on grass. */
    public float peak() {
        return peak;
    }

    public int length() {
        return count;
    }

    /** Whether there is something to play from {@code second} on, or never will be more. */
    public boolean ready(double second) {
        return whole || rate > 0 && count > (second + 0.25) * rate;
    }

    /** How long it is; infinite as long as that isn't known. */
    public double seconds() {
        return !whole ? Double.POSITIVE_INFINITY : rate > 0 ? (double) count / rate : 0;
    }

    /**
     * Plays into {@code out}, at {@link CarbonMicrophone#RATE}, what comes from {@code second} on at
     * {@code speed} times its own.
     */
    public void play(double second, double speed, boolean looping, float[] out) {
        int n = count;
        short[][] parts = shown;
        if (n == 0) {
            java.util.Arrays.fill(out, 0);
            return;
        }
        double step = rate * speed / CarbonMicrophone.RATE;
        double wide = Math.max(step, 1) / PASS;
        double reach = REACH * wide;
        float scale = (float) (1 / wide / 32767);
        for (int i = 0; i < out.length; i++) {
            double at = second * rate + i * step;
            float sum = 0;
            for (long k = (long) Math.ceil(at - reach), last = (long) Math.floor(at + reach); k <= last; k++) {
                long j = looping && whole ? Math.floorMod(k, (long) n) : k;
                if (j >= 0 && j < n) {
                    sum += SINC[(int) (Math.abs(k - at) / wide * STEPS + 0.5)] * parts[(int) (j / PART)][(int) (j % PART)];
                }
            }
            out[i] = sum * scale;
        }
    }
}
