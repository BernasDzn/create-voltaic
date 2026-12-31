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
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.element.Bjt;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A chip of a player's own: the sheet it was drawn on ({@link BoardDesign#forChip}), the package it goes into, and the one big
 * netlist that is on it once every chip put down as a block is opened up. A part of a {@link Kind#isCustom} kind has the sheet,
 * packed, as its text; {@link CustomChip} makes a circuit of it.
 */
public final class ChipDesign {
    /** Longest text of a chip, characters. */
    public static final int MAX_PACKED = 8_000;
    /** Most transistors a die has room for. */
    public static final int MOST_TRANSISTORS = 4_000;
    /** How deep chips can be blocks of chips. */
    private static final int DEEPEST = 8;
    private static final int LONGEST_SHEET = 120_000;

    private static final Kind[] PACKAGES = {Kind.CUSTOM_8, Kind.CUSTOM_14, Kind.CUSTOM_20, Kind.CUSTOM_28};

    private final BoardDesign design;
    private final Kind kind;
    /** By lead: the pad (its place among the sheet's pins) that is bonded to it, or -1. */
    private final int[] padOfLead;
    private final String[] leadNames;
    private int transistors, others, area;
    private boolean broken;

    // the netlist, or null for a chip that can't be
    private Leaf[] leaves;
    private int nets;
    /** By net of the sheet, and by pad: the net of the whole netlist it is. */
    private int[] netOfSheet, netOfPad;
    private int supply = -1, ground = -1;

    /**
     * Something on the die that isn't made of anything else on a sheet.
     *
     * @param index   its place among the sheet's parts, or -1 if it is inside a block
     * @param net     by lead: the net it is on
     * @param supply  the net that feeds it if it is a gate, or -1
     */
    record Leaf(BoardDesign.Part part, int index, int[] net, int supply, int ground) {
        boolean isLogic() {
            return part.kind().isCell() || LogicDies.builds(part.kind());
        }
    }

    // ---- as text --------------------------------------------------------------------------

    /** A sheet as the text of a chip. */
    public static String pack(BoardDesign sheet) {
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
        d.setInput(sheet.encode().getBytes(StandardCharsets.UTF_8));
        d.finish();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] some = new byte[1024];
        while (!d.finished()) {
            out.write(some, 0, d.deflate(some));
        }
        d.end();
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }

    private static BoardDesign unpack(String text) {
        Inflater in = new Inflater(true);
        try {
            in.setInput(java.util.Base64.getUrlDecoder().decode(text.strip()));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] some = new byte[4096];
            while (!in.finished()) {
                int got = in.inflate(some);
                if (got == 0 || out.size() + got > LONGEST_SHEET) {
                    return null;
                }
                out.write(some, 0, got);
            }
            BoardDesign d = BoardDesign.decode(out.toString(StandardCharsets.UTF_8));
            return d != null && d.isDie() ? d : null;
        } catch (IllegalArgumentException | DataFormatException e) {
            return null;
        } finally {
            in.end();
        }
    }

    private static final ChipDesign UNREADABLE = new ChipDesign(BoardDesign.forChip(), DEEPEST);
    private static final Map<String, ChipDesign> READ = java.util.Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ChipDesign> eldest) {
            return size() > 256;
        }
    });

    /** The chip that {@code text} is of, or null if it is of none. */
    public static ChipDesign of(String text) {
        return of(text, 0);
    }

    private static ChipDesign of(String text, int depth) {
        if (text == null || text.isBlank() || text.length() > MAX_PACKED || depth >= DEEPEST) {
            return null;
        }
        ChipDesign known = READ.get(text);
        if (known == null) {
            BoardDesign d = unpack(text);
            known = d == null ? UNREADABLE : new ChipDesign(d, depth);
            READ.put(text, known);
        }
        return known == UNREADABLE ? null : known;
    }

    /** The chip that is being drawn on {@code sheet}, as it is now. */
    public static ChipDesign sheet(BoardDesign sheet) {
        return new ChipDesign(sheet, 0);
    }

    // ---- what it is ------------------------------------------------------------------------

    private ChipDesign(BoardDesign d, int depth) {
        design = d.copy();
        int pads = d.pins().size();
        kind = Arrays.stream(PACKAGES).filter(k -> k.leads() >= pads).findFirst().orElse(PACKAGES[PACKAGES.length - 1]);
        padOfLead = bond(d.pins(), kind.leads());
        leadNames = names(d.pins(), padOfLead);
        long fets = 0, rest = 0;
        double room = 0;
        for (BoardDesign.Part p : d.parts()) {
            Kind k = p.kind();
            if (k.isCustom()) {
                ChipDesign block = of(p.text(), depth + 1);
                if (block == null || !block.isSound() || block.kind != k) {
                    broken = true;
                } else {
                    fets += block.transistors;
                    rest += block.others;
                    room += block.area;
                }
            } else if (!k.isTrace() && k != Kind.VIA && k != Kind.LABEL) {
                int t = transistorsOf(p);
                fets += t;
                rest += t == 0 ? 1 : 0;
                room += t + switch (k) {
                    case RESISTOR -> 10;
                    case CAPACITOR -> p.value() / 50e-12;
                    default -> 0;
                };
            }
        }
        transistors = (int) Math.min(fets, Integer.MAX_VALUE / 2);
        others = (int) Math.min(rest, Integer.MAX_VALUE / 2);
        area = (int) Math.min(Math.round(room), Integer.MAX_VALUE / 2);
        if (!isTooBig()) {
            layOut();
        }
    }

    /** The sheet it was drawn on: a copy. */
    public BoardDesign design() {
        return design.copy();
    }

    /** The smallest package that has a lead for each pad. */
    public Kind kind() {
        return kind;
    }

    /** What the player called it, or empty. */
    public String name() {
        return design.name();
    }

    /** By lead: the name of the pad on it, or null if there is none. */
    public String[] leadNames() {
        return leadNames.clone();
    }

    /** By lead: the pad on it, as its place among the sheet's pins, or -1 if there is none. */
    public int[] padOfLead() {
        return padOfLead.clone();
    }

    public int transistors() {
        return transistors;
    }

    /** What its circuit takes of the die, in the room a transistor takes. */
    public int area() {
        return area;
    }

    /** How many of them go on one wafer. */
    public int diesPerWafer() {
        return (int) Math.max(1, Math.min(16, Math.round(3000.0 / (area + 150))));
    }

    /** Whether there is more on it than a die has room for. */
    public boolean isTooBig() {
        return transistors > MOST_TRANSISTORS || others > MOST_TRANSISTORS || area > 4 * MOST_TRANSISTORS;
    }

    /** Whether it can be made: it has a ground, a supply if gates are on it, room for all that is, and no block that can't be made. */
    public boolean isSound() {
        return !broken && !isTooBig() && leaves != null && ground >= 0
            && (supply >= 0 || !design.has(Kind::isCell));
    }

    /**
     * Which pad is bonded to which lead: the pads of the sheet's lower half to the lower row, which lead 1 begins, the others to the
     * upper, from left to right as they lie, so that no bond wire crosses another. A row with too many gives the one nearest the
     * middle to the other row.
     */
    private static int[] bond(List<BoardDesign.Pin> pins, int leads) {
        List<Integer> low = new ArrayList<>(), high = new ArrayList<>();
        for (int i = 0; i < Math.min(pins.size(), leads); i++) {
            (pins.get(i).y() >= BoardDesign.DIE / 2 ? low : high).add(i);
        }
        for (List<Integer> full : List.of(low, high)) {
            while (full.size() > leads / 2) {
                Integer near = full.stream().min(java.util.Comparator.comparingInt(i -> Math.abs(2 * pins.get(i).y() - BoardDesign.DIE + 1))).orElseThrow();
                full.remove(near);
                (full == low ? high : low).add(near);
            }
        }
        java.util.Comparator<Integer> across = java.util.Comparator.<Integer>comparingInt(i -> pins.get(i).x()).thenComparingInt(i -> pins.get(i).y());
        low.sort(across);
        high.sort(across);
        int[] of = new int[leads];
        Arrays.fill(of, -1);
        for (int i = 0; i < low.size(); i++) {
            of[i] = low.get(i);
        }
        for (int i = 0; i < high.size(); i++) {
            of[leads - 1 - i] = high.get(i);
        }
        return of;
    }

    private static String[] names(List<BoardDesign.Pin> pins, int[] padOfLead) {
        String[] names = new String[padOfLead.length];
        boolean fed = false;
        for (int i = 0; i < names.length; i++) {
            if (padOfLead[i] < 0) {
                continue;
            }
            BoardDesign.Pin pin = pins.get(padOfLead[i]);
            boolean first = pin.kind() == BoardDesign.PinKind.VCC && !fed
                && pins.stream().filter(p -> p.kind() == BoardDesign.PinKind.VCC).findFirst().orElseThrow().equals(pin);
            fed |= first;
            names[i] = pin.kind() == BoardDesign.PinKind.GND ? "GND" : first ? "VCC"
                : pin.name().isBlank() ? pin.label().replace(" ", "") : pin.name();
        }
        return names;
    }

    // ---- the netlist -------------------------------------------------------------------------

    private int[] joined = new int[64];

    private int find(int i) {
        while (joined[i] != i) {
            joined[i] = joined[joined[i]];
            i = joined[i];
        }
        return i;
    }

    private void layOut() {
        List<Leaf> all = new ArrayList<>();
        int[] base = open(design, all, true);
        int[] number = new int[nets];
        Arrays.fill(number, -1);
        int count = 0;
        for (int i = 0; i < nets; i++) {
            int r = find(i);
            if (number[r] < 0) {
                number[r] = count++;
            }
            number[i] = number[r];
        }
        java.util.function.IntUnaryOperator to = i -> i < 0 ? -1 : number[i];
        leaves = all.stream().map(l -> new Leaf(l.part, l.index, Arrays.stream(l.net).map(to).toArray(),
            to.applyAsInt(l.supply), to.applyAsInt(l.ground))).toArray(Leaf[]::new);
        netOfSheet = Arrays.stream(netOfSheet).map(to).toArray();
        netOfPad = Arrays.stream(base).map(to).toArray();
        supply = to.applyAsInt(supply);
        ground = to.applyAsInt(ground);
        nets = count;
        joined = null;
    }

    /** Adds what is on {@code d} to the netlist; returns the net of each of its pads. */
    private int[] open(BoardDesign d, List<Leaf> into, boolean top) {
        Nets on = new Nets(d);
        int base = nets, w = d.size();
        nets += on.count;
        if (nets > joined.length) {
            joined = Arrays.copyOf(joined, Math.max(nets, 2 * joined.length));
        }
        for (int i = base; i < nets; i++) {
            joined[i] = i;
        }
        int[] pads = new int[d.pins().size()];
        int fed = -1, gnd = -1;
        for (int i = 0; i < pads.length; i++) {
            BoardDesign.Pin pin = d.pins().get(i);
            pads[i] = base + on.ofPoint[pin.y() * w + pin.x()];
            if (pin.kind() == BoardDesign.PinKind.VCC && fed < 0) {
                fed = pads[i];
            } else if (pin.kind() == BoardDesign.PinKind.GND && gnd < 0) {
                gnd = pads[i];
            }
        }
        if (top) {
            netOfSheet = new int[on.count];
            Arrays.setAll(netOfSheet, i -> base + i);
            supply = fed;
            ground = gnd;
        }
        for (int i = 0; i < d.parts().size(); i++) {
            BoardDesign.Part p = d.parts().get(i);
            if (p.kind().isTrace() || p.kind() == Kind.VIA || p.kind() == Kind.LABEL) {
                continue;
            }
            int[][] t = p.terminals();
            int[] net = new int[t.length];
            for (int k = 0; k < t.length; k++) {
                net[k] = base + on.ofPoint[t[k][1] * w + t[k][0]];
            }
            if (!p.kind().isCustom()) {
                int vcc = fed, low = gnd;
                if (!p.kind().isCell() && LogicDies.builds(p.kind())) {
                    List<String> names = List.of(p.kind().leadNames());
                    vcc = net[names.indexOf("VCC")];
                    low = net[names.indexOf("GND")];
                }
                into.add(new Leaf(p, top ? i : -1, net, vcc, low));
                continue;
            }
            ChipDesign block = of(p.text());
            if (block == null || !block.isSound() || block.kind != p.kind()) {
                continue;
            }
            int[] inner = open(block.design, into, false);
            for (int k = 0; k < net.length; k++) {
                if (block.padOfLead[k] >= 0) {
                    joined[find(inner[block.padOfLead[k]])] = find(net[k]);
                }
            }
        }
        return pads;
    }

    Leaf[] leaves() {
        return leaves;
    }

    /** How many nets there are, blocks opened up. */
    int nets() {
        return nets;
    }

    int netOfPad(int pad) {
        return netOfPad[pad];
    }

    /** The net of the netlist that net {@code n} of the sheet is. */
    int netOfSheet(int n) {
        return netOfSheet[n];
    }

    /** The net of the first VCC pad, or -1. */
    int supplyNet() {
        return supply;
    }

    int groundNet() {
        return ground;
    }

    // ---- what its parts are made of --------------------------------------------------------------

    /**
     * @param channels the leads that a transistor's channel ends on: what it drives, or lets through. On the others are only gates
     */
    record Made(int transistors, BitSet channels) {}

    private static final Map<String, Made> MADE = new ConcurrentHashMap<>();

    static Made made(BoardDesign.Part p) {
        Kind k = p.kind();
        return MADE.computeIfAbsent(k == Kind.PROM ? k.name() + Arrays.toString(BoardDesign.promWords(p.text())) : k.name(), key -> {
            if (MADE.size() > 2000) {
                MADE.clear();
            }
            Die.Builder die = new Die.Builder();
            LogicIc ic = new LogicIc(die);
            int[] n = new int[p.terminals().length];
            String[] names = k.leadNames();
            for (int i = 0; i < n.length; i++) {
                n[i] = k.isCell() ? die.node(LogicIc.NODE_CAPACITANCE, false) : switch (names[i]) {
                    case "VCC" -> Die.SUPPLY;
                    case "GND" -> Die.GROUND;
                    default -> die.node(LogicIc.NODE_CAPACITANCE, false);
                };
            }
            etch(ic, p, n);
            BitSet channels = new BitSet();
            for (int i = 0; i < n.length; i++) {
                channels.set(i, n[i] > Die.SUPPLY && ic.channels.get(n[i]));
            }
            return new Made(die.build().transistors(), channels);
        });
    }

    /** Lays a gate, or a chip of gates, between the nodes {@code n} of its leads. */
    static void etch(LogicIc ic, BoardDesign.Part p, int[] n) {
        if (p.kind().isCell()) {
            Cells.place(ic, p.kind(), n);
        } else {
            LogicDies.place(ic, p.kind(), n, p.text());
        }
    }

    private static final Map<Kind, Integer> ANALOG = new ConcurrentHashMap<>();

    /** How many transistors a part takes. */
    private static int transistorsOf(BoardDesign.Part p) {
        Kind k = p.kind();
        if (k.isCell() || LogicDies.builds(k)) {
            return made(p).transistors;
        }
        return switch (k) {
            case RESISTOR, CAPACITOR, DIODE, SCHOTTKY -> 0;
            case NMOS, PMOS, NPN, PNP, JFET -> 1;
            default -> {
                Integer known = ANALOG.get(k);
                if (known == null) {
                    // an amplifier and its like: counted on a board with nothing else on it
                    BoardDesign d = new BoardDesign();
                    d.addPart(new BoardDesign.Part(k, 2, 2, 0, k.defaultValue));
                    d.addPin(new BoardDesign.Pin(BoardDesign.PinKind.GND, 1, 15, 15));
                    known = 0;
                    for (Element e : new Board(d).circuit().elements()) {
                        known += e instanceof Mosfet || e instanceof Bjt ? 1 : 0;
                    }
                    ANALOG.put(k, known);
                }
                yield known;
            }
        };
    }

    // ---- what is solved from edge to edge ----------------------------------------------------------

    /** With this many transistors that never meet anything but each other, they are taken out of the board's circuit. */
    static final int MANY = 300;
    /** Most gates that can drive one wire there. */
    private static final int MOST_ON_A_WIRE = 12;

    /**
     * The part of a big chip that nothing outside ever touches but by way of gates. It is a {@link Die} that every such chip shares.
     *
     * @param inside    by leaf: whether it is in there
     * @param node      by net: its node on the die, or -1
     * @param portNet   by port: its net
     * @param isInput   by port: whether the net is set outside
     */
    record Core(Die die, boolean[] inside, int[] node, int[] portNet, boolean[] isInput) {}

    private Core core;
    private boolean coreSought;

    /** The core of the chip, or null if so little is in it that the board's circuit takes it all. */
    synchronized Core core() {
        if (!coreSought) {
            coreSought = true;
            core = findCore();
        }
        return core;
    }

    private boolean rail(int net) {
        return net == supply || net == ground;
    }

    private Core findCore() {
        if (supply < 0 || transistors < MANY) {
            return null;
        }
        boolean[] met = new boolean[nets];
        for (int n : netOfPad) {
            met[n] = true;
        }
        int[] with = new int[leaves.length], driver = new int[nets];
        Arrays.fill(driver, -1);
        joined = with;
        for (int i = 0; i < leaves.length; i++) {
            with[i] = i;
        }
        boolean[] fits = new boolean[leaves.length];
        for (int i = 0; i < leaves.length; i++) {
            Leaf l = leaves[i];
            fits[i] = l.isLogic() && l.supply == supply && l.ground == ground;
            if (!l.isLogic()) {
                for (int n : l.net) {
                    met[n] = true;
                }
                continue;
            }
            BitSet channels = made(l.part).channels;
            for (int k = channels.nextSetBit(0); k >= 0; k = channels.nextSetBit(k + 1)) {
                int n = l.net[k];
                if (rail(n)) {
                    continue;
                }
                if (driver[n] < 0) {
                    driver[n] = i;
                } else {
                    with[find(i)] = find(driver[n]);
                }
            }
        }
        int[] size = new int[leaves.length];
        boolean[] out = new boolean[leaves.length];
        for (int i = 0; i < leaves.length; i++) {
            if (leaves[i].isLogic()) {
                out[find(i)] |= !fits[i] || ++size[find(i)] > MOST_ON_A_WIRE;
            }
        }
        for (int n = 0; n < nets; n++) {
            if (driver[n] >= 0 && met[n]) {
                out[find(driver[n])] = true;
            }
        }
        boolean[] inside = new boolean[leaves.length], made = new boolean[nets], read = new boolean[nets], wanted = new boolean[nets];
        int count = 0;
        for (int i = 0; i < leaves.length; i++) {
            Leaf l = leaves[i];
            inside[i] = l.isLogic() && !out[find(i)];
            count += inside[i] ? made(l.part).transistors : 0;
            for (int n : l.net) {
                (inside[i] ? read : wanted)[n] = true;
            }
        }
        joined = null;
        if (count < MANY) {
            return null;
        }
        for (int n = 0; n < nets; n++) {
            made[n] = driver[n] >= 0 && !rail(n) && inside[driver[n]];
        }
        Die.Builder die = new Die.Builder();
        LogicIc ic = new LogicIc(die);
        int[] node = new int[nets];
        Arrays.fill(node, -1);
        BitSet round = inLoops(inside);
        List<Integer> ports = new ArrayList<>();
        List<Boolean> inputs = new ArrayList<>();
        for (int n = 0; n < nets; n++) {
            if (!read[n]) {
                continue;
            }
            if (rail(n)) {
                node[n] = n == supply ? Die.SUPPLY : Die.GROUND;
            } else if (made[n]) {
                node[n] = die.node(round.get(n) ? CustomChip.netFarads(n) : LogicIc.NODE_CAPACITANCE, false);
                if (round.get(n)) {
                    die.apart(node[n]);
                }
                if (wanted[n]) {
                    die.out(node[n]);
                    ports.add(n);
                    inputs.add(false);
                }
            } else if (met[n] || driver[n] >= 0) {
                node[n] = die.node(LogicIc.NODE_CAPACITANCE, false);
                die.in(node[n]);
                ports.add(n);
                inputs.add(true);
            } else {
                node[n] = Die.GROUND; // on nothing at all
            }
        }
        for (int i = 0; i < leaves.length; i++) {
            if (inside[i]) {
                etch(ic, leaves[i].part, Arrays.stream(leaves[i].net).map(n -> node[n]).toArray());
            }
        }
        boolean[] in = new boolean[ports.size()];
        for (int k = 0; k < in.length; k++) {
            in[k] = inputs.get(k);
        }
        return new Core(die.build(), inside, node, ports.stream().mapToInt(n -> n).toArray(), in);
    }

    /** The nets of gates that go round to themselves: a latch of two gates, or a ring that never rests. */
    private BitSet inLoops(boolean[] inside) {
        List<List<Integer>> on = new ArrayList<>(), back = new ArrayList<>();
        for (int n = 0; n < nets; n++) {
            on.add(new ArrayList<>());
            back.add(new ArrayList<>());
        }
        for (int i = 0; i < leaves.length; i++) {
            if (!inside[i]) {
                continue;
            }
            Leaf l = leaves[i];
            BitSet channels = made(l.part).channels;
            for (int a = 0; a < l.net.length; a++) {
                if (rail(l.net[a]) || l.part.kind() == Kind.CELL_FLIP_FLOP && a == 0) {
                    continue; // (what is at D goes no further until the clock comes)
                }
                for (int b = channels.nextSetBit(0); b >= 0; b = channels.nextSetBit(b + 1)) {
                    if (a != b && !rail(l.net[b])) {
                        on.get(l.net[a]).add(l.net[b]);
                        back.get(l.net[b]).add(l.net[a]);
                    }
                }
            }
        }
        // (Kosaraju's way: the order in which a search is done with them, then a search the other way round from the last one down)
        int[] order = new int[nets], next = new int[nets];
        int done = 0;
        boolean[] seen = new boolean[nets];
        ArrayDeque<Integer> stack = new ArrayDeque<>();
        for (int s = 0; s < nets; s++) {
            if (seen[s]) {
                continue;
            }
            seen[s] = true;
            stack.push(s);
            while (!stack.isEmpty()) {
                int n = stack.peek();
                if (next[n] < on.get(n).size()) {
                    int m = on.get(n).get(next[n]++);
                    if (!seen[m]) {
                        seen[m] = true;
                        stack.push(m);
                    }
                } else {
                    order[done++] = stack.pop();
                }
            }
        }
        BitSet loops = new BitSet();
        Arrays.fill(seen, false);
        for (int k = nets - 1; k >= 0; k--) {
            if (seen[order[k]]) {
                continue;
            }
            List<Integer> together = new ArrayList<>();
            seen[order[k]] = true;
            stack.push(order[k]);
            while (!stack.isEmpty()) {
                int n = stack.pop();
                together.add(n);
                for (int m : back.get(n)) {
                    if (!seen[m]) {
                        seen[m] = true;
                        stack.push(m);
                    }
                }
            }
            if (together.size() > 1 || on.get(order[k]).contains(order[k])) {
                together.forEach(loops::set);
            }
        }
        return loops;
    }

    /** Whether the core can run on a circuit whose big chips are fed from {@code vcc}, against {@code gnd}. */
    static boolean canRun(Board b, int vcc, int gnd) {
        return gnd == Circuit.GROUND && b.feedsDies(vcc) && b.circuit().takesDies(vcc);
    }
}
