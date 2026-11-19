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
package io.github.bernasdzn.voltaic.solver.board;

/**
 * A waveform resampled at a fixed rate for playing: whatever steps the circuit takes,
 * the value at each sample instant is interpolated between the step ends around it.
 * Samples are scaled by a full-scale value and clipped to [-1, 1], or for phones limited
 * softly, as an ear does: a loud station saturates without a hard clip's rasp.
 */
public final class Audio {
    /** Samples a second. */
    public static final int RATE = 8000;
    private static final double PERIOD = 1.0 / RATE;
    /** At most this many samples wait (half a second); older ones are dropped. */
    private static final int CAPACITY = RATE / 2;

    private final double fullScale;
    private final float[] buffer = new float[CAPACITY];
    private int count;
    private double time;
    private double nextSample;
    private double lastValue;
    private boolean started;

    /** Whether past full scale it limits softly (phones on an ear) rather than clipping (a loudspeaker). */
    private final boolean soft;

    public Audio(double fullScale) {
        this(fullScale, false);
    }

    public Audio(double fullScale, boolean soft) {
        this.fullScale = fullScale;
        this.soft = soft;
    }

    /** A step of {@code dt} ending at value {@code v}. */
    public void sample(double dt, double v) {
        double t0 = time;
        time += dt;
        if (!started) {
            started = true;
            lastValue = v;
            nextSample = time;
        }
        while (nextSample <= time) {
            double f = dt > 0 ? (nextSample - t0) / dt : 1;
            double x = lastValue + (v - lastValue) * Math.max(0, Math.min(1, f));
            if (count < CAPACITY) {
                buffer[count++] = (float) (soft ? Math.tanh(x / fullScale) : Math.max(-1, Math.min(1, x / fullScale)));
            }
            nextSample += PERIOD;
        }
        lastValue = v;
    }

    /** The samples since the last call, oldest first. */
    public float[] take() {
        float[] out = java.util.Arrays.copyOf(buffer, count);
        count = 0;
        return out;
    }
}
