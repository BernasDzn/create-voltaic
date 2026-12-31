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
package io.github.bernasdzn.voltaic.solver.tesla;

/**
 * The path that a coil's sparks have burnt into the air. The first spark goes through cold air, and it takes half a
 * million volts to push it a metre. It leaves the air hot, and before that cools the next one comes, finds the way half
 * open and gets further. That is why sparks at a hundred a second are several times as long as a single one, and why
 * they grow for a moment after the coil starts.
 */
public final class Channel {
    /** What it takes to push a spark on through cold air, V/m, and through a path as hot as it gets. */
    public static final double COLD = 500e3, HOT = 25e3;
    /** Joules in a metre of path that halve what the next spark needs: a millimetre or so of air at 4000 K. */
    static final double WARM_JOULES = 2;
    /** Seconds in which the path loses most of its heat: that of a hot thread some millimetres thick. */
    static final double COOLS_SECONDS = 7e-3;
    /** Farads of a metre of spark against the ground: a wire some centimetres thick with its corona. */
    static final double FARADS_PER_METRE = 14e-12;
    /** Of the way it still has to go, what a train of waves gains. */
    private static final double GAINS = 0.4;
    /** Joules in a metre below which the next spark doesn't find the old path any more. */
    private static final double LOST = 0.2;

    private double length;
    private double joules;

    /** Metres of the last spark. */
    public double length() {
        return length;
    }

    /** Heat in it, joules. */
    public double joules() {
        return joules;
    }

    public void restore(double length, double joules) {
        this.length = Math.max(0, length);
        this.joules = Math.max(0, joules);
    }

    /** Volts for each metre that a spark along it needs now. */
    public double gradient() {
        return gradient(0);
    }

    /** The same once {@code more} joules have gone into it. */
    double gradient(double more) {
        return Math.max(HOT, COLD / (1 + (joules + more) / Math.max(0.2, length) / WARM_JOULES));
    }

    /** {@code seconds} without a spark. */
    public void rest(double seconds) {
        joules *= Math.exp(-seconds / COOLS_SECONDS);
        if (joules < LOST * length) {
            length = joules = 0;
        }
    }

    double farads() {
        return Math.max(0.2, length) * FARADS_PER_METRE;
    }

    /** A train of waves that got up to {@code volts} and left {@code heat} joules in it; no longer than {@code most} metres. */
    void burnt(double volts, double heat, double most) {
        double old = length;
        joules += heat;
        // as far as the volts go in a path that the same heat is spread along: l COLD / (1 + J / (l WARM)) = V
        double cold = volts / COLD, warm = joules / WARM_JOULES;
        double to = Math.min(most, Math.min(volts / HOT, (cold + Math.sqrt(cold * cold + 4 * cold * warm)) / 2));
        length = to > old ? old + GAINS * (to - old) : to;
        if (length < old) {
            joules *= length / old; // the end goes cold
        }
    }

    void quiet() {
        length = 0;
    }
}
