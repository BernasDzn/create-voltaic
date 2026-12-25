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

import io.github.bernasdzn.voltaic.solver.Die;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The dies too big to draw by hand or to solve in a board's matrix: a processor, whose gates come from its
 * netlist (see tools/computer), and memories, whose cells are drawn once.
 */
public final class BigDies {
    /** Of a memory cell: its pull-downs win over its pass transistors, and those over its pull-ups. */
    private static final double CELL_DOWN = 4e-3, CELL_PASS = 1.5e-3, CELL_UP = 5e-4;
    /** Of the transistors that pull a column down to write. */
    private static final double WRITE_BETA = 1e-2;

    private BigDies() {
    }

    /** A die with the numbers of its ports by name, each name's lowest bit first. */
    public record Drawn(Die die, Map<String, int[]> ports) {
        public int port(String name) {
            return ports.get(name)[0];
        }
    }

    // ---- from a netlist -------------------------------------------------------------------

    private static Drawn processor;

    /**
     * An 8-bit processor of the 65C02's instruction set, of about 8,500 transistors. Its state changes as
     * {@code clk} rises. Ports: clk, res_n, irq_n, nmi_n, di in; dout, ab, we, sync out.
     */
    public static synchronized Drawn processor() {
        if (processor == null) {
            processor = netlist("vt65c02.net");
        }
        return processor;
    }

    /**
     * Draws the gates listed in a resource, one a line: its make, its output, its inputs. Flip-flops (DFF: Q, not Q, D,
     * clock) make both phases of the clock for themselves, and a clock gate (CG: gated clock, clock, enable) holds
     * its enable in a latch while the clock is high.
     */
    static Drawn netlist(String resource) {
        List<String[]> lines = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(BigDies.class.getResourceAsStream(resource), StandardCharsets.US_ASCII))) {
            for (String l = r.readLine(); l != null; l = r.readLine()) {
                lines.add(l.split(" "));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Die.Builder die = new Die.Builder();
        LogicIc ic = new LogicIc(die);
        Map<String, Integer> nodes = new HashMap<>(Map.of("gnd", ic.gnd, "vcc", ic.vcc));
        Map<String, int[]> ports = new HashMap<>();
        java.util.function.ToIntFunction<String> node = (name) -> nodes.computeIfAbsent(name, (n) -> ic.node(false));
        String clock = null;
        for (String[] g : lines) {
            if (g[0].equals("IN") || g[0].equals("OUT")) {
                int[] p = new int[g.length - 2];
                for (int i = 0; i < p.length; i++) {
                    if (g[0].equals("IN")) {
                        int n = ic.node(g[1].endsWith("_n"));
                        nodes.put(g[2 + i], n);
                        p[i] = die.in(n);
                    } else {
                        p[i] = die.out(node.applyAsInt(g[2 + i]));
                    }
                }
                ports.put(g[1], p);
                clock = clock == null ? g[2] : clock;
            }
        }
        // a flip-flop straight on the clock gets it as late as one behind a clock gate does
        int straight = ic.inverter(ic.nand(node.applyAsInt(clock), ic.vcc));
        for (String[] g : lines) {
            int[] n = new int[g.length];
            for (int i = 1; i < g.length && !g[0].equals("IN") && !g[0].equals("OUT"); i++) {
                n[i] = g[i].equals("-") ? -1 : node.applyAsInt(g[i]);
            }
            switch (g[0]) {
                case "IN", "OUT" -> {
                }
                case "INV" -> ic.inverter(n[2], n[1], LogicIc.BETA);
                case "BUF" -> ic.inverter(ic.inverter(n[2], true), n[1], LogicIc.BETA);
                case "ND2" -> series(ic, false, n[1], n[2], n[3]);
                case "ND3" -> series(ic, false, n[1], n[2], n[3], n[4]);
                case "ND4" -> series(ic, false, n[1], n[2], n[3], n[4], n[5]);
                case "NR2" -> series(ic, true, n[1], n[2], n[3]);
                case "NR3" -> series(ic, true, n[1], n[2], n[3], n[4]);
                case "NR4" -> series(ic, true, n[1], n[2], n[3], n[4], n[5]);
                case "AOI21" -> pairs(ic, false, n[1], n[2], n[3], n[4], -1);
                case "OAI21" -> pairs(ic, true, n[1], n[2], n[3], n[4], -1);
                case "AOI22" -> pairs(ic, false, n[1], n[2], n[3], n[4], n[5]);
                case "OAI22" -> pairs(ic, true, n[1], n[2], n[3], n[4], n[5]);
                case "XOR2", "XNR2" -> {
                    int a = n[2], b = n[3], an = ic.inverter(a, true), bn = ic.inverter(b, true);
                    boolean same = g[0].equals("XNR2");
                    ic.transmission(same ? bn : b, n[1], an, a);
                    ic.transmission(same ? b : bn, n[1], a, an);
                }
                case "CG" -> {
                    int shut = ic.inverter(n[2], true);
                    int[] held = ic.latch(n[3], shut, ic.inverter(shut));
                    ic.inverter(ic.nand(n[2], held[0]), n[1], LogicIc.BETA);
                }
                case "DFF" -> {
                    int clkN = ic.inverter(g[4].equals(clock) ? straight : n[4], true);
                    int[] q = ic.flop(n[3], ic.inverter(clkN), clkN, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE);
                    if (n[1] >= 0) {
                        ic.inverter(q[1], n[1], LogicIc.BETA);
                    }
                    if (n[2] >= 0) {
                        ic.inverter(q[0], n[2], LogicIc.BETA);
                    }
                }
                default -> throw new IllegalStateException("no gate " + g[0]);
            }
        }
        return new Drawn(die.build(), ports);
    }

    /** A NAND, or a NOR if {@code nor}: its inputs in series on one side and side by side on the other. */
    private static void series(LogicIc ic, boolean nor, int out, int... in) {
        int along = nor ? ic.vcc : out;
        for (int i = 0; i < in.length; i++) {
            boolean last = i == in.length - 1;
            int next = nor ? last ? out : ic.node(true) : last ? ic.gnd : ic.node(false);
            ic.fet(nor, in[i], next, along, LogicIc.BETA);
            ic.fet(!nor, in[i], out, nor ? ic.gnd : ic.vcc, LogicIc.BETA);
            along = next;
        }
    }

    /** An AND-OR-invert of pairs ab and cd ({@code d} < 0: c alone), or an OR-AND-invert if {@code or}. */
    private static void pairs(LogicIc ic, boolean or, int out, int a, int b, int c, int d) {
        // on one side the two of a pair are in series and the pairs side by side; on the other it is the other way about
        int near = or ? ic.vcc : ic.gnd, far = or ? ic.gnd : ic.vcc;
        int m = ic.node(or);
        ic.fet(or, a, out, m, LogicIc.BETA);
        ic.fet(or, b, m, near, LogicIc.BETA);
        int u = ic.node(!or);
        ic.fet(!or, a, u, far, LogicIc.BETA);
        ic.fet(!or, b, u, far, LogicIc.BETA);
        ic.fet(!or, c, out, u, LogicIc.BETA);
        if (d < 0) {
            ic.fet(or, c, out, near, LogicIc.BETA);
            return;
        }
        ic.fet(!or, d, out, u, LogicIc.BETA);
        int m2 = ic.node(or);
        ic.fet(or, c, out, m2, LogicIc.BETA);
        ic.fet(or, d, m2, near, LogicIc.BETA);
    }

    // ---- memories -----------------------------------------------------------------------------

    private static final Map<String, Drawn> MEMORIES = new HashMap<>();

    /**
     * A static memory of {@code 1 << lines} bytes. Ports: a, ce_n, oe_n, we_n, di in; dout, oe, oe_n_pad out (what the
     * pads of its data leads need).
     */
    public static synchronized Drawn ram(int lines) {
        return MEMORIES.computeIfAbsent("ram" + lines, (k) -> memory(lines, true));
    }

    /**
     * An erasable program memory of {@code 1 << lines} bytes: a transistor a bit, whose floating gate keeps it from conducting
     * once it is charged. Ports as {@link #ram}'s, without we_n and di.
     */
    public static synchronized Drawn rom(int lines) {
        return MEMORIES.computeIfAbsent("rom" + lines, (k) -> memory(lines, false));
    }

    private static Drawn memory(int lines, boolean writes) {
        Die.Builder die = new Die.Builder();
        LogicIc ic = new LogicIc(die);
        Map<String, int[]> ports = new HashMap<>();
        int[] address = in(die, ic, ports, "a", lines, false);
        int ceN = in(die, ic, ports, "ce_n", 1, true)[0];
        int oeN = in(die, ic, ports, "oe_n", 1, true)[0];
        int enable = ic.inverter(ceN, false);
        int read, write = -1;
        int[] di = null;
        if (writes) {
            int weN = in(die, ic, ports, "we_n", 1, true)[0];
            di = in(die, ic, ports, "di", 8, false);
            write = ic.nor(false, ceN, weN);
            read = ic.nor(false, ceN, oeN, ic.inverter(weN, false));
        } else {
            read = ic.nor(false, ceN, oeN);
        }
        int[] match = new int[2], line = new int[2];
        int[][] cell = new int[2][8], mirror = writes ? new int[2][8] : null;
        for (int s = 0; s < 2; s++) {
            // from an address lead to a row: one of the gates that each take a third of the address, and the row's own
            match[s] = ic.node(s == 0);
            int third = ic.inverter(ic.nand(match[s], ic.vcc, ic.vcc, ic.vcc, ic.vcc));
            int row = ic.nand(third, ic.vcc, ic.vcc, enable);
            line[s] = ic.node(false);
            ic.inverter(row, line[s], LogicIc.OUT_BETA);
        }
        int[] dout = new int[8];
        for (int b = 0; b < 8; b++) {
            int column = ic.node(true);
            if (writes) {
                int other = ic.node(true);
                ic.fet(true, ic.gnd, column, ic.vcc, LogicIc.PULL_UP_BETA);
                ic.fet(true, ic.gnd, other, ic.vcc, LogicIc.PULL_UP_BETA);
                int diN = ic.inverter(di[b], true);
                ic.fet(false, ic.and(write, diN), column, ic.gnd, WRITE_BETA);
                ic.fet(false, ic.and(write, di[b]), other, ic.gnd, WRITE_BETA);
                for (int s = 0; s < 2; s++) {
                    int q = ic.node(false), qN = ic.node(true);
                    cell[s][b] = q;
                    mirror[s][b] = qN;
                    ic.fet(true, qN, q, ic.vcc, CELL_UP);
                    ic.fet(false, qN, q, ic.gnd, CELL_DOWN);
                    ic.fet(true, q, qN, ic.vcc, CELL_UP);
                    ic.fet(false, q, qN, ic.gnd, CELL_DOWN);
                    ic.fet(false, line[s], column, q, CELL_PASS);
                    ic.fet(false, line[s], other, qN, CELL_PASS);
                }
                dout[b] = die.out(ic.inverter(other, false));
            } else {
                ic.fet(true, ceN, column, ic.vcc, LogicIc.PULL_UP_BETA);
                for (int s = 0; s < 2; s++) {
                    cell[s][b] = ic.node(false);
                    ic.fet(false, cell[s][b], column, ic.gnd, LogicIc.BETA);
                }
                dout[b] = die.out(ic.inverter(column, false));
            }
        }
        ports.put("dout", dout);
        int drive = ic.inverter(ic.inverter(read, true));
        ports.put("oe", new int[] {die.out(drive)});
        ports.put("oe_n_pad", new int[] {die.out(ic.inverter(drive, true))});
        die.memory(1 << lines, address, enable, match, line, cell, mirror);
        return new Drawn(die.build(), ports);
    }

    private static Drawn clock;

    /**
     * An oscillator whose speed a resistor sets. Port {@code bias} is the gate of a transistor that carries that
     * resistor's current from the supply; three stages in a ring each charge a capacitor with the same current, and a
     * flip-flop halves what comes out of the ring, so {@code out} is up as long as it is down.
     */
    public static synchronized Drawn clock() {
        if (clock == null) {
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            int bias = die.node(LogicIc.NODE_CAPACITANCE, true);
            Map<String, int[]> ports = new HashMap<>(Map.of("bias", new int[] {die.in(bias)}));
            die.held(bias);
            int[] stage = new int[3];
            for (int i = 0; i < 3; i++) {
                stage[i] = die.node(STAGE_FARADS, i == 1);
                die.apart(stage[i]);
            }
            for (int i = 0; i < 3; i++) {
                int from = stage[(i + 2) % 3], current = ic.node(true);
                ic.fet(true, bias, current, ic.vcc, LogicIc.BETA);
                ic.fet(true, from, stage[i], current, LogicIc.OUT_BETA);
                ic.fet(false, from, stage[i], ic.gnd, LogicIc.OUT_BETA);
            }
            int clkN = ic.inverter(ic.inverter(stage[2], true)), clk = ic.inverter(clkN, true);
            int d = ic.node(true);
            int[] q = ic.flop(d, clk, clkN, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE);
            ic.inverter(ic.inverter(q[1], false), d, LogicIc.BETA);
            ports.put("out", new int[] {die.out(ic.inverter(q[1], false))});
            clock = new Drawn(die.build(), ports);
        }
        return clock;
    }

    /** Of each stage of the {@link #clock}'s ring. */
    static final double STAGE_FARADS = 1.2e-9;

    private static int[] in(Die.Builder die, LogicIc ic, Map<String, int[]> ports, String name, int width, boolean high) {
        int[] n = new int[width], p = new int[width];
        for (int i = 0; i < width; i++) {
            n[i] = ic.node(high);
            p[i] = die.in(n[i]);
        }
        ports.put(name, p);
        return n;
    }
}
