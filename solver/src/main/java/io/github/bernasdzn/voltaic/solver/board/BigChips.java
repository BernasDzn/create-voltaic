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
            case PROCESSOR, RAM, EPROM, CLOCK, SERIAL_PORT -> true;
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
            default -> throw new IllegalArgumentException(kind.name());
        }
        ic.inside = c.addDie(die.die(), ic, ic.vcc, pads.nodes(die));
        return ic;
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
