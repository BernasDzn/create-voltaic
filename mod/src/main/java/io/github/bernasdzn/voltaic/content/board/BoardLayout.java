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
package io.github.bernasdzn.voltaic.content.board;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign;

/**
 * Where things sit on a placed circuit board, in model pixels of its floor-authored model
 * (see {@link io.github.bernasdzn.voltaic.util.Placement#SURFACE_FLAT}): the near edge is
 * z = 0, and a viewer standing there has model +x on their left.
 *
 * <p>The design's 16 x 16 grid fills the board one point per pixel, row 0 at the far edge,
 * column 0 on the viewer's left, so the board reads like the drafting table's drawing.
 * Every pin of the design is a terminal post standing on its own point, where wires attach.
 */
public final class BoardLayout {
    private BoardLayout() {}

    /** Top of the board's plate: a pixel of laminate on a half pixel mount. */
    public static final double PLATE_TOP = 1.5;
    /** Where wires land: the top of a pin's post. */
    public static final double PIN_TOP = PLATE_TOP + 2;

    /** Model x of grid column {@code x}. */
    public static double x(double x) {
        return BoardDesign.WIDTH - 0.5 - x;
    }

    /** Model z of grid row {@code y}. */
    public static double z(double y) {
        return BoardDesign.HEIGHT - 0.5 - y;
    }

    /** Model pixel x, z of the middle of a part's body. */
    public static double[] bodyCentre(BoardDesign.Part p) {
        int[][] t = p.terminals();
        if (p.kind().hasBody() || t.length == 0) {
            return new double[] {x(p.x()), z(p.y())};
        }
        double gx = 0, gy = 0;
        for (int[] pt : t) {
            gx += pt[0];
            gy += pt[1];
        }
        return new double[] {x(gx / t.length), z(gy / t.length)};
    }
}
