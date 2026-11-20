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
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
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
final class LogicIc {
    /** Transconductance of the logic transistors on the die. */
    static final double BETA = 2e-3;
    /** Of the output buffers, which drive the leads: a few times wider. */
    static final double OUT_BETA = 1e-2;
    /**
     * Capacitance of each node on the die, to the chip's ground. Real nodes have
     * femtofarads; more here only slows the chip from nanoseconds to microseconds, which
     * is still instant at a game tick, and gives the solver edges it can follow.
     */
    static final double NODE_CAPACITANCE = 100e-12;
    /** A board with chips restarts this short after an edge: about a node's switching time. */
    static final double RESTART_STEP = 5e-9;
    /** Error a sub-step may make at a node of a board with chips, volts (plus 2 %). */
    static final double STEP_TOLERANCE = 0.15;
    /** The supply a chip is made for, and the most it survives. */
    static final double RATED_SUPPLY = 5;
    static final double MAX_SUPPLY = 18;

    private final Circuit circuit;
    /** The supply the board is drawn for: what charged nodes start at. */
    private final double supply;
    private final int vcc;
    private final int gnd;
    final List<Mosfet> transistors = new ArrayList<>();

    private LogicIc(Circuit circuit, int vcc, int gnd, double supply) {
        this.circuit = circuit;
        this.supply = supply;
        this.vcc = vcc;
        this.gnd = gnd;
    }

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
    private int delayed(int in) {
        return inverter(inverter(in, true));
    }

    /** An inverter from {@code in} to a new node; returns it. */
    private int inverter(int in) {
        return inverter(in, false);
    }

    /** An inverter whose output starts at power-up {@code high} (or low). */
    private int inverter(int in, boolean high) {
        int out = node(high);
        inverter(in, out, BETA);
        return out;
    }

    private void inverter(int in, int out, double beta) {
        fet(true, in, out, vcc, beta);
        fet(false, in, out, gnd, beta);
    }

    /** Two inverters in a row, the second a wide one, from a node on the die out to a lead. */
    private void buffer(int in, int lead) {
        inverter(inverter(in, true), lead, OUT_BETA);
    }

    private void invertingBuffer(int in, int lead) {
        inverter(in, lead, OUT_BETA);
    }

    /** A two-input NAND; returns its output. */
    private int nand(int a, int b, boolean high) {
        int out = node(high);
        int mid = node(false);
        fet(true, a, out, vcc, BETA);
        fet(true, b, out, vcc, BETA);
        fet(false, a, out, mid, BETA);
        fet(false, b, mid, gnd, BETA);
        return out;
    }

    /** A two-input NOR; returns its output. */
    private int nor(int a, int b, boolean high) {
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
    private void transmission(int a, int b, int on, int onN) {
        fet(false, on, a, b, BETA);
        fet(true, onN, a, b, BETA);
    }

    private void fet(boolean p, int gate, int drain, int source, double beta) {
        Mosfet m = p ? Mosfet.pChannel(gate, drain, source, Board.THRESHOLD, beta)
            : Mosfet.nChannel(gate, drain, source, Board.THRESHOLD, beta);
        transistors.add(circuit.add(m));
    }

    /** A new node on the die, with its capacitance to the chip's ground, discharged. */
    private int node() {
        return node(false);
    }

    /**
     * A new node, charged to the supply at power-up if {@code high}. A real chip powers up
     * with its latches tipped one way or the other by noise; started from nothing, a solver
     * can balance a latch on its knife edge forever, so each latch starts cleared.
     */
    private int node(boolean high) {
        int n = circuit.addNode();
        circuit.add(new Capacitor(n, gnd, NODE_CAPACITANCE, high ? supply : 0));
        return n;
    }

    /** Power the chip dissipates now: every transistor's. */
    double dissipation() {
        double w = 0;
        for (Mosfet m : transistors) {
            w += Math.abs(m.power());
        }
        return w;
    }
}
