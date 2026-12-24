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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A carbon microphone: a capsule of carbon granules behind a diaphragm. Sound pressure
 * squeezes the granules, which lowers the contact resistance between them, so the
 * capsule is a resistor the sound modulates:
 *
 * <pre>
 *   R = R0 (1 - 0.3 tanh(p / 2 Pa))
 * </pre>
 *
 * (the tanh is the granules packing: a loud sound squashes the swing, as carbon does).
 * Fed through a series resistor from a supply, the voltage across it carries the sound.
 *
 * <p>Sound arrives as bursts (a clap, a note struck): a burst of amplitude {@code A} and
 * frequency {@code f} heard at {@code t0} is, at the diaphragm,
 *
 * <pre>
 *   p(t) = A env(t - t0) (sin(2 pi f (t - t0)) + 0.5 sin(2 pi 2.37 f (t - t0) + 1.1))
 *   env(s) = (1 - e^(-s/5 ms)) e^(-s/350 ms)
 * </pre>
 *
 * (a fundamental and an inharmonic overtone, struck fast and ringing down). While a burst
 * is live the element limits the solver's step to a 24th of the highest period so the
 * waveform is followed; when the room is silent it asks for nothing, so the board coasts.
 *
 * <p>A voice arrives as it is spoken instead, as pressure samples at {@link #RATE} (see
 * {@link #hear(float[], double)}), and while it sounds each step ends on a sample.
 */
public class CarbonMicrophone extends Element {
    /** Fractional resistance swing at full squeeze. */
    public static final double DEPTH = 0.3;
    /** Pressure at which the granules start to pack, Pa. */
    public static final double PACKING = 2;
    public static final double MIN_HZ = 50;
    public static final double MAX_HZ = 8000;
    /** Bursts kept alive at once; the oldest is dropped for a new one past this. */
    public static final int MAX_BURSTS = 8;
    /** A burst quieter than this is gone, Pa. */
    public static final double INAUDIBLE = 1e-4;
    private static final double RISE = 0.005;
    private static final double RING_DOWN = 0.35;
    private static final double OVERTONE = 2.37;
    private static final double OPEN = 1e9;
    /** Samples a second of a sound that arrives as it is made. */
    public static final int RATE = 8000;
    private static final double PERIOD = 1.0 / RATE;
    /** A board too slow for the voice it hears lags at most this far behind, then skips to {@link #CAUGHT_UP}, s. */
    private static final double MOST_BEHIND = 0.3;
    private static final double CAUGHT_UP = 0.1;
    /** Samples over which a skip is blended, so that it doesn't click. */
    private static final int BLEND = 32;

    private final double r0;
    private final List<double[]> bursts = new ArrayList<>(); // amplitude, frequency, start
    /** The sound that arrives as it is made, pascals: sample k is at {@code voiceStart + k / RATE}. */
    private float[] voice = new float[0];
    private int voiceCount;
    private double voiceStart;
    private double pressure;
    private double resistance;
    private boolean open;

    public CarbonMicrophone(int a, int b, double restOhms) {
        super(a, b);
        if (!(restOhms > 0)) {
            throw new IllegalArgumentException("bad microphone");
        }
        this.r0 = restOhms;
        this.resistance = restOhms;
    }

    /** Starts a burst of sound at the diaphragm, at circuit time {@code startTime}. Only between advances. */
    public void hear(double pressureAmplitudePa, double frequencyHz, double startTime) {
        if (!(pressureAmplitudePa > 0) || Double.isNaN(frequencyHz)) {
            return;
        }
        double f = Math.max(MIN_HZ, Math.min(MAX_HZ, frequencyHz));
        bursts.add(new double[] {pressureAmplitudePa, f, startTime});
        while (bursts.size() > MAX_BURSTS) {
            bursts.remove(0);
        }
    }

    /**
     * The next stretch of a sound that arrives as it is made: pressures in pascals at {@link #RATE}, from
     * where the last stretch ended, or from {@code now} (circuit time) if that is over. Only between advances.
     */
    public void hear(float[] pascals, double now) {
        double end = voiceStart + voiceCount * PERIOD;
        if (voiceCount == 0 || end < now - PERIOD) {
            // on a whole period, where a loudspeaker on the same board takes its samples too; and from the
            // end of the first step on, so that the last step of a tick finds its sample there and not a tick late
            voiceStart = (Math.ceil(now * RATE - 1e-3) + 1) * PERIOD;
            voiceCount = 0;
        } else {
            forget(now);
        }
        int n = voiceCount + pascals.length;
        if (n > voice.length) {
            voice = Arrays.copyOf(voice, Math.max(n, 2 * voice.length));
        }
        System.arraycopy(pascals, 0, voice, voiceCount, pascals.length);
        voiceCount = n;
        double behind = voiceStart + voiceCount * PERIOD - now;
        if (behind > MOST_BEHIND) {
            int skip = Math.min(voiceCount - 1, (int) ((behind - CAUGHT_UP) * RATE));
            int blend = Math.min(BLEND, Math.min(skip, voiceCount - skip));
            for (int k = 0; k < blend; k++) {
                float w = (k + 1f) / (blend + 1);
                voice[skip + k] = voice[k] * (1 - w) + voice[skip + k] * w;
            }
            voiceCount -= skip;
            System.arraycopy(voice, skip, voice, 0, voiceCount);
        }
    }

    /** Drops the samples that lie a whole period or more before {@code time}. */
    private void forget(double time) {
        int past = Math.min(voiceCount, (int) Math.floor((time - voiceStart) * RATE + 1e-6));
        if (past > 0) {
            voiceCount -= past;
            System.arraycopy(voice, past, voice, 0, voiceCount);
            voiceStart += past * PERIOD;
        }
    }

    private double voiceAt(double time) {
        double u = (time - voiceStart) * RATE;
        if (voiceCount == 0 || u < 0 || u > voiceCount) {
            return 0;
        }
        int k = Math.min((int) u, voiceCount - 1);
        double next = k + 1 < voiceCount ? voice[k + 1] : voice[k];
        return voice[k] + (next - voice[k]) * (u - k);
    }

    /** Whether any sound is still ringing. */
    public boolean hearing() {
        return !bursts.isEmpty() || voiceCount > 0;
    }

    /** Sound pressure at the diaphragm at {@code time}, pascals. */
    public double pressureAt(double time) {
        double p = voiceAt(time);
        for (double[] b : bursts) {
            double s = time - b[2];
            if (s < 0) {
                continue;
            }
            double env = (1 - Math.exp(-s / RISE)) * Math.exp(-s / RING_DOWN);
            double w = 2 * Math.PI * b[1] * s;
            p += b[0] * env * (Math.sin(w) + 0.5 * Math.sin(OVERTONE * w + 1.1));
        }
        return p;
    }

    /** Pressure at the last step solved, Pa. */
    public double pressure() {
        return pressure;
    }

    /** Present resistance. */
    public double resistance() {
        return open ? OPEN : resistance;
    }

    public boolean isOpen() {
        return open;
    }

    /** Burns the carbon open for good. */
    public void breakOpen() {
        open = true;
        requestRestamp();
    }

    @Override
    public boolean isNonLinear() {
        return true; // its resistance follows the sound
    }

    @Override
    protected boolean fixedInStep() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        pressure = pressureAt(stepTime());
        resistance = r0 * (1 - DEPTH * Math.tanh(pressure / PACKING));
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampResistor(node(0), node(1), resistance());
    }

    @Override
    protected void stepFinished(double dt) {
        double t = stepTime();
        bursts.removeIf(b -> b[0] * Math.exp(-(t - b[2]) / RING_DOWN) < INAUDIBLE);
        if (voiceCount > 0 && t >= voiceStart + voiceCount * PERIOD - 1e-9) {
            voiceCount = 0;
        }
    }

    @Override
    protected double maxStep() {
        double top = 0;
        for (double[] b : bursts) {
            top = Math.max(top, b[1]);
        }
        return Math.min(top > 0 ? 1 / (10 * top) : Double.POSITIVE_INFINITY, voiceCount > 0 ? PERIOD : Double.POSITIVE_INFINITY);
    }

    @Override
    protected double maxStepUntil(double time) {
        return voiceCount > 0 ? (Math.floor(time * RATE + 1e-6) + 1) * PERIOD : Double.POSITIVE_INFINITY;
    }

    @Override
    public double current() {
        return voltageDiff() / resistance();
    }
}
