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
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * A keyboard on the wires of a bus: contacts, and one chip that remembers which key was struck last (see
 * {@link BigDies#keyboard}). It listens at $8100 to $81FF.
 *
 * <p>A key struck puts its code on seven wires, by the diodes under it, and closes a strobe a moment later. The keys
 * games are played with also have a wire each, for as long as they are down.
 */
public final class Keyboard implements BoardBus.Fitting {
    /** What of a bus it is on (see {@link #wires}). */
    public static final List<String> WIRES = BusPads.wires("/RES", "/IRQ", "/NMI");
    /** Codes of the keys that aren't characters. */
    public static final int UP = 28, DOWN = 29, LEFT = 30, RIGHT = 31, RETURN = 13, BACKSPACE = 8, ESCAPE = 27, TAB = 9, DELETE = 127;
    /** Bits of the keys held down. */
    public static final int HELD_UP = 1, HELD_DOWN = 2, HELD_LEFT = 4, HELD_RIGHT = 8, HELD_SPACE = 16, HELD_RETURN = 32,
        HELD_SHIFT = 64, HELD_OTHER = 128;
    private static final double PULL = 10_000, CONTACT = 1, OPEN = 1e10;
    /** The most keys that wait while the machine is busy, when they are fed in and when fingers strike them. */
    private static final int MOST_WAITING = 4096, MOST_AHEAD = 64;
    /** Of one key held down, so many wait: whoever lets go of it is obeyed soon. */
    private static final int MOST_SAME = 3;

    private final Switch[] code = new Switch[7], held = new Switch[8];
    private Switch strobe, stop;
    private Circuit circuit;
    private int full, vcc;
    /** Struck and not yet taken: each key waits until the machine has read the one before. */
    private final ArrayDeque<Integer> waiting = new ArrayDeque<>();
    private int down;

    /** Strikes the key with code {@code c}. From any thread. */
    public void strike(int c) {
        c &= 127;
        synchronized (waiting) {
            if (c == ESCAPE) { // goes ahead of all there is
                waiting.clear();
            }
            int same = 0;
            for (Iterator<Integer> it = waiting.descendingIterator(); it.hasNext() && it.next() == c; ) {
                same++;
            }
            if (waiting.size() < MOST_AHEAD && same < MOST_SAME) {
                waiting.add(c);
            }
        }
    }

    /** Strikes one key after another, each when the one before has been taken: a text that is fed in. */
    public void feed(String text) {
        synchronized (waiting) {
            for (int i = 0; i < text.length() && waiting.size() < MOST_WAITING; i++) {
                waiting.add(text.charAt(i) & 127);
            }
        }
    }

    /** The keys that are down now, as bits. From any thread. */
    public void hold(int keys) {
        synchronized (waiting) {
            down = keys;
        }
    }

    @Override
    public List<String> wires() {
        return WIRES;
    }

    @Override
    public void build(Circuit c, ToIntFunction<String> wire, double supply) {
        circuit = c;
        vcc = wire.applyAsInt("VCC");
        LogicIc ic = new LogicIc(c, vcc, Circuit.GROUND, supply);
        BigChips.Pads pads = BusPads.on(ic, this, wire);
        pads.port("sel", BusPads.page(ic, pads, 1));
        pads.in("res_n", true, "/RES");
        pads.in("d", false, "D0", "D1");
        pads.port("kd", contacts(ic, code));
        pads.port("held", contacts(ic, held));
        // the strobe comes behind the code, through a resistor and a capacitor
        int early = c.addNode(), late = c.addNode();
        strobe = c.add(new Switch(vcc, early, false, CONTACT, OPEN));
        c.add(new Resistor(early, Circuit.GROUND, PULL));
        c.add(new Resistor(early, late, PULL));
        c.add(new Capacitor(late, Circuit.GROUND, 10e-9, 0));
        pads.port("kstb", ic.inverter(ic.schmitt(late), false));
        full = pads.given("full")[0];
        // ESC also has a contact on the wire that takes a processor away from whatever it does
        stop = c.add(new Switch(wire.applyAsInt("/NMI"), Circuit.GROUND, false, CONTACT, OPEN));
        ic.fet(false, pads.given("irq")[0], pads.lead("/IRQ"), ic.gnd, LogicIc.OUT_BETA);
        BusPads.answer(ic, pads);
        BigDies.Drawn die = BigDies.keyboard();
        ic.inside = c.addDie(die.die(), ic, vcc, pads.nodes(die));
    }

    /** Fills {@code of} with open contacts to the supply; returns what follows each, on the chip. */
    private int[] contacts(LogicIc ic, Switch[] of) {
        int[] in = new int[of.length];
        for (int i = 0; i < of.length; i++) {
            int wire = circuit.addNode();
            of[i] = circuit.add(new Switch(vcc, wire, false, CONTACT, OPEN));
            circuit.add(new Resistor(wire, Circuit.GROUND, PULL));
            in[i] = ic.inverter(ic.inverter(wire, true), false);
        }
        return in;
    }

    @Override
    public void tick(boolean on) {
        synchronized (waiting) {
            for (int i = 0; i < 8; i++) {
                held[i].setClosed((down >> i & 1) != 0);
            }
            if (strobe.isClosed()) {
                strobe.setClosed(false);
                stop.setClosed(false);
                return;
            }
            Integer next = waiting.peek();
            if (!on || next == null || next != ESCAPE && circuit.nodeVoltage(full) > circuit.nodeVoltage(vcc) / 2) {
                return;
            }
            waiting.poll();
            for (int i = 0; i < 7; i++) {
                code[i].setClosed((next >> i & 1) != 0);
            }
            strobe.setClosed(true);
            stop.setClosed(next == ESCAPE);
        }
    }
}
