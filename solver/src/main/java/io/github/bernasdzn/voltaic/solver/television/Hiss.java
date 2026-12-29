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
package io.github.bernasdzn.voltaic.solver.television;

/** Noise with a normal spread, from a table: a receiver needs some thirty thousand numbers of it a tick. */
final class Hiss {
    private static final int SIZE = 1 << 16;
    private static final float[] TABLE = new float[SIZE];

    static {
        java.util.Random r = new java.util.Random(65);
        for (int i = 0; i < SIZE; i++) {
            TABLE[i] = (float) r.nextGaussian();
        }
    }

    private int at, stride = 1, left;
    private long state;

    Hiss(long seed) {
        state = seed * 0x9E3779B97F4A7C15L + 0x1234567L;
    }

    float next() {
        if (--left < 0) { // somewhere else in the table, at another pace: it never repeats as a pattern on a picture
            state ^= state << 13;
            state ^= state >>> 7;
            state ^= state << 17;
            at = (int) (state >>> 20) & SIZE - 1;
            stride = (int) (state >>> 40) & 1023 | 1;
            left = 200;
        }
        at = at + stride & SIZE - 1;
        return TABLE[at];
    }
}
