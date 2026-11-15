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

/**
 * What a signal source puts out over time: a shape repeated at a frequency, scaled by an
 * amplitude (peak) around an offset, optionally modulated. A plain value object: sources
 * copy it, so a changed waveform takes effect when it is handed to them again.
 *
 * <ul>
 *   <li>{@link Shape#DC}: the offset alone.</li>
 *   <li>{@link Shape#SINE}: offset + A sin(2&pi;ft + &phi;).</li>
 *   <li>{@link Shape#SQUARE}: offset &plusmn; A, high for {@code duty} of each period.</li>
 *   <li>{@link Shape#PULSE}: offset to offset + A, high for {@code duty} of each period.</li>
 *   <li>{@link Shape#TRIANGLE}: ramps from offset &minus; A up to offset + A over {@code duty} of the
 *       period and back down over the rest (0.5 is symmetric).</li>
 *   <li>{@link Shape#SAWTOOTH}: a ramp up over the whole period, then a jump back.</li>
 * </ul>
 *
 * <p>Jumps are not instant: every edge takes {@link #edgeSeconds()} (0.2 % of a period,
 * between 1 &micro;s and 1 ms), like a real generator's slew, and its corners are
 * breakpoints, so the solver lands on them instead of stepping over an edge.
 *
 * <p>Modulation: {@link Modulation#AM} scales the amplitude by
 * 1 + m&nbsp;sin(2&pi;f<sub>m</sub>t); {@link Modulation#FM} swings the frequency by
 * &plusmn;{@code deviation} at f<sub>m</sub> (the phase is the integral of the frequency, so
 * the wave stays continuous).
 */
public final class Waveform {
    public enum Shape {
        DC, SINE, SQUARE, TRIANGLE, SAWTOOTH, PULSE
    }

    public enum Modulation {
        NONE, AM, FM
    }

    /** Samples per period the solver takes at least (and per modulation period). */
    public static final int SAMPLES_PER_PERIOD = 48;

    public Shape shape = Shape.SINE;
    /** Hertz. */
    public double frequency = 50;
    /** Peak value (volts or amps) above and below the offset. */
    public double amplitude = 1;
    public double offset;
    /** Fraction of the period a square or pulse is high, or a triangle rises: 0..1. */
    public double duty = 0.5;
    /** Radians. */
    public double phase;
    public Modulation modulation = Modulation.NONE;
    public double modFrequency = 1;
    /** AM depth, 0..1. */
    public double modDepth = 0.5;
    /** FM peak deviation, hertz. */
    public double deviation = 10;

    public Waveform() {}

    public static Waveform dc(double value) {
        Waveform w = new Waveform();
        w.shape = Shape.DC;
        w.offset = value;
        w.amplitude = 0;
        return w;
    }

    /** A sine of RMS value {@code rms}. */
    public static Waveform sineRms(double rms, double frequency, double phase) {
        Waveform w = new Waveform();
        w.shape = Shape.SINE;
        w.amplitude = Math.sqrt(2) * rms;
        w.frequency = frequency;
        w.phase = phase;
        return w;
    }

    public Waveform copy() {
        Waveform w = new Waveform();
        w.shape = shape;
        w.frequency = frequency;
        w.amplitude = amplitude;
        w.offset = offset;
        w.duty = duty;
        w.phase = phase;
        w.modulation = modulation;
        w.modFrequency = modFrequency;
        w.modDepth = modDepth;
        w.deviation = deviation;
        return w;
    }

    /** Whether it alternates (anything but plain DC with a usable frequency). */
    public boolean isAlternating() {
        return shape != Shape.DC && frequency > 0 && amplitude != 0;
    }

    private boolean periodic() {
        return shape != Shape.DC && frequency > 0;
    }

    /** Rise and fall time of an edge, seconds. */
    public double edgeSeconds() {
        if (!periodic()) {
            return 0;
        }
        return Math.max(1e-6, Math.min(1e-3, 0.002 / frequency));
    }

    /** Edge time as a fraction of the period, at most a tenth. */
    private double edge() {
        return Math.min(0.1, edgeSeconds() * frequency);
    }

    /** Duty kept far enough from 0 and 1 that both edges fit. */
    private double clampedDuty() {
        double e = edge();
        double lo = shape == Shape.TRIANGLE ? e : 2 * e;
        return Math.max(lo, Math.min(1 - lo, duty));
    }

    /** Cycles completed by time {@code t}, plus the phase: the position in the wave. */
    private double cycles(double t) {
        double c = frequency * t + phase / (2 * Math.PI);
        if (modulation == Modulation.FM && modFrequency > 0) {
            // cycles = integral of f + dev sin(2 pi fm t) dt
            c += deviation * (1 - Math.cos(2 * Math.PI * modFrequency * t)) / (2 * Math.PI * modFrequency);
        }
        return c;
    }

    /** The shape, -1..1 (pulse 0..1), at position {@code p} in its period (0..1). */
    double unit(double p) {
        double e = edge();
        double d = clampedDuty();
        return switch (shape) {
            case DC -> 0;
            case SINE -> Math.sin(2 * Math.PI * p);
            case SQUARE -> 2 * gate(p, e, d) - 1;
            case PULSE -> gate(p, e, d);
            case TRIANGLE -> p < d ? -1 + 2 * p / d : 1 - 2 * (p - d) / (1 - d);
            case SAWTOOTH -> p < 1 - e ? -1 + 2 * p / (1 - e) : 1 - 2 * (p - (1 - e)) / e;
        };
    }

    /** 0..1: a rise over [0, e), high until d, a fall over [d, d + e), then low. */
    private static double gate(double p, double e, double d) {
        if (p < e) {
            return p / e;
        }
        if (p < d) {
            return 1;
        }
        if (p < d + e) {
            return 1 - (p - d) / e;
        }
        return 0;
    }

    /** The value at time {@code t}, seconds. */
    public double value(double t) {
        if (!periodic()) {
            return offset;
        }
        double c = cycles(t);
        double p = c - Math.floor(c);
        double a = amplitude;
        if (modulation == Modulation.AM && modFrequency > 0) {
            a *= 1 + modDepth * Math.sin(2 * Math.PI * modFrequency * t);
        }
        return offset + a * unit(p);
    }

    /** Positions in the period (0..1) where the shape has a corner. */
    private double[] corners() {
        double e = edge();
        double d = clampedDuty();
        return switch (shape) {
            case SQUARE, PULSE -> new double[] {0, e, d, d + e};
            case TRIANGLE -> new double[] {0, d};
            case SAWTOOTH -> new double[] {0, 1 - e};
            default -> new double[0];
        };
    }

    /** The first corner of the wave after {@code t}, or +&infin;. */
    public double nextBreakpoint(double t) {
        if (!periodic() || amplitude == 0 || modulation == Modulation.FM) {
            return Double.POSITIVE_INFINITY; // FM bends time: corners of an FM'd square aren't tracked
        }
        double[] corners = corners();
        if (corners.length == 0) {
            return Double.POSITIVE_INFINITY;
        }
        double shift = phase / (2 * Math.PI);
        double k = Math.floor(frequency * t + shift);
        for (int extra = 0; extra < 3; extra++) {
            for (double c : corners) {
                double tc = (k + extra + c - shift) / frequency;
                if (tc > t) {
                    return tc;
                }
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    /** The longest step that still follows the wave: {@value #SAMPLES_PER_PERIOD} samples a period. */
    public double maxStep() {
        if (!periodic() || amplitude == 0) {
            return Double.POSITIVE_INFINITY;
        }
        double fastest = frequency;
        if (modulation == Modulation.FM) {
            fastest += Math.abs(deviation);
        }
        double h = 1 / (fastest * SAMPLES_PER_PERIOD);
        if (modulation != Modulation.NONE && modFrequency > 0) {
            h = Math.min(h, 1 / (modFrequency * SAMPLES_PER_PERIOD));
        }
        return h;
    }

    /** RMS of the waveform over a period (unmodulated), for labels and checks. */
    public double rms() {
        if (!periodic()) {
            return Math.abs(offset);
        }
        int n = 4096;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double v = offset + amplitude * unit((i + 0.5) / n);
            sum += v * v;
        }
        return Math.sqrt(sum / n);
    }
}
