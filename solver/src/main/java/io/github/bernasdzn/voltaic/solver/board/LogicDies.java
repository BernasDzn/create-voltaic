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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The dies of the everyday logic chips, wired of {@link LogicIc}'s cells between leads they
 * find by name ({@link Kind#leadNames}). As there, nothing computes logic: gates are
 * complementary pairs of transistors, storage is transmission gates and inverter loops, and
 * a counter counts because its flip-flops feed each other.
 */
final class LogicDies {
    private static final int NONE = LogicIc.NONE;

    private final LogicIc ic;
    private final Map<String, Integer> leads = new HashMap<>();

    private LogicDies(LogicIc ic, Kind kind, int[] n) {
        String[] names = kind.leadNames();
        for (int i = 0; i < names.length; i++) {
            leads.put(names[i], n[i]);
        }
        this.ic = ic;
    }

    /** Whether this class has a die for {@code kind}. */
    static boolean builds(Kind kind) {
        return switch (kind) {
            case SHIFT_REGISTER, DUAL_FLIP_FLOP, REGISTER, ADDER, MUX, PROM -> true;
            default -> hasGates(kind);
        };
    }

    private static boolean hasGates(Kind kind) {
        return kind.ordinal() >= Kind.QUAD_NAND.ordinal() && kind.ordinal() <= Kind.OSCILLATOR_COUNTER.ordinal();
    }

    /** Builds {@code kind}'s die between the nodes {@code n} of its leads; {@code text}: a PROM's words. */
    static LogicIc build(Circuit c, Kind kind, int[] n, double supply, String text) {
        List<String> names = List.of(kind.leadNames());
        LogicIc ic = new LogicIc(c, n[names.indexOf("VCC")], n[names.indexOf("GND")], supply);
        place(ic, kind, n, text);
        return ic;
    }

    /** Lays the transistors of a {@code kind} between the nodes {@code n} of its leads, on {@code ic}. */
    static void place(LogicIc ic, Kind kind, int[] n, String text) {
        LogicDies d = new LogicDies(ic, kind, n);
        switch (kind) {
            case SHIFT_REGISTER -> LogicIc.shiftRegister(ic, n);
            case DUAL_FLIP_FLOP -> LogicIc.dualFlipFlop(ic, n);
            case REGISTER -> LogicIc.register(ic, n);
            case ADDER -> LogicIc.adder(ic, n);
            case MUX -> LogicIc.mux(ic, n);
            case PROM -> LogicIc.prom(ic, n, LogicIc.program(text));
            case QUAD_NAND -> d.gates(4, "nand");
            case QUAD_NOR -> d.gates(4, "nor");
            case QUAD_AND -> d.gates(4, "and");
            case QUAD_OR -> d.gates(4, "or");
            case QUAD_XOR -> d.gates(4, "xor");
            case QUAD_SCHMITT_NAND -> d.gates(4, "schmitt");
            case HEX_INVERTER -> d.gates(6, "nand");
            case HEX_SCHMITT -> d.gates(6, "schmitt");
            case TRIPLE_NAND3 -> d.gates(3, "nand");
            case DUAL_NAND4 -> d.gates(2, "nand");
            case QUAD_BUFFER -> d.quadBuffer();
            case OCTAL_BUFFER -> d.octalBuffer();
            case BUS_TRANSCEIVER -> d.transceiver();
            case DECODER_3TO8 -> d.decoder3to8();
            case DUAL_DECODER_2TO4 -> d.decoder2to4();
            case SELECTOR_8TO1 -> d.selector();
            case PRIORITY_ENCODER -> d.priorityEncoder();
            case MAGNITUDE_COMPARATOR -> d.comparator();
            case SEGMENT_DRIVER -> d.segmentDriver();
            case SHIFT_REGISTER_8 -> d.shiftRegister8();
            case PARALLEL_LOAD_REGISTER -> d.parallelLoad();
            case SERIAL_IN_REGISTER -> d.serialIn();
            case OCTAL_LATCH -> d.octalStore(true);
            case OCTAL_FLIP_FLOP -> d.octalStore(false);
            case DUAL_JK -> d.dualJk();
            case COUNTER_4BIT -> d.counter4();
            case DECADE_COUNTER -> d.decadeCounter();
            case JOHNSON_COUNTER -> d.johnsonCounter();
            case RIPPLE_COUNTER -> d.rippleCounter();
            case OSCILLATOR_COUNTER -> d.oscillatorCounter();
            default -> throw new IllegalStateException("no die for " + kind);
        }
    }

    private int lead(String name) {
        Integer n = leads.get(name);
        if (n == null) {
            throw new IllegalStateException("no lead " + name);
        }
        return n;
    }

    private int not(int a) {
        return ic.inverter(a, true);
    }

    /** {a, not a} of a lead, through the chip's own input buffer. */
    private int[] both(String name) {
        int n = not(lead(name));
        return new int[] {ic.inverter(n, false), n};
    }

    /** Joins a node on the die to a lead through two inverters, the last one wide. */
    private void out(int node, String name) {
        ic.buffer(node, lead(name));
    }

    /** Joins the inverse of a node on the die to a lead through one wide inverter. */
    private void outN(int node, String name) {
        ic.invertingBuffer(node, lead(name));
    }

    // ---- gates and buffers -------------------------------------------------------------

    /** {@code count} gates of one sort, on leads 1A 1B .. 1Y, 2A .. */
    private void gates(int count, String sort) {
        for (int g = 1; g <= count; g++) {
            int inputs = 0;
            int[] in = new int[4];
            for (char c = 'A'; c <= 'D'; c++) {
                Integer n = leads.get("" + g + c);
                if (n != null) {
                    in[inputs++] = n;
                }
            }
            in = java.util.Arrays.copyOf(in, inputs);
            String y = g + "Y";
            switch (sort) {
                case "nand" -> out(ic.nand(in), y);
                case "and" -> outN(ic.nand(in), y);
                case "nor" -> out(ic.nor(true, in), y);
                case "or" -> outN(ic.nor(true, in), y);
                case "xor" -> out(ic.xor(in[0], in[1]), y);
                default -> out(ic.schmitt(in), y);
            }
        }
    }

    private void quadBuffer() {
        for (int g = 1; g <= 4; g++) {
            int[] off = both(g + "/OE");
            ic.threeState(ic.delayed(lead(g + "A")), off[1], off[0], lead(g + "Y"));
        }
    }

    private void octalBuffer() {
        for (int half = 1; half <= 2; half++) {
            int[] off = both(half + "/OE");
            for (int b = 1; b <= 4; b++) {
                ic.threeState(ic.delayed(lead(half + "A" + b)), off[1], off[0], lead(half + "Y" + b));
            }
        }
    }

    private void transceiver() {
        int[] off = both("/OE"), dir = both("DIR");
        int toB = ic.nor(false, off[0], dir[1]), toA = ic.nor(false, off[0], dir[0]);
        int toBn = not(toB), toAn = not(toA);
        for (int b = 1; b <= 8; b++) {
            ic.threeState(ic.delayed(lead("A" + b)), toB, toBn, lead("B" + b));
            ic.threeState(ic.delayed(lead("B" + b)), toA, toAn, lead("A" + b));
        }
    }

    // ---- decoders ----------------------------------------------------------------------

    private void decoder3to8() {
        int[][] in = {both("A"), both("B"), both("C")};
        int on = ic.nor(false, lead("/G2A"), lead("/G2B"), not(lead("G1")));
        for (int y = 0; y < 8; y++) {
            out(ic.nand(on, in[0][1 - (y & 1)], in[1][1 - (y >> 1 & 1)], in[2][1 - (y >> 2)]), "/Y" + y);
        }
    }

    private void decoder2to4() {
        for (int half = 1; half <= 2; half++) {
            int[][] in = {both(half + "A"), both(half + "B")};
            int on = not(lead(half + "/G"));
            for (int y = 0; y < 4; y++) {
                out(ic.nand(on, in[0][1 - (y & 1)], in[1][1 - (y >> 1)]), half + "/Y" + y);
            }
        }
    }

    /** A tree of transmission gates, C choosing between two halves, B and A within them. */
    private void selector() {
        int[][] sel = {both("A"), both("B"), both("C")};
        int[] level = new int[8];
        for (int i = 0; i < 8; i++) {
            level[i] = ic.delayed(lead("D" + i));
        }
        for (int s = 0; s < 3; s++) {
            int[] next = new int[level.length / 2];
            for (int i = 0; i < next.length; i++) {
                next[i] = ic.node();
                ic.transmission(level[2 * i], next[i], sel[s][1], sel[s][0]);
                ic.transmission(level[2 * i + 1], next[i], sel[s][0], sel[s][1]);
            }
            level = next;
        }
        int y = ic.nor(false, not(level[0]), lead("/G"));
        out(y, "Y");
        outN(y, "/W");
    }

    private void priorityEncoder() {
        // of each input, pulled low when it asks: asks[k] high, and its inverse
        int[] asks = new int[8], quiet = new int[8];
        for (int k = 0; k < 8; k++) {
            asks[k] = ic.inverter(lead("/" + k), false);
            quiet[k] = ic.inverter(asks[k], true);
        }
        int on = not(lead("/EI"));
        int none = ic.nor(true, ic.nand(quiet[0], quiet[1], quiet[2], quiet[3]), ic.nand(quiet[4], quiet[5], quiet[6], quiet[7]));
        int eo = ic.nand(none, on);
        out(eo, "/EO");
        out(ic.nand(on, eo), "/GS");
        // each bit of the number: some input with that bit set, and no higher one without it
        int a2 = ic.nand(quiet[4], quiet[5], quiet[6], quiet[7]);
        int a1 = ic.nand(quiet[7], quiet[6], ic.nand(asks[3], quiet[4], quiet[5]), ic.nand(asks[2], quiet[4], quiet[5]));
        int a0 = ic.nand(quiet[7], ic.nand(asks[5], quiet[6]), ic.nand(asks[3], quiet[4], quiet[6]),
            ic.nand(asks[1], quiet[2], quiet[4], quiet[6]));
        out(ic.nand(on, a2), "/A2");
        out(ic.nand(on, a1), "/A1");
        out(ic.nand(on, a0), "/A0");
    }

    private void comparator() {
        int[] more = new int[4], less = new int[4], same = new int[4];
        int[][] a = new int[4][], b = new int[4][];
        for (int i = 0; i < 4; i++) {
            a[i] = both("A" + i);
            b[i] = both("B" + i);
            same[i] = ic.inverter(ic.xor(a[i][0], b[i][0]), true);
        }
        int s32 = ic.and(same[3], same[2]), s321 = ic.and(same[3], same[2], same[1]);
        int all = ic.and(same[3], same[2], same[1], same[0]);
        for (int i = 0; i < 4; i++) {
            // A over B at bit i, with every bit above it the same (each the low side of a NAND)
            int above = i == 3 ? ic.vcc : i == 2 ? same[3] : i == 1 ? s32 : s321;
            more[i] = i == 3 ? ic.nand(a[i][0], b[i][1]) : ic.nand(above, a[i][0], b[i][1]);
            less[i] = i == 3 ? ic.nand(a[i][1], b[i][0]) : ic.nand(above, a[i][1], b[i][0]);
        }
        int[] gt = both("IN>"), lt = both("IN<"), eq = both("IN=");
        out(ic.nand(more[3], more[2], more[1], more[0], ic.nand(all, lt[1], eq[1])), "OUT>");
        out(ic.nand(less[3], less[2], less[1], less[0], ic.nand(all, gt[1], eq[1])), "OUT<");
        outN(ic.nand(all, eq[0]), "OUT=");
    }

    /** Which digits leave each segment dark: 6 and 9 without their tails, as the real chip draws them. */
    private static final int[][] DARK = {{1, 4, 6}, {5, 6}, {2}, {1, 4, 7, 9}, {1, 3, 4, 5, 7, 9}, {1, 2, 3, 7}, {0, 1, 7}};

    private void segmentDriver() {
        int[] hold = both("LE");
        int[][] bit = new int[4][];
        String[] names = {"A", "B", "C", "D"};
        for (int i = 0; i < 4; i++) {
            bit[i] = ic.latch(ic.delayed(lead(names[i])), hold[1], hold[0]);
        }
        int[] digit = new int[10];
        for (int d = 0; d < 10; d++) {
            if (d != 8) { // no segment is dark for an 8
                digit[d] = ic.nor(d == 0, bit[0][d & 1], bit[1][d >> 1 & 1], bit[2][d >> 2 & 1], bit[3][d >> 3]);
            }
        }
        int[] test = both("/LT");
        // dark for every segment: /BL low, or a number past 9 (D with B or C)
        int over = ic.nor(false, bit[3][1], ic.nor(true, bit[1][0], bit[2][0]));
        int lit = ic.nor(true, over, not(lead("/BL")));
        for (int s = 0; s < 7; s++) {
            int[] dark = DARK[s];
            int first = dark.length, rest = 0;
            if (dark.length > 4) {
                first = 3;
                rest = dark.length - 3;
            }
            int[] a = new int[first];
            for (int i = 0; i < first; i++) {
                a[i] = digit[dark[i]];
            }
            int clear = first == 1 ? not(a[0]) : ic.nor(true, a);
            int on;
            if (rest > 0) {
                int[] more = new int[rest];
                for (int i = 0; i < rest; i++) {
                    more[i] = digit[dark[first + i]];
                }
                on = ic.nand(clear, ic.nor(true, more), lit);
            } else {
                on = ic.nand(clear, lit);
            }
            // lit, or the lamp test: through a wide pair that can light a segment on its own
            int offN = ic.nand(on, test[0]); // high: light it
            int drive = ic.inverter(offN, true);
            ic.inverter(drive, lead("" + (char) ('a' + s)), 3 * LogicIc.OUT_BETA);
        }
    }

    // ---- registers ---------------------------------------------------------------------

    /** The clock and its inverse from a node that rises when the flip-flops should take their data. */
    private int[] clock(int rising) {
        int n = not(rising);
        return new int[] {ic.inverter(n, false), n};
    }

    private void shiftRegister8() {
        int[] shift = clock(lead("SRCLK")), show = clock(lead("RCLK")), clrN = both("/CLR"), off = both("/OE");
        int d = ic.delayed(lead("SER"));
        for (int i = 0; i < 8; i++) {
            int[] q = ic.flop(d, shift[0], shift[1], NONE, NONE, clrN[1], clrN[0]);
            int next = ic.inverter(q[1], false); // two inverters behind q: the next stage's hold time
            int[] shown = ic.flop(next, show[0], show[1], NONE, NONE, NONE, NONE);
            ic.threeState(shown[0], off[1], off[0], lead("Q" + (char) ('A' + i)));
            d = next;
        }
        out(d, "QH'");
    }

    private void parallelLoad() {
        int[] load = both("/LD"); // {not loading, loading}
        int[] clk = clock(ic.or(lead("CLK"), lead("INH")));
        int d = ic.delayed(lead("SER"));
        int[] q = null;
        for (int i = 0; i < 8; i++) {
            int[] p = both("" + (char) ('A' + i));
            int setN = ic.nand(load[1], p[0]), clrN = ic.nand(load[1], p[1]);
            q = ic.flop(d, clk[0], clk[1], ic.inverter(setN, false), setN, ic.inverter(clrN, false), clrN);
            d = ic.delayed(q[0]);
        }
        out(d, "QH");
        outN(d, "/QH");
    }

    private void serialIn() {
        int[] clk = clock(lead("CLK")), clrN = both("/CLR");
        int d = ic.and(lead("A"), lead("B"));
        for (int i = 0; i < 8; i++) {
            int[] q = ic.flop(d, clk[0], clk[1], NONE, NONE, clrN[1], clrN[0]);
            d = ic.inverter(q[1], false);
            out(d, "Q" + (char) ('A' + i));
        }
    }

    private void octalStore(boolean transparent) {
        int[] off = both("/OE");
        int[] clk = clock(lead(transparent ? "LE" : "CLK"));
        for (int i = 1; i <= 8; i++) {
            int d = ic.delayed(lead("D" + i));
            int[] q = transparent ? ic.latch(d, clk[0], clk[1]) : ic.flop(d, clk[0], clk[1], NONE, NONE, NONE, NONE);
            ic.threeState(q[0], off[1], off[0], lead("Q" + i));
        }
    }

    private void dualJk() {
        for (int i = 1; i <= 2; i++) {
            int[] clk = clock(lead("CLK" + i)), set = both("SET" + i), clr = both("RST" + i);
            int d = ic.node(), hold = ic.node(true);
            int[] q = ic.flop(d, clk[0], clk[1], set[0], set[1], clr[0], clr[1]);
            // D is J while Q is low, and not K while it is high
            int qN = ic.inverter(q[0], true), qq = ic.inverter(qN, false);
            ic.transmission(ic.delayed(lead("J" + i)), d, qN, qq);
            ic.transmission(hold, d, qq, qN);
            ic.inverter(lead("K" + i), hold, LogicIc.BETA);
            outN(qN, "Q" + i);
            outN(qq, "/Q" + i);
        }
    }

    // ---- counters ----------------------------------------------------------------------

    private void counter4() {
        int[] clk = clock(lead("CLK")), clrN = both("/CLR"), load = both("/LOAD"), ent = both("ENT");
        String[] names = {"A", "B", "C", "D"};
        int[] q = new int[4];
        int toggles = ic.and(ent[0], lead("ENP")), below = toggles;
        for (int i = 0; i < 4; i++) {
            int d = ic.node();
            int[] f = ic.flop(d, clk[0], clk[1], NONE, NONE, clrN[1], clrN[0]);
            q[i] = ic.inverter(f[1], false);
            // the number on the leads while /LOAD is low, else q turned over if every bit below is set
            ic.transmission(ic.delayed(lead(names[i])), d, load[1], load[0]);
            ic.transmission(ic.delayed(ic.xor(q[i], below)), d, load[0], load[1]);
            out(q[i], "Q" + names[i]);
            if (i < 3) {
                below = ic.and(below, q[i]);
            }
        }
        outN(ic.nand(ent[0], q[0], q[1], q[2], q[3]), "RCO");
    }

    private void decadeCounter() {
        int zeroN = ic.nand(lead("R01"), lead("R02"));
        int nineN = ic.nand(lead("R91"), lead("R92"));
        int nine = ic.inverter(nineN, false);
        int clearN = ic.nand(ic.inverter(zeroN, false), nineN), clear = ic.inverter(clearN, false); // QA, QD: 9 wins
        int wipe = ic.nand(zeroN, nineN), wipeN = ic.inverter(wipe, true); // QB, QC: both clear them
        // each half counts as its clock falls
        int[] a = clock(not(lead("CKA"))), b = clock(not(lead("CKB")));
        int da = ic.node(true);
        int[] qa = ic.flop(da, a[0], a[1], nine, nineN, clear, clearN);
        ic.inverter(ic.inverter(qa[1], false), da, LogicIc.BETA);
        out(qa[0], "QA");
        // the five: b' = not b and not d; c' = c xor b; d' = b and c
        int db = ic.node(true), dc = ic.node(), dd = ic.node();
        int[] qb = ic.flop(db, b[0], b[1], NONE, NONE, wipe, wipeN);
        int[] qc = ic.flop(dc, b[0], b[1], NONE, NONE, wipe, wipeN);
        int[] qd = ic.flop(dd, b[0], b[1], nine, nineN, clear, clearN);
        int bb = ic.inverter(qb[1], false), cc = ic.inverter(qc[1], false), ddd = ic.inverter(qd[1], false);
        ic.inverter(ic.or(bb, ddd), db, LogicIc.BETA);
        ic.inverter(ic.inverter(ic.xor(cc, bb), true), dc, LogicIc.BETA);
        ic.inverter(ic.nand(bb, cc), dd, LogicIc.BETA);
        out(bb, "QB");
        out(cc, "QC");
        out(ddd, "QD");
    }

    private void johnsonCounter() {
        int[] rst = both("RST");
        // a Schmitt trigger on the clock, as the real chip has: a slow clock counts once
        int go = ic.nor(false, ic.schmitt(lead("CLK")), lead("/CE"));
        int[] clk = clock(go);
        int[] d = new int[5], q = new int[5], qN = new int[5];
        for (int i = 0; i < 5; i++) {
            d[i] = ic.node(i == 0);
            int[] f = ic.flop(d[i], clk[0], clk[1], NONE, NONE, rst[0], rst[1]);
            q[i] = ic.inverter(f[1], false);
            qN[i] = ic.inverter(q[i], true);
        }
        ic.inverter(q[4], d[0], LogicIc.BETA);
        ic.inverter(qN[0], d[1], LogicIc.BETA);
        // the third stage follows the second only with the first or the third set, so a ring that
        // powers up in one of its 22 wrong states falls into the right ones within two rounds
        ic.inverter(ic.or(qN[1], ic.nor(true, q[0], q[2])), d[2], LogicIc.BETA);
        ic.inverter(qN[2], d[3], LogicIc.BETA);
        ic.inverter(qN[3], d[4], LogicIc.BETA);
        // each output is high in one of the ring's ten states, told by two neighbouring stages
        for (int i = 0; i < 10; i++) {
            int s = i % 5;
            int a, b;
            if (s == 0) {
                a = i == 0 ? q[0] : qN[0];
                b = i == 0 ? q[4] : qN[4];
            } else {
                a = i < 5 ? qN[s - 1] : q[s - 1];
                b = i < 5 ? q[s] : qN[s];
            }
            out(ic.nor(i == 0, a, b), "Q" + i);
        }
        out(qN[4], "CO");
    }

    /** {@code stages} flip-flops, each turning over as the one before it falls; {@code clk}: rises to count. */
    private int[] ripple(int[] clk, int[] rst, int stages) {
        int[] q = new int[stages + 1];
        for (int i = 1; i <= stages; i++) {
            int d = ic.node(true);
            int[] f = ic.flop(d, clk[0], clk[1], NONE, NONE, rst[0], rst[1]);
            ic.inverter(ic.inverter(f[1], false), d, LogicIc.BETA);
            q[i] = f[0];
            clk = new int[] {f[1], f[0]};
        }
        return q;
    }

    private void rippleCounter() {
        int[] q = ripple(clock(ic.schmitt(lead("CLK"))), both("RST"), 12);
        for (int i = 1; i <= 12; i++) {
            out(q[i], "Q" + i);
        }
    }

    private void oscillatorCounter() {
        int[] rst = both("RST");
        // two inverters to put a resistor and a capacitor round, held still by a reset
        int rtc = ic.nand(lead("RS"), rst[1]);
        out(rtc, "RTC");
        outN(rtc, "CTC");
        int[] q = ripple(clock(ic.delayed(rtc)), rst, 14);
        for (int i = 4; i <= 14; i++) {
            if (i != 11) { // the eleventh has no lead
                out(q[i], "Q" + i);
            }
        }
    }
}
