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
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The small chip one programs, solved from its transistors, doing what its programs say. */
class MicrocontrollerTest {
    private static ChipProgram program(String... lines) {
        ChipProgram p = ChipProgram.of(String.join("\n", lines));
        assertEquals("[]", p.problems().toString());
        return p;
    }

    private static BigChipsTest.Bench bench(double volts, ChipProgram p) {
        BigChipsTest.Bench b = new BigChipsTest.Bench(volts, 0.05);
        b.ic = b.chip(Kind.MICROCONTROLLER);
        b.capacitor("VCC", "GND", 10e-6);
        byte[] image = p.image();
        System.arraycopy(image, 0, b.ic.inside.memory(BigDies.PROGRAM), 0, image.length);
        return b;
    }

    private static int get(BigChipsTest.Bench b, ChipProgram p, String name) {
        byte[] m = b.ic.inside.memory(BigDies.VARIABLES);
        int at = ChipModel.at(p, name, 0);
        return (short) (m[2 * at] & 255 | (m[2 * at + 1] & 255) << 8);
    }

    /** A little of everything the processor does, held against {@link ChipModel} word for word of its memory. */
    @Test
    void itReckonsAsItsModel() {
        ChipProgram p = program("DIM B(9)", "A = 1234 : C = -77",
            "FOR I = 0 TO 9 : B(I) = (A * I + C) MOD (I + 3) : NEXT",
            "D = A / C : E = A XOR $5A5A : F = (A OR 99) AND NOT 0 : G = -A - C",
            "IF A > C AND C < 0 AND NOT (A = 1235) THEN H = 1 ELSE H = 2",
            "K = 0 : DO : K = K + 7 : GOSUB more : LOOP UNTIL K >= 50",
            "L = PICK(K AND 3, 5, -6, 7, $7FFF) : READ M, N : O = MIN(M, N) - MAX(M, C)",
            "Q = 1 : END", "MORE: R = R + ABS(C) : S = S - SGN(C) : RETURN", "DATA -2000, 31000");
        ChipModel m = new ChipModel(p).run(100_000);
        BigChipsTest.Bench b = bench(5, p);
        for (int i = 0; i < 100 && get(b, p, "Q") != 1; i++) {
            b.go(0.05);
        }
        assertEquals(1, get(b, p, "Q"));
        byte[] is = b.ic.inside.memory(BigDies.VARIABLES);
        for (int i = 0; i < p.memory(); i++) {
            if (!m.written.get(i)) {
                continue;
            }
            assertEquals(m.memory[i], is[2 * i] & 255 | (is[2 * i + 1] & 255) << 8, "word " + i + " of " + p.names());
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {3, 5, 12})
    void itBlinksInTime(double volts) {
        ChipProgram p = program("DO", "  FLIP 7", "  WAIT 4", "LOOP");
        BigChipsTest.Bench b = bench(volts, p);
        b.resistor("P7", "GND", 2000);
        double t = 0, first = 0, last = 0;
        int turns = 0;
        boolean was = false;
        while (t < 3.2) {
            b.c.advance(1e-3, Long.MAX_VALUE);
            t += 1e-3;
            boolean is = b.volts("P7") > volts / 2;
            if (is != was) {
                was = is;
                last = t;
                if (turns++ == 0) {
                    first = t;
                }
            }
        }
        System.out.printf("%.0f V: it turned %d times, every %.4f s%n", volts, turns, (last - first) / (turns - 1));
        assertEquals(0.25, (last - first) / (turns - 1), 0.015);
        assertTrue(first < 0.15, "began at " + first);
    }

    @ParameterizedTest
    @ValueSource(doubles = {3, 5, 12})
    void itTellsHowManyVolts(double volts) {
        ChipProgram p = program("DO", "  A = LEVEL(1)", "  B = LEVEL(4)", "  N = N + 1", "  WAIT 1", "LOOP");
        BigChipsTest.Bench b = bench(volts, p);
        int far = b.c.addNode();
        VoltageSource v = b.c.add(new VoltageSource(Circuit.GROUND, far, 0));
        b.c.add(new Resistor(far, b.net("P1"), 10_000));
        b.resistor("P4", "VCC", 10_000);
        b.resistor("P4", "GND", 10_000);
        StringBuilder found = new StringBuilder();
        double worst = 0;
        for (double x : new double[] {0, 0.02, 0.1, 0.25, 0.5, 0.75, 0.9, 1}) {
            v.setVoltage(x * volts);
            b.c.discontinuity();
            b.go(0.6);
            found.append(String.format("%.0f: %d, ", 1000 * x, get(b, p, "A")));
            worst = Math.max(worst, Math.abs(1000 * x - get(b, p, "A")));
            assertEquals(500, get(b, p, "B"), 20);
        }
        System.out.println(volts + " V: " + found);
        assertTrue(worst <= 25, found.toString());
    }

    @ParameterizedTest
    @ValueSource(doubles = {3, 5, 12})
    void itSounds(double volts) {
        ChipProgram p = program("SOUND 440");
        BigChipsTest.Bench b = bench(volts, p);
        b.resistor("SPK", "GND", 1000);
        b.go(0.2);
        int turns = 0;
        double first = 0, last = 0;
        boolean was = true;
        for (int i = 0; i < 20_000; i++) {
            b.c.advance(1e-5, Long.MAX_VALUE);
            boolean is = b.volts("SPK") > volts / 2;
            if (is && !was) {
                last = i * 1e-5;
                if (turns++ == 0) {
                    first = last;
                }
            }
            was = is;
        }
        System.out.printf("%.0f V: %.1f Hz%n", volts, (turns - 1) / (last - first));
        assertEquals(440, (turns - 1) / (last - first), 28);
    }

    @Test
    void itFeelsAndHoldsItsPins() {
        ChipProgram p = program("DO", "  PIN(5) = NOT PIN(6)", "  IF PIN(9) THEN HIGH 10 : FREE 11 ELSE LOW 10, 11", "  WAIT UNTIL TIME <> T", "  T = TIME",
            "LOOP");
        BigChipsTest.Bench b = bench(5, p);
        b.resistor("P11", "VCC", 1000);
        b.resistor("P5", "GND", 1000);
        b.go(0.4);
        assertTrue(b.volts("P5") > 4, "P5 " + b.volts("P5"));
        assertTrue(b.volts("P11") < 0.5, "P11 " + b.volts("P11"));
        assertTrue(b.volts("P6") < 0.05, "a pin with nothing on it is low: " + b.volts("P6"));
        b.resistor("P6", "VCC", 4700);
        b.resistor("P9", "VCC", 4700);
        b.c.discontinuity();
        b.go(0.4);
        assertTrue(b.volts("P5") < 0.1, "P5 " + b.volts("P5"));
        assertTrue(b.volts("P10") > 4.5, "P10 " + b.volts("P10"));
        assertTrue(b.volts("P11") > 4, "P11 " + b.volts("P11"));
    }

    /** A chip fresh from the machine has only ones in it: it sleeps. */
    @Test
    void anEmptyOneRests() {
        BigChipsTest.Bench b = bench(5, ChipProgram.of(""));
        b.go(1);
        long e = b.c.edges();
        b.go(1);
        assertTrue(b.c.edges() - e < 40_000, "edges " + (b.c.edges() - e));
        for (int i = 1; i <= ChipProgram.PINS; i++) {
            assertTrue(b.volts("P" + i) < 0.05);
        }
    }

    /** Whatever happens to its supply, or to the board about it, it begins at the beginning. */
    @Test
    void itBeginsAfresh() {
        ChipProgram p = program("A = A + 1 : B = 77", "DO : C = C + 1 : WAIT 1 : LOOP");
        BigChipsTest.Bench b = bench(5, p);
        b.resistor("VCC", "GND", 1000);
        b.go(0.5);
        int before = get(b, p, "C");
        assertTrue(before >= 6 && before <= 9, "" + before);
        for (int i = 0; i < 2; i++) {
            if (i == 0) {
                b.supply.setVoltage(0);
                b.c.discontinuity();
                b.go(0.2);
                b.supply.setVoltage(5);
                b.c.discontinuity();
            } else {
                b.resistor("P1", "GND", 1e5); // (the board is put together anew)
            }
            b.go(0.3);
            assertEquals(1, get(b, p, "A"));
            assertEquals(77, get(b, p, "B"));
            assertTrue(get(b, p, "C") >= 3 && get(b, p, "C") <= 5, "" + get(b, p, "C"));
        }
    }
}
