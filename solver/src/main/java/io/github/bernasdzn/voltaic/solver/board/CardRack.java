/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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

import java.util.List;

/**
 * A rack: slots for cards side by side, whose wires join the pins of the same name on all of them, and posts to the world.
 * A pin named as a post is on that post; any other name is a wire between the cards alone.
 */
public final class CardRack {
    /** Cards it holds. */
    public static final int SLOTS = 7;
    /** Volts its supply post is made for. */
    public static final double SUPPLY = 5;
    /** The wires in and out besides the supply: OUT 1 to 8, IN 1 to 8. */
    public static final int WIRES = 8;

    private CardRack() {
    }

    /** The posts as pins of a board with nothing else on it: VCC, GND, OUT 1 to {@link #WIRES}, IN 1 to {@link #WIRES}. */
    public static BoardDesign frame() {
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(SUPPLY);
        d.addPin(new BoardDesign.Pin(BoardDesign.PinKind.VCC, 1, 0, 0, 0, "VCC"));
        d.addPin(new BoardDesign.Pin(BoardDesign.PinKind.GND, 1, 2, 0, 0, "GND"));
        for (int i = 0; i < WIRES; i++) {
            d.addPin(new BoardDesign.Pin(BoardDesign.PinKind.OUT, i + 1, 2 * i, 2, 0, "OUT " + (i + 1)));
        }
        for (int i = 0; i < WIRES; i++) {
            d.addPin(new BoardDesign.Pin(BoardDesign.PinKind.IN, i + 1, 2 * i, 4, 0, "IN " + (i + 1)));
        }
        return d;
    }

    /** The circuit of a rack with these cards (null for an empty slot) and these things on its wires. */
    public static Board of(BoardDesign[] cards, List<Board.Fitting> fittings) {
        return new Board(frame(), java.util.Arrays.copyOf(cards, SLOTS), fittings);
    }
}
