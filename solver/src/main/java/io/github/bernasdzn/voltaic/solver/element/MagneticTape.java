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

import java.util.Arrays;

/**
 * A reel of magnetic tape: how strongly it is magnetised along its length, a cell for each sample that passes
 * the head at the standard speed. Run it faster than it was recorded and everything on it is higher.
 *
 * <p>The iron oxide is made of grains that point one way or the other, so tape that has been magnetised at all
 * hisses: each cell is off by a little that stays the same as often as it is played. Tape fresh from the
 * factory is demagnetised and silent.
 *
 * <p>Safe from any thread: a tape is recorded on while the world is saved.
 */
public final class MagneticTape {
    /** Cells that pass the head in a second at the standard speed. */
    public static final int CELLS_PER_SECOND = 8000;
    /** Seconds on a reel at the standard speed. */
    public static final int SECONDS = 300;
    public static final int LENGTH = SECONDS * CELLS_PER_SECOND;
    /** The grains' share of full magnetisation. */
    public static final double GRAIN = 2e-3;
    private static final int CHUNK = CELLS_PER_SECOND;
    /** Points of the curve through the cells on either side of a place. */
    private static final int SIDE = 3;
    private static final float[] DECODED = new float[256];

    static {
        for (int i = 0; i < 256; i++) {
            byte b = (byte) i;
            DECODED[i] = (float) (Math.signum(b) * (Math.pow(256, Math.abs(b) / 127.0) - 1) / 255);
        }
    }

    /** By second of tape; null while it is fresh. A byte a cell, finer near zero than near full (mu-law). */
    private final byte[][] chunks = new byte[SECONDS][];
    private int used;

    /** Magnetises cell {@code cell}: {@code m} from -1 to 1 of all the oxide can hold. */
    public synchronized void write(int cell, double m) {
        if (cell < 0 || cell >= LENGTH) {
            return;
        }
        byte[] c = chunks[cell / CHUNK];
        if (c == null) {
            c = chunks[cell / CHUNK] = new byte[CHUNK];
        }
        double x = Math.max(-1, Math.min(1, m + GRAIN * grain(cell)));
        c[cell % CHUNK] = (byte) Math.round(Math.signum(x) * 127 * Math.log1p(255 * Math.abs(x)) / Math.log(256));
        used = Math.max(used, cell + 1);
    }

    /** A number between -1 and 1 that belongs to a cell. */
    private static double grain(int cell) {
        int h = cell * 0x9E3779B9;
        h = (h ^ h >>> 15) * 0x85EBCA6B;
        h = (h ^ h >>> 13) * 0xC2B2AE35;
        return (h ^ h >>> 16) / 2147483648.0;
    }

    private double cell(int i) {
        if (i < 0 || i >= LENGTH) {
            return 0;
        }
        byte[] c = chunks[i / CHUNK];
        return c == null ? 0 : DECODED[c[i % CHUNK] & 0xFF];
    }

    /** How it is magnetised at a place between two cells. */
    public synchronized double at(double place) {
        int i = (int) Math.floor(place);
        double f = place - i;
        return cell(i) * (1 - f) + cell(i + 1) * f;
    }

    /** How fast that changes along the tape there, per cell: the slope of a smooth curve through the cells around. */
    public synchronized double slope(double place) {
        int i = (int) Math.floor(place);
        double f = place - i, sum = 0;
        for (int j = 1 - SIDE; j <= SIDE; j++) {
            double m = cell(i + j);
            if (m == 0) {
                continue;
            }
            // the derivative of the j-th Lagrange polynomial
            double d = 0, under = 1;
            for (int k = 1 - SIDE; k <= SIDE; k++) {
                if (k == j) {
                    continue;
                }
                under *= j - k;
                double product = 1;
                for (int l = 1 - SIDE; l <= SIDE; l++) {
                    if (l != j && l != k) {
                        product *= f - l;
                    }
                }
                d += product;
            }
            sum += m * d / under;
        }
        return sum;
    }

    /** Whether nothing was ever recorded between two places. */
    public synchronized boolean fresh(double from, double to) {
        int a = Math.max(0, (int) Math.floor(from) / CHUNK), b = Math.min(SECONDS - 1, (int) Math.floor(to) / CHUNK);
        for (int i = a; i <= b; i++) {
            if (chunks[i] != null) {
                return false;
            }
        }
        return true;
    }

    /** One past the last cell ever recorded. */
    public synchronized int used() {
        return used;
    }

    /** All that was ever recorded, from the tape's start, as {@link #load} takes it. */
    public synchronized byte[] save() {
        byte[] out = new byte[used];
        for (int i = 0; i * CHUNK < used; i++) {
            if (chunks[i] != null) {
                System.arraycopy(chunks[i], 0, out, i * CHUNK, Math.min(CHUNK, used - i * CHUNK));
            }
        }
        return out;
    }

    public synchronized void load(byte[] cells) {
        used = Math.min(cells.length, LENGTH);
        for (int i = 0; i < SECONDS; i++) {
            int from = i * CHUNK, to = Math.min(used, from + CHUNK);
            boolean any = false;
            for (int k = from; k < to && !any; k++) {
                any = cells[k] != 0;
            }
            chunks[i] = any ? Arrays.copyOf(Arrays.copyOfRange(cells, from, to), CHUNK) : null;
        }
    }
}
