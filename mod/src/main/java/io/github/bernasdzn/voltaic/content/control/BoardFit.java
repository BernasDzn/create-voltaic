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
package io.github.bernasdzn.voltaic.content.control;

import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine;

/** How a drawing lies on a board: a unit of it is {@code scale} pixels, its corner at ({@code x}, {@code y}) pixels from the board's top left. */
public record BoardFit(double scale, double x, double y) {
    /** The frame, the strip with the clock on top and the one with the last alarm underneath, pixels. */
    public static final double FRAME = 1.5, HEAD = 4, FOOT = 4;
    /** A small network isn't drawn larger than this: its lettering is 3 pixels high then. */
    private static final double MOST = 0.36;

    public static BoardFit of(int across, int down, SingleLine drawing) {
        double w = 16 * across - 2 * FRAME - 2, h = 16 * down - 2 * FRAME - HEAD - FOOT - 1;
        double scale = Math.min(MOST, Math.min(w / Math.max(1, drawing.width()), h / Math.max(1, drawing.height())));
        return new BoardFit(scale, FRAME + 1 + (w - scale * drawing.width()) / 2, FRAME + HEAD + 0.5 + (h - scale * drawing.height()) / 2);
    }

    public double unitX(double pixels) {
        return (pixels - x) / scale;
    }

    public double unitY(double pixels) {
        return (pixels - y) / scale;
    }
}
