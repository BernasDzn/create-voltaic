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
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

/**
 * The ready-made logic layouts in docs/layouts/logic (drawn by tools/pcb/logic_layouts.py):
 * every gate's truth table at 5 V, its LED lit only while the output is high, and the
 * 4-bit register loading and holding.
 */
class LogicLayoutsTest {
    private static final double TICK = 0.05;
    private static final double VCC = 5;
    private static final Path DIR = Path.of("..", "docs", "layouts", "logic");

    private static Board load(String file) throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(DIR.resolve(file)).trim());
        assertEquals(VCC, d.supplyVoltage());
        Board b = new Board(d);
        assertTrue(b.runnable(), file + ": " + b.problems());
        b.setSupplyVoltage(VCC);
        return b;
    }

    private static int pin(Board b, PinKind kind, int index) {
        for (int i = 0; i < b.design().pins().size(); i++) {
            BoardDesign.Pin p = b.design().pins().get(i);
            if (p.kind() == kind && p.index() == index) {
                return i;
            }
        }
        throw new AssertionError("no " + kind + " " + index);
    }

    private static void settle(Board b) {
        b.circuit().advance(TICK, Long.MAX_VALUE);
        b.circuit().advance(TICK, Long.MAX_VALUE);
    }

    private static void truthTable(String file, int inputs, IntBinaryOperator f) throws IOException {
        Board b = load(file);
        int out = pin(b, PinKind.OUT, 1);
        int led = -1;
        for (int i = 0; i < b.design().parts().size(); i++) {
            if (b.design().parts().get(i).kind() == Kind.LED) {
                led = i;
            }
        }
        for (int a = 0; a < 2; a++) {
            for (int c = 0; c < (inputs > 1 ? 2 : 1); c++) {
                b.setInput(pin(b, PinKind.IN, 1), a * VCC);
                if (inputs > 1) {
                    b.setInput(pin(b, PinKind.IN, 2), c * VCC);
                }
                settle(b);
                double v = b.pinVoltage(out);
                String at = file + " " + a + (inputs > 1 ? "," + c : "") + ": out " + v;
                if (f.applyAsInt(a, c) == 1) {
                    assertTrue(v > 0.8 * VCC, at);
                    assertTrue(b.partCurrent(led) > 0.005, at + ", LED " + b.partCurrent(led));
                } else {
                    assertTrue(v < 0.1 * VCC, at);
                    assertTrue(Math.abs(b.partCurrent(led)) < 1e-4, at + ", LED " + b.partCurrent(led));
                }
            }
        }
    }

    @Test
    void everyGateFollowsItsTruthTable() throws IOException {
        truthTable("not_gate.pcb", 1, (a, c) -> 1 - a);
        truthTable("and_gate.pcb", 2, (a, c) -> a & c);
        truthTable("or_gate.pcb", 2, (a, c) -> a | c);
        truthTable("nand_gate.pcb", 2, (a, c) -> 1 - (a & c));
        truthTable("nor_gate.pcb", 2, (a, c) -> 1 - (a | c));
        truthTable("xor_gate.pcb", 2, (a, c) -> a ^ c);
        truthTable("xnor_gate.pcb", 2, (a, c) -> 1 - (a ^ c));
    }

    @Test
    void theRegisterLoadsWhileLoadIsHighAndHoldsAfter() throws IOException {
        Board b = load("4-bit_register.pcb");
        int loadPin = pin(b, PinKind.IN, 5);
        int[] word = {0b1010, 0b0101, 0b1111, 0b0000, 0b0110};
        int held = -1;
        for (int w : word) {
            // set D while LOAD is low: Q must not move
            for (int bit = 0; bit < 4; bit++) {
                b.setInput(pin(b, PinKind.IN, bit + 1), (w >> bit & 1) * VCC);
            }
            settle(b);
            if (held >= 0) {
                assertEquals(held, read(b), "held while LOAD is low, D = " + Integer.toBinaryString(w));
            }
            b.setInput(loadPin, VCC);
            settle(b);
            assertEquals(w, read(b), "loaded " + Integer.toBinaryString(w));
            b.setInput(loadPin, 0);
            settle(b);
            assertEquals(w, read(b), "kept " + Integer.toBinaryString(w) + " after LOAD dropped");
            held = w;
        }
    }

    /** Q4..Q1 as a number; each Q must be clearly high or low. */
    private static int read(Board b) {
        int w = 0;
        for (int bit = 0; bit < 4; bit++) {
            double v = b.pinVoltage(pin(b, PinKind.OUT, bit + 1));
            assertTrue(v > 0.9 * VCC || v < 0.1 * VCC, "Q" + (bit + 1) + " undecided at " + v);
            w |= (v > VCC / 2 ? 1 : 0) << bit;
        }
        return w;
    }
}
