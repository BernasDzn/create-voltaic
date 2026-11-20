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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The logic chips: transistor-level dies that shift, load, clock and clear as their pinouts say. */
class LogicChipsTest {
    private static final double TICK = 0.05;
    private static final double VCC = 5;

    /** A board with one chip at (2, 2), a pin on every lead (VCC and GND pins on the supply leads). */
    private static final class Rig {
        final Board board;
        final Map<String, Integer> pin = new HashMap<>();

        Rig(Kind kind) {
            this(kind, "");
        }

        Rig(Kind kind, String text) {
            BoardDesign d = new BoardDesign();
            d.setSupplyVoltage(VCC);
            Part chip = new Part(kind, 2, 2, 0, 0, 0, text);
            d.addPart(chip);
            int[][] t = chip.terminals();
            String[] names = kind.leadNames();
            int in = 1, out = 1;
            for (int i = 0; i < t.length; i++) {
                String nm = names[i];
                if (nm.equals("NC")) {
                    continue;
                }
                PinKind k = nm.equals("VCC") ? PinKind.VCC : nm.equals("GND") ? PinKind.GND
                    : isOutput(kind, nm) ? PinKind.OUT : PinKind.IN;
                Pin p = d.addPin(new Pin(k, k == PinKind.IN ? in++ : k == PinKind.OUT ? out++ : 1, t[i][0], t[i][1]));
                pin.put(nm, d.pins().indexOf(p));
            }
            board = new Board(d);
            assertTrue(board.runnable(), board.problems().toString());
            board.setSupplyVoltage(VCC);
            for (String nm : names) {
                if (pin.containsKey(nm) && d.pins().get(pin.get(nm)).kind() == PinKind.IN) {
                    set(nm, false);
                }
            }
            tick();
        }

        static boolean isOutput(Kind kind, String nm) {
            return switch (kind) {
                case ADDER -> nm.startsWith("S") || nm.equals("COUT");
                case MUX -> nm.startsWith("Y");
                case PROM -> nm.startsWith("D");
                default -> nm.startsWith("Q") || nm.startsWith("/Q");
            };
        }

        void set(String name, boolean high) {
            board.setInput(pin.get(name), high ? VCC : 0);
        }

        void tick() {
            board.circuit().advance(TICK, Long.MAX_VALUE);
        }

        boolean read(String name) {
            double v = board.pinVoltage(pin.get(name));
            assertTrue(v > 0.9 * VCC || v < 0.1 * VCC, name + " undecided at " + v);
            return v > VCC / 2;
        }

        /** A clock pulse on {@code clk}: high for a tick, then low for a tick. */
        void pulse(String clk) {
            set(clk, true);
            tick();
            set(clk, false);
            tick();
        }

        int word(String prefix) {
            int w = 0;
            for (int b = 0; b < 4; b++) {
                w |= (read(prefix + (b + 1)) ? 1 : 0) << b;
            }
            return w;
        }
    }

    @Test
    void shiftRegisterLoadsShiftsAndClears() {
        Rig r = new Rig(Kind.SHIFT_REGISTER);
        // parallel load 1011 (Q1 = 1, Q2 = 1, Q3 = 0, Q4 = 1)
        int[] words = {0b1011, 0b0110, 0b1111, 0b0001};
        int before = 0;
        for (int w : words) {
            for (int b = 0; b < 4; b++) {
                r.set("P" + (b + 1), (w >> b & 1) != 0);
            }
            r.set("LOAD", true);
            r.tick();
            assertEquals(before, r.word("Q"), "nothing moves before the clock edge");
            r.pulse("CLK");
            assertEquals(w, r.word("Q"), "loaded " + Integer.toBinaryString(w));
            before = w;
        }
        // changing P without a clock changes nothing
        r.set("P1", false);
        r.tick();
        r.tick();
        assertEquals(0b0001, r.word("Q"));
        // shift: SER 1, 0, 1, 1 in; each edge moves every bit up
        r.set("LOAD", false);
        int expect = 0b0001;
        for (boolean s : new boolean[] {true, false, true, true, false}) {
            r.set("SER", s);
            r.tick();
            r.pulse("CLK");
            expect = (expect << 1 | (s ? 1 : 0)) & 0xF;
            assertEquals(expect, r.word("Q"), "after shifting in " + s);
        }
        // clear wins at once, without a clock, and holds against the clock
        r.set("CLR", true);
        r.tick();
        assertEquals(0, r.word("Q"));
        r.set("SER", true);
        r.pulse("CLK");
        assertEquals(0, r.word("Q"));
        r.set("CLR", false);
        r.tick();
        assertEquals(0, r.word("Q"));
        r.pulse("CLK");
        assertEquals(1, r.word("Q"), "shifts again once clear lets go");
    }

    @Test
    void cascadedRegistersOnOneBoardMakeEightBits() {
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(VCC);
        Part a = new Part(Kind.SHIFT_REGISTER, 1, 1, 0, 0);
        Part b = new Part(Kind.SHIFT_REGISTER, 1, 8, 0, 0);
        d.addPart(a);
        d.addPart(b);
        int[][] ta = a.terminals(), tb = b.terminals();
        // supply, clock, LOAD, CLR of both by pins on each; a's Q4 to b's SER by a pin pair tied
        // through copper is simplest as one trace path: Q4 of a is at row 1, SER of b at row 11
        Map<String, Integer> pins = new HashMap<>();
        java.util.function.BiConsumer<String, Pin> add = (n, p) -> pins.put(n, d.pins().indexOf(d.addPin(p)));
        add.accept("VCCa", new Pin(PinKind.VCC, 1, ta[13][0], ta[13][1]));
        add.accept("VCCb", new Pin(PinKind.VCC, 2, tb[13][0], tb[13][1]));
        add.accept("GNDa", new Pin(PinKind.GND, 1, ta[6][0], ta[6][1]));
        add.accept("GNDb", new Pin(PinKind.GND, 2, tb[6][0], tb[6][1]));
        add.accept("SER", new Pin(PinKind.IN, 1, ta[0][0], ta[0][1]));
        add.accept("CLKa", new Pin(PinKind.IN, 2, ta[7][0], ta[7][1]));
        add.accept("CLKb", new Pin(PinKind.IN, 3, tb[7][0], tb[7][1]));
        add.accept("LOADa", new Pin(PinKind.IN, 4, ta[5][0], ta[5][1]));
        add.accept("LOADb", new Pin(PinKind.IN, 5, tb[5][0], tb[5][1]));
        add.accept("CLRa", new Pin(PinKind.IN, 6, ta[8][0], ta[8][1]));
        add.accept("CLRb", new Pin(PinKind.IN, 7, tb[8][0], tb[8][1]));
        for (int i = 0; i < 4; i++) {
            add.accept("Qa" + (i + 1), new Pin(PinKind.OUT, i + 1, ta[12 - i][0], ta[12 - i][1]));
            add.accept("Qb" + (i + 1), new Pin(PinKind.OUT, i + 5, tb[12 - i][0], tb[12 - i][1]));
        }
        // a trace from a's Q4 (x=4, y=1) round the left edge down to b's SER (x=1, y=11)
        int[] q4 = ta[9], ser = tb[0];
        int x = q4[0], y = q4[1];
        // up to row 0, left to column 0, down to the SER row, right to SER
        d.addPart(new Part(Kind.WIRE, x, y, 3, 0));
        for (int xx = x; xx > 0; xx--) {
            d.addPart(new Part(Kind.WIRE, xx, 0, 2, 0));
        }
        for (int yy = 0; yy < ser[1]; yy++) {
            d.addPart(new Part(Kind.WIRE, 0, yy, 1, 0));
        }
        for (int xx = 0; xx < ser[0]; xx++) {
            d.addPart(new Part(Kind.WIRE, xx, ser[1], 0, 0));
        }
        Board board = new Board(d);
        assertTrue(board.runnable(), board.problems().toString());
        board.setSupplyVoltage(VCC);
        for (Pin p : d.pins()) {
            if (p.kind() == PinKind.IN) {
                board.setInput(d.pins().indexOf(p), 0);
            }
        }
        // b's GND pin is a net of its own: the outside wire grounds it
        board.setInput(pins.get("GNDb"), 0);
        board.circuit().advance(TICK, Long.MAX_VALUE);
        int pattern = 0b10110011;
        for (int i = 7; i >= 0; i--) {
            board.setInput(pins.get("SER"), (pattern >> i & 1) * VCC);
            board.circuit().advance(TICK, Long.MAX_VALUE);
            board.setInput(pins.get("CLKa"), VCC);
            board.setInput(pins.get("CLKb"), VCC);
            board.circuit().advance(TICK, Long.MAX_VALUE);
            board.setInput(pins.get("CLKa"), 0);
            board.setInput(pins.get("CLKb"), 0);
            board.circuit().advance(TICK, Long.MAX_VALUE);
        }
        int got = 0;
        for (int i = 0; i < 4; i++) {
            got |= (board.pinVoltage(pins.get("Qa" + (i + 1))) > VCC / 2 ? 1 : 0) << i;
            got |= (board.pinVoltage(pins.get("Qb" + (i + 1))) > VCC / 2 ? 1 : 0) << (i + 4);
        }
        // the first bit in has moved furthest: Q8 holds bit 7 of the pattern, Q1 bit 0
        assertEquals(pattern, got, Integer.toBinaryString(got));
    }

    @Test
    void dualFlipFlopTakesDOnTheRisingEdgeOnly() {
        Rig r = new Rig(Kind.DUAL_FLIP_FLOP);
        for (String h : new String[] {"1", "2"}) {
            r.set("D" + h, true);
            r.tick();
            assertFalse(r.read("Q" + h), "not before an edge");
            assertTrue(r.read("/Q" + h));
            r.set("CLK" + h, true);
            r.tick();
            assertTrue(r.read("Q" + h), "takes D on the rising edge");
            assertFalse(r.read("/Q" + h));
            r.set("D" + h, false);
            r.tick();
            assertTrue(r.read("Q" + h), "holds while the clock stays high");
            r.set("CLK" + h, false);
            r.tick();
            assertTrue(r.read("Q" + h), "the falling edge does nothing");
            r.set("CLR" + h, true);
            r.tick();
            assertFalse(r.read("Q" + h), "clear");
            r.set("CLR" + h, false);
            r.tick();
        }
        // the other half kept to itself: toggle half 1 as a divider by feeding /Q1 back is
        // done on a board; here check the halves are independent
        r.set("D1", true);
        r.tick();
        r.pulse("CLK1");
        assertTrue(r.read("Q1"));
        assertFalse(r.read("Q2"));
    }

    @Test
    void registerLoadsOnlyWhileEnabled() {
        Rig r = new Rig(Kind.REGISTER);
        for (int b = 0; b < 4; b++) {
            r.set("D" + (b + 1), (0b1010 >> b & 1) != 0);
        }
        r.tick();
        r.pulse("CLK");
        assertEquals(0, r.word("Q"), "EN low: holds");
        r.set("EN", true);
        r.tick();
        r.pulse("CLK");
        assertEquals(0b1010, r.word("Q"), "EN high: loads");
        r.set("EN", false);
        for (int b = 0; b < 4; b++) {
            r.set("D" + (b + 1), (0b0111 >> b & 1) != 0);
        }
        r.tick();
        for (int k = 0; k < 3; k++) {
            r.pulse("CLK");
            assertEquals(0b1010, r.word("Q"), "holds over clocks");
        }
        r.set("EN", true);
        r.tick();
        r.pulse("CLK");
        assertEquals(0b0111, r.word("Q"));
        r.set("CLR", true);
        r.tick();
        assertEquals(0, r.word("Q"), "clear");
    }

    @Test
    void adderAddsEveryPair() {
        Rig r = new Rig(Kind.ADDER);
        for (int a = 0; a < 16; a++) {
            for (int b = 0; b < 16; b += 3) {
                for (int cin = 0; cin < 2; cin++) {
                    for (int i = 0; i < 4; i++) {
                        r.set("A" + (i + 1), (a >> i & 1) != 0);
                        r.set("B" + (i + 1), (b >> i & 1) != 0);
                    }
                    r.set("CIN", cin != 0);
                    r.tick();
                    int sum = r.word("S") | (r.read("COUT") ? 16 : 0);
                    assertEquals(a + b + cin, sum, a + " + " + b + " + " + cin);
                }
            }
        }
    }

    @Test
    void muxPicksBOnSelect() {
        Rig r = new Rig(Kind.MUX);
        for (int i = 0; i < 4; i++) {
            r.set("A" + (i + 1), (0b0110 >> i & 1) != 0);
            r.set("B" + (i + 1), (0b1100 >> i & 1) != 0);
        }
        r.tick();
        assertEquals(0b0110, r.word("Y"));
        r.set("SEL", true);
        r.tick();
        assertEquals(0b1100, r.word("Y"));
    }

    @Test
    void promReadsItsProgram() {
        String program = "0123456789ABCDEFFEDCBA9876543210";
        Rig r = new Rig(Kind.PROM, program);
        int[] words = LogicIc.program(program);
        for (int a = 0; a < 16; a++) {
            for (int i = 0; i < 4; i++) {
                r.set("A" + i, (a >> i & 1) != 0);
            }
            r.tick();
            int d = 0;
            for (int b = 0; b < 8; b++) {
                d |= (r.read("D" + b) ? 1 : 0) << b;
            }
            assertEquals(words[a], d, "word " + a);
        }
    }

    @Test
    void aChipOnTooHighASupplyFailsShorted() {
        Rig r = new Rig(Kind.DUAL_FLIP_FLOP);
        r.board.setSupplyVoltage(24);
        r.tick();
        assertTrue(r.board.partFailed(0));
    }

    @Test
    void anOutputPinOnABoardWithChipsFollowsItsNet() {
        // a diode from IN 1 onto a net with 10k to ground and an OUT pin; a chip elsewhere
        // turns latency on. The OUT pin's node sits behind one ohm: holding it at rest once
        // pinned the net at 4.5 V after IN 1 fell
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(VCC);
        d.addPin(new Pin(PinKind.VCC, 1, 0, 0));
        d.addPin(new Pin(PinKind.GND, 1, 0, 5));
        int in = d.pins().indexOf(d.addPin(new Pin(PinKind.IN, 1, 2, 0)));
        d.addPart(new Part(Kind.DIODE, 2, 0, 1, 0));
        d.addPart(new Part(Kind.RESISTOR, 2, 1, 1, 10e3));
        for (int y = 2; y < 5; y++) {
            d.addPart(new Part(Kind.WIRE, 2, y, 1, 0));
        }
        d.addPart(new Part(Kind.WIRE, 1, 5, 0, 0));
        d.addPart(new Part(Kind.WIRE, 0, 5, 0, 0));
        d.addPart(new Part(Kind.WIRE, 2, 1, 0, 0));
        int out = d.pins().indexOf(d.addPin(new Pin(PinKind.OUT, 1, 3, 1)));
        d.addPart(new Part(Kind.SHIFT_REGISTER, 6, 6, 0, 0));
        Board b = new Board(d);
        b.setSupplyVoltage(VCC);
        for (int t = 0; t < 20; t++) {
            b.setInput(in, t >= 5 && t < 10 ? VCC : 0);
            b.circuit().advance(TICK, Long.MAX_VALUE);
            double v = b.pinVoltage(out);
            if (t >= 7 && t < 10) {
                assertTrue(v > 4, "high at " + t + ": " + v);
            } else if (t >= 11) {
                assertTrue(Math.abs(v) < 0.1, "falls with IN 1 at " + t + ": " + v);
            }
        }
    }
}
