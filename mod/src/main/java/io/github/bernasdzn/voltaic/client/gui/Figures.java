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

import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.resources.ResourceLocation;

/** Lit figures of seven bars, with the bars that are out showing faintly. Draws digits, A to F, "-", "." and blanks. */
public final class Figures {
    private static final ResourceLocation BIG = Voltaic.asResource("textures/gui/panel/digits.png");
    private static final ResourceLocation SMALL = Voltaic.asResource("textures/gui/panel/digits_small.png");
    /** The cells of the sheets; the last one has every bar. */
    private static final String CELLS = "0123456789- ErLHABCDF~";

    private Figures() {}

    /** How wide {@link #draw} draws this. */
    public static int width(String number, boolean big) {
        int w = 0;
        for (int i = 0; i < number.length(); i++) {
            w += number.charAt(i) == '.' ? 3 : big ? 9 : 7;
        }
        return w;
    }

    public static void draw(Canvas c, String number, int x, int y, boolean big, int color) {
        int w = big ? 8 : 6, h = big ? 14 : 10;
        for (int i = 0; i < number.length(); i++) {
            char ch = number.charAt(i) == '−' ? '-' : number.charAt(i);
            if (ch == '.') {
                c.fill(x, y + h - 2, big ? 2 : 1, 2, color);
                x += 3;
                continue;
            }
            int cell = CELLS.indexOf(ch);
            ResourceLocation sheet = big ? BIG : SMALL;
            c.cell(sheet, CELLS.length() - 1, 0, w, h, CELLS.length(), 1, x, y, Ink.alpha(color, 0.1));
            if (cell >= 0 && ch != ' ') {
                c.cell(sheet, cell, 0, w, h, CELLS.length(), 1, x, y, color);
            }
            x += w + 1;
        }
    }

    /** A value as "-12.5" and "mV": its figures, and what is written after them. */
    public static String[] split(String value) {
        // (seven bars have no plus)
        int from = value.startsWith("+") ? 1 : 0, i = from;
        while (i < value.length() && "-−.0123456789".indexOf(value.charAt(i)) >= 0) {
            i++;
        }
        return new String[] {value.substring(from, i), value.substring(i).trim()};
    }

    /** A value in a box, its figures against the right edge and its unit after them. */
    public static void value(Canvas c, int x, int y, int w, int h, String value, boolean big, int color) {
        String[] v = split(value);
        int unit = v[1].isEmpty() ? 0 : c.font.width(v[1]) + 1;
        int right = x + w - 4 - unit, fh = big ? 14 : 10;
        draw(c, v[0], right - width(v[0], big), y + (h - fh) / 2, big, color);
        c.text(v[1], right + 2, y + (h + fh) / 2 - 8, Ink.alpha(color, 0.8));
    }
}
