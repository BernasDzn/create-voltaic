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
 * <p>The design's 16 x 12 grid fills the board one point per pixel, row 0 at the far edge,
 * column 0 on the viewer's left, so the board reads like the drafting table's drawing.
 * The terminal strip runs along the near edge: VCC, GND, then signal pins 1 to 4.
 */
public final class BoardLayout {
    private BoardLayout() {}

    /** Post centres along the strip, left to right as you face the board. */
    public static final double[] POST_X = {14, 11.5, 9, 6.5, 4, 1.5};
    public static final double POST_Z = 2;
    /** Where wires land: the top of a post's cap. */
    public static final double POST_TOP = 4.1;
    /** Top of the board's plate. */
    public static final double PLATE_TOP = 1;

    /** Model x of grid column {@code x}. */
    public static double x(double x) {
        return BoardDesign.WIDTH - 0.5 - x;
    }

    /** Model z of grid row {@code y}. */
    public static double z(double y) {
        return 15.5 - y;
    }

    /** The post (0..5) a block terminal is on, or -1: 0 VCC, 1 GND, then terminal 2k for pin k. */
    public static int postOf(int terminal) {
        if (terminal == 0 || terminal == 1) {
            return terminal;
        }
        return terminal >= 2 && terminal % 2 == 0 && terminal / 2 <= BoardDesign.SIGNAL_PORTS ? terminal / 2 + 1 : -1;
    }

    /** The post a design pin is wired to. */
    public static int postOf(BoardDesign.Pin pin) {
        return switch (pin.kind()) {
            case VCC -> 0;
            case GND -> 1;
            case IN, OUT -> pin.index() + 1;
        };
    }
}
