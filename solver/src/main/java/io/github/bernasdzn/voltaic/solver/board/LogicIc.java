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
import io.github.bernasdzn.voltaic.solver.Die;
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.ArrayList;
import java.util.List;

/**
 * The inside of a CMOS logic chip: the transistors on its die, wired between its leads.
 * Nothing here computes logic: every chip is MOSFETs (the board's own MOSFET model) and
 * the capacitance of the nodes between them, solved with the rest of the board, so a chip
 * is as slow, as power-hungry and as fussy about its supply as the transistors make it.
 *
 * <p>The flip-flops are the textbook static master-slave kind: a transmission gate lets
 * D into the master latch while the clock is low; on the rising edge that gate shuts, the
 * master's own feedback gate closes the loop, and the gate into the slave opens, so the
 * slave (and Q) take what the master held at the edge. Clear is asynchronous and wins
 * over the clock: it forces the master's and the slave's gates (a NAND and a NOR in place
 * of two inverters) so Q falls at once and stays low while CLR is high.
 */
final class LogicIc implements Dissipates {
    /** Transconductance of the logic transistors on the die. */
    static final double BETA = 2e-3;
    /** Of the output buffers, which drive the leads: a few times wider. */
    static final double OUT_BETA = 1e-2;
    /** Channel-length modulation of the die's transistors, 1/V: a {@link Mosfet}'s own. */
    static final double LAMBDA = 0.01;
    /**
     * Capacitance of each node on the die, to the chip's ground. Real nodes have
     * femtofarads; more here only slows the chip from nanoseconds to microseconds, which
     * is still instant at a game tick, and gives the solver edges it can follow.
     */
    static final double NODE_CAPACITANCE = 100e-12;
    /** A board with chips restarts this short after an edge: about a node's switching time. */
    static final double RESTART_STEP = 5e-9;
    /** Newton iterations a sub-step of a board with chips may take before it is redone shorter. */
    static final int ADVANCE_ITERATIONS = 10;
    /** Error a sub-step may make at a node of a board with chips, volts (plus 2 %). */
    static final double STEP_TOLERANCE = 0.05;
    /** The supply a chip is made for, and the most it survives. */
    static final double RATED_SUPPLY = 5;
    static final double MAX_SUPPLY = 18;

    private final Circuit circuit;
    /** Where the transistors go in place of {@link #circuit}: the inside of a chip too big for it. */
    private final Die.Builder die;
    /** What charged nodes start at: the supply the board is drawn for, if a chip can stand it. */
    private final double supply;
    final int vcc;
    final int gnd;
    final List<Mosfet> transistors = new ArrayList<>();
    /** Those of them that are solved in the circuit's own matrix, while {@link Circuit#apart()} was as it is remembered here. */
    private Mosfet[] here;
    private Object hereWhile;
    private int hereOf;

    /** The big die behind these pads (see {@link BigChips}), or null. */
    Circuit.PlacedDie inside;

    LogicIc(Circuit circuit, int vcc, int gnd, double supply) {
        this.circuit = circuit;
        this.die = null;
        // (a board drawn for the mains feeds its chips from a low supply of their own. Nodes charged
        // to 120 V drove 22 V back into the chip's rail, and the timer of a lamp flasher failed in
        // its first microsecond, with nothing wired to the board)
        this.supply = supply > MAX_SUPPLY ? RATED_SUPPLY : supply;
        this.vcc = vcc;
        this.gnd = gnd;
        // the die's own supply rail: wells and wiring hold it like a small capacitor, so a chip
        // whose supply isn't there yet keeps a rail, not a node a few transistors can fling
        circuit.add(new Capacitor(vcc, gnd, DIE_CAPACITANCE, 0));
    }

    /** Builds on {@code die}. */
    LogicIc(Die.Builder die) {
        this.circuit = null;
        this.die = die;
        this.supply = RATED_SUPPLY;
        this.vcc = Die.SUPPLY;
        this.gnd = Die.GROUND;
    }

    /** Capacitance of the die between its supply and ground leads. */
    static final double DIE_CAPACITANCE = 1e-9;

    // ---- the chips -------------------------------------------------------------------

    /** Lead order of a {@link BoardDesign.Kind#SHIFT_REGISTER}, as its kind lists them. */
    static final int SR_SER = 0, SR_P1 = 1, SR_LOAD = 5, SR_GND = 6, SR_CLK = 7, SR_CLR = 8, SR_Q4 = 9, SR_Q1 = 12,
        SR_VCC = 13;

    /**
     * A 4-bit shift register with synchronous parallel load (as a 74HC194 run one way): on
     * each rising CLK edge, with LOAD low the bits move up one (SER into Q1, Q1 into Q2 ...
     * Q4 drops out), and with LOAD high Q1..Q4 take P1..P4. CLR high clears every bit at
     * once. Q4 is also the serial out: wire it to the next chip's SER to make 8, 12, 16 bits.
     * {@code n} are the nodes of its 14 leads.
     */
    static LogicIc shiftRegister(Circuit c, int[] n, double supply) {
        LogicIc ic = new LogicIc(c, n[SR_VCC], n[SR_GND], supply);
        int clkN = ic.inverter(n[SR_CLK], true);
        int clk = ic.inverter(clkN);
        int loadN = ic.inverter(n[SR_LOAD], true);
        int load = ic.inverter(loadN);
        int clrN = ic.inverter(n[SR_CLR], true);
        int clr = ic.inverter(clrN);
        int prev = ic.delayed(n[SR_SER]);
        for (int bit = 0; bit < 4; bit++) {
            // the mux: P while loading, else the bit below
            int d = ic.node();
            ic.transmission(ic.delayed(n[SR_P1 + bit]), d, load, loadN);
            ic.transmission(prev, d, loadN, load);
            int q = ic.flipFlop(d, clk, clkN, clr, clrN);
            ic.buffer(q, n[SR_Q1 - bit]);
            prev = ic.delayed(q);
        }
        return ic;
    }

    /** Lead order of a {@link BoardDesign.Kind#DUAL_FLIP_FLOP} (a 74HC74 without presets). */
    static final int FF_CLR1 = 0, FF_D1 = 1, FF_CLK1 = 2, FF_Q1 = 4, FF_QN1 = 5, FF_GND = 6, FF_QN2 = 7, FF_Q2 = 8,
        FF_CLK2 = 10, FF_D2 = 11, FF_CLR2 = 12, FF_VCC = 13;

    /** Two D flip-flops, rising-edge, each with Q, Q-bar and an asynchronous clear. */
    static LogicIc dualFlipFlop(Circuit c, int[] n, double supply) {
        LogicIc ic = new LogicIc(c, n[FF_VCC], n[FF_GND], supply);
        int[][] halves = {{n[FF_D1], n[FF_CLK1], n[FF_CLR1], n[FF_Q1], n[FF_QN1]},
            {n[FF_D2], n[FF_CLK2], n[FF_CLR2], n[FF_Q2], n[FF_QN2]}};
        for (int[] h : halves) {
            int clkN = ic.inverter(h[1], true);
            int clk = ic.inverter(clkN);
            int clrN = ic.inverter(h[2], true);
            int clr = ic.inverter(clrN);
            int q = ic.flipFlop(ic.delayed(h[0]), clk, clkN, clr, clrN);
            ic.buffer(q, h[3]);
            ic.invertingBuffer(q, h[4]);
        }
        return ic;
    }

    /** Lead order of a {@link BoardDesign.Kind#REGISTER}: the shift register's, with D for P and EN for LOAD. */
    static final int RG_D1 = 1, RG_EN = 5, RG_GND = 6, RG_CLK = 7, RG_CLR = 8, RG_Q1 = 12, RG_VCC = 13;

    /** A 4-bit register: Q takes D on a rising CLK edge while EN is high, else holds; CLR clears. */
    static LogicIc register(Circuit c, int[] n, double supply) {
        LogicIc ic = new LogicIc(c, n[RG_VCC], n[RG_GND], supply);
        int clkN = ic.inverter(n[RG_CLK], true);
        int clk = ic.inverter(clkN);
        int enN = ic.inverter(n[RG_EN], true);
        int en = ic.inverter(enN);
        int clrN = ic.inverter(n[RG_CLR], true);
        int clr = ic.inverter(clrN);
        for (int bit = 0; bit < 4; bit++) {
            // the enable: D while EN is high, else the flip-flop's own Q fed round again
            int d = ic.node();
            ic.transmission(ic.delayed(n[RG_D1 + bit]), d, en, enN);
            int q = ic.node();
            ic.transmission(q, d, enN, en);
            int out = ic.flipFlop(d, clk, clkN, clr, clrN);
            // the loop round the enable is from Q itself, through a buffer for the hold time
            ic.joinDelayed(out, q);
            ic.buffer(out, n[RG_Q1 - bit]);
        }
        return ic;
    }

    /** Lead order of a {@link BoardDesign.Kind#ADDER}. */
    static final int[] AD_A = {0, 2, 4, 6}, AD_B = {1, 3, 5, 8}, AD_S = {10, 11, 12, 13};
    static final int AD_GND = 7, AD_CIN = 9, AD_COUT = 14, AD_VCC = 15;

    /**
     * A 4-bit ripple-carry adder of mirror full adders: each bit's inverted carry and sum
     * come straight from 24 transistors, and an inverter on each turns them right way up.
     */
    static LogicIc adder(Circuit c, int[] n, double supply) {
        LogicIc ic = new LogicIc(c, n[AD_VCC], n[AD_GND], supply);
        int carry = n[AD_CIN];
        for (int bit = 0; bit < 4; bit++) {
            int a = n[AD_A[bit]], b = n[AD_B[bit]];
            int carryN = ic.node(true);
            // carry: low when two or three of a, b, carry are high
            int p1 = ic.node(), p2 = ic.node(), n1 = ic.node(), n2 = ic.node();
            ic.fet(true, a, p1, ic.vcc, BETA);
            ic.fet(true, b, carryN, p1, BETA);
            ic.fet(true, a, p2, ic.vcc, BETA);
            ic.fet(true, b, p2, ic.vcc, BETA);
            ic.fet(true, carry, carryN, p2, BETA);
            ic.fet(false, a, n1, ic.gnd, BETA);
            ic.fet(false, b, carryN, n1, BETA);
            ic.fet(false, a, n2, ic.gnd, BETA);
            ic.fet(false, b, n2, ic.gnd, BETA);
            ic.fet(false, carry, carryN, n2, BETA);
            // sum: low when all three are high, or one is and the carry isn't
            int sumN = ic.node(true);
            int q1 = ic.node(), q2 = ic.node(), q3 = ic.node(), m1 = ic.node(), m2 = ic.node(), m3 = ic.node();
            ic.fet(true, a, q1, ic.vcc, BETA);
            ic.fet(true, b, q1, ic.vcc, BETA);
            ic.fet(true, carry, q1, ic.vcc, BETA);
            ic.fet(true, carryN, sumN, q1, BETA);
            ic.fet(true, a, q2, ic.vcc, BETA);
            ic.fet(true, b, q3, q2, BETA);
            ic.fet(true, carry, sumN, q3, BETA);
            ic.fet(false, a, m1, ic.gnd, BETA);
            ic.fet(false, b, m1, ic.gnd, BETA);
            ic.fet(false, carry, m1, ic.gnd, BETA);
            ic.fet(false, carryN, sumN, m1, BETA);
            ic.fet(false, a, m2, ic.gnd, BETA);
            ic.fet(false, b, m3, m2, BETA);
            ic.fet(false, carry, sumN, m3, BETA);
            ic.inverter(sumN, n[AD_S[bit]], OUT_BETA);
            carry = ic.inverter(carryN, false);
        }
        // the top carry out through a wide inverter of its own
        ic.inverter(ic.inverter(carry, true), n[AD_COUT], OUT_BETA);
        return ic;
    }

    /** Lead order of a {@link BoardDesign.Kind#MUX}. */
    static final int[] MX_A = {1, 4, 10, 13}, MX_B = {2, 5, 9, 12}, MX_Y = {3, 6, 8, 11};
    static final int MX_SEL = 0, MX_GND = 7, MX_VCC = 15;

    /** Four 2-to-1 multiplexers on one select: transmission gates, then a buffer to each Y. */
    static LogicIc mux(Circuit c, int[] n, double supply) {
        LogicIc ic = new LogicIc(c, n[MX_VCC], n[MX_GND], supply);
        int selN = ic.inverter(n[MX_SEL], true);
        int sel = ic.inverter(selN);
        for (int bit = 0; bit < 4; bit++) {
            int m = ic.node();
            ic.transmission(n[MX_A[bit]], m, selN, sel);
            ic.transmission(n[MX_B[bit]], m, sel, selN);
            ic.buffer(m, n[MX_Y[bit]]);
        }
        return ic;
    }

    /** Lead order of a {@link BoardDesign.Kind#PROM}. */
    static final int[] PR_A = {0, 1, 2, 3}, PR_D = {4, 5, 6, 8, 9, 10, 11, 12};
    static final int PR_GND = 7, PR_VCC = 15;
    /** The bit lines' pull-ups: weak, so a single cell pulls its line well down. */
    static final double PULL_UP_BETA = 2e-4;

    /**
     * A 16 x 8 PROM: true and inverted address lines, a NOR decoder that raises one word
     * line, and a NOR matrix: on each bit line a weak pull-up and an NMOS to ground for
     * every word with a 1 in that bit, so the selected word pulls its 1 bits low; an
     * inverter on each line turns them back to 1s at D0..D7. {@code program} is the
     * contents, a byte per word.
     */
    static LogicIc prom(Circuit c, int[] n, double supply, int[] program) {
        LogicIc ic = new LogicIc(c, n[PR_VCC], n[PR_GND], supply);
        int[] addr = new int[4], addrN = new int[4];
        for (int i = 0; i < 4; i++) {
            addrN[i] = ic.inverter(n[PR_A[i]], true);
            addr[i] = ic.inverter(addrN[i]);
        }
        int[] bitLine = new int[8];
        for (int b = 0; b < 8; b++) {
            bitLine[b] = ic.node(true);
            ic.fet(true, ic.gnd, bitLine[b], ic.vcc, PULL_UP_BETA);
        }
        for (int word = 0; word < 16; word++) {
            int value = word < program.length ? program[word] : 0;
            if (value == 0) {
                continue; // a word of all 0s needs no line: nothing on it would pull
            }
            // the word line is high when every address line matches: a NOR of the ones that don't
            int[] wrong = new int[4];
            for (int i = 0; i < 4; i++) {
                wrong[i] = (word >> i & 1) != 0 ? addrN[i] : addr[i];
            }
            int line = ic.nor4(wrong, word == 0);
            for (int b = 0; b < 8; b++) {
                if ((value >> b & 1) != 0) {
                    ic.fet(false, line, bitLine[b], ic.gnd, BETA);
                }
            }
        }
        for (int b = 0; b < 8; b++) {
            ic.inverter(bitLine[b], n[PR_D[b]], OUT_BETA);
        }
        return ic;
    }

    /** A PROM's program from its part text: see {@link BoardDesign#promWords}. */
    static int[] program(String text) {
        return BoardDesign.promWords(text);
    }

    // ---- cells -----------------------------------------------------------------------

    /**
     * A master-slave D flip-flop; returns its Q node (inside the chip). {@code clk} and
     * {@code clkN} are the buffered clock and its inverse, {@code clr}, {@code clrN} the
     * clear and its inverse.
     */
    private int flipFlop(int d, int clk, int clkN, int clr, int clrN) {
        // master: transparent while the clock is low
        int m1 = node(false);
        transmission(d, m1, clkN, clk);
        int m2 = nand(m1, clrN, true);           // !D, held high by a clear
        int m3 = inverter(m2, false);
        transmission(m3, m1, clk, clkN);         // closes the loop while the clock is high
        // slave: transparent while the clock is high
        int s1 = node(true);
        transmission(m2, s1, clk, clkN);
        int q = nor(s1, clr, false);             // Q, low while cleared
        int s3 = inverter(q, true);
        transmission(s3, s1, clkN, clk);         // closes the loop while the clock is low
        return q;
    }

    /**
     * Two inverters: the input buffer every data input has, which also holds data back
     * behind the clock, so a flip-flop still sees the old value at the edge when its D
     * changes on that same edge (another flip-flop's Q, clocked together): the hold time.
     */
    int delayed(int in) {
        return inverter(inverter(in, true));
    }

    /** An inverter from {@code in} to a new node; returns it. */
    int inverter(int in) {
        return inverter(in, false);
    }

    /** An inverter whose output starts at power-up {@code high} (or low). */
    int inverter(int in, boolean high) {
        int out = node(high);
        inverter(in, out, BETA);
        return out;
    }

    void inverter(int in, int out, double beta) {
        fet(true, in, out, vcc, beta);
        fet(false, in, out, gnd, beta);
    }

    /** Two inverters in a row, the second a wide one, from a node on the die out to a lead. */
    void buffer(int in, int lead) {
        inverter(inverter(in, true), lead, OUT_BETA);
    }

    void invertingBuffer(int in, int lead) {
        inverter(in, lead, OUT_BETA);
    }

    /** A two-input NAND; returns its output. */
    int nand(int a, int b, boolean high) {
        int out = node(high);
        int mid = node(false);
        fet(true, a, out, vcc, BETA);
        fet(true, b, out, vcc, BETA);
        fet(false, a, out, mid, BETA);
        fet(false, b, mid, gnd, BETA);
        return out;
    }

    /** A four-input NOR: four PMOS in series from VCC, four NMOS side by side to GND. */
    private int nor4(int[] in, boolean high) {
        int out = node(high);
        int up = vcc;
        for (int i = 0; i < 4; i++) {
            int next = i == 3 ? out : node(high);
            fet(true, in[i], next, up, BETA);
            up = next;
        }
        for (int i = 0; i < 4; i++) {
            fet(false, in[i], out, gnd, BETA);
        }
        return out;
    }

    /**
     * A NAND of any number of inputs: a PMOS for each side by side to VCC, an NMOS for each in
     * series to GND. Returns its output, which starts high.
     */
    int nand(int... in) {
        int out = node(true);
        int down = out;
        for (int i = 0; i < in.length; i++) {
            fet(true, in[i], out, vcc, BETA);
            int next = i == in.length - 1 ? gnd : node(false);
            fet(false, in[i], down, next, BETA);
            down = next;
        }
        return out;
    }

    /** A NOR of any number of inputs; {@code high}: how its output starts. */
    int nor(boolean high, int... in) {
        int out = node(high);
        int up = vcc;
        for (int i = 0; i < in.length; i++) {
            int next = i == in.length - 1 ? out : node(high);
            fet(true, in[i], next, up, BETA);
            fet(false, in[i], out, gnd, BETA);
            up = next;
        }
        return out;
    }

    /** An AND: a NAND and an inverter. */
    int and(int... in) {
        return inverter(nand(in), false);
    }

    /** An OR: a NOR and an inverter. */
    int or(int... in) {
        return inverter(nor(true, in), false);
    }

    /** An exclusive OR: two transmission gates that pass b, or its inverse while a is high. */
    int xor(int a, int b) {
        int an = inverter(a, true), bn = inverter(b, true);
        int out = node(false);
        transmission(b, out, an, a);
        transmission(bn, out, a, an);
        return out;
    }

    /**
     * An inverter with a Schmitt trigger's two thresholds: each side is a pair in series, and
     * a third transistor, on while the output has not yet flipped, holds the pair's middle
     * against the input. At 5 V the output falls when the input rises past 3 V or so and
     * rises again when it comes back under 2.
     */
    int schmitt(int... in) {
        int out = node(true);
        int up = vcc, down = gnd;
        if (in.length == 1) {
            return schmitt(in[0], HOLD_BETA);
        }
        // a NAND of Schmitt triggers: the inputs' pull-ups side by side, their pull-downs in series
        for (int i = 0; i < in.length; i++) {
            int p = node(true);
            fet(true, in[i], p, up, INPUT_BETA);
            fet(true, in[i], out, p, INPUT_BETA);
            fet(true, out, gnd, p, HOLD_BETA);
        }
        int below = down;
        for (int i = 0; i < in.length; i++) {
            int n = node(true), top = i == in.length - 1 ? out : node(true);
            fet(false, in[i], n, below, INPUT_BETA * in.length);
            fet(false, in[i], top, n, INPUT_BETA * in.length);
            fet(false, out, vcc, n, HOLD_BETA * in.length);
            below = top;
        }
        return out;
    }

    /** An inverting Schmitt trigger whose holding transistors have a gain of {@code hold}: the more, the further apart its thresholds. */
    int schmitt(int in, double hold) {
        int out = node(true), p = node(true), n = node(true);
        fet(true, in, p, vcc, INPUT_BETA);
        fet(true, in, out, p, INPUT_BETA);
        fet(true, out, gnd, p, hold);
        fet(false, in, n, gnd, INPUT_BETA);
        fet(false, in, out, n, INPUT_BETA);
        fet(false, out, vcc, n, hold);
        return out;
    }

    /**
     * Of a Schmitt trigger's transistors: small ones, as its input may take its time. Until it
     * flips, supply current runs through the holding transistors; at the size of the others a
     * slow oscillator on 12 V drew 85 mA there, and the chip died of the heat.
     */
    static final double INPUT_BETA = BETA * 0.04;
    /** Of its holding transistors: they set how far apart its thresholds are. */
    private static final double HOLD_BETA = INPUT_BETA * 0.6;

    /**
     * A three-state output: {@code lead} follows {@code in} while {@code on} is high, and is
     * let go (both its transistors off) while it is low.
     */
    void threeState(int in, int on, int onN, int lead) {
        int p = nand(in, on), n = nor(false, in, onN);
        fet(true, p, lead, vcc, OUT_BETA);
        fet(false, n, lead, gnd, OUT_BETA);
    }

    /** A transparent latch: follows {@code d} while {@code open} is high, else holds. Returns {q, not q}. */
    int[] latch(int d, int open, int openN) {
        int m = node(false);
        transmission(d, m, open, openN);
        int qN = inverter(m, true);
        int q = inverter(qN, false);
        transmission(q, m, openN, open);
        return new int[] {q, qN};
    }

    /** No set or clear on a {@link #flop}. */
    static final int NONE = -1;

    /**
     * A master-slave D flip-flop with an asynchronous set and clear, either {@link #NONE}
     * ({@code setN}, {@code clrN}: their inverses; the clear wins). Takes D as {@code clk}
     * rises. Returns {q, not q}; it powers up cleared.
     */
    int[] flop(int d, int clk, int clkN, int set, int setN, int clr, int clrN) {
        int m1 = node(false);
        transmission(d, m1, clkN, clk);
        int m2 = clr < 0 ? inverter(m1, true) : nand(m1, clrN);
        int m3 = set < 0 ? inverter(m2, false) : nand(m2, setN);
        transmission(m3, m1, clk, clkN);
        int s1 = node(true);
        transmission(m2, s1, clk, clkN);
        int q = clr < 0 ? inverter(s1, false) : nor(false, s1, clr);
        int s3 = set < 0 ? inverter(q, true) : nor(true, q, set);
        transmission(s3, s1, clkN, clk);
        return new int[] {q, s3};
    }

    /**
     * One like it on a clock it shares with others: {@code phases} are {first half open, its inverse, second half open, its
     * inverse}, never both open. What holds a value in each half is weak, and gives way to what brings the next. Returns {q, not q},
     * cleared as the power comes on.
     */
    int[] flop(int d, int[] phases) {
        int m1 = node(false), m3 = node(false), s1 = node(true), s3 = node(true);
        transmission(d, m1, phases[0], phases[1]);
        int m2 = inverter(m1, true);
        inverter(m2, m3, HOLDS_BETA);
        transmission(m3, m1, phases[1], phases[0]);
        transmission(m2, s1, phases[2], phases[3]);
        int q = inverter(s1, false);
        inverter(q, s3, HOLDS_BETA);
        transmission(s3, s1, phases[3], phases[2]);
        return new int[] {q, s3};
    }

    private static final double HOLDS_BETA = BETA / 8;

    /** A resistor on the die. */
    void resistor(int a, int b, double ohms) {
        others.add(circuit.add(new Resistor(a, b, ohms)));
    }

    /** One of the die's own junctions, which clamps a lead that leaves the supply's range: 0.8 V at 20 mA. */
    void clamp(int anode, int cathode) {
        others.add(circuit.add(new Diode(anode, cathode, 1e-15, 1, 0)));
    }

    /** Counts another part of the same die with this one. */
    void shares(LogicIc part) {
        parts.add(part);
    }

    private final List<Element> others = new ArrayList<>();
    private final List<LogicIc> parts = new ArrayList<>();

    /** Joins {@code to} (a node made for it) to {@code from} through the input buffer's two inverters. */
    private void joinDelayed(int from, int to) {
        inverter(inverter(from, true), to, BETA);
    }

    /** A two-input NOR; returns its output. */
    int nor(int a, int b, boolean high) {
        int out = node(high);
        int mid = node(false);
        fet(true, a, mid, vcc, BETA);
        fet(true, b, out, mid, BETA);
        fet(false, a, out, gnd, BETA);
        fet(false, b, out, gnd, BETA);
        return out;
    }

    /**
     * A transmission gate between {@code a} and {@code b}: an NMOS gated by {@code on} and a
     * PMOS by {@code onN} (its inverse) side by side, so it passes both levels fully.
     */
    void transmission(int a, int b, int on, int onN) {
        fet(false, on, a, b, BETA);
        fet(true, onN, a, b, BETA);
    }

    void fet(boolean p, int gate, int drain, int source, double beta) {
        if (die != null) {
            die.transistor(p, gate, drain, source, Board.THRESHOLD, beta, LAMBDA);
            return;
        }
        Mosfet m = p ? Mosfet.pChannel(gate, drain, source, Board.THRESHOLD, beta)
            : Mosfet.nChannel(gate, drain, source, Board.THRESHOLD, beta);
        transistors.add(circuit.add(m));
        circuit.chipGate(m, this, vcc, gnd);
    }

    /** A new node on the die, with its capacitance to the chip's ground, discharged. */
    int node() {
        return node(false);
    }

    /**
     * A new node, charged to the supply at power-up if {@code high}. A real chip powers up
     * with its latches tipped one way or the other by noise; started from nothing, a solver
     * can balance a latch on its knife edge forever, so each latch starts cleared.
     */
    int node(boolean high) {
        if (die != null) {
            return die.node(NODE_CAPACITANCE, high);
        }
        int n = circuit.addNode();
        circuit.add(new Capacitor(n, gnd, NODE_CAPACITANCE, high ? supply : 0));
        return n;
    }

    /** Power the chip dissipates now: every transistor's. */
    @Override
    public double dissipation() {
        double w = 0;
        if (here == null || circuit.apart() != hereWhile || transistors.size() != hereOf) {
            hereWhile = circuit.apart();
            hereOf = transistors.size();
            here = transistors.stream().filter(m -> !circuit.isApart(m)).toArray(Mosfet[]::new);
        }
        for (Mosfet m : here) {
            w += Math.abs(m.power());
        }
        w += circuit.wattsApart(this);
        for (Element e : others) {
            w += Math.abs(e.power());
        }
        for (LogicIc part : parts) {
            w += part.dissipation();
        }
        return w;
    }
}
