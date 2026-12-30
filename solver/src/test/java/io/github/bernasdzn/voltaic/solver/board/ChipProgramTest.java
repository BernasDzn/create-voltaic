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

import java.util.Random;
import org.junit.jupiter.api.Test;

/** The small chip's language, on a model of the chip. */
class ChipProgramTest {
    private static ChipProgram program(String... lines) {
        ChipProgram p = ChipProgram.of(String.join("\n", lines));
        assertEquals("[]", p.problems().toString());
        return p;
    }

    private static ChipModel run(ChipProgram p) {
        ChipModel m = new ChipModel(p).run(200_000);
        assertTrue(m.asleep, "still at line " + p.lineOf(m.pc));
        return m;
    }

    /** A sum at random, and what it comes to. */
    private record Sum(String text, int value) {
        static Sum random(Random r, int deep, int[] names) {
            if (deep == 0 || r.nextInt(5) == 0) {
                if (r.nextInt(3) > 0) {
                    int i = r.nextInt(names.length);
                    return new Sum("" + (char) ('A' + i), names[i]);
                }
                int v = switch (r.nextInt(4)) {
                    case 0 -> r.nextInt(10);
                    case 1 -> -r.nextInt(300);
                    case 2 -> r.nextInt(3000);
                    default -> (short) r.nextInt();
                };
                return new Sum(v < 0 ? v == Short.MIN_VALUE ? "$8000" : "(-" + -v + ")" : "" + v, v);
            }
            Sum a = random(r, deep - 1, names), b = random(r, deep - 1, names);
            int x = a.value, y = b.value;
            String of = a.text + "," + b.text + ")";
            return switch (r.nextInt(22)) {
                case 0, 1 -> a.with("+", b, x + y);
                case 2, 3 -> a.with("-", b, x - y);
                case 4, 5 -> a.with("*", b, x * y);
                case 6 -> y == 0 ? a : a.with("/", b, x / y);
                case 7 -> y == 0 ? a : a.with(" MOD ", b, Math.floorMod(x, Math.abs(y)));
                case 8 -> a.with(" AND ", b, x & y);
                case 9 -> a.with(" OR ", b, x | y);
                case 10 -> a.with(" XOR ", b, x ^ y);
                case 11 -> a.with("=", b, x == y ? -1 : 0);
                case 12 -> a.with("<>", b, x != y ? -1 : 0);
                case 13 -> a.with("<", b, x < y ? -1 : 0);
                case 14 -> a.with(">", b, x > y ? -1 : 0);
                case 15 -> a.with("<=", b, x <= y ? -1 : 0);
                case 16 -> a.with(">=", b, x >= y ? -1 : 0);
                case 17 -> new Sum("(NOT " + a.text + ")", x == 0 ? -1 : 0);
                case 18 -> new Sum("MIN(" + of, Math.min(x, y));
                case 19 -> new Sum("MAX(" + of, Math.max(x, y));
                case 20 -> new Sum("ABS(" + a.text + ")", (short) Math.abs(x));
                default -> new Sum("SGN(" + a.text + ")", Integer.signum(x));
            };
        }

        Sum with(String op, Sum b, int v) {
            return new Sum("(" + text + op + b.text + ")", (short) v);
        }
    }

    @Test
    void sumsComeOutAsTheyShould() {
        Random r = new Random(430);
        for (int i = 0; i < 6000; i++) {
            int[] names = {r.nextInt(12), -r.nextInt(12), (short) r.nextInt(), r.nextInt(1000)};
            Sum s = Sum.random(r, 1 + r.nextInt(4), names), t = Sum.random(r, 1 + r.nextInt(3), names);
            ChipProgram p = program("A=" + names[0] + ":B=" + names[1] + ":C=" + names[2] + ":D=" + names[3], "X=" + s.text,
                "IF " + t.text + " THEN Y=1 ELSE Y=2", "DO UNTIL Z=1 OR " + t.text, "Z=1", "LOOP");
            ChipModel m = run(p);
            assertEquals(s.value, m.get(p, "X"), s.text + " of " + java.util.Arrays.toString(names));
            assertEquals(t.value != 0 ? 1 : 2, m.get(p, "Y"), t.text + " of " + java.util.Arrays.toString(names));
            assertEquals(t.value != 0 ? 0 : 1, m.get(p, "Z"), t.text);
        }
    }

    @Test
    void loopsAndBranches() {
        ChipProgram p = program(
            "CONST N = 5, BIG = $4000",
            "DIM B(N)",
            "FOR I = 0 TO N: B(I) = I * I: NEXT I",
            "FOR I = 10 TO 1 STEP -3: S = S * 10 + I: NEXT",
            "FOR I = 1 TO 3",
            "  FOR J = 1 TO 3 : IF J = 2 THEN EXIT",
            "  T = T + 1 : NEXT : NEXT",
            "K = 2",
            "again: K = K + 1",
            "if k < 6 then goto Again",
            "GOSUB more : GOSUB 100",
            "ON 2 GOTO bad, good, bad",
            "bad: Q = 99 : END",
            "good: ON 3 GOSUB 100, 100, 110, 100",
            "ON 4 GOSUB 100, 110",
            "IF K = 1 THEN",
            "  Q = 1",
            "ELSE IF K = 12 THEN ' as it should be",
            "  Q = 2 : IF B(2) = 4 THEN W = 1 ELSE W = 2",
            "ELSE",
            "  Q = 3",
            "END IF",
            "FOR I = 1 TO 4 : READ V : R = R * 10 + V : NEXT",
            "RESTORE late : READ L",
            "READ M",
            "X = PICK(2, 5, 6, -7, BIG) : Y = PICK(9, 1, 2) : Z = PICK(K - 9, 1, 2, 3, BIG)",
            "B(K + 5) = 4 : O = B(K + 40) : B(3) = B(2) + B(I - I + 5)",
            "IF L = 8 THEN IF K = 0 THEN U = 1 ELSE U = 2",
            "DO : H = H + 1 : LOOP WHILE H < 7",
            "DO WHILE H < 9 : H = H + 1 : LOOP",
            "END",
            "MORE: K = K + 2 : GOSUB 100 : RETURN",
            "100 K = K + 2",
            "RETURN",
            "110 G = G + 1 : RETURN",
            "DATA 1, 2, 3",
            "late: DATA 8 ' the last");
        ChipModel m = run(p);
        assertEquals(10 * 1000 + 7 * 100 + 4 * 10 + 1, m.get(p, "S"));
        assertEquals(3, m.get(p, "T"));
        assertEquals(12, m.get(p, "K"));
        assertEquals(1, m.get(p, "G"));
        assertEquals(2, m.get(p, "Q"));
        assertEquals(1, m.get(p, "W"));
        assertEquals(1238, m.get(p, "R"));
        assertEquals(8, m.get(p, "L"));
        assertEquals(1, m.get(p, "M"));
        assertEquals(-7, m.get(p, "X"));
        assertEquals(0, m.get(p, "Y"));
        assertEquals(0x4000, m.get(p, "Z"));
        assertEquals(0, m.get(p, "O"));
        assertEquals(29, m.get(p, "B", 3));
        assertEquals(2, m.get(p, "U"));
        assertEquals(9, m.get(p, "H"));
    }

    @Test
    void pinsWaitsAndTones() {
        ChipProgram p = program("HIGH 1, 3", "PINS(5 TO 8) = 10", "N = 11", "PIN(N) = 1", "FLIP 3", "I = PIN(2) + PINS(9 TO 10) * 10",
            "LOW N : HIGH N - 1", "WAIT 8", "HIGH 2", "WAIT 1.5 SECONDS", "FREE 2 : J = PIN(2)", "SOUND 440", "WAIT UNTIL PIN(2) = 0",
            "SOUND I * 40, 4", "V = LEVEL(4)", "T = TIME", "LOW 2");
        ChipModel m = new ChipModel(p);
        m.pins = 0b01000000010;
        m.level[3] = 512;
        m.run(500);
        assertEquals(20 + 1, m.get(p, "I")); // (pin 2 is let go somewhere, so it isn't an output until it is told to be)
        assertEquals(0b1010100001 | 0b01000000000, m.out);
        m.beats(31);
        assertEquals(0, m.out & 2);
        m.beats(2);
        assertEquals(2, m.out & 2);
        m.beats(97);
        assertEquals(0, m.dir & 2);
        assertEquals(1, m.get(p, "J"));
        assertEquals(76, m.tone);
        m.pins = 0;
        m.beats(9);
        assertEquals(33500 / 840, m.tone);
        m.beats(20);
        assertEquals(0, m.tone);
        assertEquals(512, m.get(p, "V"));
        assertEquals(2, m.dir & 2);
        assertEquals(m.beats >> 2, m.get(p, "T"), 1);
    }

    @Test
    void chanceIsFair() {
        ChipProgram p = program("DIM N(6)", "FOR I = 1 TO 1200", "  R = RND(6)", "  N(R) = N(R) + 1", "NEXT");
        ChipModel m = new ChipModel(p).run(2_000_000);
        for (int i = 1; i <= 6; i++) {
            assertEquals(200, m.get(p, "N", i), 60, "times " + i);
        }
        assertEquals(0, m.get(p, "N", 0));
    }

    private static String wrong(String... lines) {
        StringBuilder sb = new StringBuilder();
        for (ChipProgram.Problem q : ChipProgram.of(String.join("\n", lines)).problems()) {
            sb.append(q.line()).append(':').append(q.column()).append(' ').append(q.key()).append(q.args()).append("; ");
        }
        return sb.toString().strip();
    }

    @Test
    void mistakesAreShownWhereTheyAre() {
        assertEquals("1:0 what[PRNT];", wrong("A = 1", "PRNT 5"));
        assertEquals("0:4 want_number_here[];", wrong("A = "));
        assertEquals("0:5 range[1, 11];", wrong("HIGH 12"));
        assertEquals("0:10 range[1, 4];", wrong("A = LEVEL(5)"));
        assertEquals("0:5 no_label[THERE];", wrong("GOTO there"));
        assertEquals("0:0 open_for[];", wrong("FOR I = 1 TO 5", "HIGH 1"));
        assertEquals("1:0 misplaced[NEXT];", wrong("HIGH 1", "NEXT"));
        assertEquals("0:7 what[?];", wrong("IF A = ? THEN", "HIGH 1", "END IF"));
        assertEquals("0:0 word[WAIT];", wrong("LET WAIT = 5").replace("0:4", "0:0"));
        assertEquals("1:4 no_row[B];", wrong("A = 1", "A = B(4)"));
        assertEquals("0:4 whole[];", wrong("A = 1.5"));
        assertEquals("0:5 no_data[];", wrong("READ A"));
        assertEquals("2:0 twice[A];", wrong("A: HIGH 1", "LOW 1", "A: LOW 1"));
        assertEquals("0:0 memory[141, 128];", wrong("DIM B(99), C(40)"));
    }

    @Test
    void everyProgramSaysSomething() {
        // (whatever is typed, it is to be read or complained of, never to fail)
        Random r = new Random(7);
        String[] bits = {"IF", "THEN", "ELSE", "END", "FOR", "I", "=", "1", "TO", "NEXT", "(", ")", ",", ":", "\n", "PIN", "PINS", "WAIT", "DO",
            "LOOP", "UNTIL", "99999", "1.5", "S", "A", "+", "-", "*", "/", "MOD", "NOT", "ON", "GOTO", "GOSUB", "DATA", "READ", "RESTORE", "DIM",
            "CONST", "PICK", "LEVEL", "SOUND", "EXIT", "FREE", "RETURN", "'", "$", "%", "%1", "$F", "?", "\n", "\n", ".", "TIME", "LET"};
        for (int i = 0; i < 40_000; i++) {
            StringBuilder sb = new StringBuilder();
            for (int n = r.nextInt(14); n >= 0; n--) {
                sb.append(bits[r.nextInt(bits.length)]).append(' ');
            }
            ChipProgram p;
            try {
                p = ChipProgram.of(sb.toString());
            } catch (RuntimeException e) {
                throw new AssertionError(sb.toString(), e);
            }
            assertTrue(p.problems().isEmpty() || p.length() == 0);
        }
    }

    @Test
    void aProgramFitsInAPartsText() {
        String s = "' a light that blinks, with | , and ;\r\nDO\r\n\tFLIP 1\n\tWAIT 8\nLOOP\n\n\n";
        String t = ChipProgram.pack(s);
        assertTrue(t.matches("[A-Za-z0-9_-]+"), t);
        assertEquals("' a light that blinks, with | , and ;\nDO\n  FLIP 1\n  WAIT 8\nLOOP", ChipProgram.unpack(t));
        assertEquals("", ChipProgram.unpack("what is this"));
        assertEquals("", ChipProgram.pack("  \n"));
    }

    @Test
    void examplesAreFit() {
        for (String name : ChipProgram.EXAMPLES) {
            ChipProgram p = ChipProgram.of(ChipProgram.example(name));
            assertEquals("[]", p.problems().toString(), name);
            assertEquals(p.source(), ChipProgram.unpack(ChipProgram.pack(p.source())));
            for (String l : p.source().split("\n")) {
                assertTrue(l.length() <= 60, l);
            }
        }
    }

    @Test
    void theLockOpensToItsKeys() {
        for (int[] keys : new int[][] {{2, 4, 4, 3}, {2, 4, 3, 3}}) {
            ChipModel m = new ChipModel(ChipProgram.of(ChipProgram.example("lock")));
            m.beats(4);
            for (int k : keys) {
                m.pins = 1 << k - 1;
                m.beats(10);
                m.pins = 0;
                m.beats(10);
            }
            assertEquals(keys[2] == 4 ? 64 : 0, m.out & 64);
            m.beats(64 * 6);
            assertEquals(0, m.out & 64);
        }
    }

    @Test
    void theDieShowsWhatItThrew() {
        ChipProgram p = ChipProgram.of(ChipProgram.example("dice"));
        ChipModel m = new ChipModel(p);
        m.beats(100);
        java.util.Set<Integer> seen = new java.util.TreeSet<>();
        for (int i = 0; i < 40; i++) {
            m.pins = 2;
            m.beats(5 + i % 3);
            m.pins = 0;
            m.beats(300);
            assertEquals(m.get(p, "N"), Integer.bitCount(m.out >> 4));
            seen.add(m.get(p, "N"));
        }
        assertEquals("[1, 2, 3, 4, 5, 6]", seen.toString());
    }
}
