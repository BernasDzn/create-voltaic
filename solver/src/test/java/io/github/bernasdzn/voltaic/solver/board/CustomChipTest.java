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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** A player's own chips: drawn on a sheet, tried there, and put on a board. */
class CustomChipTest {
    /** How a chip is tried: on its own sheet, or in its package on a board. */
    enum Where { SHEET, BOARD }

    static final class Rig {
        final Board board;
        private final List<Pin> pads;
        private final double volts;

        Rig(BoardDesign sheet, Where where) {
            volts = sheet.supplyVoltage();
            pads = sheet.pins();
            BoardDesign d = sheet;
            if (where == Where.BOARD) {
                ChipDesign chip = ChipDesign.of(ChipDesign.pack(sheet));
                assertNotNull(chip);
                assertTrue(chip.isSound());
                d = new BoardDesign();
                d.setSupplyVoltage(volts);
                Part p = new Part(chip.kind(), 1, 1, 0, 0, 0, ChipDesign.pack(sheet));
                assertTrue(d.holds(p));
                d.addPart(p);
                for (int i = 0; i < pads.size(); i++) {
                    for (int k = 0; k < chip.padOfLead().length; k++) {
                        if (chip.padOfLead()[k] == i) {
                            Pin pad = pads.get(i);
                            d.addPin(new Pin(pad.kind(), pad.index(), p.terminals()[k][0], p.terminals()[k][1], 0, pad.name()));
                        }
                    }
                }
            }
            board = new Board(d);
            assertTrue(board.runnable(), board.problems().toString());
            board.setSupplyVoltage(volts);
            for (int i = 0; i < pads.size(); i++) {
                if (pads.get(i).kind() == PinKind.IN) {
                    board.setInput(i, 0);
                }
            }
            tick();
        }

        int pin(String name) {
            for (int i = 0; i < pads.size(); i++) {
                if (pads.get(i).name().equals(name)) {
                    return i;
                }
            }
            throw new IllegalArgumentException(name);
        }

        Rig set(String name, boolean high) {
            board.setInput(pin(name), high ? volts : 0);
            return this;
        }

        Rig tick() {
            board.circuit().advance(0.05, Long.MAX_VALUE);
            return this;
        }

        Rig pulse(String name) {
            return set(name, true).tick().set(name, false).tick();
        }

        boolean read(String name) {
            double v = board.pinVoltage(pin(name));
            assertTrue(v > 0.9 * volts || v < 0.1 * volts, name + " undecided at " + v);
            return v > volts / 2;
        }

        int number(String prefix, int bits) {
            int n = 0;
            for (int b = 0; b < bits; b++) {
                n |= (read(prefix + b) ? 1 : 0) << b;
            }
            return n;
        }

        void number(String prefix, int bits, int n) {
            for (int b = 0; b < bits; b++) {
                set(prefix + b, (n >> b & 1) != 0);
            }
        }
    }

    static SheetMaker powered(String name) {
        return new SheetMaker(name).pad(PinKind.VCC, "VCC", 16, 0).pad(PinKind.GND, "GND", 16, 31);
    }

    /** Every cell of gates against its table, with its inputs on pads. */
    @ParameterizedTest
    @EnumSource(Where.class)
    void gatesDoWhatTheirTransistorsDo(Where where) {
        Object[][] table = {{Kind.CELL_NOT, 0b01}, {Kind.CELL_BUFFER, 0b10}, {Kind.CELL_SCHMITT, 0b01}, {Kind.CELL_NAND, 0b0111},
            {Kind.CELL_NOR, 0b0001}, {Kind.CELL_AND, 0b1000}, {Kind.CELL_OR, 0b1110}, {Kind.CELL_XOR, 0b0110},
            {Kind.CELL_NAND3, 0b01111111}, {Kind.CELL_NOR3, 0b00000001}, {Kind.CELL_MUX, 0b11001010}, {Kind.CELL_ADDER, 0b10010110}};
        SheetMaker s = powered("GATES");
        String[] in = {"A", "B", "C"};
        for (int i = 0; i < 3; i++) {
            s.pad(PinKind.IN, in[i], 0, 8 + 6 * i);
        }
        int k = 0;
        for (Object[] row : table) {
            Kind kind = (Kind) row[0];
            String[] leads = kind.leadNames();
            int x = 4 + k % 4 * 7, y = 4 + k / 4 * 8;
            s.part("g" + k, kind, x, y);
            s.pad(PinKind.OUT, "Y" + k, 31, 2 + 2 * k);
            int outs = kind == Kind.CELL_ADDER ? 2 : 1;
            for (int i = 0; i < leads.length - outs; i++) {
                s.join(in[i], "g" + k + "." + leads[i]);
            }
            s.join("Y" + k, "g" + k + "." + leads[leads.length - outs]);
            k++;
        }
        Rig r = new Rig(s.route(), where);
        for (int a = 0; a < 8; a++) {
            r.set("A", (a & 1) != 0).set("B", (a & 2) != 0).set("C", (a & 4) != 0).tick();
            for (int i = 0; i < table.length; i++) {
                int inputs = ((Kind) table[i][0]).leads() - (table[i][0] == Kind.CELL_ADDER ? 2 : 1);
                assertEquals(((int) table[i][1] >> (a & (1 << inputs) - 1) & 1) != 0, r.read("Y" + i), table[i][0] + " of " + a);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Where.class)
    void storesAndSwitches(Where where) {
        SheetMaker s = powered("STORES").pad(PinKind.IN, "D", 0, 5).pad(PinKind.IN, "CK", 0, 10).pad(PinKind.IN, "EN", 0, 15)
            .pad(PinKind.IN, "EN2", 0, 20).pad(PinKind.IN, "R", 0, 25)
            .part("ff", Kind.CELL_FLIP_FLOP, 6, 4).part("la", Kind.CELL_LATCH, 6, 12).part("t1", Kind.CELL_TRISTATE, 6, 18)
            .part("t2", Kind.CELL_TRISTATE, 6, 22).part("sw", Kind.CELL_SWITCH, 14, 20).part("n1", Kind.CELL_NAND, 20, 4)
            .part("n2", Kind.CELL_NAND, 20, 10).part("inv", Kind.CELL_NOT, 14, 26)
            .pad(PinKind.OUT, "Q", 31, 4).pad(PinKind.OUT, "QN", 31, 6).pad(PinKind.OUT, "L", 31, 12).pad(PinKind.OUT, "BUS", 31, 18)
            .pad(PinKind.OUT, "SW", 31, 22).pad(PinKind.OUT, "RS", 31, 26);
        s.join("D", "ff.D", "la.D", "t1.A").join("CK", "ff.CLK").join("ff.Q", "Q").join("ff./Q", "QN").join("EN", "la.EN", "t1.EN")
            .join("la.Q", "L").join("EN2", "t2.EN", "sw.EN").join("ff.Q", "t2.A").join("t1.Y", "t2.Y", "BUS", "sw.A").join("sw.B", "SW")
            .join("R", "ff.CLR", "inv.A").join("inv.Y", "n1.A").join("CK", "n2.A").join("n1.Y", "n2.B").join("n2.Y", "n1.B").join("n1.Y", "RS");
        Rig r = new Rig(s.route(), where);
        assertFalse(r.read("Q"));
        r.set("D", true).tick();
        assertFalse(r.read("Q"));
        r.pulse("CK");
        assertTrue(r.read("Q"));
        assertFalse(r.read("QN"));
        r.set("D", false).tick();
        assertTrue(r.read("Q"));
        r.set("D", true).set("EN", true).tick();
        assertTrue(r.read("L"));
        assertTrue(r.read("BUS"));
        r.set("EN", false).tick().set("D", false).tick();
        assertTrue(r.read("L"));
        r.pulse("CK");
        assertFalse(r.read("Q"));
        r.set("D", true).tick().pulse("CK").set("D", false).set("EN2", true).tick();
        assertTrue(r.read("BUS"));
        assertTrue(r.read("SW"));
        r.set("R", true).tick();
        assertFalse(r.read("Q"));
        assertTrue(r.read("RS"));
        r.set("CK", true).tick().set("R", false).tick();
        assertTrue(r.read("RS"), "a latch of two gates holds what it was set to");
        r.set("CK", false).tick().set("CK", true).tick();
        assertFalse(r.read("RS"), "and what it was cleared to");
    }

    /** A counter of {@code bits} from flip-flops and half adders. */
    static BoardDesign counter(int bits) {
        return counter(bits, false);
    }

    /** @param buffered whether its pads have buffers of their own, so that nothing else on it ever meets the outside */
    static BoardDesign counter(int bits, boolean buffered) {
        SheetMaker s = powered("COUNT").pad(PinKind.IN, "CK", 0, 16).pad(PinKind.IN, "R", 0, 20);
        for (int b = 0; b < bits; b++) {
            int x = 3 + b % 4 * 7, y = 3 + b / 4 * 13;
            s.part("ff" + b, Kind.CELL_FLIP_FLOP, x, y).part("x" + b, Kind.CELL_XOR, x, y + 4).part("a" + b, Kind.CELL_AND, x + 3, y + 7);
            s.pad(PinKind.OUT, "Q" + b, b < bits / 2 ? 3 + 3 * b : 3 + 3 * (b - bits / 2), b < bits / 2 ? 0 : 31);
            s.join("CK", "ff" + b + ".CLK").join("R", "ff" + b + ".CLR").join("ff" + b + ".Q", buffered ? "b" + b + ".A" : "Q" + b, "x" + b + ".A", "a" + b + ".A")
                .join("x" + b + ".Y", "ff" + b + ".D");
            if (buffered) {
                s.part("b" + b, Kind.CELL_BUFFER, x, y + 9).join("b" + b + ".Y", "Q" + b);
            }
            s.join(b == 0 ? "VCC" : "a" + (b - 1) + ".Y", "x" + b + ".B", "a" + b + ".B");
        }
        return s.route();
    }

    @ParameterizedTest
    @EnumSource(Where.class)
    void aCounterCounts(Where where) {
        counts(where, false);
        counts(where, true);
    }

    private static void counts(Where where, boolean buffered) {
        BoardDesign d = counter(8, buffered);
        ChipDesign chip = ChipDesign.sheet(d);
        assertTrue(chip.transistors() > ChipDesign.MANY, chip.transistors() + " transistors");
        assertEquals(buffered, chip.core() != null);
        Rig r = new Rig(d, where);
        long start = System.nanoTime();
        for (int n = 1; n < 40; n++) {
            r.pulse("CK");
            assertEquals(n, r.number("Q", 8));
        }
        System.out.println(where + " counter: " + chip.transistors() + " transistors, " + (System.nanoTime() - start) / 39e6 + " ms a count, core "
            + (chip.core() == null ? "none" : chip.core().die().transistors()) + ", " + ChipDesign.pack(d).length() + " characters");
        r.set("R", true).tick();
        assertEquals(0, r.number("Q", 8));
    }

    /** What isn't a gate: a relaxation oscillator of a Schmitt trigger, a resistor and a capacitor, and a common-emitter stage. */
    @ParameterizedTest
    @EnumSource(Where.class)
    void resistorsAndCapacitorsOnTheDie(Where where) {
        SheetMaker s = powered("OSC").pad(PinKind.OUT, "Y", 31, 10).pad(PinKind.OUT, "C", 31, 20).pad(PinKind.IN, "B", 0, 20)
            .part("st", Kind.CELL_SCHMITT, 8, 6).part("r", new Part(Kind.RESISTOR, 8, 9, 0, 10e6)).part("c", new Part(Kind.CAPACITOR, 5, 12, 1, 10e-9))
            .part("buf", Kind.CELL_BUFFER, 16, 6).part("q", Kind.NPN, 12, 20).part("rb", new Part(Kind.RESISTOR, 4, 20, 0, 100e3))
            .part("rc", new Part(Kind.RESISTOR, 20, 16, 0, 4700));
        s.join("st.Y", "r.2", "buf.A").join("st.A", "r.1", "c.1").join("c.2", "GND").join("buf.Y", "Y").join("B", "rb.1").join("rb.2", "q.B")
            .join("q.C", "rc.1", "C").join("rc.2", "VCC").join("q.E", "GND");
        Rig r = new Rig(s.route(), where);
        int edges = 0;
        boolean was = false;
        for (int i = 0; i < 400; i++) {
            r.board.circuit().advance(0.005, Long.MAX_VALUE);
            boolean now = r.board.pinVoltage(r.pin("Y")) > 2.5;
            edges += now != was ? 1 : 0;
            was = now;
        }
        // 100 ms of time constant between thresholds of about 2 and 3 volts: some 12 swings a second
        assertTrue(edges > 30 && edges < 80, edges + " edges in two seconds");
        assertTrue(r.board.pinVoltage(r.pin("C")) > 4.9);
        r.set("B", true).tick();
        assertTrue(r.board.pinVoltage(r.pin("C")) < 0.3);
        assertFalse(where == Where.SHEET ? r.board.chipFailed() : r.board.partFailed(0));
    }

    /** A chip as a block of another, fed by the rails under it, and a ready-made chip's circuit beside it. */
    @ParameterizedTest
    @EnumSource(Where.class)
    void chipsWithinChips(Where where) {
        SheetMaker half = powered("HALF").pad(PinKind.IN, "A", 0, 10).pad(PinKind.IN, "B", 0, 20).pad(PinKind.OUT, "S", 31, 10)
            .pad(PinKind.OUT, "C", 31, 20).part("x", Kind.CELL_XOR, 10, 8).part("a", Kind.CELL_AND, 10, 18);
        half.join("A", "x.A", "a.A").join("B", "x.B", "a.B").join("x.Y", "S").join("a.Y", "C");
        String text = ChipDesign.pack(half.route());
        ChipDesign block = ChipDesign.of(text);
        assertEquals(Kind.CUSTOM_8, block.kind());
        assertEquals("HALF", new Part(block.kind(), 0, 0, 0, 0, 0, text).marking());
        SheetMaker s = powered("FULL").pad(PinKind.IN, "A", 0, 8).pad(PinKind.IN, "B", 0, 16).pad(PinKind.IN, "CI", 0, 24)
            .pad(PinKind.OUT, "S", 31, 8).pad(PinKind.OUT, "CO", 31, 24).pad(PinKind.OUT, "N", 31, 28)
            .part("h1", new Part(block.kind(), 6, 8, 0, 0, 0, text)).part("h2", new Part(block.kind(), 16, 8, 0, 0, 0, text))
            .part("or", Kind.CELL_OR, 22, 20).part("nand", Kind.QUAD_NAND, 6, 20);
        s.join("A", "h1.A").join("B", "h1.B").join("h1.S", "h2.A").join("CI", "h2.B").join("h2.S", "S").join("h1.C", "or.A").join("h2.C", "or.B")
            .join("or.Y", "CO").join("A", "nand.1A").join("B", "nand.1B").join("nand.1Y", "N");
        Rig r = new Rig(s.route(), where);
        for (int a = 0; a < 8; a++) {
            r.set("A", (a & 1) != 0).set("B", (a & 2) != 0).set("CI", (a & 4) != 0).tick();
            int sum = Integer.bitCount(a);
            assertEquals((sum & 1) != 0, r.read("S"));
            assertEquals(sum > 1, r.read("CO"));
            assertEquals((a & 3) != 3, r.read("N"));
        }
    }

    /** Three inverters in a row go round and round, on a small die and on a big one, and the server gets on with its time. */
    @Test
    void ringsRing() {
        for (int more : new int[] {0, 1}) {
            SheetMaker s = powered("RING").pad(PinKind.OUT, "Y", 31, 10).part("a", Kind.CELL_NAND, 4, 4).part("b", Kind.CELL_NOT, 10, 4)
                .part("c", Kind.CELL_NOT, 16, 4).part("y", Kind.CELL_BUFFER, 22, 8).pad(PinKind.IN, "GO", 0, 6);
            s.join("GO", "a.A").join("a.Y", "b.A").join("b.Y", "c.A").join("c.Y", "a.B", "y.A").join("y.Y", "Y");
            if (more > 0) {
                for (int i = 0; i < 2; i++) {
                    s.part("big" + i, Kind.COUNTER_4BIT, 4, 14 + 6 * i);
                }
                s.join("GO", "big0.CLK", "big1.CLK");
            }
            ChipDesign chip = ChipDesign.sheet(s.route());
            Rig r = new Rig(s.sheet, Where.BOARD);
            r.set("GO", true);
            long start = System.nanoTime();
            int edges = 0;
            boolean was = false;
            for (int i = 0; i < 2000; i++) {
                r.board.circuit().advance(10e-9, Long.MAX_VALUE);
                boolean now = r.board.pinVoltage(r.pin("Y")) > 2.5;
                edges += now != was ? 1 : 0;
                was = now;
            }
            double spent = (System.nanoTime() - start) / 1e6;
            System.out.println("ring: core " + (chip.core() != null) + ", " + edges + " edges in 20 us, " + spent + " ms");
            assertTrue(edges > 20, edges + " edges");
            long at = System.nanoTime();
            r.board.circuit().advance(0.05, 5_000_000);
            assertTrue(System.nanoTime() - at < 500_000_000L, "stops when its time is up");
        }
    }

    @Test
    void sheetsPackAndComeBack() {
        BoardDesign d = counter(8);
        BoardDesign back = ChipDesign.of(ChipDesign.pack(d)).design();
        assertEquals(d.encode(), back.encode());
        assertTrue(back.isDie());
        assertTrue(d.sameLayout(back));
        assertNull(ChipDesign.of("nonsense"));
        assertNull(ChipDesign.of(ChipDesign.pack(new BoardDesign())));
        // a chip on a board is part of its text, and of what makes two boards alike
        BoardDesign board = new BoardDesign(), other = new BoardDesign();
        board.addPart(new Part(Kind.CUSTOM_14, 1, 1, 0, 0, 0, ChipDesign.pack(d)));
        other.addPart(new Part(Kind.CUSTOM_14, 1, 1, 0, 0, 0, ChipDesign.pack(counter(4))));
        assertEquals(board.encode(), BoardDesign.decode(board.encode()).encode());
        assertFalse(board.sameLayout(other));
        // no lamp on a chip, no cell on a board
        BoardDesign wrong = BoardDesign.forChip();
        wrong.addPart(new Part(Kind.LED, 1, 1, 0, 0));
        assertNull(tryDecode(wrong.encode()));
        BoardDesign gates = new BoardDesign();
        gates.addPart(new Part(Kind.CELL_NAND, 1, 1, 0, 0));
        assertNull(tryDecode(gates.encode()));
    }

    private static BoardDesign tryDecode(String text) {
        try {
            return BoardDesign.decode(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Test
    void whatCannotBeMade() {
        BoardDesign d = BoardDesign.forChip();
        d.addPart(new Part(Kind.CELL_NOT, 5, 5, 0, 0));
        assertEquals(List.of(Board.Problem.NO_GROUND), new Board(d).problems());
        d.addPin(new Pin(PinKind.GND, 1, 0, 0));
        assertEquals(List.of(Board.Problem.CELLS_UNFED), new Board(d).problems());
        assertFalse(ChipDesign.sheet(d).isSound());
        d.addPin(new Pin(PinKind.VCC, 1, 1, 0));
        assertTrue(ChipDesign.sheet(d).isSound());
        // an unsound chip on a board is an empty package
        BoardDesign b = new BoardDesign();
        b.addPart(new Part(Kind.CUSTOM_8, 1, 1, 0, 0, 0, "rubbish"));
        b.addPin(new Pin(PinKind.GND, 1, 15, 15));
        new Board(b).circuit().advance(0.05, Long.MAX_VALUE);
    }

    /** Too much supply kills it, short across its leads, as it does any chip. */
    @Test
    void burnsOnTooMuchSupply() {
        BoardDesign d = counter(4);
        Rig r = new Rig(d, Where.BOARD);
        assertFalse(r.board.partFailed(0));
        r.board.setSupplyVoltage(24);
        r.tick();
        assertTrue(r.board.partFailed(0));
    }
}
