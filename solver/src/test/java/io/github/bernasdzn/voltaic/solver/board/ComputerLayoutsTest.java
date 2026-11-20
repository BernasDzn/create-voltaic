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
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Voltaic-4 computer in docs/layouts/computer (drawn by tools/pcb/computer_layouts.py):
 * four boards wired pin to pin the way the guide says, each wire carrying a pin's voltage to
 * the next board one tick later as the world's wires do, clocked by a square wave. The
 * count-by-three program must show 0, 3, 6, 9, ... on the output board, LEDs and all.
 */
class ComputerLayoutsTest {
    private static final double TICK = 0.05;
    private static final double VCC = 5;
    private static final Path DIR = Path.of("..", "docs", "layouts", "computer");
    /** Ticks per clock period: high for half, low for half. */
    private static final int PERIOD = 8;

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
        throw new AssertionError(b.design().name() + ": no " + kind + " " + index);
    }

    /** A wire from one board's output pin to another board's input pin. */
    private record Wire(Board from, int out, Board to, int in) {
    }

    private final Board pc;
    private final Board rom;
    private final Board acc;
    private final Board out;
    private final List<Board> boards;
    private final List<Wire> wires = new ArrayList<>();

    ComputerLayoutsTest() throws IOException {
        pc = load("program_counter.pcb");
        rom = load("program_memory.pcb");
        acc = load("accumulator.pcb");
        out = load("output.pcb");
        boards = List.of(pc, rom, acc, out);
        for (int i = 0; i < 4; i++) {
            wire(rom, 1 + i, pc, 4 + i);    // D0-3 (IMM) to the PC's jump address
            wire(rom, 1 + i, acc, 5 + i);   // and to the accumulator's adder
            wire(pc, 1 + i, rom, 1 + i);    // PC0-3 address the memory
            wire(acc, 1 + i, out, 4 + i);   // A0-3 to the output register
        }
        wire(rom, 8, pc, 3);    // D7 JMP
        wire(rom, 7, acc, 3);   // D6 LDA
        wire(rom, 6, acc, 4);   // D5 ZERO
        wire(rom, 5, out, 3);   // D4 OUT
    }

    private void wire(Board from, int outIndex, Board to, int inIndex) {
        wires.add(new Wire(from, pin(from, PinKind.OUT, outIndex), to, pin(to, PinKind.IN, inIndex)));
    }

    /** CLK (input 1) and CLR (input 2) of the three clocked boards. */
    private void control(boolean clock, boolean clear) {
        for (Board b : List.of(pc, acc, out)) {
            b.setInput(pin(b, PinKind.IN, 1), clock ? VCC : 0);
            b.setInput(pin(b, PinKind.IN, 2), clear ? VCC : 0);
        }
    }

    private void tick() {
        for (Board b : boards) {
            b.circuit().advance(TICK, Long.MAX_VALUE);
        }
        double[] v = new double[wires.size()];
        for (int i = 0; i < v.length; i++) {
            v[i] = wires.get(i).from.pinVoltage(wires.get(i).out);
        }
        for (int i = 0; i < v.length; i++) {
            wires.get(i).to.setInput(wires.get(i).in, v[i]);
        }
    }

    private static int word(Board b, int first, int bits) {
        int w = 0;
        for (int i = 0; i < bits; i++) {
            double v = b.pinVoltage(pin(b, PinKind.OUT, first + i));
            assertTrue(v > 0.9 * VCC || v < 0.1 * VCC, b.design().name() + " O" + (first + i) + " undecided at " + v);
            w |= (v > VCC / 2 ? 1 : 0) << i;
        }
        return w;
    }

    private int lit() {
        int w = 0;
        List<BoardDesign.Part> parts = out.design().parts();
        // the LEDs stand left to right Q3..Q0
        List<Integer> leds = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).kind() == Kind.LED) {
                leds.add(i);
            }
        }
        leds.sort((a, b) -> Integer.compare(parts.get(b).x(), parts.get(a).x()));
        for (int bit = 0; bit < leds.size(); bit++) {
            if (out.partCurrent(leds.get(bit)) > 0.002) {
                w |= 1 << bit;
            }
        }
        return w;
    }

    @Test
    void theCountByThreeProgramCountsInThrees() {
        // reset: CLR high a few ticks clears PC, A and OUT
        for (int t = 0; t < 4; t++) {
            control(false, true);
            tick();
        }
        assertEquals(0, word(pc, 1, 4), "PC cleared");
        assertEquals(0, word(out, 1, 4), "output cleared");
        // let go of CLR a little before the first clock edge (the flip-flops' recovery time)
        control(false, false);
        tick();
        tick();
        List<Integer> shown = new ArrayList<>();
        List<Integer> trace = new ArrayList<>();
        for (int cycle = 0; cycle < 22; cycle++) {
            for (int t = 0; t < PERIOD; t++) {
                control(t < PERIOD / 2, false);
                tick();
            }
            trace.add(word(pc, 1, 4));
            int o = word(out, 1, 4);
            assertEquals(o, lit(), "LEDs show the output register");
            if (shown.isEmpty() || shown.get(shown.size() - 1) != o) {
                shown.add(o);
            }
        }
        // 0: A <- 0, 1: OUT, 2: A += 3, 3: JMP 1 -> PC runs 1 2 3 1 2 3 ...
        assertEquals(List.of(1, 2, 3, 1, 2, 3, 1), trace.subList(0, 7), "program counter");
        assertEquals(List.of(0, 3, 6, 9, 12, 15, 2), shown.subList(0, 7), "output, PC " + trace);
    }
}
