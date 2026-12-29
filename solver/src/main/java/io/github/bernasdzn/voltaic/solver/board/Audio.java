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
 * as an ear does: past {@link #EAR_LEVEL} of full scale the ear turns a loud sound down
 * within ten milliseconds or so and lets it back up over a few tenths of a second (the
 * acoustic reflex), so a station close by whistles at full volume, clean, instead of saturating into
 * a roar; a click past that is rounded off softly.
 */
public final class Audio {
    /** Samples a second. */
    public static final int RATE = 8000;
    static final double PERIOD = 1.0 / RATE;
    /** At most this many samples wait (half a second); older ones are dropped. */
    private static final int CAPACITY = RATE / 2;

    private final double fullScale;
    private final float[] buffer = new float[CAPACITY];
    private int count;
    private double time;
    private double nextSample;
    private double lastValue;
    private boolean started;

    /** Whether it limits as an ear does (phones on an ear) rather than clipping (a loudspeaker). */
    private final boolean soft;
    /** Share of full scale past which the ear turns a sound down. */
    static final double EAR_LEVEL = 0.6;
    /** Full scales of loudness the ear turns down over (louder still saturates softly). */
    static final double EAR_SPAN = 4;
    private static final double EAR_ATTACK = 1 - Math.exp(-PERIOD / 0.01);
    private static final double EAR_RELEASE = Math.exp(-PERIOD / 0.15);
    /** The ear's measure of how loud it is now, in full scales of peak (a click barely moves it). */
    private double loudness;

    public Audio(double fullScale) {
        this(fullScale, false);
    }

    public Audio(double fullScale, boolean soft) {
        this.fullScale = fullScale;
        this.soft = soft;
    }

    /** The first time after {@code time} that a sample is taken: they are taken at whole periods of the circuit's time. */
    static double sampleAfter(double time) {
        return (Math.floor(time / PERIOD + 1e-6) + 1) * PERIOD;
    }

    /** A step of {@code dt} ending at value {@code v}. */
    public void sample(double dt, double v) {
        double t0 = time;
        time += dt;
        if (!started) {
            started = true;
            lastValue = v;
            nextSample = sampleAfter(t0);
        }
        while (nextSample <= time + 1e-6 * PERIOD) {
            double f = dt > 0 ? (nextSample - t0) / dt : 1;
            double x = lastValue + (v - lastValue) * Math.max(0, Math.min(1, f));
            if (count < CAPACITY) {
                buffer[count++] = (float) (soft ? ear(x / fullScale) : Math.max(-1, Math.min(1, x / fullScale)));
            }
            nextSample += PERIOD;
        }
        lastValue = v;
    }

    /** What an ear makes of the next sample {@code y}, 1 for full scale. */
    public float limit(double y) {
        return (float) ear(y);
    }

    private double ear(double y) {
        // a sine's peak from its mean; a crack far past full scale (a key closing, a valve
        // striking) counts as no more than EAR_SPAN loud, so it doesn't deafen for seconds
        double m = EAR_SPAN * Math.tanh(Math.abs(y) / EAR_SPAN) * (Math.PI / 2);
        loudness = m > loudness ? loudness + (m - loudness) * EAR_ATTACK : loudness * EAR_RELEASE;
        double gain = loudness > EAR_LEVEL ? EAR_LEVEL / loudness : 1;
        return Math.tanh(y * gain);
    }

    /** The samples since the last call, oldest first. */
    public float[] take() {
        float[] out = java.util.Arrays.copyOf(buffer, count);
        count = 0;
        return out;
    }
}
