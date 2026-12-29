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

/**
 * The card a station shows while it has nothing else to show, drawn to try a receiver on: squares and a circle to see
 * whether the picture is in shape, steps from black to white, finer and finer bars, and a hand that goes round once in ten
 * seconds, to tell a picture from a photograph of one.
 */
public final class TestCard {
    private static final int W = Standard.COLUMNS, H = 2 * Standard.ROWS;
    private static final String LETTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-.";
    /** Five columns of seven dots a letter, the lowest bit on top. */
    private static final int[] DOTS = {
        0, 0, 0, 0, 0, 126, 17, 17, 17, 126, 127, 73, 73, 73, 54, 62, 65, 65, 65, 34, 127, 65, 65, 34, 28,
        127, 73, 73, 73, 65, 127, 9, 9, 9, 1, 62, 65, 73, 73, 122, 127, 8, 8, 8, 127, 0, 65, 127, 65, 0,
        32, 64, 65, 63, 1, 127, 8, 20, 34, 65, 127, 64, 64, 64, 64, 127, 2, 12, 2, 127, 127, 4, 8, 16, 127,
        62, 65, 65, 65, 62, 127, 9, 9, 9, 6, 62, 65, 81, 33, 94, 127, 9, 25, 41, 70, 70, 73, 73, 73, 49,
        1, 1, 127, 1, 1, 63, 64, 64, 64, 63, 31, 32, 64, 32, 31, 63, 64, 56, 64, 63, 99, 20, 8, 20, 99,
        7, 8, 112, 8, 7, 97, 81, 73, 69, 67,
        62, 81, 73, 69, 62, 0, 66, 127, 64, 0, 66, 97, 81, 73, 70, 33, 65, 69, 75, 49, 24, 20, 18, 127, 16,
        39, 69, 69, 69, 57, 60, 74, 73, 73, 48, 1, 113, 9, 5, 3, 54, 73, 73, 73, 54, 6, 73, 73, 41, 30,
        8, 8, 8, 8, 8, 0, 96, 96, 0, 0};

    private final float[] still = new float[W * H];
    private final float[] field = new float[W * Standard.ROWS];
    private int fields;

    public TestCard(String name) {
        double cx = W / 2.0, cy = H / 2.0, r = 48;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                // squares are as high as they are wide: a column is as wide as a row is high, near enough
                double px = x + 0.5 - cx, py = (y + 0.5 - cy) * (W * 0.75 / H), d = Math.hypot(px, py);
                double v = 0.36;
                if (Math.floorMod((int) Math.floor(px + 8), 16) == 0 || Math.floorMod((int) Math.floor(py + 8), 16) == 0) {
                    v = 0.85;
                }
                if (y < 5 || y >= H - 5 || x < 6 || x >= W - 6) {
                    v = ((x / 8 + y / 5) & 1) == 0 ? 0.95 : 0.03;
                }
                if (d < r) {
                    v = 0.55;
                    if (py > 6 && py < 20 && Math.abs(px) < 42) { // six steps of grey
                        v = Math.floor((px + 42) / 14) / 5;
                    } else if (py >= 20 && py < 34 && Math.abs(px) < 36) { // bars, 5, 4, 3 and 2 columns wide
                        int part = (int) ((px + 36) / 18), wide = 5 - part;
                        v = ((int) ((px + 36 - 18 * part) / wide) & 1) == 0 ? 0.95 : 0.05;
                    }
                }
                if (Math.abs(d - r) < 1.1) {
                    v = 1;
                }
                still[y * W + x] = (float) v;
            }
        }
        write("VOLTAIC", 19, 2);
        write(name, 89, 1);
    }

    private void write(String text, int top, int size) {
        String s = text.toUpperCase(java.util.Locale.ROOT);
        s = s.length() > 20 ? s.substring(0, 20) : s;
        int wide = s.length() * 6 * size, left = (W - wide) / 2;
        for (int y = top - 2; y < top + 7 * size + 2; y++) {
            for (int x = left - 3; x < left + wide + 2; x++) {
                if (x >= 0 && x < W && y >= 0 && y < H) {
                    still[y * W + x] = 0.04f;
                }
            }
        }
        for (int i = 0; i < s.length(); i++) {
            int letter = Math.max(0, LETTERS.indexOf(s.charAt(i)));
            for (int dx = 0; dx < 5 * size; dx++) {
                for (int dy = 0; dy < 7 * size; dy++) {
                    int x = left + i * 6 * size + dx, y = top + dy;
                    if ((DOTS[letter * 5 + dx / size] >> dy / size & 1) != 0 && x >= 0 && x < W && y >= 0 && y < H) {
                        still[y * W + x] = 0.97f;
                    }
                }
            }
        }
    }

    /** The rows of one field, as {@link Coder#code} takes them; good until the next call. */
    public float[] next(boolean second) {
        for (int row = 0; row < Standard.ROWS; row++) {
            System.arraycopy(still, (2 * row + (second ? 1 : 0)) * W, field, row * W, W);
        }
        double a = 2 * Math.PI * (fields++ % (10 * Standard.FIELDS_PER_SECOND)) / (10.0 * Standard.FIELDS_PER_SECOND);
        for (double d = 0; d < 11; d += 0.25) {
            double x = W / 2.0 + d * Math.sin(a), y = 49 - d * Math.cos(a) * H / (W * 0.75);
            int row = (int) Math.floor(y);
            if (row >= 0 && (row & 1) == (second ? 1 : 0)) {
                field[(row >> 1) * W + (int) x] = 1;
                field[(row >> 1) * W + (int) x + 1] = 1;
            }
        }
        return field;
    }
}
