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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The chips with a big die in them (see {@link BigDies}): a computer's. The pads, between the die and the leads, are
 * transistors of the board's circuit like any small chip's.
 */
final class BigChips {
    private BigChips() {
    }

    static boolean builds(BoardDesign.Kind kind) {
        return switch (kind) {
            case PROCESSOR, RAM, EPROM, CLOCK, SERIAL_PORT, MICROCONTROLLER -> true;
            default -> false;
        };
    }

    static LogicIc build(BoardDesign.Kind kind, Circuit c, int[] n, double supply) {
        List<String> names = List.of(kind.leadNames());
        LogicIc ic = new LogicIc(c, n[names.indexOf("VCC")], n[names.indexOf("GND")], supply);
        Pads pads = new Pads(ic, names, n);
        BigDies.Drawn die = switch (kind) {
            case PROCESSOR -> BigDies.processor();
            case RAM -> BigDies.ram(15);
            case EPROM -> BigDies.rom(15);
            case CLOCK -> BigDies.clock();
            case SERIAL_PORT -> BigDies.serial();
            case MICROCONTROLLER -> BigDies.microcontroller();
            default -> throw new IllegalArgumentException(kind.name());
        };
        switch (kind) {
            case PROCESSOR -> {
                // the die's state changes as its clock rises: as PHI2 falls, where a bus cycle begins
                pads.clock = ic.inverter(n[names.indexOf("PHI2")], false);
                pads.port("clk", ic.inverter(ic.inverter(pads.clock, true), false));
                pads.in("res_n", true, "/RES");
                pads.in("irq_n", true, "/IRQ");
                pads.in("nmi_n", true, "/NMI");
                pads.in("di", false, leads("D", 8));
                pads.out("ab", leads("A", 16));
                pads.out("sync", "SYNC");
                int we = pads.given("we")[0];
                ic.invertingBuffer(ic.inverter(ic.inverter(we, true)), n[names.indexOf("R/W")]);
                // data goes out in the half of the cycle in which PHI2 is high
                int drive = ic.nand(we, ic.inverter(pads.clock, true), true);
                pads.threeState("dout", ic.inverter(drive), drive, leads("D", 8));
            }
            case RAM, EPROM -> {
                pads.in("a", false, leads("A", 15));
                pads.in("ce_n", true, "/CE");
                pads.in("oe_n", true, "/OE");
                if (kind == BoardDesign.Kind.RAM) {
                    pads.in("we_n", true, "/WE");
                    pads.in("di", false, leads("D", 8));
                }
                pads.threeState("dout", pads.given("oe")[0], pads.given("oe_n_pad")[0], leads("D", 8));
            }
            case CLOCK -> {
                pads.pace();
                pads.out("out", "OUT");
            }
            case SERIAL_PORT -> {
                pads.pace();
                pads.in("phi2", false, "PHI2");
                pads.in("res_n", true, "/RES");
                pads.in("rw", true, "R/W");
                pads.port("sel", ic.inverter(pads.lead("/CS"), false));
                pads.in("a", false, "A0");
                pads.in("d", false, leads("D", 8));
                // (what comes in may take its time, and wander: between 1.8 and 3.2 V of 5 it stays as it was)
                pads.port("rx", ic.inverter(ic.schmitt(pads.lead("RX"), 1.5 * LogicIc.INPUT_BETA), false));
                pads.out("tx", "TX");
                int drive = ic.inverter(pads.given("q_on")[0], true);
                pads.threeState("q", ic.inverter(drive), drive, leads("D", 8));
            }
            case MICROCONTROLLER -> microcontroller(c, ic, pads);
            default -> throw new IllegalArgumentException(kind.name());
        }
        ic.inside = c.addDie(die.die(), ic, ic.vcc, pads.nodes(die));
        return ic;
    }

    // ---- the pads of a microcontroller ------------------------------------------------------------

    static final int PINS = 11;
    /** Its first pins can measure volts. */
    static final int VOLT_PINS = 4;
    /** Of the transistor that holds a pin low that nothing else drives: some 50 kilohms. */
    private static final double HOLD_LOW_BETA = 5e-6;
    /** What the ramp charges: this makes it take a thousand beats of the quick clock to the whole supply. */
    private static final double RAMP_FARADS = 44.4e-9;
    /** Of the transistor that charges it, against the one that the resistor's current goes through. */
    private static final double RAMP_BETA = LogicIc.BETA * 0.2795;

    private static final double WIDE_BETA = LogicIc.BETA * 10;

    private static void microcontroller(Circuit c, LogicIc ic, Pads pads) {
        int bias = c.addNode();
        c.add(new Capacitor(bias, ic.gnd, LogicIc.NODE_CAPACITANCE, 0));
        ic.fet(true, bias, bias, ic.vcc, LogicIc.BETA);
        ic.resistor(bias, ic.gnd, BigDies.PACE_OHMS);
        // (that resistor has all of the supply but a transistor's threshold; a second one, held at one threshold, makes up for
        // it (and, long and narrow, for a little more: transistors carry more with more across them), so that what paces the clocks
        // goes with the supply, and they hardly do)
        int one = c.addNode(), feed = c.addNode();
        ic.resistor(one, ic.gnd, BigDies.PACE_OHMS);
        ic.resistor(ic.vcc, feed, 5 * BigDies.PACE_OHMS);
        c.add(new Capacitor(feed, ic.gnd, LogicIc.NODE_CAPACITANCE, 0));
        ic.fet(false, one, feed, ic.gnd, LogicIc.BETA / 90);
        ic.fet(false, feed, bias, one, LogicIc.BETA);
        c.standsBetween(one);
        c.standsBetween(feed);
        pads.port("bias", bias);

        // it is held at its beginning until its supply has been there for some milliseconds, and so again whenever it begins afresh
        int late = c.addNode();
        c.add(new Capacitor(late, ic.gnd, 10e-9, 0));
        ic.resistor(ic.vcc, late, 1e6);
        ic.clamp(late, ic.vcc);
        ic.fet(false, pads.given("drop")[0], late, ic.gnd, LogicIc.BETA);
        int low = ic.schmitt(late, 1.5 * LogicIc.INPUT_BETA);
        pads.port("low", low);
        pads.port("res_n", ic.inverter(low, false));

        String[] names = leads("P", PINS, 1);
        int[] out = pads.given("out", PINS), dir = pads.given("dir", PINS), volts = pads.given("volts", VOLT_PINS), seen = new int[PINS];
        for (int i = 0; i < PINS; i++) {
            int lead = pads.lead(names[i]), let = ic.inverter(dir[i], true);
            ic.threeState(out[i], dir[i], let, lead);
            // held low while it is an input, but for one that is to say how many volts there are
            int hold = i < VOLT_PINS ? ic.nor(true, dir[i], volts[i]) : let;
            ic.fet(false, hold, lead, ic.gnd, HOLD_LOW_BETA);
            seen[i] = ic.inverter(ic.schmitt(lead, 1.5 * LogicIc.INPUT_BETA), false);
        }
        pads.port("pin", seen);
        pads.out("spk", "SPK");

        // Volts: a ramp goes up from nothing until it is as high as the pin. The same current that paces the clocks charges it,
        // so its time in beats is the pin's part of the supply, whatever that is and however well the resistor came out.
        int[] meter = pads.given("meter", 5);
        int chosen = ic.node(false), ramp = c.addNode();
        c.add(new Capacitor(ramp, ic.gnd, RAMP_FARADS, 0));
        // (what leaks off them; it also keeps them among what the board solves, which the comparator follows finely)
        ic.resistor(chosen, ic.gnd, 1e9);
        ic.resistor(ramp, ic.gnd, 1e9);
        for (int i = 0; i < VOLT_PINS; i++) {
            ic.transmission(pads.lead(names[i]), chosen, meter[i], ic.inverter(meter[i], true));
        }
        int rest = ic.inverter(meter[4], true), go = ic.inverter(rest, false);
        ic.fet(false, rest, ramp, ic.gnd, LogicIc.BETA);
        ic.fet(true, bias, ramp, supplied(ic, rest), RAMP_BETA);
        // what tells which is higher: up to the middle of the supply a pair that sees all that lies below, and from there on
        // one that sees all that lies above
        int sink = ic.node(false);
        ic.fet(true, bias, sink, supplied(ic, rest), LogicIc.BETA);
        ic.fet(false, sink, sink, ic.gnd, LogicIc.BETA);
        c.standsBetween(sink);
        int[] says = new int[2];
        for (int s = 0; s < 2; s++) {
            boolean p = s == 0;
            int tail = ic.node(p), left = ic.node(!p), right = ic.node(!p), rail = p ? ic.gnd : ic.vcc, high = ic.node(p);
            ic.fet(p, p ? bias : sink, tail, p ? supplied(ic, rest) : ic.gnd, LogicIc.BETA);
            ic.fet(p, chosen, left, tail, LogicIc.BETA);
            ic.fet(p, ramp, right, tail, LogicIc.BETA);
            // (these are wide, so that they need little more than their threshold: a pin near the rail leaves them no more)
            ic.fet(!p, left, left, rail, WIDE_BETA);
            ic.fet(!p, left, right, rail, WIDE_BETA);
            ic.fet(!p, right, high, rail, WIDE_BETA);
            ic.fet(p, p ? bias : sink, high, p ? supplied(ic, rest) : ic.gnd, LogicIc.BETA);
            for (int n : new int[] {tail, left, right, high}) {
                c.standsBetween(n);
            }
            says[s] = ic.inverter(high, true);
        }
        // (the second has a say only while the ramp is up there: below it, it sees nothing)
        int up = ic.inverter(ic.schmitt(ramp), false);
        int over = ic.nand(says[0], ic.nand(up, ic.inverter(says[1], false)));
        pads.port("over", ic.and(over, go));
    }

    /** What comes from the supply while {@code rest} is low. */
    private static int supplied(LogicIc ic, int rest) {
        int from = ic.node(true);
        ic.fet(true, rest, from, ic.vcc, LogicIc.BETA);
        return from;
    }

    private static String[] leads(String name, int count, int from) {
        String[] s = new String[count];
        for (int i = 0; i < count; i++) {
            s[i] = name + (i + from);
        }
        return s;
    }

    private static String[] leads(String name, int count) {
        String[] s = new String[count];
        for (int i = 0; i < count; i++) {
            s[i] = name + i;
        }
        return s;
    }

    /** Between leads and ports. */
    static final class Pads {
        final LogicIc ic;
        final List<String> names;
        final int[] lead;
        final Map<String, int[]> of = new HashMap<>();
        int clock;

        Pads(LogicIc ic, List<String> names, int[] lead) {
            this.ic = ic;
            this.names = names;
            this.lead = lead;
        }

        int lead(String name) {
            return lead[names.indexOf(name)];
        }

        void port(String port, int... nodes) {
            of.put(port, nodes);
        }

        /** An input: two inverters from the lead. */
        void in(String port, boolean high, String... leads) {
            int[] p = new int[leads.length];
            for (int i = 0; i < p.length; i++) {
                p[i] = ic.inverter(ic.inverter(lead[names.indexOf(leads[i])], !high), high);
            }
            of.put(port, p);
        }

        /** The transistor that carries the current of the resistor at SET: its gate is where those of the ring's must be. */
        void pace() {
            int set = lead("SET");
            ic.fet(true, set, set, ic.vcc, LogicIc.BETA);
            port("bias", set);
        }

        /** Nodes that the die sets. */
        int[] given(String port) {
            return of.computeIfAbsent(port, (k) -> new int[] {ic.node(false)});
        }

        int[] given(String port, int count) {
            return of.computeIfAbsent(port, (k) -> java.util.stream.IntStream.range(0, count).map(i -> ic.node(false)).toArray());
        }

        /** Outputs, each through two inverters, the second a wide one. */
        void out(String port, String... leads) {
            int[] p = new int[leads.length];
            for (int i = 0; i < p.length; i++) {
                p[i] = ic.node(false);
                ic.buffer(p[i], lead[names.indexOf(leads[i])]);
            }
            of.put(port, p);
        }

        void threeState(String port, int on, int onN, String... leads) {
            int[] p = new int[leads.length];
            for (int i = 0; i < p.length; i++) {
                p[i] = ic.node(false);
                ic.threeState(p[i], on, onN, lead[names.indexOf(leads[i])]);
            }
            of.put(port, p);
        }

        /** The nodes by the die's own order of ports. */
        int[] nodes(BigDies.Drawn die) {
            int[] all = new int[die.die().ports()];
            for (Map.Entry<String, int[]> p : die.ports().entrySet()) {
                int[] here = of.get(p.getKey());
                if (here == null || here.length != p.getValue().length) {
                    throw new IllegalStateException("port " + p.getKey());
                }
                for (int i = 0; i < here.length; i++) {
                    all[p.getValue()[i]] = here[i];
                }
            }
            return all;
        }
    }
}
