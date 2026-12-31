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
package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;

/**
 * The cells a chip's sheet offers: gates, latches and switches a player puts on a chip of their own. As in the ready-made chips
 * nothing here computes logic; each is a handful of transistors of {@link LogicIc}'s, between the nodes of its leads. What a cell
 * drives, it drives with a pair of transistors; its inputs are gates alone, but for the two sides of a {@link Kind#CELL_SWITCH}.
 */
final class Cells {
    private Cells() {}

    /** Lays a cell between the nodes {@code n} of its leads. */
    static void place(LogicIc ic, Kind kind, int[] n) {
        switch (kind) {
            case CELL_NOT -> ic.inverter(n[0], n[1], LogicIc.BETA);
            case CELL_BUFFER -> ic.buffer(n[0], n[1]);
            case CELL_SCHMITT -> ic.inverter(ic.inverter(ic.schmitt(n[0]), false), n[1], LogicIc.BETA);
            case CELL_NAND -> ic.nandInto(n[2], n[0], n[1]);
            case CELL_NOR -> ic.norInto(n[2], true, n[0], n[1]);
            case CELL_AND -> ic.inverter(ic.nand(n[0], n[1]), n[2], LogicIc.BETA);
            case CELL_OR -> ic.inverter(ic.nor(true, n[0], n[1]), n[2], LogicIc.BETA);
            case CELL_NAND3 -> ic.nandInto(n[3], n[0], n[1], n[2]);
            case CELL_NOR3 -> ic.norInto(n[3], true, n[0], n[1], n[2]);
            case CELL_XOR -> {
                int[] a = both(ic, n[0]), b = both(ic, n[1]);
                // b's inverse while a is low, else b; and that turned over
                int same = ic.node(true);
                ic.transmission(b[1], same, a[1], a[0]);
                ic.transmission(b[0], same, a[0], a[1]);
                ic.inverter(same, n[2], LogicIc.BETA);
            }
            case CELL_MUX -> {
                int[] s = both(ic, n[2]);
                int chosen = ic.node(true);
                ic.transmission(ic.inverter(n[0], true), chosen, s[1], s[0]);
                ic.transmission(ic.inverter(n[1], true), chosen, s[0], s[1]);
                ic.inverter(chosen, n[3], LogicIc.BETA);
            }
            case CELL_TRISTATE -> {
                int[] on = both(ic, n[1]);
                ic.threeState(n[0], on[0], on[1], n[2]);
            }
            case CELL_SWITCH -> {
                int[] on = both(ic, n[1]);
                ic.transmission(n[0], n[2], on[0], on[1]);
            }
            case CELL_LATCH -> {
                int[] open = both(ic, n[1]), q = ic.latch(ic.delayed(n[0]), open[0], open[1]);
                ic.inverter(q[1], n[2], LogicIc.BETA);
                ic.inverter(q[0], n[3], LogicIc.BETA);
            }
            case CELL_FLIP_FLOP -> {
                int[] clk = both(ic, n[1]), clr = both(ic, n[2]);
                int[] q = ic.flop(ic.delayed(n[0]), clk[0], clk[1], LogicIc.NONE, LogicIc.NONE, clr[0], clr[1]);
                int low = ic.inverter(q[0], true);
                ic.inverter(low, n[3], LogicIc.BETA);
                ic.inverter(q[0], n[4], LogicIc.BETA);
            }
            case CELL_ADDER -> {
                int[] low = ic.addBit(n[0], n[1], n[2]);
                ic.inverter(low[1], n[3], LogicIc.BETA);
                ic.inverter(low[0], n[4], LogicIc.BETA);
            }
            default -> throw new IllegalStateException("no cell " + kind);
        }
    }

    /** {the node's level behind two inverters, its inverse}. */
    private static int[] both(LogicIc ic, int node) {
        int n = ic.inverter(node, true);
        return new int[] {ic.inverter(n, false), n};
    }
}
