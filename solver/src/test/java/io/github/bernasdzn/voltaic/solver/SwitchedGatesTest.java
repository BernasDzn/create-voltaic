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
package io.github.bernasdzn.voltaic.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BigDies;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The insides of big chips from edge to edge, on ideal pads. */
class SwitchedGatesTest {
    /** A die by itself: its ports set and read by hand. */
    static final class Bench {
        final BigDies.Drawn die;
        final SwitchedGates gates;
        long t;

        Bench(BigDies.Drawn die) {
            this.die = die;
            gates = new SwitchedGates(die.die().net, 1, 5);
        }

        void set(String port, int value) {
            int[] p = die.ports().get(port);
            for (int i = 0; i < p.length; i++) {
                gates.drive(die.die().ports[p[i]], (value >> i & 1) != 0, 7, t);
            }
        }

        int get(String port) {
            int v = 0;
            int[] p = die.ports().get(port);
            for (int i = 0; i < p.length; i++) {
                v |= gates.high(die.die().ports[p[i]]) ? 1 << i : 0;
            }
            return v;
        }

        void go(double microseconds) {
            t += (long) (microseconds * 1e6);
            while (gates.run(t) >= 0) {
                // on to t
            }
        }
    }

    /** A processor on an ideal memory; returns the address it fetches its last instruction from. */
    static int run(Bench cpu, byte[] memory, int clocks) {
        cpu.set("res_n", 0);
        cpu.set("irq_n", 1);
        cpu.set("nmi_n", 1);
        int fetched = -1;
        for (int k = 0; k < clocks; k++) {
            if (k == 6) {
                cpu.set("res_n", 1);
            }
            cpu.set("clk", 0);
            cpu.go(10);
            int at = cpu.get("ab");
            if (cpu.get("we") == 0) {
                cpu.set("di", memory[at] & 255);
            } else {
                memory[at] = (byte) cpu.get("dout");
            }
            if (cpu.get("sync") != 0 && k > 6) {
                if (at == fetched) {
                    return at; // it jumps to itself: done
                }
                fetched = at;
            }
            cpu.go(10);
            cpu.set("clk", 1);
            cpu.go(20);
        }
        return fetched;
    }

    @Test
    void theProcessorAddsUpTheNumbersToAHundred() {
        byte[] memory = new byte[65536];
        int[] program = {
            0xA9, 0x00, 0x85, 0x10, 0x85, 0x11, //  LDA #0  STA $10  STA $11
            0xA2, 0x64,                         //  LDX #100
            0x18, 0x8A, 0x65, 0x10, 0x85, 0x10, //  CLC  TXA  ADC $10  STA $10
            0x90, 0x02, 0xE6, 0x11,             //  BCC +2  INC $11
            0xCA, 0xD0, 0xF3,                   //  DEX  BNE
            0x4C, 0x15, 0x02};                  //  JMP *
        for (int i = 0; i < program.length; i++) {
            memory[0x200 + i] = (byte) program[i];
        }
        memory[0xfffd] = 2;
        Bench cpu = new Bench(BigDies.processor());
        assertEquals(0x215, run(cpu, memory, 6000));
        assertEquals(5050, memory[0x10] & 255 | (memory[0x11] & 255) << 8);
        double q = cpu.gates.takeCharge();
        assertTrue(q > 1e-7 && q < 1e-2, "charge " + q);
    }

    @Test
    void aMemoryKeepsWhatIsWrittenToIt() {
        Bench ram = new Bench(BigDies.ram(15));
        ram.set("ce_n", 1);
        ram.set("oe_n", 0);
        ram.set("we_n", 1);
        ram.go(2);
        java.util.Random random = new java.util.Random(4);
        int[] at = new int[60], value = new int[60];
        for (int i = 0; i < at.length; i++) {
            at[i] = random.nextInt(1 << 15);
            value[i] = random.nextInt(256);
            ram.set("a", at[i]);
            ram.set("we_n", 0);
            ram.set("di", value[i]);
            ram.go(2);
            assertEquals(0, ram.get("oe"));
            ram.set("ce_n", 0);
            ram.go(2);
            ram.set("ce_n", 1);
            ram.go(2);
        }
        ram.set("we_n", 1);
        for (int i = at.length - 1; i >= 0; i--) {
            // half the time the address moves while the row is open
            if (i % 2 == 0) {
                ram.set("ce_n", 1);
                ram.go(1);
            }
            ram.set("a", at[i]);
            ram.set("ce_n", 0);
            ram.go(2);
            assertEquals(value[i], ram.get("dout"), "word " + at[i]);
            assertEquals(1, ram.get("oe"));
        }
        ram.set("ce_n", 1);
        ram.go(2);
        assertEquals(0, ram.get("oe"));
    }

    @Test
    void aProgramMemoryShowsItsWords() {
        Bench rom = new Bench(BigDies.rom(13));
        byte[] data = rom.gates.memory(0);
        new java.util.Random(5).nextBytes(data);
        rom.set("oe_n", 0);
        rom.set("ce_n", 0);
        for (int a : new int[] {0, 1, 5, 4096, 8191, 4097, 77}) {
            rom.set("a", a);
            rom.go(3);
            assertEquals(data[a] & 255, rom.get("dout"), "word " + a);
        }
    }
}
