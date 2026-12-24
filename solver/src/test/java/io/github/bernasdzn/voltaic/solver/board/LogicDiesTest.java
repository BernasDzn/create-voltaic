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
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The everyday logic chips (see {@link LogicDies}): their transistors do what their data
 * sheets' truth tables say, every line of them where that is practical.
 */
class LogicDiesTest {
    private static final double TICK = 0.05;

    /** One chip on the bench, with its supply and its inputs clipped on. */
    private static final class Rig {
        final Bench b;
        final double vcc;

        Rig(Kind kind, double vcc, String inputs) {
            this.vcc = vcc;
            b = new Bench(kind);
            b.ground("GND").hold("VCC", vcc);
            for (String s : inputs.split(" ")) {
                b.hold(s, 0);
            }
        }

        Rig(Kind kind, String inputs) {
            this(kind, 5, inputs);
        }

        Rig set(String leads, boolean high) {
            for (String s : leads.split(" ")) {
                b.hold(s, high ? vcc : 0);
            }
            return this;
        }

        /** Puts the bits of {@code word}, lowest first, on the named leads. */
        Rig word(String leads, int word) {
            String[] n = leads.split(" ");
            for (int i = 0; i < n.length; i++) {
                b.hold(n[i], (word >> i & 1) != 0 ? vcc : 0);
            }
            return this;
        }

        Rig tick() {
            b.run(TICK);
            return this;
        }

        Rig rise(String clk) {
            set(clk, false).tick();
            return set(clk, true).tick();
        }

        Rig fall(String clk) {
            set(clk, true).tick();
            return set(clk, false).tick();
        }

        boolean read(String lead) {
            double v = b.volts(lead);
            assertTrue(v > 0.9 * vcc || v < 0.1 * vcc, lead + " undecided at " + v);
            return v > vcc / 2;
        }

        int read(String... leads) {
            int w = 0;
            for (int i = 0; i < leads.length; i++) {
                w |= (read(leads[i]) ? 1 : 0) << i;
            }
            return w;
        }
    }

    private static String[] names(String s) {
        return s.split(" ");
    }

    // ---- gates ---------------------------------------------------------------------------

    private static void gates(Kind kind, int gates, int inputs, IntPredicate y) {
        StringBuilder in = new StringBuilder();
        for (int g = 1; g <= gates; g++) {
            for (int i = 0; i < inputs; i++) {
                in.append(in.length() == 0 ? "" : " ").append(g).append(inputs == 1 ? 'A' : (char) ('A' + i));
            }
        }
        for (double vcc : new double[] {5, 12}) {
            Rig r = new Rig(kind, vcc, in.toString());
            int n = 1 << inputs;
            for (int k = 0; k < n; k++) {
                // each gate at another line of the table, so a crossed wire shows
                int word = 0;
                for (int g = 0; g < gates; g++) {
                    word |= (k + g) % n << g * inputs;
                }
                r.word(in.toString(), word).tick();
                for (int g = 0; g < gates; g++) {
                    assertEquals(y.test((k + g) % n), r.read((g + 1) + "Y"),
                        kind + " gate " + (g + 1) + " with " + Integer.toBinaryString((k + g) % n) + " at " + vcc + " V");
                }
            }
        }
    }

    @Test
    void gatesFollowTheirTruthTables() {
        gates(Kind.QUAD_NAND, 4, 2, w -> w != 3);
        gates(Kind.QUAD_NOR, 4, 2, w -> w == 0);
        gates(Kind.QUAD_AND, 4, 2, w -> w == 3);
        gates(Kind.QUAD_OR, 4, 2, w -> w != 0);
        gates(Kind.QUAD_XOR, 4, 2, w -> w == 1 || w == 2);
        gates(Kind.QUAD_SCHMITT_NAND, 4, 2, w -> w != 3);
        gates(Kind.HEX_INVERTER, 6, 1, w -> w == 0);
        gates(Kind.HEX_SCHMITT, 6, 1, w -> w == 0);
        gates(Kind.TRIPLE_NAND3, 3, 3, w -> w != 7);
        gates(Kind.DUAL_NAND4, 2, 4, w -> w != 15);
    }

    @Test
    void schmittTriggersHaveTwoThresholds() {
        for (Kind k : new Kind[] {Kind.HEX_SCHMITT, Kind.QUAD_SCHMITT_NAND}) {
            Rig r = new Rig(k, k == Kind.HEX_SCHMITT ? "1A 2A 3A 4A 5A 6A" : "1A 1B 2A 2B 3A 3B 4A 4B");
            if (k == Kind.QUAD_SCHMITT_NAND) {
                r.set("1B", true);
            }
            double up = 0, down = 0;
            for (double v = 0; v <= 5 && up == 0; v += 0.1) {
                r.b.hold("1A", v);
                if (!r.tick().read("1Y")) {
                    up = v;
                }
            }
            for (double v = 5; v >= 0 && down == 0; v -= 0.1) {
                r.b.hold("1A", v);
                if (r.tick().read("1Y")) {
                    down = v;
                }
            }
            assertTrue(up > 2.6 && up < 3.6 && down < 2.4 && down > 1.4 && up - down > 0.7, k + ": " + up + " and " + down);
        }
    }

    @Test
    void aSchmittInverterAResistorAndACapacitorMakeAnOscillator() {
        Bench b = new Bench(Kind.HEX_SCHMITT);
        b.ground("GND", "2A", "3A", "4A", "5A", "6A").hold("VCC", 5);
        b.resistor("1Y", "1A", 100e3);
        b.capacitor("1A", "gnd", 1e-6);
        int[] edges = {0, 0};
        b.run(3, 1e-3, t -> {
            int now = b.volts("1Y") > 2.5 ? 1 : 0;
            edges[1] += now != edges[0] ? 1 : 0;
            edges[0] = now;
        });
        double hertz = edges[1] / 2.0 / 3;
        assertTrue(hertz > 8 && hertz < 25, "about 1.2 / RC: " + hertz);
    }

    @Test
    void threeStateBuffersLetGo() {
        Rig r = new Rig(Kind.QUAD_BUFFER, "1/OE 1A 2/OE 2A 3/OE 3A 4/OE 4A");
        r.b.resistor("1Y", "mid", 10_000);
        r.b.hold("mid", 2.5);
        r.set("1A", true).tick();
        assertTrue(r.read("1Y"));
        r.set("1A", false).tick();
        assertFalse(r.read("1Y"));
        r.set("1/OE", true).tick();
        assertEquals(2.5, r.b.volts("1Y"), 0.01, "let go: whatever else is on the wire decides");

        Rig o = new Rig(Kind.OCTAL_BUFFER, "1/OE 1A1 1A2 1A3 1A4 2/OE 2A1 2A2 2A3 2A4");
        for (int w : new int[] {0b10100101, 0b01011010, 0b11110000}) {
            o.word("1A1 1A2 1A3 1A4 2A1 2A2 2A3 2A4", w).tick();
            assertEquals(w, o.read(names("1Y1 1Y2 1Y3 1Y4 2Y1 2Y2 2Y3 2Y4")));
        }

        Rig t = new Rig(Kind.BUS_TRANSCEIVER, "DIR /OE");
        String a = "A1 A2 A3 A4 A5 A6 A7 A8", y = "B1 B2 B3 B4 B5 B6 B7 B8";
        for (int way = 0; way < 2; way++) {
            Rig x = new Rig(Kind.BUS_TRANSCEIVER, "DIR /OE " + (way == 1 ? a : y));
            x.set("DIR", way == 1);
            for (int w : new int[] {0x35, 0xCA}) {
                x.word(way == 1 ? a : y, w).tick();
                assertEquals(w, x.read(names(way == 1 ? y : a)), "way " + way);
            }
        }
    }

    // ---- decoders ------------------------------------------------------------------------

    @Test
    void decodersPullOneLineLow() {
        Rig r = new Rig(Kind.DECODER_3TO8, "A B C /G2A /G2B G1");
        String[] y = names("/Y0 /Y1 /Y2 /Y3 /Y4 /Y5 /Y6 /Y7");
        assertEquals(255, r.tick().read(y), "not enabled");
        r.set("G1", true);
        for (int i = 0; i < 8; i++) {
            assertEquals(255 ^ 1 << i, r.word("A B C", i).tick().read(y));
        }
        assertEquals(255, r.set("/G2B", true).tick().read(y));

        Rig d = new Rig(Kind.DUAL_DECODER_2TO4, "1/G 1A 1B 2/G 2A 2B");
        d.set("2/G", true);
        for (int i = 0; i < 4; i++) {
            d.word("1A 1B", i).tick();
            assertEquals(15 ^ 1 << i, d.read(names("1/Y0 1/Y1 1/Y2 1/Y3")));
            assertEquals(15, d.read(names("2/Y0 2/Y1 2/Y2 2/Y3")));
        }
    }

    @Test
    void theSelectorPicksOneOfEight() {
        Rig r = new Rig(Kind.SELECTOR_8TO1, "D0 D1 D2 D3 D4 D5 D6 D7 A B C /G");
        for (int data : new int[] {0b10110010, 0b01001101}) {
            r.word("D0 D1 D2 D3 D4 D5 D6 D7", data);
            for (int i = 0; i < 8; i++) {
                r.word("A B C", i).tick();
                assertEquals((data >> i & 1) != 0, r.read("Y"));
                assertEquals((data >> i & 1) == 0, r.read("/W"));
            }
        }
        r.set("/G", true).tick();
        assertFalse(r.read("Y"));
    }

    @Test
    void thePriorityEncoderNumbersTheHighestRequest() {
        String in = "/0 /1 /2 /3 /4 /5 /6 /7";
        Rig r = new Rig(Kind.PRIORITY_ENCODER, in + " /EI");
        for (int asks = 0; asks < 256; asks += asks < 16 ? 1 : 7) {
            r.word(in, ~asks & 255).tick();
            int top = 31 - Integer.numberOfLeadingZeros(asks);
            assertEquals(asks == 0 ? 7 : 7 ^ top, r.read(names("/A0 /A1 /A2")), "asking " + Integer.toBinaryString(asks));
            assertEquals(asks == 0, r.read("/GS"));
            assertEquals(asks != 0, r.read("/EO"));
        }
        r.set("/EI", true).tick();
        assertEquals(31, r.read(names("/A0 /A1 /A2 /GS /EO")), "off");
    }

    @Test
    void theComparatorOrdersEveryPairOfNumbers() {
        Rig r = new Rig(Kind.MAGNITUDE_COMPARATOR, "A0 A1 A2 A3 B0 B1 B2 B3 IN> IN= IN<");
        r.set("IN=", true);
        for (int a = 0; a < 16; a++) {
            for (int b = 0; b < 16; b++) {
                r.word("A0 A1 A2 A3", a).word("B0 B1 B2 B3", b).tick();
                assertEquals(a > b ? 1 : a == b ? 2 : 4, r.read(names("OUT> OUT= OUT<")), a + " and " + b);
            }
        }
        // equal here: the chip below decides
        r.word("A0 A1 A2 A3", 6).word("B0 B1 B2 B3", 6).set("IN=", false).set("IN>", true).tick();
        assertEquals(1, r.read(names("OUT> OUT= OUT<")));
        r.set("IN>", false).set("IN<", true).tick();
        assertEquals(4, r.read(names("OUT> OUT= OUT<")));
    }

    @Test
    void theSegmentDriverDrawsDigits() {
        Rig r = new Rig(Kind.SEGMENT_DRIVER, "A B C D /LT /BL LE");
        String[] seg = names("a b c d e f g");
        assertEquals(127, r.tick().read(seg), "lamp test");
        r.set("/LT", true).tick();
        assertEquals(0, r.read(seg), "blanked");
        r.set("/BL", true);
        int[] digits = {0b0111111, 0b0000110, 0b1011011, 0b1001111, 0b1100110, 0b1101101, 0b1111100, 0b0000111, 0b1111111,
            0b1100111, 0, 0, 0, 0, 0, 0};
        for (int d = 0; d < 16; d++) {
            assertEquals(digits[d], r.word("A B C D", d).tick().read(seg), "digit " + d);
        }
        r.word("A B C D", 3).tick();
        r.set("LE", true).tick();
        r.word("A B C D", 7).tick();
        assertEquals(digits[3], r.read(seg), "latched");
    }

    // ---- registers -------------------------------------------------------------------------

    @Test
    void theShiftRegisterShowsItsByteAllAtOnce() {
        Rig r = new Rig(Kind.SHIFT_REGISTER_8, "SER SRCLK RCLK /CLR /OE");
        r.set("/CLR", true).tick();
        String[] q = names("QA QB QC QD QE QF QG QH");
        int before = 0;
        for (int w : new int[] {0b10110010, 0b01001101, 0xFF}) {
            for (int i = 7; i >= 0; i--) { // QH's bit first
                r.set("SER", (w >> i & 1) != 0).rise("SRCLK");
                assertEquals(before, r.read(q), "nothing shows while it shifts");
            }
            assertEquals((w & 128) != 0, r.read("QH'"));
            r.rise("RCLK");
            assertEquals(w, r.read(q));
            before = w;
        }
        r.set("/CLR", false).tick();
        assertFalse(r.read("QH'"));
        assertEquals(0xFF, r.read(q), "the output latch keeps its byte");
        r.rise("RCLK");
        assertEquals(0, r.read(q));
    }

    @Test
    void theParallelLoadRegisterClocksItsByteOut() {
        String in = "A B C D E F G H";
        Rig r = new Rig(Kind.PARALLEL_LOAD_REGISTER, in + " /LD CLK INH SER");
        for (int w : new int[] {0b10110010, 0b01001101}) {
            r.word(in, w).set("/LD", false).tick();
            r.set("/LD", true).tick();
            for (int i = 7; i >= 0; i--) {
                assertEquals((w >> i & 1) != 0, r.read("QH"), "bit " + i);
                assertEquals((w >> i & 1) == 0, r.read("/QH"));
                r.rise("CLK");
            }
        }
        r.word(in, 0x80).set("/LD CLK", false).tick();
        r.set("INH", true).tick();
        r.set("/LD", true).tick();
        r.rise("CLK").rise("CLK");
        assertTrue(r.read("QH"), "inhibited, it holds");
    }

    @Test
    void theSerialInRegisterShiftsAndClears() {
        Rig r = new Rig(Kind.SERIAL_IN_REGISTER, "A B CLK /CLR");
        r.set("/CLR B", true).tick();
        int expect = 0;
        for (int i = 0; i < 20; i++) {
            boolean bit = (0b1011001110001011 >> i & 1) != 0;
            r.set("A", bit).rise("CLK");
            expect = (expect << 1 | (bit ? 1 : 0)) & 255;
            assertEquals(expect, r.read(names("QA QB QC QD QE QF QG QH")), "clock " + i);
        }
        assertEquals(0, r.set("/CLR", false).tick().read(names("QA QB QC QD QE QF QG QH")));
    }

    @Test
    void latchesFollowAndFlipFlopsSample() {
        String d = "D1 D2 D3 D4 D5 D6 D7 D8";
        String[] q = names("Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8");
        Rig l = new Rig(Kind.OCTAL_LATCH, d + " LE /OE");
        l.set("LE", true);
        assertEquals(0x5A, l.word(d, 0x5A).tick().read(q));
        assertEquals(0xA5, l.word(d, 0xA5).tick().read(q), "open: it follows");
        l.set("LE", false).tick();
        assertEquals(0xA5, l.word(d, 0xFF).tick().read(q), "shut: it holds");
        Rig f = new Rig(Kind.OCTAL_FLIP_FLOP, d + " CLK /OE");
        for (int w : new int[] {0x5A, 0xA5, 0x0F}) {
            assertEquals(w, f.word(d, w).rise("CLK").read(q));
            assertEquals(w, f.word(d, ~w & 255).tick().read(q), "the clock is up, but only its edge counts");
            assertEquals(w, f.set("CLK", false).tick().read(q));
        }
    }

    @Test
    void jkFlipFlopsSetResetHoldAndToggle() {
        Rig r = new Rig(Kind.DUAL_JK, "J1 K1 CLK1 SET1 RST1 J2 K2 CLK2 SET2 RST2");
        r.tick();
        boolean q = false;
        int[] orders = {2, 0, 3, 3, 1, 3, 0, 1, 2, 3, 3, 3}; // {K, J} bits: J = 2, K = 1
        for (int o : orders) {
            r.set("J1", (o & 2) != 0).set("K1", (o & 1) != 0).rise("CLK1");
            q = o == 2 || o != 1 && (o == 3) != q;
            assertEquals(q, r.read("Q1"), "J K = " + o);
            assertEquals(!q, r.read("/Q1"));
            assertFalse(r.read("Q2"), "the other half stays out of it");
        }
        r.set("SET2", true).tick();
        assertTrue(r.read("Q2"));
        r.set("SET2", false).tick();
        assertTrue(r.read("Q2"));
        r.set("RST2", true).tick();
        assertFalse(r.read("Q2"));
    }

    // ---- counters --------------------------------------------------------------------------

    @Test
    void theFourBitCounterCountsLoadsAndCarries() {
        Rig r = new Rig(Kind.COUNTER_4BIT, "A B C D CLK /CLR /LOAD ENP ENT");
        String[] q = names("QA QB QC QD");
        r.tick();
        r.set("/CLR /LOAD ENP ENT", true).tick();
        for (int i = 1; i <= 18; i++) {
            r.rise("CLK");
            assertEquals(i & 15, r.read(q), "clock " + i);
            assertEquals((i & 15) == 15, r.read("RCO"));
        }
        r.word("A B C D", 13).set("/LOAD", false).rise("CLK");
        assertEquals(13, r.read(q));
        r.set("/LOAD", true).set("ENP", false).rise("CLK");
        assertEquals(13, r.read(q), "not enabled");
        r.set("/CLR", false).tick();
        assertEquals(0, r.read(q));
    }

    @Test
    void theDecadeCounterCountsBcdAndResets() {
        // QA wired to CKB
        Rig r = new Rig(Kind.DECADE_COUNTER, "CKA R01 R02 R91 R92");
        r.b.resistor("QA", "CKB", 0.01);
        String[] q = names("QA QB QC QD");
        r.tick();
        for (int i = 1; i <= 23; i++) {
            r.fall("CKA");
            assertEquals(i % 10, r.read(q), "clock " + i);
        }
        r.set("R01 R02", true).tick();
        assertEquals(0, r.read(q));
        r.set("R91 R92", true).tick();
        assertEquals(9, r.read(q), "nine wins");
        r.set("R01 R02 R91 R92", false).tick();
        r.fall("CKA");
        assertEquals(0, r.read(q));
    }

    @Test
    void theJohnsonCounterRaisesOneOutputAtATime() {
        Rig r = new Rig(Kind.JOHNSON_COUNTER, "CLK /CE RST");
        String[] q = names("Q0 Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9");
        r.tick();
        assertEquals(1, r.read(q));
        for (int i = 1; i <= 23; i++) {
            r.rise("CLK");
            assertEquals(1 << i % 10, r.read(q), "clock " + i);
            assertEquals(i % 10 < 5, r.read("CO"));
        }
        r.set("CLK", false).tick();
        r.set("/CE", true).rise("CLK");
        assertEquals(1 << 3, r.read(q), "held");
        r.set("RST", true).tick();
        assertEquals(1, r.read(q));
    }

    @Test
    void theRippleCounterCountsInBinary() {
        Rig r = new Rig(Kind.RIPPLE_COUNTER, "CLK RST");
        String[] q = names("Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9 Q10 Q11 Q12");
        r.tick();
        for (int i = 1; i <= 70; i++) {
            r.fall("CLK");
            assertEquals(i, r.read(q));
        }
        int[] falls = {70};
        boolean[] high = {false};
        r.b.run(1.1, 1e-3, t -> {
            falls[0] += high[0] ? 1 : 0;
            high[0] = !high[0];
            r.set("CLK", high[0]);
        });
        r.tick();
        assertEquals(falls[0], r.read(q));
        r.set("RST", true).tick();
        assertEquals(0, r.read(q));
    }

    @Test
    void theOscillatorCounterClocksItself() {
        Bench b = new Bench(Kind.OSCILLATOR_COUNTER);
        b.ground("GND").hold("VCC", 5);
        b.hold("RST", 5);
        // 1 / (2.2 R C) = 45 Hz with 100k and 100 nF
        b.resistor("RTC", "x", 100e3);
        b.capacitor("CTC", "x", 100e-9);
        b.resistor("RS", "x", 1e6);
        b.run(0.1);
        assertTrue(b.volts("RTC") > 4.9, "a reset holds the oscillator still");
        b.hold("RST", 0);
        int[] edges = {0, 0};
        b.run(1.5, 1e-3, t -> {
            int now = b.volts("Q4") > 2.5 ? 1 : 0;
            edges[1] += now > edges[0] ? 1 : 0;
            edges[0] = now;
        });
        // Q4 rises every 16 cycles, the first time after 8
        assertEquals(1.5 * 45.5 / 16 + 0.5, edges[1], 1);
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"QUAD_NAND", "SHIFT_REGISTER_8", "OSCILLATOR_COUNTER", "BUS_TRANSCEIVER"})
    void tooMuchSupplyKillsThem(Kind kind) {
        Bench b = new Bench(kind);
        b.ground("GND").hold("VCC", 24);
        b.run(0.5);
        assertTrue(b.failed());
    }

    @ParameterizedTest
    @ValueSource(doubles = {3.3, 9, 15})
    void theyCountOnAnySupplyInTheirRange(double vcc) {
        Rig r = new Rig(Kind.JOHNSON_COUNTER, vcc, "CLK /CE RST");
        Rig c = new Rig(Kind.RIPPLE_COUNTER, vcc, "CLK RST");
        r.tick();
        c.tick();
        for (int i = 1; i <= 12; i++) {
            r.rise("CLK");
            c.fall("CLK");
            assertEquals(1 << i % 10, r.read(names("Q0 Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9")));
            assertEquals(i, c.read(names("Q1 Q2 Q3 Q4 Q5 Q6 Q7 Q8 Q9 Q10 Q11 Q12")));
        }
    }
}
