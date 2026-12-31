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
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.board.CustomChipTest.Rig;
import io.github.bernasdzn.voltaic.solver.board.CustomChipTest.Where;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * The chips that come with the mod, docs/layouts/dies, and the board that has one: drawn here, and each does what it is for.
 * After a change here, {@code VOLTAIC_DRAW_CHIPS=1 ./gradlew :solver:test --tests '*OwnChipsTest*'} draws the files again.
 */
class OwnChipsTest {
    private static final Path LAYOUTS = Path.of("..", "docs", "layouts");

    /** A NOT gate from its two transistors. */
    private static BoardDesign inverter() {
        SheetMaker s = new SheetMaker("INVERTER").pad(PinKind.VCC, "VCC", 16, 8).pad(PinKind.GND, "GND", 16, 24)
            .pad(PinKind.IN, "A", 9, 16).pad(PinKind.OUT, "Y", 23, 16);
        s.part("p", new Part(Kind.PMOS, 16, 13, 0, s.sheet.defaultValue(Kind.PMOS))).part("n", new Part(Kind.NMOS, 16, 19, 0, s.sheet.defaultValue(Kind.NMOS)));
        return s.join("A", "p.G", "n.G").join("p.D", "n.D", "Y").join("p.S", "VCC").join("n.S", "GND").route();
    }

    /** Four flip-flops and half adders: counts to 15 and begins again. */
    private static BoardDesign counter() {
        SheetMaker s = new SheetMaker("COUNTER").pad(PinKind.VCC, "VCC", 28, 1).pad(PinKind.GND, "GND", 28, 30)
            .pad(PinKind.IN, "CLK", 1, 25).pad(PinKind.IN, "CLR", 1, 29);
        for (int b = 0; b < 4; b++) {
            int x = 4 + b * 7;
            s.part("ff" + b, Kind.CELL_FLIP_FLOP, x, 15).part("x" + b, Kind.CELL_XOR, x, 8).part("b" + b, Kind.CELL_BUFFER, x, 20)
                .pad(PinKind.OUT, "Q" + b, x + 1, 1);
            s.join("CLK", "ff" + b + ".CLK").join("CLR", "ff" + b + ".CLR").join("x" + b + ".Y", "ff" + b + ".D")
                .join("ff" + b + ".Q", "x" + b + ".A", "b" + b + ".A").join("b" + b + ".Y", "Q" + b);
            if (b < 3) {
                s.part("a" + b, Kind.CELL_AND, x + 1, 24).join("ff" + b + ".Q", "a" + b + ".A").join("a" + b + ".Y", "x" + (b + 1) + ".B");
            }
            s.join(b == 0 ? "VCC" : "a" + (b - 1) + ".Y", "x" + b + ".B");
            if (b < 3) {
                s.join(b == 0 ? "VCC" : "a" + (b - 1) + ".Y", "a" + b + ".B");
            }
        }
        return s.route();
    }

    /** Four adders in a row, each with the carry of the one before it. */
    private static BoardDesign adder() {
        SheetMaker s = new SheetMaker("ADDER").pad(PinKind.VCC, "VCC", 30, 1).pad(PinKind.GND, "GND", 1, 30).pad(PinKind.IN, "CI", 1, 1)
            .pad(PinKind.OUT, "CO", 30, 30);
        for (int b = 0; b < 4; b++) {
            int x = 3 + b * 7;
            s.pad(PinKind.IN, "A" + b, x + 1, 1).pad(PinKind.IN, "B" + b, x + 3, 1).pad(PinKind.OUT, "S" + b, x + 3, 30)
                .part("add" + b, Kind.CELL_ADDER, x, 12).part("b" + b, Kind.CELL_BUFFER, x, 21)
                .join("A" + b, "add" + b + ".A").join("B" + b, "add" + b + ".B").join("add" + b + ".SUM", "b" + b + ".A").join("b" + b + ".Y", "S" + b)
                .join(b == 0 ? "CI" : "add" + (b - 1) + ".COUT", "add" + b + ".CIN");
        }
        return s.join("add3.COUT", "CO").route();
    }

    /**
     * A die that rolls while ROLL is high: a Schmitt trigger with a resistor and a capacitor drives three flip-flops in a ring, which
     * go through six states, and stops where it is as ROLL falls. ONE lights the middle eye, TWO, FOUR and SIX a pair each.
     */
    private static BoardDesign dice() {
        SheetMaker s = new SheetMaker("DICE").pad(PinKind.VCC, "VCC", 16, 1).pad(PinKind.GND, "GND", 16, 30).pad(PinKind.IN, "ROLL", 1, 24)
            .pad(PinKind.OUT, "ONE", 30, 6).pad(PinKind.OUT, "TWO", 30, 12).pad(PinKind.OUT, "FOUR", 30, 18).pad(PinKind.OUT, "SIX", 30, 24);
        // what rolls it
        s.part("st", Kind.CELL_SCHMITT, 3, 19).part("go", Kind.CELL_AND, 7, 19).part("r", new Part(Kind.RESISTOR, 4, 26, 0, 2.7e6))
            .part("c", new Part(Kind.CAPACITOR, 3, 27, 1, 5e-9)).part("down", new Part(Kind.RESISTOR, 7, 28, 0, 100e3))
            .join("st.Y", "go.A").join("ROLL", "go.B", "down.1").join("down.2", "GND").join("go.Y", "r.2").join("r.1", "st.A", "c.1").join("c.2", "GND");
        // six states: 000 100 110 111 011 001
        for (int b = 0; b < 3; b++) {
            s.part("ff" + b, Kind.CELL_FLIP_FLOP, 3 + 7 * b, 9).join("go.Y", "ff" + b + ".CLK").join("GND", "ff" + b + ".CLR");
        }
        s.join("ff2./Q", "ff0.D").join("ff0.Q", "ff1.D");
        s.part("or", Kind.CELL_OR, 15, 15).join("ff0.Q", "or.A").join("ff2.Q", "or.B");
        s.part("in", Kind.CELL_AND, 13, 4).join("ff1.Q", "in.A").join("or.Y", "in.B").join("in.Y", "ff2.D"); // (so that 010 and 101 lead out)
        // what it shows: 000 is one, those with the last bit are four, five, six, and 111 is six
        s.part("x1", Kind.CELL_XOR, 18, 3).part("x2", Kind.CELL_XOR, 22, 4).part("n", Kind.CELL_NOT, 26, 6)
            .join("ff0.Q", "x1.A").join("ff1.Q", "x1.B").join("x1.Y", "x2.A").join("ff2.Q", "x2.B").join("x2.Y", "n.A").join("n.Y", "ONE");
        s.part("two", Kind.CELL_BUFFER, 24, 12).join("or.Y", "two.A").join("two.Y", "TWO");
        s.part("four", Kind.CELL_BUFFER, 24, 18).join("ff2.Q", "four.A").join("four.Y", "FOUR");
        s.part("six", Kind.CELL_AND, 22, 23).join("ff0.Q", "six.A").join("ff2.Q", "six.B").join("six.Y", "SIX");
        return s.route();
    }

    /** The dice with the chip above: seven eyes and a button. */
    private static BoardDesign diceBoard() {
        BoardDesign d = new BoardDesign();
        d.setLayers(2);
        d.setSupplyVoltage(5);
        SheetMaker s = new SheetMaker(d, "Dice, own chip").pad(PinKind.VCC, "VCC", 0, 0).pad(PinKind.GND, "GND", 0, 15);
        s.part("u", new Part(Kind.CUSTOM_8, 1, 7, 0, 0, 0, ChipDesign.pack(dice())));
        s.part("roll", new Part(Kind.BUTTON, 2, 13, 0, 0)).join("roll.1", "VCC").join("roll.2", "u.ROLL");
        int[][] eyes = {{11, 7}, {9, 4}, {13, 10}, {9, 10}, {13, 4}, {9, 7}, {13, 7}};
        String[] of = {"ONE", "TWO", "TWO", "FOUR", "FOUR", "SIX", "SIX"};
        for (int i = 0; i < eyes.length; i++) {
            s.part("e" + i, new Part(Kind.LED, eyes[i][0], eyes[i][1], 0, 1));
        }
        String[] pad = {"ONE", "TWO", "FOUR", "SIX"};
        int[][] at = {{7, 1}, {10, 1}, {7, 13}, {10, 13}};
        for (int i = 0; i < 4; i++) {
            s.part("r" + i, new Part(Kind.RESISTOR, at[i][0], at[i][1], 0, i == 0 ? 330 : 150)).join("u." + pad[i], "r" + i + ".1");
            for (int e = 0; e < eyes.length; e++) {
                if (of[e].equals(pad[i])) {
                    s.join("r" + i + ".2", "e" + e + ".A").join("e" + e + ".K", "GND");
                }
            }
        }
        return s.join("u.VCC", "VCC").join("u.GND", "GND").route();
    }

    private static BoardDesign shipped(String file, BoardDesign drawn) throws IOException {
        Path at = LAYOUTS.resolve(file + ".pcb");
        if (System.getenv("VOLTAIC_DRAW_CHIPS") != null) {
            Files.createDirectories(at.getParent());
            Files.writeString(at, drawn.encode() + "\n");
        }
        assertEquals(drawn.encode(), Files.readString(at).strip(), file + " isn't what is drawn here");
        return drawn;
    }

    @ParameterizedTest
    @EnumSource(Where.class)
    void theInverterInverts(Where where) throws IOException {
        Rig r = new Rig(shipped("dies/inverter", inverter()), where);
        assertTrue(r.read("Y"));
        assertFalse(r.set("A", true).tick().read("Y"));
    }

    @ParameterizedTest
    @EnumSource(Where.class)
    void theCounterCounts(Where where) throws IOException {
        Rig r = new Rig(shipped("dies/counter", counter()), where);
        r.set("CLR", true).tick().set("CLR", false).tick();
        for (int n = 1; n < 18; n++) {
            assertEquals(n % 16, r.pulse("CLK").number("Q", 4));
        }
    }

    @ParameterizedTest
    @EnumSource(Where.class)
    void theAdderAdds(Where where) throws IOException {
        Rig r = new Rig(shipped("dies/adder", adder()), where);
        for (int n = 0; n < 40; n++) {
            int a = n * 7 % 16, b = n * 11 % 16, c = n % 2;
            r.number("A", 4, a);
            r.number("B", 4, b);
            r.set("CI", c == 1).tick();
            assertEquals(a + b + c, r.number("S", 4) + (r.read("CO") ? 16 : 0));
        }
    }

    @ParameterizedTest
    @EnumSource(Where.class)
    void theDiceRollsAllSix(Where where) throws IOException {
        Rig r = new Rig(shipped("dies/dice", dice()), where);
        Set<Integer> seen = new HashSet<>();
        for (int n = 0; n < 60; n++) {
            r.set("ROLL", true).tick();
            for (int k = 0; k < n % 4; k++) {
                r.tick();
            }
            r.set("ROLL", false).tick();
            int eyes = (r.read("ONE") ? 1 : 0) + (r.read("TWO") ? 2 : 0) + (r.read("FOUR") ? 2 : 0) + (r.read("SIX") ? 2 : 0);
            assertTrue(eyes >= 1 && eyes <= 6 && (eyes < 4 || r.read("FOUR")), "shows " + eyes);
            seen.add(eyes);
        }
        assertEquals(6, seen.size(), "it only ever shows " + seen);
    }

    @Test
    void theDiceBoardLightsItsEyes() throws IOException {
        Board b = new Board(shipped("logic/dice_own_chip", diceBoard()));
        assertTrue(b.runnable(), b.problems().toString());
        b.setSupplyVoltage(5);
        int button = -1;
        for (int i = 0; i < b.design().parts().size(); i++) {
            button = b.design().parts().get(i).kind() == Kind.BUTTON ? i : button;
        }
        Set<Integer> seen = new HashSet<>();
        long start = System.nanoTime();
        for (int n = 0; n < 40; n++) {
            b.setControl(button, 1);
            for (int k = 0; k <= n % 3; k++) {
                b.circuit().advance(0.05, Long.MAX_VALUE);
            }
            b.setControl(button, 0);
            b.circuit().advance(0.05, Long.MAX_VALUE);
            int lit = 0;
            for (int i = 0; i < b.design().parts().size(); i++) {
                assertFalse(b.partFailed(i));
                if (b.design().parts().get(i).kind() == Kind.LED) {
                    double amps = b.partCurrent(i);
                    assertTrue(amps < 1e-4 || amps > 0.003 && amps < 0.02, "amps of an eye: " + amps);
                    lit += amps > 1e-3 ? 1 : 0;
                }
            }
            seen.add(lit);
        }
        System.out.println("dice board: " + (System.nanoTime() - start) / 1e6 / 119 + " ms a tick, " + ChipDesign.sheet(dice()).transistors() + " transistors");
        assertEquals(Set.of(1, 2, 3, 4, 5, 6), seen);
    }
}
