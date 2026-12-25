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
package io.github.bernasdzn.voltaic.client.gui;

/** The colours things light up in on the menus. */
public final class Ink {
    /** Lettering on dark keys and on wood. */
    public static final int CREAM = 0xFFEDE3C8;
    public static final int DIM = 0xFF9C8E78;
    public static final int FAINT = 0xFF6E6252;
    /** Lit figures: volts, amperes, watts, and whatever else. */
    public static final int VOLTS = 0xFFFFC04D;
    public static final int AMPS = 0xFF6FD6E0;
    public static final int WATTS = 0xFFF08A7A;
    public static final int OTHER = 0xFFE9DFC2;
    public static final int GOOD = 0xFF8FE07A;
    public static final int WARN = 0xFFFFB24A;
    public static final int BAD = 0xFFFF7A66;
    /** The legend of a key that is lit from below. */
    public static final int LIT = 0xFFFFDF8C;

    private Ink() {}

    /** The colour with {@code a} (0 to 1) of its own strength. */
    public static int alpha(int color, double a) {
        return (int) Math.round((color >>> 24) * Math.max(0, Math.min(1, a))) << 24 | color & 0xFFFFFF;
    }

    public static int mix(int a, int b, double t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int from = a >>> s & 255, to = b >>> s & 255;
            out |= (int) Math.round(from + (to - from) * t) << s;
        }
        return out;
    }
}
