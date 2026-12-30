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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Gates that stand at one rail or the other whenever nothing moves: the inside of a chip far too big to be
 * stepped transistor by transistor. Time here goes from edge to edge (a node crossing the middle of its
 * swing), and what an edge does to a circuit that sees it is solved from its transistors once and remembered
 * ({@link GateKind}).
 *
 * <p>Transistors joined through their channels are one circuit. A circuit that only one other sees goes with
 * it into a <em>cell</em> (a flip-flop, an adder's bit): what becomes of a cell is put together from what
 * becomes of its circuits, edge by edge, once, and remembered as well, so what goes on inside it costs
 * nothing after that. A node still on its way when the next edge would send it back stays where it was: a
 * pulse shorter than the gate behind it doesn't come out, as in the real thing.
 *
 * <p>Memories ({@link Store}) are rows of like cells of which one at a time is joined to its columns. A cell behind
 * two transistors that are off is alone with its state, and one bit says all of it; the transistors of the row that
 * opens are the ones solved.
 *
 * <p>Times are in picoseconds from when it was made.
 */
final class SwitchedGates {
    static final int GROUND = 0;
    /** Cells grow to at most this many inputs and nodes: more, and hardly any situation comes twice. */
    private static final int CELL_INPUTS = 6, CELL_NODES = 24;
    /** A cell that isn't at rest after so many edges never will be: a ring. */
    private static final int ENDLESS = 400;
    /** Supplies are told apart by this much, volts, and held voltages by {@link #HOLD}. */
    static final double VOLTS = 0.25;
    static final double HOLD = 0.002;
    private static final long NEVER = Long.MAX_VALUE;

    /** What it is made of. */
    static final class Net {
        int nodes = 1;
        int vcc = -1;
        final IntList gate = new IntList(), drain = new IntList(), source = new IntList(), chip = new IntList();
        final java.util.BitSet pChannel = new java.util.BitSet();
        double[] beta = new double[64], threshold = new double[64], lambda = new double[64];
        double[] farads = new double[64];
        /** How a node stands when the power comes on. */
        final java.util.BitSet high = new java.util.BitSet();
        /** Nodes that something outside follows, and nodes of rings: never inside a cell. */
        final java.util.BitSet seen = new java.util.BitSet(), apart = new java.util.BitSet();
        /** Nodes that something outside sets. */
        final java.util.BitSet given = new java.util.BitSet();
        /** Nodes at a voltage in between that hardly moves against the supply: a current source's gate. */
        final java.util.BitSet held = new java.util.BitSet();
        final List<Store> stores = new ArrayList<>();
        /** Whether {@link #high} is not how nodes stand when the power comes on, but where they stood at work. */
        boolean atWork;

        int node(double capacitance, boolean up) {
            int n = nodes++;
            if (n >= farads.length) {
                farads = Arrays.copyOf(farads, 2 * n);
            }
            farads[n] = capacitance;
            high.set(n, up);
            return n;
        }

        void transistor(boolean p, int g, int d, int s, double b, double t, double l, int ofChip) {
            int k = gate.size;
            if (k == beta.length) {
                beta = Arrays.copyOf(beta, 2 * k);
                threshold = Arrays.copyOf(threshold, 2 * k);
                lambda = Arrays.copyOf(lambda, 2 * k);
            }
            gate.add(g);
            drain.add(d);
            source.add(s);
            chip.add(ofChip);
            pChannel.set(k, p);
            beta[k] = b;
            threshold[k] = t;
            lambda[k] = l;
        }
    }

    static final class IntList {
        int[] at = new int[64];
        int size;

        void add(int v) {
            if (size == at.length) {
                at = Arrays.copyOf(at, 2 * size);
            }
            at[size++] = v;
        }

        int[] toArray() {
            return Arrays.copyOf(at, size);
        }
    }

    /**
     * A memory: words of like cells, of which one row's transistors at a time are joined to the columns.
     * Two rows can be on the way at once, the one that shuts and the one that opens, so the columns' circuits have
     * the transistors of two cells each.
     */
    static final class Store {
        final int words, bits;
        /** The nodes that number the word, lowest bit first, and the one that opens its row while high. */
        final int[] address;
        final int enable;
        /** By slot: the row gate's input that says its word is the one addressed (set from here), and the word line it drives. */
        final int[] match, line;
        /**
         * By slot and bit: of a memory that can be written, the node of the cell that stands at its bit; of a
         * read-only one, the gate of the cell's transistor, which goes up with the line where the bit is 1.
         */
        final int[][] cell;
        /** The cell's other node, at the bit's inverse; null for a read-only memory. */
        final int[][] mirror;
        /** What it holds, {@link #bits}/8 bytes a word. */
        byte[] data;
        /** The word each slot's row is of. */
        final int[] word = new int[2];
        /** Told of every word that changed, or of -1 if all of them may have, or null. */
        java.util.function.IntConsumer changed;
        private boolean waiting;

        Store(int words, int bits, int[] address, int enable, int[] match, int[] line, int[][] cell, int[][] mirror) {
            this.words = words;
            this.bits = bits;
            this.address = address;
            this.enable = enable;
            this.match = match;
            this.line = line;
            this.cell = cell;
            this.mirror = mirror;
            data = new byte[words * bits / 8];
        }

        boolean bit(int word, int b) {
            return (data[word * (bits / 8) + (b >> 3)] >> (b & 7) & 1) != 0;
        }

        /** The same memory with its nodes moved up by {@code by}, holding {@code data}. */
        Store moved(java.util.function.IntUnaryOperator to, byte[] data) {
            Store s = new Store(words, bits, map(address, to), to.applyAsInt(enable), map(match, to), map(line, to),
                Arrays.stream(cell).map(c -> map(c, to)).toArray(int[][]::new),
                mirror == null ? null : Arrays.stream(mirror).map(c -> map(c, to)).toArray(int[][]::new));
            s.data = data;
            return s;
        }

        private static int[] map(int[] nodes, java.util.function.IntUnaryOperator to) {
            return Arrays.stream(nodes).map(to).toArray();
        }
    }

    // ---- kinds of cells ----------------------------------------------------------------

    /** What comes of an edge on an input of a cell, as it is put together. */
    private static final class Act {
        long state;
        double charge;
        /** By output: the edges on it, each its time, level and slew. */
        List<List<long[]>> edges;
    }

    /** Numbers by number, 0 for none. */
    private static final class Ways {
        /** A key and its number, side by side. */
        private long[] table = new long[64];
        private int size;

        long get(long key) {
            for (int i = hash(key) & table.length - 2;; i = i + 2 & table.length - 2) {
                if (table[i] == key || table[i + 1] == 0) {
                    return table[i + 1];
                }
            }
        }

        void put(long key, long to) {
            if (++size * 4 > table.length) {
                long[] was = table;
                table = new long[2 * was.length];
                for (int i = 0; i < was.length; i += 2) {
                    if (was[i + 1] != 0) {
                        set(was[i], was[i + 1]);
                    }
                }
            }
            set(key, to);
        }

        private void set(long key, long to) {
            int i = hash(key) & table.length - 2;
            while (table[i + 1] != 0) {
                i = i + 2 & table.length - 2;
            }
            table[i] = key;
            table[i + 1] = to;
        }

        private static int hash(long key) {
            key *= 0x9E3779B97F4A7C15L;
            return (int) (key >>> 32);
        }
    }

    /** The situations one kind of cell has been seen in on one supply: by its state and inputs, where its row in {@link #ways} is. */
    private static final class Seen {
        final GateKind[] kinds;
        final Ways rows = new Ways();

        Seen(GateKind[] kinds) {
            this.kinds = kinds;
        }
    }

    /** Cells wired alike. Nodes and inputs are numbered within the cell; {@code ~node} stands for a node where an input could be. */
    private static final class CellKind {
        int nodes, inputs;
        GateKind.Builder[] make;
        int[][] circuitNodes, circuitInputs;
        /** By node and by input: the circuits that see it, and as which of their inputs. */
        int[][] nodeCircuits, nodeAs, inputCircuits, inputAs;
        int[] outputs, outputOf;
        final Map<Integer, Seen> seen = new HashMap<>();
        Seen now;

        void at(int volts) {
            int key = volts;
            for (GateKind.Builder m : make) {
                for (double h : m.held) {
                    key = key * 4099 + (int) Math.round(h / HOLD);
                }
            }
            now = seen.computeIfAbsent(key, (v) -> new Seen(
                Arrays.stream(make).map(m -> m.at(volts * VOLTS)).toArray(GateKind[]::new)));
        }
    }

    // ---- the circuits --------------------------------------------------------------------

    private final Net net;
    private final int nodes;
    private final Store[] stores;
    // by circuit (transistors joined through their channels)
    private int[][] circuitNodes, circuitInputs;
    private GateKind.Builder[] make;
    private int[] circuitChip;
    /** By node: its circuit, or -1. */
    private final int[] circuitOf;

    // by cell
    private CellKind[] kind;
    /** By cell: the row in {@link #ways} of the situation it is in, its chip, and where its outputs are in {@link #outputs}. */
    private int[] row, cellChip, outputAt;
    private int[][] cellNodes, cellInputs;
    private int[] outputs;
    private Map<String, CellKind> kinds;
    /** By node: its cell and bit there, for nodes in circuits. */
    private final int[] cellOf, bitOf;
    /**
     * By node, from where to where in {@link #fan}: the cells that see it ({@code >> 9}), each with {@link #COMMON} times the
     * input it is there.
     */
    private int[] fanAt, fan;

    /**
     * What is known of the cells' situations, a row each: before it the state, the inputs and the amps at rest, then by
     * input and slew what an edge there does, or 0 if none has come yet. Nearly all edges have one of the {@link #COMMON}
     * slews from {@link #FASTEST} on, so only those are here, close together for the processor's sake; the others are in
     * {@link #rare}. The low half is the charge it takes, as a float. The high half is where in the {@link #book} the rest
     * is, or, with the top bit set, just the row it leads to, if nothing moves on the outputs and the amps stay as they
     * are: so it is with most.
     */
    private long[] ways;
    private int waysSize;
    private static final int STATE = -3, IN = -2, AMPS = -1, COMMON = 8, FASTEST = 8;
    private Ways rare = new Ways();
    /**
     * What edges do that move something, one after another: the row it leads to, above it {@link #RESTS} if that takes other
     * amps, and above that how many outputs move; then edge by edge how long after the one before, its level, its slew,
     * whether it is the last on that output, and which output. The first ones are the lone edges {@link #drive} makes.
     */
    private long[] book;
    private int bookSize;
    private static final int LEVEL = 32, SLEW = 33, OUTPUT = 39;
    private static final long LAST = 1L << 38, RESTS = 1L << 32;
    private static final int LONE = 2 * GateKind.SLEWS, MOST = 1 << 22;

    // by node: its level, where it is in the queue or -1, and the edge in the book that is next
    private final byte[] level;
    private final int[] place, edge;
    private final byte[] role;
    private final Store[] storeOf;
    private static final byte ADDRESS = 1, ENABLE = 2, LINE = 4, FOLLOWED = 8, APART = 16;
    private static final int OF_STORE = ADDRESS | ENABLE | LINE;

    private long[] heapTime;
    private int[] heapNode;
    private int heapSize;

    /** The time everything here has come to. */
    private long now;
    private int volts;
    private final double[] heldAt;

    /** Coulombs the supply gave since last asked, of all and by chip, and the amps it gives with everything at rest. */
    private double charge;
    private final double[] chipCharge, chipAmps;
    private double restingAmps;
    private long restingSince;
    private final long[] chipSince;
    long edges, looks, composed;

    /**
     * @param net   what there is
     * @param chips how many chips its transistors are of
     * @param volts the supply
     */
    SwitchedGates(Net net, int chips, double volts) {
        this.net = net;
        nodes = net.nodes;
        circuitOf = new int[nodes];
        cellOf = new int[nodes];
        bitOf = new int[nodes];
        level = new byte[nodes];
        edge = new int[nodes];
        lone();
        place = new int[nodes];
        Arrays.fill(place, -1);
        role = new byte[nodes];
        storeOf = new Store[nodes];
        heapTime = new long[64];
        heapNode = new int[64];
        heldAt = new double[nodes];
        chipCharge = new double[chips];
        chipAmps = new double[chips];
        chipSince = new long[chips];
        this.volts = bin(volts);
        stores = net.stores.toArray(Store[]::new);
        for (Store s : stores) {
            for (int a : s.address) {
                roleOf(a, ADDRESS, s);
            }
            roleOf(s.enable, ENABLE, s);
            roleOf(s.line[0], LINE, s);
            roleOf(s.line[1], LINE, s);
        }
        for (int n = net.seen.nextSetBit(0); n >= 0; n = net.seen.nextSetBit(n + 1)) {
            role[n] |= FOLLOWED;
        }
        for (int n = net.apart.nextSetBit(0); n >= 0; n = net.apart.nextSetBit(n + 1)) {
            role[n] |= APART;
        }
        findCircuits();
        findCells();
        powerUp();
    }

    private void roleOf(int node, byte as, Store s) {
        if (storeOf[node] != null && storeOf[node] != s) {
            throw new IllegalArgumentException("a node of two memories");
        }
        role[node] |= as;
        storeOf[node] = s;
    }

    private static int bin(double volts) {
        return (int) Math.round(volts / VOLTS);
    }

    private boolean rail(int node) {
        return node == GROUND || node == net.vcc;
    }

    private static int find(int[] joined, int i) {
        while (joined[i] != i) {
            joined[i] = joined[joined[i]];
            i = joined[i];
        }
        return i;
    }

    private void findCircuits() {
        int transistors = net.gate.size;
        int[] gate = net.gate.at, drain = net.drain.at, source = net.source.at;
        int[] joined = new int[nodes];
        boolean[] channel = new boolean[nodes];
        for (int i = 0; i < nodes; i++) {
            joined[i] = i;
        }
        for (int f = 0; f < transistors; f++) {
            channel[drain[f]] = true;
            channel[source[f]] = true;
            if (!rail(drain[f]) && !rail(source[f])) {
                joined[find(joined, drain[f])] = find(joined, source[f]);
            }
        }
        Arrays.fill(circuitOf, -1);
        int[] number = new int[nodes];
        Arrays.fill(number, -1);
        int[] size = new int[nodes];
        int count = 0;
        for (int i = 0; i < nodes; i++) {
            if (!rail(i) && channel[i]) {
                int r = find(joined, i);
                if (number[r] < 0) {
                    number[r] = count++;
                }
                circuitOf[i] = number[r];
                size[number[r]]++;
            }
        }
        circuitNodes = new int[count][];
        circuitInputs = new int[count][];
        make = new GateKind.Builder[count];
        circuitChip = new int[count];
        int[] local = new int[nodes];
        for (int c = 0; c < count; c++) {
            circuitNodes[c] = new int[size[c]];
            size[c] = 0;
        }
        for (int i = 0; i < nodes; i++) {
            int c = circuitOf[i];
            if (c >= 0) {
                local[i] = size[c];
                circuitNodes[c][size[c]++] = i;
            }
        }
        int[] fets = new int[count];
        for (int f = 0; f < transistors; f++) {
            fets[circuitOfFet(f)]++;
        }
        int[][] of = new int[count][];
        for (int c = 0; c < count; c++) {
            of[c] = new int[fets[c]];
            fets[c] = 0;
        }
        for (int f = 0; f < transistors; f++) {
            int c = circuitOfFet(f);
            of[c][fets[c]++] = f;
        }
        for (int c = 0; c < count; c++) {
            GateKind.Builder b = new GateKind.Builder(circuitNodes[c].length, of[c].length);
            for (int k = 0; k < circuitNodes[c].length; k++) {
                b.farads[k] = net.farads[circuitNodes[c][k]];
            }
            IntList inputs = new IntList(), held = new IntList();
            for (int f : of[c]) {
                int g = gate[f];
                boolean inside = !rail(g) && circuitOf[g] == c;
                int on;
                if (rail(g)) {
                    on = g == GROUND ? GateKind.GND : GateKind.VCC;
                } else if (inside) {
                    on = local[g];
                } else if (net.held.get(g)) {
                    on = GateKind.HELD - indexIn(held, g);
                } else {
                    on = indexIn(inputs, g);
                }
                b.add(on, inside, end(drain[f], local), end(source[f], local), net.pChannel.get(f), net.beta[f], net.threshold[f], net.lambda[f]);
                circuitChip[c] = net.chip.at[f];
            }
            b.inputs = inputs.size;
            b.held = new double[held.size];
            b.heldNodes = held.toArray();
            make[c] = b;
            circuitInputs[c] = inputs.toArray();
        }
    }

    private int circuitOfFet(int f) {
        int d = net.drain.at[f];
        return circuitOf[rail(d) ? net.source.at[f] : d];
    }

    private int end(int node, int[] local) {
        return node == GROUND ? GateKind.GND : node == net.vcc ? GateKind.VCC : local[node];
    }

    private static int indexIn(IntList list, int value) {
        for (int i = 0; i < list.size; i++) {
            if (list.at[i] == value) {
                return i;
            }
        }
        list.add(value);
        return list.size - 1;
    }

    // ---- the cells -------------------------------------------------------------------------

    private void findCells() {
        int count = circuitNodes.length;
        IntList[] seenBy = new IntList[nodes];
        for (int c = 0; c < count; c++) {
            for (int n : circuitInputs[c]) {
                if (seenBy[n] == null) {
                    seenBy[n] = new IntList();
                }
                seenBy[n].add(c);
            }
        }
        int[] of = new int[count];
        List<List<Integer>> members = new ArrayList<>();
        for (int c = 0; c < count; c++) {
            of[c] = c;
            members.add(new ArrayList<>(List.of(c)));
        }
        for (boolean again = true; again;) {
            again = false;
            for (int c = 0; c < count; c++) {
                List<Integer> mine = members.get(c);
                int only = mine == null ? -1 : onlyListener(c, mine, seenBy, of);
                if (only < 0) {
                    continue;
                }
                List<Integer> both = new ArrayList<>(members.get(only));
                both.addAll(mine);
                if (!small(both, of, c, only)) {
                    continue;
                }
                for (int g : mine) {
                    of[g] = only;
                }
                members.set(only, both);
                members.set(c, null);
                again = true;
            }
        }
        List<List<Integer>> cells = new ArrayList<>();
        for (List<Integer> m : members) {
            if (m != null) {
                for (int g : m) {
                    of[g] = cells.size();
                }
                cells.add(m);
            }
        }
        int size = cells.size();
        kind = new CellKind[size];
        row = new int[size];
        cellChip = new int[size];
        outputAt = new int[size];
        cellNodes = new int[size][];
        cellInputs = new int[size][];
        IntList outs = new IntList();
        kinds = new HashMap<>();
        ways = new long[1 << 14];
        waysSize = 1;
        Arrays.fill(cellOf, -1);
        IntList[] fans = new IntList[nodes];
        for (int c = 0; c < size; c++) {
            kind[c] = describe(c, cells.get(c), seenBy, of);
            cellChip[c] = circuitChip[cells.get(c).get(0)];
            outputAt[c] = outs.size;
            for (int i : kind[c].outputs) {
                outs.add(cellNodes[c][i]);
            }
            for (int i = 0; i < cellInputs[c].length; i++) {
                int n = cellInputs[c][i];
                if (fans[n] == null) {
                    fans[n] = new IntList();
                }
                fans[n].add((c << 6 | i) * COMMON);
            }
        }
        outputs = outs.toArray();
        IntList all = new IntList();
        fanAt = new int[nodes + 1];
        for (int n = 0; n < nodes; n++) {
            for (int k = 0; fans[n] != null && k < fans[n].size; k++) {
                all.add(fans[n].at[k]);
            }
            fanAt[n + 1] = all.size;
        }
        fan = all.toArray();
    }

    /** The one cell that sees the nodes of cell {@code c}, or -1 if there are more, or none, or something outside does. */
    private int onlyListener(int c, List<Integer> mine, IntList[] seenBy, int[] of) {
        int only = -1;
        for (int g : mine) {
            if (make[g].held.length > 0) {
                return -1;
            }
            for (int n : circuitNodes[g]) {
                if (role[n] != 0) {
                    return -1;
                }
                if (seenBy[n] != null) {
                    for (int k = 0; k < seenBy[n].size; k++) {
                        int d = of[seenBy[n].at[k]];
                        if (d != c && d != only) {
                            if (only >= 0 || make[seenBy[n].at[k]].held.length > 0) {
                                return -1;
                            }
                            only = d;
                        }
                    }
                }
            }
        }
        return only;
    }

    private boolean small(List<Integer> circuits, int[] of, int c, int d) {
        int size = 0;
        LinkedHashSet<Integer> inputs = new LinkedHashSet<>();
        for (int g : circuits) {
            size += circuitNodes[g].length;
            for (int n : circuitInputs[g]) {
                int from = circuitOf[n] < 0 ? -1 : of[circuitOf[n]];
                if (from != c && from != d) {
                    inputs.add(n);
                }
            }
        }
        return size <= CELL_NODES && inputs.size() <= CELL_INPUTS;
    }

    /** Numbers a cell's nodes and inputs in an order that comes out the same for every cell wired alike. */
    private CellKind describe(int c, List<Integer> circuits, IntList[] seenBy, int[] of) {
        LinkedHashSet<Integer> order = new LinkedHashSet<>();
        ArrayDeque<Integer> next = new ArrayDeque<>();
        for (int g : circuits) {
            for (int n : circuitNodes[g]) {
                if (seenOutside(n, c, seenBy, of)) {
                    if (order.add(g)) {
                        next.add(g);
                    }
                    break;
                }
            }
        }
        for (int from = 0; order.size() < circuits.size() || !next.isEmpty();) {
            if (next.isEmpty()) {
                int g = circuits.get(from++);
                if (order.add(g)) {
                    next.add(g);
                }
                continue;
            }
            for (int n : circuitInputs[next.poll()]) {
                int g = circuitOf[n];
                if (g >= 0 && of[g] == c && order.add(g)) {
                    next.add(g);
                }
            }
        }
        IntList ns = new IntList(), is = new IntList(), outs = new IntList();
        for (int g : order) {
            for (int n : circuitNodes[g]) {
                cellOf[n] = c;
                bitOf[n] = ns.size;
                ns.add(n);
            }
        }
        int count = order.size();
        CellKind k = new CellKind();
        k.make = new GateKind.Builder[count];
        k.circuitNodes = new int[count][];
        k.circuitInputs = new int[count][];
        StringBuilder key = new StringBuilder();
        int at = 0;
        for (int g : order) {
            k.make[at] = make[g];
            k.circuitNodes[at] = Arrays.stream(circuitNodes[g]).map(n -> bitOf[n]).toArray();
            k.circuitInputs[at] = Arrays.stream(circuitInputs[g]).map(n -> cellOf[n] == c ? ~bitOf[n] : indexIn(is, n)).toArray();
            key.append(System.identityHashCode(make[g].at(volts * VOLTS))).append(Arrays.toString(k.circuitInputs[at]));
            if (make[g].held.length > 0) {
                key.append("of its own ").append(g);
            }
            at++;
        }
        for (int i = 0; i < ns.size; i++) {
            if (seenOutside(ns.at[i], c, seenBy, of)) {
                outs.add(i);
            }
        }
        k.nodes = ns.size;
        k.inputs = is.size;
        k.outputs = outs.toArray();
        cellNodes[c] = ns.toArray();
        cellInputs[c] = is.toArray();
        if (!GateKind.fits(Math.min(k.nodes, 24), k.inputs) || k.nodes + k.inputs > 52) {
            throw new IllegalStateException("a cell of " + k.nodes + " nodes and " + k.inputs + " inputs");
        }
        CellKind known = kinds.putIfAbsent(key + Arrays.toString(k.outputs), k);
        if (known != null) {
            return known;
        }
        k.nodeCircuits = new int[k.nodes][];
        k.nodeAs = new int[k.nodes][];
        k.inputCircuits = new int[k.inputs][];
        k.inputAs = new int[k.inputs][];
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < (side == 0 ? k.nodes : k.inputs); i++) {
                IntList who = new IntList(), as = new IntList();
                for (int g = 0; g < count; g++) {
                    for (int j = 0; j < k.circuitInputs[g].length; j++) {
                        if (k.circuitInputs[g][j] == (side == 0 ? ~i : i)) {
                            who.add(g);
                            as.add(j);
                        }
                    }
                }
                (side == 0 ? k.nodeCircuits : k.inputCircuits)[i] = who.toArray();
                (side == 0 ? k.nodeAs : k.inputAs)[i] = as.toArray();
            }
        }
        k.outputOf = new int[k.nodes];
        Arrays.fill(k.outputOf, -1);
        for (int i = 0; i < k.outputs.length; i++) {
            k.outputOf[k.outputs[i]] = i;
        }
        k.at(volts);
        return k;
    }

    private boolean seenOutside(int n, int c, IntList[] seenBy, int[] of) {
        if (role[n] != 0) {
            return true;
        }
        if (seenBy[n] != null) {
            for (int k = 0; k < seenBy[n].size; k++) {
                if (of[seenBy[n].at[k]] != c) {
                    return true;
                }
            }
        }
        return false;
    }

    // ---- how things stand ---------------------------------------------------------------------

    /** Whether node {@code n} is of one of the circuits here. */
    boolean has(int n) {
        return n < nodes && cellOf[n] >= 0;
    }

    /** Whether node {@code n} stands at the supply, or is last known to have. */
    boolean high(int n) {
        return cellOf[n] < 0 || kind[cellOf[n]].outputOf[bitOf[n]] >= 0 ? level[n] != 0 : (state(cellOf[n]) >> bitOf[n] & 1) != 0;
    }

    /** What was written is gone: each cell falls to one side or the other, as its transistors happen to be matched. */
    void forget() {
        for (Store s : stores) {
            if (s.mirror != null) {
                new java.util.Random(s.words).nextBytes(s.data);
                if (s.changed != null) {
                    s.changed.accept(-2);
                }
            }
        }
    }

    /** Everything as when the power comes on: latches as their nodes are charged, memories as they are filled. */
    void powerUp() {
        clearPending();
        for (int n = 0; n < nodes; n++) {
            level[n] = (byte) (net.high.get(n) || n == net.vcc ? 1 : 0);
        }
        for (Store s : stores) {
            s.word[0] = s.word[1] = word(s);
            if (!net.atWork) {
                level[s.match[0]] = 1;
                level[s.match[1]] = 0;
            }
            s.waiting = false;
        }
        settle(!net.atWork);
        for (Store s : stores) {
            for (int slot = 0; slot < 2; slot++) {
                for (int b = 0; level[s.line[slot]] != 0 && b < s.cell[slot].length; b++) { // it comes on with a row open
                    byte one = (byte) (s.bit(s.word[slot], b) ? 1 : 0);
                    level[s.cell[slot][b]] = one;
                    if (s.mirror != null) {
                        level[s.mirror[slot][b]] = (byte) (1 - one);
                    }
                }
            }
        }
        settle(!net.atWork);
        net.atWork = false; // (the next time is when the power comes on)
        takeLevels();
        kick();
    }

    /**
     * What has no rest (a ring) goes on its way, and what it turns with it: a cell that doesn't stand where its inputs leave
     * it comes to rest there, and its outputs cross over next.
     */
    private void kick() {
        for (int c = 0; c < kind.length; c++) {
            kick(c);
        }
    }

    private void kick(int c) {
        CellKind k = kind[c];
        GateKind[] kinds = k.now.kinds;
        long was = state(c), rest = was;
        for (int round = 0; round < 60; round++) {
            long before = rest;
            for (int g = 0; g < kinds.length; g++) {
                int[] own = k.circuitNodes[g];
                long to = kinds[g].settled(own(own, rest), of(k.circuitInputs[g], rest, ways[row[c] + IN]));
                for (int j = 0; j < own.length; j++) {
                    rest = rest & ~(1L << own[j]) | (to >> j & 1) << own[j];
                }
            }
            if (rest == before) {
                break;
            }
        }
        if (rest == was) {
            return;
        }
        goTo(c, rowOf(k, rest, ways[row[c] + IN]));
        for (int i = 0; i < k.nodes; i++) {
            if (k.outputOf[i] >= 0 && ((was ^ rest) >> i & 1) != 0) {
                drive(cellNodes[c][i], (rest >> i & 1) != 0, 7, this.now + 1000);
            }
        }
    }

    /** Stops where it is, everything that was on its way arrived: {@link #high} says where each node stands. */
    void standStill() {
        clearPending();
        for (int c = 0; c < kind.length; c++) {
            for (int k = 0; k < cellNodes[c].length; k++) {
                level[cellNodes[c][k]] = (byte) (state(c) >> k & 1);
            }
        }
        for (Store s : stores) {
            s.waiting = false;
        }
    }

    /**
     * Goes on from {@link #standStill}, or for the first time, after the nodes of {@code outside} were taken elsewhere: to where
     * {@code up} has them.
     */
    void goOn(java.util.BitSet outside, java.util.BitSet up) {
        clearPending(); // (what set off as the power came on: it is seen to afresh, from where the nodes are now)
        for (int n = outside.nextSetBit(0); n >= 0; n = outside.nextSetBit(n + 1)) {
            level[n] = (byte) (up.get(n) ? 1 : 0);
        }
        settle(false);
        takeLevels();
        kick();
        for (Store s : stores) {
            if (level[s.enable] != 0) {
                address(s, 0);
            }
        }
        rested();
        for (int chip = 0; chip < chipAmps.length; chip++) {
            rested(chip);
        }
    }

    /**
     * Takes every circuit to where it comes to rest from the levels its nodes have. With {@code rings} those of rings
     * too, which only go round and round: that leaves one edge under way in each, but whatever counts their rounds
     * counts these.
     */
    private void settle(boolean rings) {
        for (int round = 0; round < 60; round++) {
            boolean moved = false;
            for (int g = 0; g < circuitNodes.length; g++) {
                if (!rings && Arrays.stream(circuitNodes[g]).anyMatch(net.apart::get)) {
                    continue;
                }
                long s = bits(circuitNodes[g]), to = make[g].at(volts * VOLTS).settled(s, bits(circuitInputs[g]));
                if (to != s) {
                    moved = true;
                    for (int k = 0; k < circuitNodes[g].length; k++) {
                        level[circuitNodes[g][k]] = (byte) (to >> k & 1);
                    }
                }
            }
            if (!moved) {
                return;
            }
        }
    }

    private long bits(int[] of) {
        long b = 0;
        for (int k = 0; k < of.length; k++) {
            b |= (long) level[of[k]] << k;
        }
        return b;
    }

    /** Sets every cell's inputs and nodes by {@link #level}. */
    private void takeLevels() {
        restingAmps = 0;
        Arrays.fill(chipAmps, 0);
        for (int c = 0; c < kind.length; c++) {
            row[c] = rowOf(kind[c], bits(cellNodes[c]), bits(cellInputs[c]));
            double amps = Double.longBitsToDouble(ways[row[c] + AMPS]);
            restingAmps += amps;
            chipAmps[cellChip[c]] += amps;
        }
    }

    private static double restAmps(CellKind k, long state, long in) {
        double sum = 0;
        for (int g = 0; g < k.make.length; g++) {
            sum += k.now.kinds[g].restAmps(own(k.circuitNodes[g], state), of(k.circuitInputs[g], state, in));
        }
        return sum;
    }

    private static long of(int[] which, long state, long in) {
        long b = 0;
        for (int j = 0; j < which.length; j++) {
            int i = which[j];
            b |= (i < 0 ? state >> ~i & 1 : in >> i & 1) << j;
        }
        return b;
    }

    /** {@link #of} for a circuit's own nodes, which are numbered from 0 in {@code which}. */
    private static long own(int[] which, long state) {
        long b = 0;
        for (int j = 0; j < which.length; j++) {
            b |= (state >> which[j] & 1) << j;
        }
        return b;
    }

    private void clearPending() {
        heapSize = 0;
        Arrays.fill(place, -1);
    }

    /** The supply is at {@code to} volts now. */
    void supply(double to) {
        if (Math.abs(to / VOLTS - volts) < 0.8) {
            return;
        }
        double by = Math.max(1, bin(to)) * VOLTS - volts * VOLTS;
        volts = Math.max(1, bin(to));
        for (int n = net.held.nextSetBit(0); n >= 0; n = net.held.nextSetBit(n + 1)) {
            heldAt[n] += by; // (it goes with the supply)
        }
        for (GateKind.Builder m : make) {
            if (m.held.length > 0) {
                m.held = Arrays.stream(m.heldNodes).mapToDouble(n -> heldAt[n]).toArray();
            }
        }
        long[] state = new long[row.length], in = new long[row.length];
        for (int c = 0; c < row.length; c++) {
            state[c] = ways[row[c] + STATE];
            in[c] = ways[row[c] + IN];
        }
        for (CellKind k : kinds.values()) {
            k.at(volts);
        }
        for (int c = 0; c < row.length; c++) {
            goTo(c, rowOf(kind[c], state[c], in[c]));
        }
    }

    double volts() {
        return volts * VOLTS;
    }

    /** Whether the supply has been gone: what was held in latches and memories is to be as when the power comes on. */
    private boolean out;

    /** The supply is gone: nothing stands anywhere. */
    void powerDown() {
        out = true;
    }

    /** Whether the power has just come on, for the first time or after {@link #powerDown}. */
    boolean takeOut() {
        boolean was = out;
        out = false;
        return was;
    }

    /** Node {@code n}, one of those that hardly move, stands {@code below} volts under the supply now. */
    void hold(int n, double below) {
        double at = Math.round((volts * VOLTS - below) / HOLD) * HOLD;
        if (at == heldAt[n]) {
            return;
        }
        heldAt[n] = at;
        for (int g = 0; g < make.length; g++) {
            for (int k = 0; k < make[g].held.length; k++) {
                if (make[g].heldNodes[k] == n) {
                    make[g].held = make[g].held.clone();
                    make[g].held[k] = at;
                    int c = cellOf[circuitNodes[g][0]]; // (the one of its kind)
                    long state = ways[row[c] + STATE], in = ways[row[c] + IN];
                    kind[c].at(volts);
                    goTo(c, rowOf(kind[c], state, in));
                    kick(c); // (a ring that had nothing to go round on stands still until it has)
                }
            }
        }
    }

    // ---- from edge to edge ------------------------------------------------------------------------

    long now() {
        return now;
    }

    /** Whether nothing is on its way but in the rings, which never rest. */
    boolean isQuiet() {
        for (int h = 0; h < heapSize; h++) {
            if ((role[heapNode[h]] & APART) == 0) {
                return false;
            }
        }
        return true;
    }

    /** When the next edge comes, or {@link Long#MAX_VALUE}. */
    long next() {
        return heapSize == 0 ? NEVER : heapTime[0];
    }

    /**
     * Has the node {@code n}, which something outside sets, cross over to {@code up} at {@code when} with a swing of
     * {@code slew} (see {@link GateKind#slew}). What it was still to do from then on it no longer does.
     */
    void drive(int n, boolean up, int slew, long when) {
        if (place[n] >= 0) {
            drop(n);
        }
        if (level[n] != 0 == up) {
            return;
        }
        edge[n] = 2 * slew + (up ? 1 : 0);
        push(n, Math.max(now, when));
    }

    /** What made a node followed from outside move: which node, and the {@link GateKind#slew} of its swing. */
    int lastSlew;

    /**
     * Goes on to {@code until}, or to the first edge of a node that is followed from outside. Returns that node, or
     * -1 at {@code until}.
     */
    int run(long until) {
        while (heapSize > 0 && heapTime[0] <= until) {
            int n = heapNode[0];
            now = heapTime[0];
            long e = book[edge[n]];
            int slew = (int) (e >>> SLEW) & 31;
            if ((e & LAST) == 0) {
                down(0, n, now + (int) book[++edge[n]]);
            } else {
                drop(n);
            }
            cross(n, (byte) (e >>> LEVEL & 1), slew);
            if ((role[n] & FOLLOWED) != 0) {
                lastSlew = slew;
                return n;
            }
        }
        now = Math.max(now, until);
        return -1;
    }

    /** Node {@code n} crosses over now: everything that sees it does what it does. */
    private void cross(int n, byte to, int slew) {
        edges++;
        level[n] = to;
        int as = role[n];
        if ((as & OF_STORE) != 0) {
            before(n, as, to, slew);
        }
        for (int k = fanAt[n], end = fanAt[n + 1]; k < end; k++) {
            int c = fan[k] >> 9, place = row[c] + (fan[k] & 0x1F8);
            looks++;
            long way = (slew & -COMMON) == FASTEST ? ways[place + slew - FASTEST] : rare.get((long) place << 5 | slew);
            if (way == 0) {
                way = firstTime(c, fan[k] >> 3 & 63, slew);
            }
            double q = Float.intBitsToFloat((int) way);
            charge += q;
            chipCharge[cellChip[c]] += q;
            int to2 = (int) (way >> 32);
            if (to2 < 0) {
                row[c] = to2 & Integer.MAX_VALUE;
            } else {
                move(c, to2);
            }
        }
        if ((as & OF_STORE) != 0) {
            after(n, as, to, slew);
        }
    }

    /** Cell {@code c} does what is at {@code p} in the book. */
    private void move(int c, int p) {
        long head = book[p++];
        if ((head & RESTS) != 0) {
            goTo(c, (int) head);
        } else {
            row[c] = (int) head;
        }
        int first = outputAt[c];
        for (int left = (int) (head >> 33); left > 0; left--) {
            long e = book[p];
            int x = outputs[first + (int) (e >>> OUTPUT)];
            long t = now + (int) e;
            if (place[x] >= 0) {
                drop(x);
            }
            boolean moves = true;
            if ((e >>> LEVEL & 1) == level[x]) { // it had not come as far as this takes it back from
                moves = (e & LAST) == 0;
                if (moves) {
                    e = book[++p];
                    t += (int) e;
                }
            }
            if (moves) {
                edge[x] = p;
                push(x, t);
            }
            while ((e & LAST) == 0) {
                e = book[++p];
            }
            p++;
        }
    }

    private long state(int c) {
        return ways[row[c] + STATE];
    }

    /** Cell {@code c} is in the situation of row {@code r} now. */
    private void goTo(int c, int r) {
        long was = ways[row[c] + AMPS], is = ways[r + AMPS];
        row[c] = r;
        if (was != is) {
            double more = Double.longBitsToDouble(is) - Double.longBitsToDouble(was);
            int chip = cellChip[c];
            rested();
            rested(chip);
            restingAmps += more;
            chipAmps[chip] += more;
        }
    }

    /** Adds what flowed at rest since last time to the charge. */
    private void rested() {
        if (now > restingSince) {
            charge += restingAmps * ((now - restingSince) * 1e-12);
        }
        restingSince = now;
    }

    private void rested(int chip) {
        if (now > chipSince[chip]) {
            chipCharge[chip] += chipAmps[chip] * ((now - chipSince[chip]) * 1e-12);
        }
        chipSince[chip] = now;
    }

    /** Coulombs the supply gave since this was last asked. */
    double takeCharge() {
        rested();
        double q = charge;
        charge = 0;
        return q;
    }

    /** The same of one chip. */
    double takeCharge(int chip) {
        rested(chip);
        double q = chipCharge[chip];
        chipCharge[chip] = 0;
        return q;
    }

    // ---- the queue: a heap of nodes by when their next edge comes ------------------------------------

    private void push(int n, long t) {
        if (heapSize == heapNode.length) {
            heapNode = Arrays.copyOf(heapNode, 2 * heapSize);
            heapTime = Arrays.copyOf(heapTime, 2 * heapSize);
        }
        up(heapSize++, n, t);
    }

    private void up(int p, int n, long t) {
        while (p > 0) {
            int q = p - 1 >> 1;
            if (heapTime[q] <= t) {
                break;
            }
            heapTime[p] = heapTime[q];
            place[heapNode[p] = heapNode[q]] = p;
            p = q;
        }
        heapTime[p] = t;
        heapNode[p] = n;
        place[n] = p;
    }

    private void down(int p, int n, long t) {
        while (true) {
            int c = 2 * p + 1;
            if (c >= heapSize) {
                break;
            }
            if (c + 1 < heapSize && heapTime[c + 1] < heapTime[c]) {
                c++;
            }
            if (heapTime[c] >= t) {
                break;
            }
            heapTime[p] = heapTime[c];
            place[heapNode[p] = heapNode[c]] = p;
            p = c;
        }
        heapTime[p] = t;
        heapNode[p] = n;
        place[n] = p;
    }

    private void drop(int n) {
        int p = place[n];
        place[n] = -1;
        int last = --heapSize;
        if (p < last) {
            int l = heapNode[last];
            long t = heapTime[last];
            up(p, l, t);
            if (place[l] == p) {
                down(p, l, t);
            }
        }
    }

    // ---- what a cell does ------------------------------------------------------------------------------

    /** Puts together what comes of a cell's situation from what comes of its circuits'. */
    private Act compose(CellKind k, long state, long in, int moved, int slew) {
        composed++;
        int count = k.make.length;
        GateKind[] kinds = k.now.kinds;
        long[] ns = new long[count], is = new long[count];
        for (int g = 0; g < count; g++) {
            ns[g] = own(k.circuitNodes[g], state);
            is[g] = of(k.circuitInputs[g], state, in);
        }
        byte[] at = new byte[k.nodes], to = new byte[k.nodes], how = new byte[k.nodes];
        long[] when = new long[k.nodes];
        Arrays.fill(when, NEVER);
        for (int i = 0; i < k.nodes; i++) {
            at[i] = (byte) (state >> i & 1);
        }
        List<List<long[]>> out = new ArrayList<>();
        for (int i = 0; i < k.outputs.length; i++) {
            out.add(new ArrayList<>());
        }
        Act a = new Act();
        long time = 0;
        int[] who = k.inputCircuits[moved], as = k.inputAs[moved];
        for (int count2 = 0;; count2++) {
            for (int j = 0; j < who.length; j++) {
                int g = who[j];
                GateKind.Outcome o = kinds[g].outcome(ns[g], is[g], as[j], slew);
                is[g] ^= 1L << as[j];
                ns[g] = o.state;
                a.charge += o.charge;
                for (int q = 0; q < o.node.length; q++) {
                    int n = k.circuitNodes[g][o.node[q]];
                    byte l = (byte) (o.state >> o.node[q] & 1);
                    when[n] = NEVER;
                    if (at[n] != l) {
                        when[n] = time + o.delay[q];
                        to[n] = l;
                        how[n] = o.slew[q];
                    }
                }
            }
            int next = -1;
            for (int n = 0; n < k.nodes; n++) {
                if (when[n] != NEVER && (next < 0 || when[n] < when[next])) {
                    next = n;
                }
            }
            if (next < 0) {
                break;
            }
            if (count2 > ENDLESS) {
                throw new Endless();
            }
            time = when[next];
            when[next] = NEVER;
            at[next] = to[next];
            slew = how[next];
            if (k.outputOf[next] >= 0) {
                out.get(k.outputOf[next]).add(new long[] {time, at[next], slew});
            }
            who = k.nodeCircuits[next];
            as = k.nodeAs[next];
        }
        a.edges = out;
        for (int i = 0; i < k.nodes; i++) {
            a.state |= (long) at[i] << i;
        }
        return a;
    }

    /** The start of the book: a lone edge at once for each level and slew. */
    private void lone() {
        book = new long[1 << 12];
        for (bookSize = 0; bookSize < LONE; bookSize++) {
            book[bookSize] = LAST | (long) (bookSize >> 1) << SLEW | (long) (bookSize & 1) << LEVEL;
        }
    }

    /** The row of a situation: a new one if there is none yet. */
    private int rowOf(CellKind k, long state, long in) {
        long key = state << k.inputs | in;
        int r = (int) k.now.rows.get(key);
        if (r == 0) {
            r = waysSize - STATE;
            waysSize = r + k.inputs * COMMON;
            if (waysSize > ways.length) {
                ways = Arrays.copyOf(ways, Math.max(waysSize, 2 * ways.length));
            }
            ways[r + STATE] = state;
            ways[r + IN] = in;
            ways[r + AMPS] = Double.doubleToRawLongBits((float) restAmps(k, state, in));
            k.now.rows.put(key, r);
        }
        return r;
    }

    /** Works out and writes down what an edge on input {@code i} of cell {@code c} does in the situation it is in. */
    private long firstTime(int c, int i, int slew) {
        if (waysSize > MOST || bookSize > MOST) {
            startOver();
        }
        CellKind k = kind[c];
        long in = ways[row[c] + IN];
        Act a = compose(k, state(c), in, i, slew);
        int to = rowOf(k, a.state, in ^ 1L << i), at = bookSize, moving = 0;
        note(0);
        for (int o = 0; o < a.edges.size(); o++) {
            List<long[]> on = a.edges.get(o);
            long before = 0;
            for (long[] x : on) {
                note(Math.min(Integer.MAX_VALUE, x[0] - before) | x[1] << LEVEL | x[2] << SLEW | (long) o << OUTPUT);
                before = x[0];
            }
            if (!on.isEmpty()) {
                book[bookSize - 1] |= LAST;
                moving++;
            }
        }
        long way = Float.floatToRawIntBits((float) a.charge) & 0xFFFFFFFFL;
        boolean rests = ways[to + AMPS] != ways[row[c] + AMPS];
        if (moving == 0 && !rests) {
            bookSize = at;
            way |= (long) (to | 1 << 31) << 32;
        } else {
            book[at] = to | (rests ? RESTS : 0) | (long) moving << 33;
            way |= (long) at << 32;
        }
        int place = row[c] + i * COMMON;
        if ((slew & -COMMON) == FASTEST) {
            ways[place + slew - FASTEST] = way;
        } else {
            rare.put((long) place << 5 | slew, way);
        }
        return way;
    }

    private void note(long what) {
        if (bookSize == book.length) {
            book = Arrays.copyOf(book, 2 * bookSize);
        }
        book[bookSize++] = what;
    }

    /** It is full: all is forgotten but where things stand and what is on its way. */
    private void startOver() {
        long[] was = book;
        lone();
        for (int h = 0; h < heapSize; h++) {
            int n = heapNode[h], from = edge[n];
            if (from >= LONE) {
                edge[n] = bookSize;
                do {
                    note(was[from]);
                } while ((was[from++] & LAST) == 0);
            }
        }
        long[] old = ways;
        ways = new long[1 << 14];
        waysSize = 1;
        rare = new Ways();
        for (CellKind k : kinds.values()) {
            k.seen.clear();
            k.at(volts);
        }
        for (int c = 0; c < row.length; c++) {
            row[c] = rowOf(kind[c], old[row[c] + STATE], old[row[c] + IN]);
        }
    }

    /** A ring inside one cell: it has no rest to be remembered by. */
    static final class Endless extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Endless() {
            super("a ring within a cell");
        }
    }

    // ---- memories ------------------------------------------------------------------------------------------

    /** What memory {@code k} holds, {@link Store#bits}/8 bytes a word: the array itself. */
    byte[] memory(int k) {
        return stores[k].data;
    }

    void whenWritten(int k, java.util.function.IntConsumer told) {
        stores[k].changed = told;
    }

    /** Whether the row of word {@code w} of memory {@code k} is open or on its way: then its cells have it, not the array. */
    boolean open(int k, int w) {
        Store s = stores[k];
        for (int slot = 0; slot < 2; slot++) {
            if (s.word[slot] == w && (level[s.line[slot]] != 0 || place[s.line[slot]] >= 0)) {
                return true;
            }
        }
        return false;
    }

    private int word(Store s) {
        int w = 0;
        for (int i = 0; i < s.address.length; i++) {
            w |= level[s.address[i]] << i;
        }
        return w % s.words;
    }

    private void before(int n, int as, byte to, int slew) {
        Store s = storeOf[n];
        if ((as & ENABLE) != 0 && to != 0) {
            // the rows' gates have stood shut: whichever is addressed now, its gate stands as this one's does
            int slot = level[s.match[0]] != 0 ? 0 : 1;
            if (level[s.line[slot]] == 0 && place[s.line[slot]] < 0) {
                s.word[slot] = word(s);
            }
        }
        if ((as & LINE) != 0 && to != 0) {
            open(s, n == s.line[0] ? 0 : 1, slew);
        }
    }

    private void after(int n, int as, byte to, int slew) {
        Store s = storeOf[n];
        if ((as & LINE) != 0 && to == 0) {
            shut(s, n == s.line[0] ? 0 : 1, slew);
            if (s.waiting) {
                address(s, slew);
            }
        }
        if ((as & (ADDRESS | ENABLE)) != 0 && level[s.enable] != 0) {
            address(s, slew);
        }
    }

    /** The word asked for may be another: the row that no longer is it shuts, and the one that is opens. */
    private void address(Store s, int slew) {
        s.waiting = false;
        int w = word(s);
        int slot = level[s.match[0]] != 0 ? 0 : level[s.match[1]] != 0 ? 1 : -1;
        if (slot >= 0) {
            if (s.word[slot] == w) {
                return;
            }
            cross(s.match[slot], (byte) 0, slew);
        }
        int other = slot == 0 ? 1 : 0;
        for (int k = 0; k < 2; k++, other ^= 1) {
            if (level[s.line[other]] == 0 && place[s.line[other]] < 0 && level[s.match[other]] == 0) {
                s.word[other] = w;
                cross(s.match[other], (byte) 1, slew);
                return;
            }
        }
        s.waiting = true; // two rows are still on their way: this one's turn comes when one has shut
    }

    /** A row opens: its cells join the columns. */
    private void open(Store s, int slot, int slew) {
        int w = s.word[slot];
        int[] cell = s.cell[slot];
        if (s.mirror == null) {
            for (int b = 0; b < cell.length; b++) {
                byte to = (byte) (s.bit(w, b) ? 1 : 0);
                if (level[cell[b]] != to) {
                    cross(cell[b], to, slew);
                }
            }
            return;
        }
        for (int b = 0; b < cell.length; b++) {
            boolean one = s.bit(w, b);
            int a = cell[b], z = s.mirror[slot][b], c = cellOf[a];
            if (cellOf[z] == c) {
                stand(c, state(c) & ~(1L << bitOf[a] | 1L << bitOf[z]) | 1L << bitOf[one ? a : z]);
            } else {
                stand(c, state(c) & ~(1L << bitOf[a]) | (one ? 1L : 0) << bitOf[a]);
                stand(cellOf[z], state(cellOf[z]) & ~(1L << bitOf[z]) | (one ? 0L : 1) << bitOf[z]);
            }
            level[a] = (byte) (one ? 1 : 0);
            level[z] = (byte) (one ? 0 : 1);
        }
    }

    /** A row has shut: its cells keep what they have. */
    private void shut(Store s, int slot, int slew) {
        int[] cell = s.cell[slot];
        if (s.mirror == null) {
            for (int n : cell) {
                if (level[n] != 0) {
                    cross(n, (byte) 0, slew);
                }
            }
            return;
        }
        int w = s.word[slot], bytes = s.bits / 8;
        boolean changed = false;
        for (int i = 0; i < bytes; i++) {
            int v = 0;
            for (int b = 0; b < 8; b++) {
                int n = cell[8 * i + b];
                v |= (int) (state(cellOf[n]) >> bitOf[n] & 1) << b;
            }
            changed |= s.data[w * bytes + i] != (byte) v;
            s.data[w * bytes + i] = (byte) v;
        }
        if (changed && s.changed != null) {
            s.changed.accept(w);
        }
    }

    /** Cell {@code c} has the state {@code to}, set from here. */
    private void stand(int c, long to) {
        if (state(c) != to) {
            goTo(c, rowOf(kind[c], to, ways[row[c] + IN]));
        }
    }
}
