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

/** What tools/computer/vt430.v says the chip does with its words, to hold the compiler and the transistors against. */
final class ChipModel {
    final int[] words, memory = new int[ChipProgram.MEMORY];
    int a, x, pc, pins, out, dir, until, tone, volts, count;
    /** The words of memory that something has been put in: the others may hold anything. */
    final java.util.BitSet written = new java.util.BitSet();
    boolean c, l, done, asleep, awaiting;
    /** Beats since the start, instructions done, and beats before it that it woke. */
    int beats;
    long steps;
    /** What LEVEL finds, thousandths of the supply, by pin. */
    final int[] level = new int[ChipProgram.VOLT_PINS];

    ChipModel(ChipProgram p) {
        words = p.words();
    }

    private int from(int n, boolean m) {
        if (!m) {
            return n;
        }
        if ((n & 512) == 0) {
            return memory[(n & 256) != 0 ? x : n & 127];
        }
        return switch (n & 15) {
            case 0 -> (pins & ~dir | out & dir) & 0x7ff;
            case 1 -> out;
            case 2 -> dir;
            case 3 -> beats & 0xffff;
            case 5 -> beats >> 2 & 0xffff;
            case 7 -> (done ? 0x8000 : 0) | count;
            default -> 0;
        };
    }

    /** One of its slow clock's beats. */
    void beat() {
        beats++;
        if (asleep && (!awaiting || (beats & 0xffff) == until)) {
            asleep = false;
        }
        if ((volts & 16) != 0 && !done) {
            for (int i = 0; i < level.length; i++) {
                if ((volts >> i & 1) != 0) {
                    count = count + level[i] + ChipCompiler.LEVEL_LEAST & 0x7ff;
                }
            }
            done = true;
        }
    }

    /** Runs until it sleeps, or has done {@code most} instructions. */
    ChipModel run(long most) {
        while (!asleep && most-- > 0) {
            step();
        }
        return this;
    }

    /** Runs for {@code n} beats, doing as much in each as the chip has time for. */
    ChipModel beats(int n) {
        for (int i = 0; i < n; i++) {
            run(62);
            beat();
        }
        return this;
    }

    private void step() {
        int w = words[pc], op = w >> 12 & 15, n = w & 0x7ff;
        boolean m = (w & 0x800) != 0;
        pc = pc + 1 & 0x7ff;
        steps++;
        int b = op == ST ? 0 : from(n, m);
        switch (op) {
            case 0 -> a = b;
            case 1, 2 -> {
                int s = a + b + (op == 2 && c ? 1 : 0);
                c = s > 0xffff;
                a = s & 0xffff;
            }
            case 3 -> {
                c = a >= b;
                l = (short) a < (short) b;
                a = a - b & 0xffff;
            }
            case 4 -> a &= b;
            case 5 -> a |= b;
            case 6 -> a ^= b;
            case 7 -> {
                c = (a & 1) != 0;
                a = m ? ((short) a >> 1) & 0xffff : a >> 1;
            }
            case ST -> {
                if ((n & 512) == 0) {
                    int at = (n & 256) != 0 ? x : n & 127;
                    memory[at] = a;
                    written.set(at);
                    break;
                }
                switch (n & 15) {
                    case 1 -> out = a & 0x7ff;
                    case 2 -> dir = a & 0x7fff;
                    case 4 -> until = a;
                    case 6 -> tone = a & 1023;
                    case 7 -> {
                        volts = a & 31;
                        done &= (volts & 16) != 0;
                    }
                    case 8 -> x = a & 127;
                    default -> throw new IllegalStateException("written to " + n);
                }
            }
            case 9 -> a = words[a & 0x7ff];
            case 10 -> pc = b & 0x7ff;
            case 11 -> {
                a = pc;
                pc = n;
            }
            case 12 -> pc = (a == 0) != m ? n : pc;
            case 13 -> pc = c != m ? n : pc;
            case 14 -> pc = l != m ? n : pc;
            default -> {
                asleep = true;
                awaiting = m;
            }
        }
    }

    private static final int ST = 8;

    /** What a program calls {@code name}, or the {@code i}th of a row. */
    static int at(ChipProgram p, String name, int i) {
        return p.names().stream().filter(n -> n.name().equals(name)).findFirst().orElseThrow().at() + i;
    }

    int get(ChipProgram p, String name) {
        return (short) memory[at(p, name, 0)];
    }

    int get(ChipProgram p, String name, int i) {
        return (short) memory[at(p, name, i)];
    }
}
