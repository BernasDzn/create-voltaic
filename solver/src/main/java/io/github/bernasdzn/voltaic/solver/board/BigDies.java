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
import java.util.Arrays;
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
        Die.Builder die = new Die.Builder();
        Map<String, int[]> ports = new HashMap<>();
        netlist(resource, die, new LogicIc(die), ports, Map.of(), false);
        return new Drawn(die.build(), ports);
    }

    /**
     * Draws a list's gates on {@code die}: the ports named in {@code inner} are nodes there already, the rest go to {@code ports}.
     * With {@code alone} no other chip keeps step with its clock (see {@link #phases}).
     */
    private static void netlist(String resource, Die.Builder die, LogicIc ic, Map<String, int[]> ports, Map<String, int[]> inner, boolean alone) {
        List<String[]> lines = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(BigDies.class.getResourceAsStream(resource), StandardCharsets.US_ASCII))) {
            for (String l = r.readLine(); l != null; l = r.readLine()) {
                lines.add(l.split(" "));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Map<String, Integer> nodes = new HashMap<>(Map.of("gnd", ic.gnd, "vcc", ic.vcc));
        java.util.function.ToIntFunction<String> node = (name) -> nodes.computeIfAbsent(name, (n) -> ic.node(false));
        String clock = null;
        List<int[]> tied = new ArrayList<>();
        java.util.Set<Integer> given = new java.util.HashSet<>();
        for (String[] g : lines) {
            clock = clock == null ? g[2] : clock;
            if (inner.containsKey(g[1]) && (g[0].equals("IN") || g[0].equals("OUT"))) {
                int[] in = inner.get(g[1]);
                for (int i = 0; i < in.length; i++) {
                    Integer there = nodes.putIfAbsent(g[2 + i], in[i]);
                    if (there != null) { // two ports of one node, or a port at a rail
                        tied.add(g[0].equals("IN") ? new int[] {in[i], there} : new int[] {there, in[i]});
                    }
                }
            } else if (g[0].equals("IN") || g[0].equals("OUT")) {
                int[] p = new int[g.length - 2];
                for (int i = 0; i < p.length; i++) {
                    if (g[0].equals("IN")) {
                        int n = ic.node(g[1].endsWith("_n"));
                        nodes.put(g[2 + i], n);
                        p[i] = die.in(n);
                        given.add(n);
                    } else {
                        p[i] = die.out(node.applyAsInt(g[2 + i]));
                    }
                }
                ports.put(g[1], p);
            }
        }
        // a flip-flop straight on the clock gets it as late as one behind a clock gate does
        Map<Integer, int[]> clocks = new HashMap<>();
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
                    int ck = g[4].equals(clock) ? straight : n[4];
                    int clkN = alone ? -1 : ic.inverter(ck, true);
                    // (whoever sets a port drives gates here, never the inside of a flip-flop)
                    int d = given.contains(n[3]) ? ic.inverter(ic.inverter(n[3], true)) : n[3];
                    int[] q = alone ? ic.flop(d, clocks.computeIfAbsent(ck, (c) -> phases(ic, c)))
                        : ic.flop(d, ic.inverter(clkN), clkN, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE);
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
        for (int[] t : tied) {
            ic.inverter(ic.inverter(t[0], true), t[1], LogicIc.BETA);
        }
    }

    /**
     * What a clock gives all the flip-flops on it: {first half open, its inverse, second half open, its inverse}. Either half opens
     * only when the other has shut, both as the clock rises and as it falls. (With a pair of inverters in each flip-flop instead,
     * half of all that moved in a processor was those. It makes them look at what they are given a little later, though: a chip on a bus,
     * whose data goes with the clock, has no time for that.)
     */
    private static int[] phases(LogicIc ic, int clock) {
        int soon = ic.inverter(clock, true), late = ic.inverter(ic.inverter(ic.inverter(ic.inverter(soon, false), true), false), true);
        int firstN = ic.nand(soon, late), second = ic.nor(soon, late, false);
        return new int[] {ic.inverter(firstN, true), firstN, second, ic.inverter(second, true)};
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
        int[] columns = store(die, ic, 1 << lines, 8, address, enable, write, di, writes);
        int[] dout = new int[8];
        for (int b = 0; b < 8; b++) {
            dout[b] = die.out(ic.inverter(columns[b], false));
        }
        ports.put("dout", dout);
        int drive = ic.inverter(ic.inverter(read, true));
        ports.put("oe", new int[] {die.out(drive)});
        ports.put("oe_n_pad", new int[] {die.out(ic.inverter(drive, true))});
        return new Drawn(die.build(), ports);
    }

    /**
     * The cells of a memory of {@code words} words and what opens a row of them while {@code enable} is high.
     *
     * @param write high to put {@code di} into the open row
     * @return the columns, each low when its bit of the open row is a one
     */
    private static int[] store(Die.Builder die, LogicIc ic, int words, int bits, int[] address, int enable, int write, int[] di,
        boolean writes) {
        int[] match = new int[2], line = new int[2];
        int[][] cell = new int[2][bits], mirror = writes ? new int[2][bits] : null;
        for (int s = 0; s < 2; s++) {
            // from an address lead to a row: one of the gates that each take a third of the address, and the row's own
            match[s] = ic.node(s == 0);
            int third = ic.inverter(ic.nand(match[s], ic.vcc, ic.vcc, ic.vcc, ic.vcc));
            int row = ic.nand(third, ic.vcc, ic.vcc, enable);
            line[s] = ic.node(false);
            ic.inverter(row, line[s], LogicIc.OUT_BETA);
        }
        int[] columns = new int[bits];
        for (int b = 0; b < bits; b++) {
            int column = ic.node(true);
            columns[b] = column;
            if (!writes) {
                ic.fet(true, ic.gnd, column, ic.vcc, LogicIc.PULL_UP_BETA);
                for (int s = 0; s < 2; s++) {
                    cell[s][b] = ic.node(false);
                    ic.fet(false, cell[s][b], column, ic.gnd, LogicIc.BETA);
                }
                continue;
            }
            int other = ic.node(true);
            columns[b] = other;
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
        }
        die.memory(words, address, enable, match, line, cell, mirror);
        return columns;
    }

    // ---- a screen and a keyboard ---------------------------------------------------------------

    /** The memories of a {@link #screen}, in the order they are in on its die. */
    static final int CHARACTERS = 0, FONT = 1, PIXELS = 2;

    /**
     * What drives a screen of LEDs (tools/computer/screen.v): {@code rows} rows of up to 128 characters. Its memories are
     * the characters, two bytes each (which, and its colours), the font, eight bytes a character, a byte a line from
     * the top, its lowest bit on the left, and the cells behind the pixels: a character's font bytes and its colours, nine
     * bytes a place. Ports as in the Verilog.
     */
    static synchronized Drawn screen(int rows) {
        return MEMORIES.computeIfAbsent("screen" + rows, (k) -> {
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            Map<String, int[]> ports = new HashMap<>();
            Map<String, int[]> inner = new HashMap<>();
            for (Object[] n : new Object[][] {{"osc", 1}, {"osc_on", 1}, {"ta", 13}, {"t_ce", 1}, {"t_we", 1}, {"ti", 16}, {"to", 16},
                {"f_ce", 1}, {"p_we", 1}}) {
                inner.put((String) n[0], wires(ic, (int) n[1]));
            }
            netlist("screen.net", die, ic, ports, inner, false);
            ring(die, ic, inner.get("osc_on")[0], inner.get("osc")[0], 3, 40e-12);
            int[] address = inner.get("ta"), what = inner.get("ti");
            int[] character = Arrays.copyOf(what, 8);
            int[] column = store(die, ic, rows << 7, 16, address, inner.get("t_ce")[0], inner.get("t_we")[0], what, true);
            for (int b = 0; b < 16; b++) {
                ic.inverter(column[b], inner.get("to")[b], LogicIc.BETA);
            }
            int[] font = store(die, ic, 256, 64, character, inner.get("f_ce")[0], -1, null, false);
            int[] pixels = new int[72];
            for (int b = 0; b < 72; b++) {
                pixels[b] = b < 64 ? ic.inverter(font[b], false) : what[8 + b - 64];
            }
            // (the cells behind the pixels are a wide thing to drive: they have their own address lines)
            int[] far = Arrays.stream(address).map(n -> ic.inverter(ic.inverter(n, true), false)).toArray();
            store(die, ic, rows << 7, 72, far, inner.get("p_we")[0], inner.get("p_we")[0], pixels, true);
            return new Drawn(die.build(), ports);
        });
    }

    /** What stands between the keys and a processor (tools/computer/keyboard.v). Ports as in the Verilog. */
    static synchronized Drawn keyboard() {
        return MEMORIES.computeIfAbsent("keyboard", (k) -> {
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            Map<String, int[]> ports = new HashMap<>();
            Map<String, int[]> inner = Map.of("beat", wires(ic, 1));
            netlist("keyboard.net", die, ic, ports, inner, false);
            // sixteen beats a second, from a ring at 512 hertz: five flip-flops, each counting the one before
            int q = ic.node(false);
            ring(die, ic, ic.vcc, q, 3, BEAT_FARADS);
            q = halved(ic, q, 5);
            ic.inverter(ic.inverter(q, true), inner.get("beat")[0], LogicIc.BETA);
            return new Drawn(die.build(), ports);
        });
    }

    /** What stands between a processor and something that works at its own time (tools/computer/port.v): ports as there. */
    static synchronized Drawn port() {
        return MEMORIES.computeIfAbsent("port", (k) -> {
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            Map<String, int[]> ports = new HashMap<>();
            Map<String, int[]> inner = new HashMap<>();
            for (Object[] n : new Object[][] {{"ma", 11}, {"m_ce", 1}, {"m_we", 1}, {"mi", 8}, {"mo", 8}}) {
                inner.put((String) n[0], wires(ic, (int) n[1]));
            }
            netlist("port.net", die, ic, ports, inner, false);
            int[] column = store(die, ic, 2048, 8, inner.get("ma"), inner.get("m_ce")[0], inner.get("m_we")[0], inner.get("mi"), true);
            for (int b = 0; b < 8; b++) {
                ic.inverter(column[b], inner.get("mo")[b], LogicIc.BETA);
            }
            return new Drawn(die.build(), ports);
        });
    }

    /**
     * What stands between a processor and a cable to others (tools/computer/net.v). Its {@link #paced} oscillator goes round eight
     * times a bit, and rests while the line does. Ports as in the Verilog, and {@code bias}.
     */
    static synchronized Drawn net() {
        return MEMORIES.computeIfAbsent("net", (k) -> {
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            Map<String, int[]> ports = new HashMap<>();
            Map<String, int[]> inner = new HashMap<>();
            for (Object[] n : new Object[][] {{"ma", 11}, {"m_ce", 1}, {"m_we", 1}, {"mi", 8}, {"mo", 8}, {"osc", 1}, {"osc_on", 1}}) {
                inner.put((String) n[0], wires(ic, (int) n[1]));
            }
            int[] phi2 = in(die, ic, ports, "phi2", 1, false);
            inner.put("phi2", phi2);
            int late = late(ic, phi2[0]);
            inner.put("late", new int[] {late});
            inner.put("later", new int[] {late(ic, late)});
            netlist("net.net", die, ic, ports, inner, false);
            int[] column = store(die, ic, 2048, 8, inner.get("ma"), inner.get("m_ce")[0], inner.get("m_we")[0], inner.get("mi"), true);
            for (int b = 0; b < 8; b++) {
                ic.inverter(column[b], inner.get("mo")[b], LogicIc.BETA);
            }
            int last = paced(die, ic, ports, inner.get("osc_on")[0]);
            ic.inverter(ic.inverter(last, true), inner.get("osc")[0], LogicIc.BETA);
            return new Drawn(die.build(), ports);
        });
    }

    /** A low {@code node} as it was four inverters ago. */
    private static int late(LogicIc ic, int node) {
        for (int i = 0; i < 2; i++) {
            node = ic.inverter(ic.inverter(node, true), false);
        }
        return node;
    }

    /** What {@code node} does, {@code times} times halved: flip-flops, each counting the one before. */
    private static int halved(LogicIc ic, int node, int times) {
        int q = node;
        for (int i = 0; i < times; i++) {
            int d = ic.node(true), qN = ic.inverter(q, true);
            int[] half = ic.flop(d, ic.inverter(qN), qN, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE);
            ic.inverter(ic.inverter(half[1], false), d, LogicIc.BETA);
            q = ic.inverter(half[1], false);
        }
        return q;
    }

    private static int[] wires(LogicIc ic, int count) {
        int[] w = new int[count];
        for (int i = 0; i < count; i++) {
            w[i] = ic.node(false);
        }
        return w;
    }

    /**
     * A ring of {@code stages} inverters (an odd number), each weak and with {@code farads} to charge, that goes round while
     * {@code on} is high and rests with {@code out} low.
     */
    private static void ring(Die.Builder die, LogicIc ic, int on, int out, int stages, double farads) {
        int[] stage = new int[stages];
        for (int i = 0; i < stages; i++) {
            stage[i] = die.node(farads, i % 2 == 0);
            die.apart(stage[i]);
        }
        int last = stage[stages - 1];
        // held high by its pull-up while it is off, so the others stand low, high ...
        ic.fet(true, on, stage[0], ic.vcc, RING_BETA);
        ic.fet(true, last, stage[0], ic.vcc, RING_BETA);
        int m = ic.node(false);
        ic.fet(false, on, m, ic.gnd, LogicIc.BETA);
        ic.fet(false, last, stage[0], m, RING_BETA);
        for (int i = 1; i < stages; i++) {
            ic.fet(true, stage[i - 1], stage[i], ic.vcc, RING_BETA);
            ic.fet(false, stage[i - 1], stage[i], ic.gnd, RING_BETA);
        }
        ic.inverter(ic.inverter(ic.inverter(stage[0], false), true), out, LogicIc.BETA);
    }

    /** The narrow transistors of a {@link #ring}. */
    private static final double RING_BETA = 2e-5;
    private static final double BEAT_FARADS = 17.6e-9;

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
            Map<String, int[]> ports = new HashMap<>();
            int clkN = ic.inverter(ic.inverter(paced(die, ic, ports, -1), true)), clk = ic.inverter(clkN, true);
            int d = ic.node(true);
            int[] q = ic.flop(d, clk, clkN, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE, LogicIc.NONE);
            ic.inverter(ic.inverter(q[1], false), d, LogicIc.BETA);
            ports.put("out", new int[] {die.out(ic.inverter(q[1], false))});
            clock = new Drawn(die.build(), ports);
        }
        return clock;
    }

    /**
     * A ring that a resistor paces through the port {@code bias}, at 400 megahertz-ohms over its resistance. With an
     * {@code on} (-1 for none) it goes round only while that is high.
     *
     * @return the last of its stages
     */
    private static int paced(Die.Builder die, LogicIc ic, Map<String, int[]> ports, int on) {
        return paced(die, ic, bias(die, ports), on, LogicIc.BETA, STAGE_FARADS, false);
    }

    private static int bias(Die.Builder die, Map<String, int[]> ports) {
        int bias = die.node(LogicIc.NODE_CAPACITANCE, true);
        ports.put("bias", new int[] {die.in(bias)});
        die.held(bias);
        return bias;
    }

    /**
     * One whose current comes through transistors of {@code beta}, into {@code farads} a stage: its speed goes with the one over
     * the other. With {@code sharp} two inverters stand between a stage and the next, that find the middle of the supply in its slow
     * swing whatever the supply is.
     */
    private static int paced(Die.Builder die, LogicIc ic, int bias, int on, double beta, double farads, boolean sharp) {
        int[] stage = new int[3];
        for (int i = 0; i < 3; i++) {
            stage[i] = die.node(farads, i == 1);
            die.apart(stage[i]);
        }
        for (int i = 0; i < 3; i++) {
            int from = stage[(i + 2) % 3], current = ic.node(true), ground = ic.gnd;
            if (sharp) {
                // (the first has next to nothing to drive, or it would be late, and the later the lower the supply)
                int first = die.node(5e-12, i != 2);
                ic.inverter(from, first, LogicIc.BETA);
                from = ic.inverter(first, i == 2);
            }
            // (so placed, what is between the two of a sharp one's leaves nothing in the capacitor beside it at a stroke)
            ic.fet(true, sharp ? from : bias, current, ic.vcc, sharp ? LogicIc.OUT_BETA : beta);
            ic.fet(true, sharp ? bias : from, stage[i], current, sharp ? beta : LogicIc.OUT_BETA);
            if (i == 0 && on >= 0) {
                ground = ic.node(false);
                ic.fet(false, on, ground, ic.gnd, LogicIc.OUT_BETA);
                ic.fet(true, on, stage[0], ic.vcc, RING_BETA);
            }
            ic.fet(false, from, stage[i], ground, LogicIc.OUT_BETA);
        }
        return stage[2];
    }

    /** Of each stage of such a ring. */
    static final double STAGE_FARADS = 1.2e-9;

    /**
     * A serial port (tools/computer/serial.v). Its {@link #paced} oscillator goes round sixteen times a bit, and rests while there is
     * nothing to do. Ports as in the Verilog, and {@code bias}.
     */
    static synchronized Drawn serial() {
        return MEMORIES.computeIfAbsent("serial", (k) -> {
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            Map<String, int[]> ports = new HashMap<>();
            Map<String, int[]> inner = Map.of("osc", wires(ic, 1), "osc_on", wires(ic, 1));
            netlist("serial.net", die, ic, ports, inner, false);
            int last = paced(die, ic, ports, inner.get("osc_on")[0]);
            ic.inverter(ic.inverter(last, true), inner.get("osc")[0], LogicIc.BETA);
            return new Drawn(die.build(), ports);
        });
    }

    /** The memories of a {@link #microcontroller}, in the order they are in on its die. */
    static final int PROGRAM = 0, VARIABLES = 1;
    /** Words of its program, and of its memory. */
    static final int PROGRAM_WORDS = 2048, VARIABLE_WORDS = 128;
    /** What the resistor that paces its rings has, ohms, and how fast they go, hertz: the processor's, the quick one, and the slow one. */
    static final double PACE_OHMS = 200e3;
    static final double PROCESSOR_HERTZ = 8000, QUICK_HERTZ = 33_500, SLOW_HERTZ = 256;

    /**
     * A processor, its program, its memory and its clocks on one chip (tools/computer/vt430.v): about 11,000 transistors. Its
     * clocks are three {@link #paced} rings: the processor's stands still while it sleeps, the quick one unless there is a
     * tone to make or a voltage to measure. Ports as in the Verilog, and {@code bias}.
     */
    static synchronized Drawn microcontroller() {
        return MEMORIES.computeIfAbsent("microcontroller", (k) -> {
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            Map<String, int[]> ports = new HashMap<>();
            Map<String, int[]> inner = new HashMap<>();
            for (Object[] n : new Object[][] {{"clk", 1}, {"awake", 1}, {"half", 1}, {"osc", 1}, {"osc_on", 1}, {"pa", 11}, {"p_ce", 1}, {"at", 11},
                {"po", 16}, {"ma", 7}, {"m_ce", 1}, {"m_we", 1}, {"mi", 16}, {"mo", 16}}) {
                inner.put((String) n[0], wires(ic, (int) n[1]));
            }
            netlist("vt430.net", die, ic, ports, inner, true);
            int bias = bias(die, ports);
            // (the smaller the capacitors, the more of a round is the transistors' own time; trimmed at the factory)
            double one = 400e6 / PACE_OHMS * STAGE_FARADS; // (farads times hertz)
            int clk = paced(die, ic, bias, inner.get("awake")[0], LogicIc.BETA, 1.487 * one / PROCESSOR_HERTZ, true);
            ic.inverter(ic.inverter(clk, true), inner.get("clk")[0], LogicIc.OUT_BETA);
            int osc = paced(die, ic, bias, inner.get("osc_on")[0], LogicIc.BETA, 1.477 * one / QUICK_HERTZ, true);
            ic.inverter(ic.inverter(osc, true), inner.get("osc")[0], LogicIc.BETA);
            int slow = paced(die, ic, bias, -1, LogicIc.BETA / 16, 1.431 * one / 16 / SLOW_HERTZ, true);
            // (three flip-flops make 32 hertz of it, which go over 64 times)
            ic.inverter(ic.inverter(halved(ic, ic.inverter(slow, true), 3), true), inner.get("half")[0], LogicIc.BETA);
            // a latch that comes up set whenever the chip begins afresh, even with the supply there already (as when the board has been
            // put together anew): it empties the capacitor that holds the chip at its beginning, until that is seen to be empty
            int low = die.node(LogicIc.NODE_CAPACITANCE, false), drop = ic.node(true), dropN = ic.inverter(drop, false);
            ports.put("low", new int[] {die.in(low)});
            ic.fet(false, dropN, drop, ic.gnd, LogicIc.BETA);
            ic.fet(false, low, drop, ic.gnd, LogicIc.BETA);
            int upper = ic.node(true);
            ic.fet(true, dropN, upper, ic.vcc, 2 * LogicIc.BETA);
            ic.fet(true, low, drop, upper, 2 * LogicIc.BETA);
            ports.put("drop", new int[] {die.out(ic.inverter(dropN, true))});
            int[] word = store(die, ic, PROGRAM_WORDS, 16, inner.get("pa"), inner.get("p_ce")[0], -1, null, false);
            int[] column = store(die, ic, VARIABLE_WORDS, 16, inner.get("ma"), inner.get("m_ce")[0], inner.get("m_we")[0], inner.get("mi"), true);
            for (int b = 0; b < 16; b++) {
                ic.inverter(word[b], inner.get("po")[b], LogicIc.BETA);
                ic.inverter(column[b], inner.get("mo")[b], LogicIc.BETA);
            }
            microcontrollerAt = inner.get("at");
            return new Drawn(die.build(), ports);
        });
    }

    /** The nodes of a {@link #microcontroller} that say which word of its program comes next, lowest bit first. */
    static int[] microcontrollerAt;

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
