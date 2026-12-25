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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** A computer's chips wired to each other in a circuit, with their pads, their clock and their supply. */
class BigChipsTest {
    /** A circuit wired by the names of its nets. */
    static class Bench {
        final Circuit c = new Circuit();
        final Map<String, Integer> nets = new HashMap<>();
        final VoltageSource supply;
        final Resistor behind;

        Bench(double volts, double ohms) {
            c.setLatencyEnabled(false);
            c.setSparseThreshold(Board.SPARSE_THRESHOLD);
            nets.put("GND", Circuit.GROUND);
            int far = c.addNode();
            supply = c.add(new VoltageSource(Circuit.GROUND, far, volts));
            behind = c.add(new Resistor(far, net("VCC"), ohms));
            c.setStepBounds(1e-10, Double.POSITIVE_INFINITY, LogicIc.RESTART_STEP);
            c.setAdvanceIterations(LogicIc.ADVANCE_ITERATIONS);
            c.setStepTolerance(LogicIc.STEP_TOLERANCE, 0.02);
            c.setGatesApart(Map.of(net("VCC"), volts, Circuit.GROUND, 0.0));
        }

        int net(String name) {
            return nets.computeIfAbsent(name, (n) -> c.addNode());
        }

        /** A chip with its leads on nets of their own names, but for those given as {@code lead=net}. */
        LogicIc chip(BoardDesign.Kind kind, String... leads) {
            Map<String, String> on = new HashMap<>();
            for (String l : leads) {
                on.put(l.substring(0, l.indexOf('=')), l.substring(l.indexOf('=') + 1));
            }
            String[] names = kind.leadNames();
            int[] n = new int[names.length];
            for (int i = 0; i < n.length; i++) {
                n[i] = net(on.getOrDefault(names[i], names[i]));
            }
            return BigChips.builds(kind) ? BigChips.build(kind, c, n, 5) : LogicDies.build(c, kind, n, 5);
        }

        void resistor(String a, String b, double ohms) {
            c.add(new Resistor(net(a), net(b), ohms));
        }

        void capacitor(String a, String b, double farads) {
            c.add(new Capacitor(net(a), net(b), farads, 0));
        }

        double volts(String net) {
            return c.nodeVoltage(net(net));
        }

        /** On by {@code seconds}, a tick at a time. */
        long go(double seconds) {
            long steps = 0;
            for (double t = 0; t < seconds - 1e-9; t += 0.05) {
                var r = c.advance(Math.min(0.05, seconds - t), Long.MAX_VALUE);
                assertTrue(r.ok());
                steps += r.steps();
            }
            return steps;
        }
    }

    /** The whole computer: 32 KB of memory below, a program memory above, one quad NAND to tell them apart. */
    static final class Computer extends Bench {
        final LogicIc processor, ram, rom;

        Computer(double ohms, double set, int... program) {
            super(5, ohms);
            processor = chip(BoardDesign.Kind.PROCESSOR, "R/W=RW", "/RES=RES", "/IRQ=VCC", "/NMI=VCC");
            ram = chip(BoardDesign.Kind.RAM, "/CE=RAMCE", "/OE=GND", "/WE=RW");
            rom = chip(BoardDesign.Kind.EPROM, "VPP=VCC", "/CE=A15N", "/OE=GND");
            chip(BoardDesign.Kind.QUAD_NAND, "1A=A15", "1B=A15", "1Y=A15N", "2A=A15N", "2B=PHI2", "2Y=RAMCE",
                "3A=GND", "3B=GND", "3Y=NC1", "4A=GND", "4B=GND", "4Y=NC2");
            chip(BoardDesign.Kind.CLOCK, "OUT=PHI2");
            resistor("SET", "GND", set);
            resistor("RES", "VCC", 10_000);
            capacitor("RES", "GND", 100e-9);
            capacitor("VCC", "GND", 10e-6);
            byte[] rom = this.rom.inside.memory(0);
            for (int i = 0; i < program.length; i++) {
                rom[i] = (byte) program[i];
            }
            rom[0x7ffd] = (byte) 0x80;
        }

        int ram(int at) {
            return ram.inside.memory(0)[at] & 255;
        }
    }

    @Test
    void theClockGoesAsFastAsItsResistorSays() {
        for (double ohms : new double[] {10_000, 30_000, 100_000}) {
            Bench b = new Bench(5, 0.1);
            b.chip(BoardDesign.Kind.CLOCK, "OUT=PHI2");
            // a counter of the clock's falls: its twelfth stage turns over every 2048th
            b.chip(BoardDesign.Kind.RIPPLE_COUNTER, "CLK=PHI2", "RST=GND");
            b.resistor("SET", "GND", ohms);
            b.go(0.1);
            int turns = 0;
            boolean was = b.volts("Q5") > 2.5;
            double t = 0;
            for (; t < 0.2; t += 1e-4) {
                b.c.advance(1e-4, Long.MAX_VALUE);
                boolean is = b.volts("Q5") > 2.5;
                turns += is != was ? 1 : 0;
                was = is;
            }
            double hertz = turns / 2.0 * 32 / t;
            assertEquals(200e6 / ohms, hertz, 0.15 * 200e6 / ohms, "with " + ohms + " ohms");
        }
    }

    @Test
    void aComputerCounts() {
        Computer c = new Computer(0.05, 20_000,
            0xA2, 0x00, 0x86, 0x10, 0x86, 0x11, //  LDX #0  STX $10  STX $11
            0xE6, 0x10, 0xD0, 0xFC, 0xE6, 0x11, 0x4C, 0x06, 0x80); // INC $10  BNE  INC $11  JMP
        c.go(0.5);
        int n = c.ram(0x10) | c.ram(0x11) << 8;
        // ten thousand clocks a second, some eight of them a count, half a second
        assertTrue(n > 450 && n < 900, "counted to " + n);
        double amps = c.behind.current();
        assertTrue(amps > 1e-3 && amps < 0.05, "draws " + amps);
    }
}
