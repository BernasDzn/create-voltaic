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
package io.github.bernasdzn.voltaic.client.guide;

/** The guide's colours. Text and accents share the drafting table's palette. */
final class Look {
    static final int TEXT = 0xFFE8DCC0;
    static final int BRIGHT = 0xFFFFF6DC;
    static final int DIM = 0xFF9FA9AE;
    static final int FAINT = 0xFF67757F;
    /** Text on the wooden frame. */
    static final int ON_WOOD = 0xFFD9C7A2;
    static final int ON_WOOD_DIM = 0xFF97836A;
    static final int BRASS = 0xFFE7B95B;
    static final int LINK = 0xFF7FC8E8;
    static final int TERM = 0xFFB9D8A8;
    static final int CODE = 0xFFF0C98A;
    static final int GOOD = 0xFF60D070;
    static final int BAD = 0xFFE06050;
    static final int WARN = 0xFFE8A33D;
    static final int POSITIVE = 0xFFFF7060;
    static final int NEGATIVE = 0xFF7F9CFF;
    static final int INLINE = 0xFFF0C060;
    static final int LINE = 0xFF33475A;
    static final int SHADE = 0x50000000;

    /** Lines of a chart in order: told apart on the slate by colour-blind eyes too (neighbours above ΔE 17). */
    static final int[] SERIES = {0xFFC98A1B, 0xFF2FA3CF, 0xFFE0603F, 0xFFA273DE, 0xFF4FA36B};

    private Look() {}

    static int alpha(int color, double a) {
        return color & 0xFFFFFF | (int) Math.round(255 * Math.max(0, Math.min(1, a))) << 24;
    }

    static int mix(int a, int b, double t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            out |= (int) Math.round((a >>> s & 255) * (1 - t) + (b >>> s & 255) * t) << s;
        }
        return out;
    }
}
