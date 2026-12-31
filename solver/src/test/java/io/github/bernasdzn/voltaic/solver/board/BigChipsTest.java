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
        final Circuit c;
        final Map<String, Integer> nets;
        final VoltageSource supply;
        final Resistor behind;
        LogicIc ic;

        /** What {@code other} stands on, to put more on it; null for one of 5 V. */
        Bench(Bench other) {
            this(5, 0.1, other);
        }

        Bench(double volts, double ohms) {
            this(volts, ohms, null);
        }

        private Bench(double volts, double ohms, Bench other) {
            c = other == null ? new Circuit() : other.c;
            nets = other == null ? new HashMap<>() : other.nets;
            if (other != null) {
                supply = other.supply;
                behind = other.behind;
                return;
            }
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
            return BigChips.builds(kind) ? BigChips.build(kind, c, n, 5) : LogicDies.build(c, kind, n, 5, "");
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

    /** Memories that are chosen for good, so that they come on with a row of theirs open; written and read by hand. */
    @Test
    void memoriesComeOnChosen() {
        for (BoardDesign.Kind kind : new BoardDesign.Kind[] {BoardDesign.Kind.RAM, BoardDesign.Kind.EPROM}) {
            for (int first : new int[] {0, 3}) {
                Bench b = new Bench(5, 0.05);
                Map<String, VoltageSource> held = new HashMap<>();
                for (String lead : new String[] {"A0", "A1", "IN", "/WE"}) {
                    int far = b.c.addNode();
                    held.put(lead, b.c.add(new VoltageSource(Circuit.GROUND, far, 0)));
                    b.c.add(new Resistor(far, b.net(lead), 100));
                }
                String[] on = new String[kind == BoardDesign.Kind.RAM ? 15 : 16];
                for (int i = 2; i < 15; i++) {
                    on[i - 2] = "A" + i + "=GND";
                }
                on[13] = "/CE=GND";
                on[14] = "/OE=GND";
                boolean ram = kind == BoardDesign.Kind.RAM;
                if (!ram) {
                    on[15] = "VPP=VCC";
                }
                byte[] cells = b.chip(kind, on).inside.memory(0);
                java.util.function.BiConsumer<String, Integer> set = (lead, v) -> {
                    held.get(lead).setVoltage(v * 5);
                    for (int i = 0; i < 4; i++) {
                        assertTrue(b.c.advance(1e-5, Long.MAX_VALUE).ok());
                    }
                };
                held.get("/WE").setVoltage(5);
                held.get("A0").setVoltage((first & 1) * 5);
                held.get("A1").setVoltage((first >> 1) * 5);
                b.go(0.05);
                if (ram) {
                    b.resistor("IN", "D0", 10_000);
                }
                for (int round = 0; round < 2 && ram; round++) {
                    for (int at = 0; at < 4; at++) {
                        set.accept("A0", at & 1);
                        set.accept("A1", at >> 1);
                        set.accept("IN", at % 3 == round ? 1 : 0);
                        set.accept("/WE", 0);
                        set.accept("/WE", 1);
                    }
                    for (int at = 0; at < 4; at++) {
                        set.accept("IN", at % 3 == round ? 0 : 1);
                        set.accept("A0", at & 1);
                        set.accept("A1", at >> 1);
                        assertEquals(at % 3 == round, b.volts("D0") > 2.5, "from " + first + ", round " + round + ", at " + at);
                    }
                }
                for (int at = 0; at < 4 && !ram; at++) {
                    cells[at] = (byte) (0x35 * (at + 1));
                }
                for (int at : new int[] {1, 2, 0, 3}) {
                    set.accept("A0", at & 1);
                    set.accept("A1", at >> 1);
                    for (int i = 0; i < 8; i++) {
                        assertEquals(cells[at] >> i & 1, b.volts("D" + i) > 2.5 ? 1 : 0, kind + " from " + first + ": D" + i + " at " + at);
                    }
                }
            }
        }
    }

    /**
     * A gate with one input on a memory's lead and one on a resistor, so that it is solved in steps while the memory goes
     * from edge to edge. Whenever the memory's edge comes, also right at the end of one of the gate's steps, it sees it.
     */
    @Test
    void aGateBesideAMemorySeesEveryEdge() {
        Bench b = new Bench(5, 0.05);
        int far = b.c.addNode();
        VoltageSource address = b.c.add(new VoltageSource(Circuit.GROUND, far, 0));
        b.c.add(new Resistor(far, b.net("A0"), 100));
        String[] on = new String[17];
        for (int i = 1; i < 15; i++) {
            on[i - 1] = "A" + i + "=GND";
        }
        on[14] = "/CE=GND";
        on[15] = "/OE=GND";
        on[16] = "VPP=VCC";
        b.chip(BoardDesign.Kind.EPROM, on).inside.memory(0)[1] = 1;
        b.chip(BoardDesign.Kind.TRIPLE_NAND3, "1A=D0", "1B=UP", "1C=UP", "1Y=Y", "2A=Y", "2B=Y", "2C=Y", "2Y=Z", "3A=GND", "3B=GND", "3C=GND");
        b.resistor("UP", "VCC", 10_000);
        b.go(0.05);
        java.util.function.BiConsumer<Double, Double> go = (volts, seconds) -> {
            address.setVoltage(volts);
            b.c.discontinuity();
            assertTrue(b.c.advance(seconds, Long.MAX_VALUE).ok());
        };
        int late = 0;
        for (int i = 0; i < 600; i++) {
            go.accept(5.0, 2e-6 + i * 3e-9);
            assertTrue(b.volts("D0") > 4 && b.volts("Y") < 1);
            go.accept(0.0, 1e-6);
            assertTrue(b.volts("D0") < 1);
            late += b.volts("Y") < 4 ? 1 : 0;
            go.accept(0.0, 5e-6);
        }
        assertEquals(0, late, "edges it was late to see");
    }

    /** A serial port's leads, held by hand: what a processor does with it a cycle at a time. */
    static final class Port extends Bench {
        final String name;
        private final Map<String, VoltageSource> held;

        Port(Port beside, String name, double set, String rx) {
            super(beside);
            this.name = name;
            held = beside == null ? new HashMap<>() : beside.held;
            String[] own = {"D0", "D1", "D2", "D3", "D4", "D5", "D6", "D7", "A0", "R/W", "/CS", "PHI2", "/RES"};
            for (String lead : own) {
                int far = c.addNode();
                held.put(name + lead, c.add(new VoltageSource(Circuit.GROUND, far, lead.startsWith("/") || lead.equals("R/W") ? 5 : 0)));
                c.add(new Resistor(far, net(name + lead), lead.startsWith("D") ? 10_000 : 100)); // (its own outputs win)
            }
            String[] on = new String[own.length + 3];
            for (int i = 0; i < own.length; i++) {
                on[i] = own[i] + "=" + name + own[i];
            }
            on[own.length] = "SET=" + name + "SET";
            on[own.length + 1] = "TX=" + name + "TX";
            on[own.length + 2] = "RX=" + rx;
            chip(BoardDesign.Kind.SERIAL_PORT, on);
            resistor(name + "SET", "GND", set);
        }

        void lead(String lead, boolean high) {
            held.get(name + lead).setVoltage(high ? 5 : 0);
        }

        void wait(double seconds) {
            for (int i = 0; i < 4; i++) { // (the chip hears of a lead that moved when the step that moved it is over)
                assertTrue(c.advance(seconds / 4, Long.MAX_VALUE).ok());
            }
        }

        void write(int at, int value) {
            for (int i = 0; i < 8; i++) {
                lead("D" + i, (value >> i & 1) != 0);
            }
            lead("A0", at != 0);
            lead("R/W", false);
            lead("/CS", false);
            wait(1e-5);
            lead("PHI2", true);
            wait(5e-5);
            lead("PHI2", false);
            wait(1e-5);
            lead("/CS", true);
            lead("R/W", true);
            wait(1e-5);
        }

        int read(int at) {
            lead("A0", at != 0);
            lead("/CS", false);
            wait(1e-5);
            lead("PHI2", true);
            wait(5e-5);
            int value = 0;
            for (int i = 0; i < 8; i++) {
                value |= volts(name + "D" + i) > 2.5 ? 1 << i : 0;
            }
            lead("PHI2", false);
            wait(1e-5);
            lead("/CS", true);
            wait(1e-5);
            return value;
        }

        void reset() {
            lead("/RES", false);
            for (int i = 0; i < 100; i++) { // (its clock goes on meanwhile, as on any bus)
                lead("PHI2", i % 2 == 0);
                wait(1e-4);
            }
            lead("/RES", true);
            wait(1e-3);
        }

        /** Waits for a bit of its state. */
        void until(int bit, String what) {
            for (int i = 0; i < 200; i++) {
                if ((read(1) >> bit & 1) != 0) {
                    return;
                }
                wait(1e-3);
            }
            throw new AssertionError("never " + what);
        }
    }

    /** One port sends to another whose clock is not the same, over a wire that turns everything round. */
    @Test
    void aSerialPortHearsAnother() {
        for (double set : new double[] {33_000, 39_000, 46_000}) {
            Port from = new Port(null, "S.", 39_000, "GND"), to = new Port(from, "R.", set, "OVER");
            from.chip(BoardDesign.Kind.QUAD_NAND, "1A=S.TX", "1B=S.TX", "1Y=OVER", "2A=GND", "2B=GND", "2Y=NC2",
                "3A=GND", "3B=GND", "3Y=NC3", "4A=GND", "4B=GND", "4Y=NC4");
            from.reset();
            to.reset();
            assertEquals(0b0110_0000, from.read(1), "room for a byte, and all is out");
            assertEquals(0, to.read(1) & 0b1000_1011, "nothing has come, and it isn't listening");
            to.write(1, 1);
            from.write(1, 2);
            from.wait(0.02);
            assertEquals(0b1001, to.read(1) & 0b1000_1011, "it hears the ones between bytes, and takes them for nothing else");
            int[] bytes = {0x00, 0xFF, 0x55, 0xA6, 0x01, 0x80};
            for (int b : bytes) {
                from.until(6, "room for another");
                from.write(0, b);
                // (a byte is on its way while the next one is written)
                if (b != bytes[0]) {
                    to.until(7, "a byte");
                    assertEquals(bytes[java.util.stream.IntStream.range(0, 6).filter(i -> bytes[i] == b).findFirst().getAsInt() - 1],
                        to.read(0), "with " + set + " ohms");
                    assertEquals(0, to.read(1) >> 7, "it was taken");
                }
            }
            to.until(7, "the last byte");
            assertEquals(0x80, to.read(0));
            from.until(5, "rid of it all");
            from.write(1, 0);
            from.wait(0.02);
            assertEquals(1, to.read(1) & 0b1000_1011, "silence");
        }
    }
}
