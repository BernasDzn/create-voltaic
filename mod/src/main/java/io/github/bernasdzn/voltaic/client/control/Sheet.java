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
package io.github.bernasdzn.voltaic.client.control;

import net.minecraft.util.FormattedCharSequence;

/** What a network's drawing is put on: the board's face in the world, or the cabinet's window. In the drawing's units, y down. */
interface Sheet {
    void fill(double x0, double y0, double x1, double y1, int argb);

    /** A bar of a length and a width round a middle, turned from upright by an angle. */
    void bar(double x, double y, double length, double width, double angle, int argb);

    /** Lettering, its height 9 times {@code size}. */
    void text(FormattedCharSequence s, double x, double y, double size, int argb);

    /** What follows is drawn over what came before. */
    void layer();

    /** Whether lettering can be read from here. */
    boolean readable();
}
