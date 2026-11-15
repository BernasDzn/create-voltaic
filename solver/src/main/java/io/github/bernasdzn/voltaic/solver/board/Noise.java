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

/** Smooth, repeatable random signals for noise sources (no breakpoints, no state). */
public final class Noise {
    private Noise() {}

    /** A uniform random number in [-1, 1) for integer {@code k} of stream {@code seed}. */
    public static double hash(long seed, long k) {
        long z = seed * 0x9E3779B97F4A7C15L + k * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return ((z >>> 11) * 0x1.0p-53) * 2 - 1;
    }

    /**
     * Random values every {@code period} seconds, joined by smooth (cosine) ramps: noise
     * band-limited to about 1/(2 period), standard deviation about 0.5.
     */
    public static double smooth(long seed, double t, double period) {
        double x = t / period;
        long k = (long) Math.floor(x);
        double f = x - k;
        double w = 0.5 - 0.5 * Math.cos(Math.PI * f);
        return hash(seed, k) * (1 - w) + hash(seed, k + 1) * w;
    }
}
