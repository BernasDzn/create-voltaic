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
package io.github.bernasdzn.voltaic.solver.surge;

import java.util.function.DoubleSupplier;

/**
 * The current of a lightning stroke: Heidler's function, the one the lightning standards
 * (IEC 62305-1) use, with a front that starts flat, climbs steeply and falls away
 * exponentially.
 *
 * <p>The figures of a natural stroke are drawn from the distributions CIGRE measured on
 * towers and masts: nine in ten are negative, with a median of 30 kA and a tail of 75 µs, and
 * one in ten is positive, which is about as strong at the median but far more often enormous,
 * and lasts three times as long.
 *
 * @param peak   crest of the current, amps
 * @param front  front time, seconds (the steep part of the climb)
 * @param tail   time to fall back to half, seconds
 * @param strokes how many times the flash strikes down the same channel
 */
public record Stroke(double peak, double front, double tail, int strokes) {
    /** Steepness exponent of the front, as in the standard. */
    private static final int N = 10;
    public static final double WEAKEST = 5e3, STRONGEST = 200e3;
    /** What the flash's later strokes add to the heat of its first: each has about a sixth of its energy. */
    private static final double LATER_STROKE = 1 / 6.0;

    public Stroke {
        if (!(peak > 0) || !(front > 0) || !(tail > 2 * front) || strokes < 1) {
            throw new IllegalArgumentException("bad stroke " + peak + " A, " + front + "/" + tail + " s");
        }
    }

    /** The textbook negative stroke: 30 kA at the median. */
    public static final Stroke TYPICAL = new Stroke(30e3, 5e-6, 75e-6, 3);

    /** A stroke as nature deals them. {@code uniform}: a source of numbers in [0, 1). */
    public static Stroke natural(DoubleSupplier uniform) {
        boolean positive = uniform.getAsDouble() < 0.1;
        double z = normal(uniform), later = uniform.getAsDouble();
        double decades = positive ? 0.45 : 0.26;
        double amps = (positive ? 35e3 : 30e3) * Math.pow(10, decades * z);
        amps = Math.max(WEAKEST, Math.min(STRONGEST, amps));
        return positive ? new Stroke(amps, 15e-6, 230e-6, 1) : new Stroke(amps, 5e-6, 75e-6, 1 + (int) (later * 5));
    }

    private static double normal(DoubleSupplier uniform) {
        double u = 1 - uniform.getAsDouble(), v = uniform.getAsDouble();
        return Math.sqrt(-2 * Math.log(u)) * Math.cos(2 * Math.PI * v);
    }

    double tau1() {
        return 1.82 * front;
    }

    private double tau2() {
        return tail / Math.log(2);
    }

    /** The current {@code t} seconds in, as a fraction of the peak. */
    public double shape(double t) {
        if (t <= 0) {
            return 0;
        }
        double a = tau1(), b = tau2();
        double k = Math.pow(t / a, N);
        double eta = Math.exp(-(a / b) * Math.pow(N * b / a, 1.0 / N));
        return k / (1 + k) * Math.exp(-t / b) / eta;
    }

    public double current(double t) {
        return peak * shape(t);
    }

    /** Heat the whole flash leaves in each ohm it passes through, joules per ohm (its action integral). */
    public double specificEnergy() {
        return peak * peak * 0.5 * tau2() * repeats();
    }

    /** By how much the flash's later strokes multiply the heat of its first. */
    public double repeats() {
        return 1 + LATER_STROKE * (strokes - 1);
    }

    /**
     * The potential a stroke {@code distance} metres away lifts an open wire {@code height}
     * metres above ground to, volts at the crest: Rusck's formula for the field of a return
     * stroke climbing at 0.4 of the speed of light.
     */
    public double inducedVolts(double height, double distance) {
        double beta = 0.4;
        double k = 30 * (1 + beta / Math.sqrt(2) / Math.sqrt(1 - beta * beta / 2));
        return k * peak * Math.max(0, height) / Math.max(NEAREST, distance);
    }

    /** Nearer than this the field of a stroke no longer follows its distance, m. */
    private static final double NEAREST = 5;
}
