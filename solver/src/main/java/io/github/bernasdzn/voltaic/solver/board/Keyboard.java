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
import io.github.bernasdzn.voltaic.solver.Element;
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
    /** How long a key is down, and how long none is before the next, seconds: many times what the strobe's delay takes. */
    private static final double STROKE = 1e-3;
    /** How soon after a key it is looked whether the machine has read it, and how long is waited at most to look again, seconds. */
    private static final double SOON = 2e-3, SELDOM = 50e-3;

    private final Switch[] code = new Switch[7], held = new Switch[8];
    private Switch strobe, stop;
    private Circuit circuit;
    private int full, vcc;
    /** Struck and not yet taken: each key waits until the machine has read the one before. */
    private final ArrayDeque<Integer> waiting = new ArrayDeque<>();
    private int down;
    private Fingers fingers;
    private boolean on;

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
        fingers = c.add(new Fingers());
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
        this.on = on;
        synchronized (waiting) {
            for (int i = 0; i < 8; i++) {
                held[i].setClosed((down >> i & 1) != 0);
            }
            if (!waiting.isEmpty()) {
                fingers.start();
            }
        }
    }

    /**
     * What strikes the keys, in the circuit's own time: an advance of it can be a whole tick or, on a busy server, next to
     * none of one, and a key has to be down for as long either way.
     */
    private final class Fingers extends Element {
        /** When they next do something, or never. */
        private double at = Double.POSITIVE_INFINITY;
        private double patience = SOON;

        Fingers() {
            super(vcc, Circuit.GROUND);
        }

        void start() {
            if (at == Double.POSITIVE_INFINITY) {
                at = circuit.time() + STROKE;
            }
        }

        @Override
        public double current() {
            return 0;
        }

        @Override
        protected double nextBreakpoint(double time) {
            return at > time ? at : Double.POSITIVE_INFINITY;
        }

        @Override
        protected void stepFinished(double dt) {
            double t = stepTime();
            if (t >= at - 1e-12) {
                at = t + move();
            }
        }

        /** Does what is next; returns how long to wait after it. */
        private double move() {
            if (strobe.isClosed()) {
                strobe.setClosed(false);
                stop.setClosed(false);
                return STROKE;
            }
            synchronized (waiting) {
                Integer next = waiting.peek();
                if (next == null || !on) {
                    patience = SOON;
                    return Double.POSITIVE_INFINITY;
                }
                if (next != ESCAPE && circuit.voltageNow(full) > circuit.nodeVoltage(vcc) / 2) {
                    double wait = patience;
                    patience = Math.min(SELDOM, 1.5 * patience);
                    return wait;
                }
                patience = SOON;
                waiting.poll();
                for (int i = 0; i < 7; i++) {
                    code[i].setClosed((next >> i & 1) != 0);
                }
                strobe.setClosed(true);
                stop.setClosed(next == ESCAPE);
                return STROKE;
            }
        }
    }
}
