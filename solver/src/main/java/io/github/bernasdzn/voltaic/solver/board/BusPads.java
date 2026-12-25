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

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** What the chips of a bus's fittings have between them and its wires. */
final class BusPads {
    /** The wires that {@link #page} and {@link #answer} are on. */
    private static final List<String> PAGE = List.of("A0", "A1", "A8", "A9", "/IO", "PHI2", "RW", "D0", "D1", "D2", "D3", "D4", "D5", "D6", "D7");

    private BusPads() {
    }

    /** The wires of a fitting that has 256 bytes of the addresses, and of {@code more}. */
    static List<String> wires(String... more) {
        List<String> all = new ArrayList<>(PAGE);
        all.addAll(List.of(more));
        return List.copyOf(all);
    }

    /** Pads on the wires that a fitting uses, by those wires' names. */
    static BigChips.Pads on(LogicIc ic, BoardBus.Fitting of, ToIntFunction<String> wire) {
        return new BigChips.Pads(ic, of.wires(), of.wires().stream().mapToInt(wire).toArray());
    }

    /**
     * The ports every chip of a processor's bus has: phi2, rw, a (the lowest two bits of the address) and d. Returns what is
     * high while the address is in page {@code page} (from 0) of the 256 bytes each from $8000 on, repeated to $8FFF:
     * the program card says when it is in those 8 KB, by pulling /IO low.
     */
    static int page(LogicIc ic, BigChips.Pads pads, int page) {
        pads.in("phi2", false, "PHI2");
        pads.in("rw", true, "RW");
        pads.in("a", false, "A0", "A1");
        int[] high = new int[3], low = new int[3];
        String[] lines = {"A8", "A9", "/IO"};
        for (int i = 0; i < 3; i++) {
            low[i] = ic.inverter(pads.lead(lines[i]), true);
            high[i] = ic.inverter(low[i], false);
        }
        return ic.and((page & 1) != 0 ? high[0] : low[0], (page & 2) != 0 ? high[1] : low[1], low[2]);
    }

    /**
     * What is high while the address is in block {@code number} of the eight of 256 bytes each from $9800 on, among those the program
     * card leaves to others by pulling /EXT low.
     */
    static int outer(LogicIc ic, BigChips.Pads pads, int number) {
        String[] lines = {"A8", "A9", "A10"};
        int[] is = new int[3];
        for (int i = 0; i < 3; i++) {
            int low = ic.inverter(pads.lead(lines[i]), true);
            is[i] = (number >> i & 1) != 0 ? ic.inverter(low, false) : low;
        }
        int on = ic.and(ic.inverter(pads.lead("/EXT"), true), ic.inverter(ic.inverter(pads.lead("A11"), true), false));
        return ic.and(is[0], is[1], ic.and(is[2], on));
    }

    /** The ports q and q_on, on the data wires. */
    static void answer(LogicIc ic, BigChips.Pads pads) {
        int on = pads.given("q_on")[0], off = ic.inverter(on, true);
        String[] d = new String[8];
        for (int i = 0; i < 8; i++) {
            d[i] = "D" + i;
        }
        pads.threeState("q", ic.inverter(off), ic.inverter(ic.inverter(off, false), true), d);
    }
}
