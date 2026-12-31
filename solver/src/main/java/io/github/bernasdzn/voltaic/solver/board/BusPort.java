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

import io.github.bernasdzn.voltaic.solver.Circuit;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Something that isn't of a computer's own time and world, plugged into its bus: the two meet over a memory of 2 KB in one
 * chip, which both read and write (see {@link BigDies#port}). The processor sees one page of it at a time.
 *
 * <p>All of this is for the thread the bus {@linkplain BoardBus.Fitting#tick meets the world} on.
 */
public abstract class BusPort implements BoardBus.Fitting {
    /** Bytes of a page, as many as the processor sees at a time, and pages. */
    static final int PAGE = 64, PAGES = 32;
    /** The most letters of a text: what a text of BASIC holds. */
    public static final int LETTERS = 47;
    public static final List<String> WIRES = wiresOf();

    private final int number;
    private final List<String> wires;
    private Circuit.PlacedDie chip;
    private byte[] cells;
    /** What is still to be put in, in its order: where, and what. */
    private final ArrayDeque<int[]> late = new ArrayDeque<>();
    private boolean on;
    /** Whether its power has yet to come on, and its memory holds what was in it when the game was left. */
    private boolean held;

    /** @param number which block of 256 addresses it has, from $9800 on */
    BusPort(int number) {
        this(number, WIRES);
    }

    /** One with a chip of its own (see {@link #die}), that is on more wires than the others: {@code wires}. */
    BusPort(int number, List<String> wires) {
        this.number = number;
        this.wires = wires;
    }

    static List<String> wiresOf(String... more) {
        List<String> all = new ArrayList<>(List.of(more));
        for (int i = 0; i < 12; i++) {
            if (i != 7) {
                all.add("A" + i);
            }
        }
        all.addAll(List.of("/EXT", "PHI2", "RW"));
        for (int i = 0; i < 8; i++) {
            all.add("D" + i);
        }
        return List.copyOf(all);
    }

    @Override
    public final List<String> wires() {
        return wires;
    }

    @Override
    public final void build(Circuit c, ToIntFunction<String> wire, double supply) {
        int vcc = wire.applyAsInt("VCC");
        LogicIc ic = new LogicIc(c, vcc, Circuit.GROUND, supply);
        BigChips.Pads pads = BusPads.on(ic, this, wire);
        pads.port("sel", BusPads.outer(ic, pads, number));
        pads.in("phi2", false, "PHI2");
        pads.in("rw", true, "RW");
        pads.in("d", false, "D0", "D1", "D2", "D3", "D4", "D5", "D6", "D7");
        BusPads.answer(ic, pads);
        BigDies.Drawn die = die(c, ic, pads, supply);
        chip = c.addDie(die.die(), ic, vcc, pads.nodes(die));
        ic.inside = chip;
        cells = chip.memory(0);
        chip.whenWritten(0, at -> held = at == -1 || held && at >= 0);
    }

    /** Its chip, the first memory of which is the one to meet over, with {@code pads} for all of its ports that others don't have. */
    BigDies.Drawn die(Circuit c, LogicIc ic, BigChips.Pads pads, double supply) {
        pads.in("a", false, "A0", "A1", "A2", "A3", "A4", "A5", "A6");
        return BigDies.port();
    }

    /** Puts a byte into the memory: now, or as soon as the processor isn't at it. What is put first is there first. */
    final void put(int at, int value) {
        late.add(new int[] {at, value});
    }

    /** Whether all that was {@link #put} is in. */
    final boolean settled() {
        return late.isEmpty();
    }

    /** What the memory holds there. */
    final int get(int at) {
        return cells[at] & 255;
    }

    /** Puts in a text, its length first, padded to {@link #LETTERS} so that nothing of the last one shows. */
    final void putText(int at, String text) {
        byte[] letters = plain(text).getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < letters.length; i++) {
            put(at + 1 + i, letters[i]);
        }
        put(at, letters.length);
    }

    final String getText(int at) {
        int length = Math.min(get(at), LETTERS);
        return new String(cells, at + 1, length, StandardCharsets.US_ASCII);
    }

    /** A text as a computer that knows nothing but plain letters can have it. */
    static String plain(String text) {
        String flat = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFKD).replaceAll("\\p{M}", "")
            .replace('\u03bc', 'u').replace("\u03a9", "ohm").replaceAll("[^ -~]", " ")
            .strip().replaceAll(" +", " ");
        return flat.length() > LETTERS ? flat.substring(0, LETTERS) : flat;
    }

    @Override
    public final void tick(boolean on) {
        if (on && !this.on) {
            late.clear();
            started(held);
        }
        this.on = on;
        held = false;
        if (on) {
            work();
            while (!late.isEmpty() && !chip.open(0, late.peek()[0])) {
                int[] next = late.poll();
                cells[next[0]] = (byte) next[1];
            }
        }
    }

    /** Whether the bus has its volts. */
    public final boolean isOn() {
        return on;
    }

    /** Whether it is about to go on from what its memory holds (see {@link BoardBus#goOnFrom}). */
    final boolean isHeld() {
        return held;
    }

    /**
     * Its power has come on: whatever the memory is to hold has to go into it again. Or, if it {@code goesOn}, it is there
     * already, just as the processor last saw and left it.
     */
    abstract void started(boolean goesOn);

    /** Once a tick while it has power, before what was {@link #put} goes in. */
    abstract void work();
}
