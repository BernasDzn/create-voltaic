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
package io.github.bernasdzn.voltaic.guide;

import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.bus.KeyboardBlock;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlock;
import io.github.bernasdzn.voltaic.content.bus.PortBlock;
import io.github.bernasdzn.voltaic.grid.BusBlock;
import io.github.bernasdzn.voltaic.grid.Buses;
import io.github.bernasdzn.voltaic.guide.Diagram.Drawing;
import io.github.bernasdzn.voltaic.guide.Diagram.Frame;
import io.github.bernasdzn.voltaic.guide.Diagram.Lead;
import io.github.bernasdzn.voltaic.guide.Diagram.Lines;
import io.github.bernasdzn.voltaic.guide.Diagram.Port;
import io.github.bernasdzn.voltaic.guide.Diagram.Rail;
import io.github.bernasdzn.voltaic.guide.Diagram.Sign;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardBus;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BusPort;
import io.github.bernasdzn.voltaic.solver.board.NetworkPort;
import io.github.bernasdzn.voltaic.content.bus.MagneticDrumBlock;
import io.github.bernasdzn.voltaic.content.bus.NetworkPortBlock;
import io.github.bernasdzn.voltaic.solver.board.Keyboard;
import io.github.bernasdzn.voltaic.solver.board.LedScreen;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Reads a circuit diagram the way somebody with a pencil would, along its lines and over its dots, and
 * holds what it finds against the machine it is of: every part of every board there once, and joined
 * to the very leads that the copper and the wires join it to.
 */
final class DiagramCheck {
    private final MachineFile machine;
    private final Diagram diagram;
    private final Consumer<String> bad;

    private DiagramCheck(MachineFile machine, Diagram diagram, Consumer<String> bad) {
        this.machine = machine;
        this.diagram = diagram;
        this.bad = s -> bad.accept("the circuit diagram of " + machine.name + ": " + s);
    }

    static void check(MachineFile machine, Consumer<String> bad) {
        new DiagramCheck(machine, Diagram.read(machine.name), bad).run();
    }

    /** What belongs together, found by joining two at a time. */
    private static final class Groups {
        private final Map<Object, Object> up = new HashMap<>();

        Object of(Object a) {
            Object at = a;
            for (Object next = up.putIfAbsent(at, at); next != null && next != at; next = up.get(at)) {
                at = next;
            }
            return at;
        }

        void join(Object a, Object b) {
            up.put(of(a), of(b));
        }

        /** The groups, each as those of its members that {@code keys} has. */
        Set<Set<Object>> among(Collection<?> keys) {
            Map<Object, Set<Object>> out = new HashMap<>();
            for (Object k : keys) {
                out.computeIfAbsent(of(k), q -> new HashSet<>()).add(k);
            }
            return new HashSet<>(out.values());
        }
    }

    private record PartLead(int part, String lead) {
        @Override
        public String toString() {
            return part + "." + lead;
        }
    }

    private record BoardPin(int pin) {
        @Override
        public String toString() {
            return "pin " + pin;
        }
    }

    private record Terminal(BlockPos block, int index) {
        @Override
        public String toString() {
            return block.toShortString() + "." + index;
        }
    }

    private record Point(int x, int y) {}

    private record Piece(int net, int i) {}

    private record Strand(int wire, int strand) {}

    // ---- following the lines ----------------------------------------------------------------

    private static boolean on(int x, int y, int[] p, int i) {
        return x >= Math.min(p[i], p[i + 2]) && x <= Math.max(p[i], p[i + 2])
            && y >= Math.min(p[i + 1], p[i + 3]) && y <= Math.max(p[i + 1], p[i + 3]);
    }

    /** Joins pieces of wire that end on each other, or cross under a dot; two that only cross stay apart. */
    private static void follow(Groups groups, List<Lines> nets) {
        for (int n = 0; n < nets.size(); n++) {
            int[] a = nets.get(n).pieces();
            int[] dots = nets.get(n).dots();
            for (int i = 0; i < a.length; i += 4) {
                Piece at = new Piece(n, i);
                for (int m = n; m < nets.size(); m++) {
                    int[] b = nets.get(m).pieces();
                    for (int j = 0; j < b.length; j += 4) {
                        if (on(a[i], a[i + 1], b, j) || on(a[i + 2], a[i + 3], b, j) || on(b[j], b[j + 1], a, i)
                            || on(b[j + 2], b[j + 3], a, i)) {
                            groups.join(at, new Piece(m, j));
                        }
                    }
                }
                for (int j = 0; j < dots.length; j += 2) {
                    if (on(dots[j], dots[j + 1], a, i)) {
                        groups.join(at, new Point(dots[j], dots[j + 1]));
                    }
                }
            }
        }
    }

    /** Joins {@code what} to the lines that pass here, and to what else ends here. */
    private static void touch(Groups groups, List<Lines> nets, int x, int y, Object what) {
        groups.join(what, new Point(x, y));
        for (int n = 0; n < nets.size(); n++) {
            int[] a = nets.get(n).pieces();
            for (int i = 0; i < a.length; i += 4) {
                if (on(x, y, a, i)) {
                    groups.join(what, new Piece(n, i));
                }
            }
        }
    }

    // ---- a board ------------------------------------------------------------------------------

    /** What a drawing joins: leads, pins, and the rails its signs stand for by {@code rail}'s names. */
    private static Groups read(Drawing d) {
        Groups groups = new Groups();
        List<Lines> nets = d.nets().stream().map(Diagram.Net::lines).toList();
        follow(groups, nets);
        for (Diagram.Part p : d.parts()) {
            for (int i = 0; i < p.leads().size(); i++) {
                Lead l = p.leads().get(i);
                touch(groups, nets, l.x(), l.y(), p.block() == null ? new PartLead(p.index(), l.name())
                    : new Terminal(p.block(), p.terminals()[i]));
            }
        }
        for (Port p : d.ports()) {
            touch(groups, nets, p.x(), p.y(), new BoardPin(p.pin()));
        }
        for (Sign s : d.signs()) {
            // on a board a bar is its supply and the other its ground; among the blocks a sign has a name
            touch(groups, nets, s.x(), s.y(), "rail " + d.nets().get(s.net()).rail() + s.above());
        }
        return groups;
    }

    /** Whether a diagram shows it: copper is only what joins the others. */
    private static boolean isPart(BoardDesign.Kind k) {
        return !k.isTrace() && !k.isHole() && k != BoardDesign.Kind.JUMPER && k.leads() > 0;
    }

    private void board(Frame f, BoardDesign design) {
        Board board = new Board(design);
        Groups there = new Groups();
        Map<PartLead, Integer> leads = new HashMap<>();
        for (int i = 0; i < design.parts().size(); i++) {
            BoardDesign.Part p = design.parts().get(i);
            if (!isPart(p.kind())) {
                continue;
            }
            int[][] at = p.terminals();
            String[] names = p.leadNames();
            Map<String, Integer> twice = new HashMap<>();
            for (int k = 0; k < at.length; k++) {
                String name = k < names.length && names[k] != null ? names[k] : String.valueOf(k + 1);
                if (name.equals("~") || p.kind() == BoardDesign.Kind.RELAY_DPDT && k > 1) {
                    name += twice.merge(name, 1, Integer::sum);
                }
                int net = board.netAt(0, at[k][0], at[k][1]);
                if (net >= 0) {
                    there.join(new PartLead(i, name), net);
                    leads.put(new PartLead(i, name), net);
                }
            }
        }
        for (int i = 0; i < design.pins().size(); i++) {
            there.join(new BoardPin(i), board.netAt(0, design.pins().get(i).x(), design.pins().get(i).y()));
        }
        Set<Object> keys = new HashSet<>();
        Set<Integer> drawn = new HashSet<>();
        for (Diagram.Part p : f.drawing().parts()) {
            drawn.add(p.index());
            if (p.index() < 0 || p.index() >= design.parts().size()
                || !design.parts().get(p.index()).kind().name().equals(p.kind())) {
                bad.accept(f.title() + ": the board has no " + p.kind() + " at " + p.index());
                return;
            }
            for (Lead l : p.leads()) {
                PartLead key = new PartLead(p.index(), l.name());
                if (!leads.containsKey(key)) {
                    bad.accept(f.title() + ": " + p.name() + " has no lead " + l.name());
                } else if (!keys.add(key)) {
                    bad.accept(f.title() + ": " + p.name() + "'s lead " + l.name() + " is there twice");
                }
            }
            double value = design.parts().get(p.index()).value();
            List<String> numbers = p.words().stream().flatMap(w -> Stream.of(w.text().split(" ")))
                .filter(w -> !w.equals(p.name()) && w.matches("\\d.*")).toList();
            if (design.parts().get(p.index()).kind().hasValue() && !numbers.isEmpty()
                && numbers.stream().noneMatch(w -> says(w, value))) {
                bad.accept(f.title() + ": " + p.name() + " is " + BoardDesign.formatValue(value) + ", not " + numbers);
            }
        }
        for (Port p : f.drawing().ports()) {
            keys.add(new BoardPin(p.pin()));
        }
        for (int i = 0; i < design.parts().size(); i++) {
            if (isPart(design.parts().get(i).kind()) && !drawn.contains(i)) {
                bad.accept(f.title() + ": " + design.parts().get(i).kind() + " (" + i + ") isn't on it");
            }
        }
        // leads that aren't drawn are those of gates that nobody uses: open, or tied away
        for (Map.Entry<PartLead, Integer> e : leads.entrySet()) {
            if (!keys.contains(e.getKey())) {
                boolean used = leads.entrySet().stream().anyMatch(o -> o.getKey().part != e.getKey().part
                    && o.getValue().equals(e.getValue()) && keys.contains(o.getKey())) && !supply(design, board, e.getValue());
                if (used) {
                    bad.accept(f.title() + ": lead " + e.getKey() + " isn't on it");
                }
            }
        }
        differ(f.title(), read(f.drawing()).among(keys), there.among(keys));
    }

    private static boolean says(String word, double value) {
        try {
            double v = BoardDesign.parseValue(word);
            return Math.abs(v - value) <= 0.02 * Math.abs(value);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static boolean supply(BoardDesign design, Board board, int net) {
        return design.pins().stream().anyMatch(p -> board.netAt(0, p.x(), p.y()) == net
            && (p.kind() == BoardDesign.PinKind.VCC || p.kind() == BoardDesign.PinKind.GND));
    }

    private void differ(String where, Set<Set<Object>> drawn, Set<Set<Object>> real) {
        Set<Set<Object>> wrong = new HashSet<>(drawn), missing = new HashSet<>(real);
        wrong.removeAll(real);
        missing.removeAll(drawn);
        if (!wrong.isEmpty() || !missing.isEmpty()) {
            bad.accept(where + ": it joins " + words(wrong) + " where the machine has " + words(missing));
        }
    }

    private static String words(Set<Set<Object>> groups) {
        return groups.stream().map(g -> g.stream().map(Object::toString).collect(Collectors.toCollection(TreeSet::new)).toString())
            .sorted().collect(Collectors.joining(" and "));
    }

    // ---- the machine --------------------------------------------------------------------------

    private void run() {
        Groups there = new Groups();
        Map<BlockPos, BoardDesign> boards = new HashMap<>();
        Set<BlockPos> wired = new HashSet<>();
        for (MachineFile.Placed p : machine.blocks) {
            if (p.data() == null) {
                continue;
            }
            for (Tag t : p.data().getList("VoltaicWires", Tag.TAG_COMPOUND)) {
                CompoundTag w = (CompoundTag) t;
                BlockPos far = p.pos().offset(w.getInt("DX"), w.getInt("DY"), w.getInt("DZ"));
                there.join(new Terminal(p.pos(), w.getInt("Term")), new Terminal(far, w.getInt("FarTerm")));
                if (!p.state().is(VoltaicBlocks.WIRE_CONNECTOR.get())) { // a joint inside the case, and nothing else
                    wired.add(p.pos());
                }
            }
            BoardDesign design = MachineFile.board(p);
            if (design != null && design.parts().stream().anyMatch(q -> isPart(q.kind()))) { // (a name plate is none)
                boards.put(p.pos(), design);
            }
        }
        plugIn(there, boards, wired);
        Groups drawn = new Groups();
        List<Lines> wires = diagram.wires.stream().map(Diagram.Wire::lines).toList();
        follow(drawn, wires);
        Set<Object> keys = new HashSet<>();
        Set<BlockPos> shown = new HashSet<>();
        for (int i = 0; i < diagram.frames.size(); i++) {
            Frame f = diagram.frames.get(i);
            Map<Integer, Object> outside = new HashMap<>();
            if (f.at() != null) {
                BoardDesign design = boards.get(f.at());
                if (design == null || !shown.add(f.at())) {
                    bad.accept(f.title() + ": there is no board at " + f.at().toShortString() + ", or it has a frame already");
                    continue;
                }
                board(f, design);
                for (int pin = 0; pin < design.pins().size(); pin++) {
                    if (f.drawing().port(pin) == null) {
                        bad.accept(f.title() + ": pin " + pin + " isn't on it");
                    }
                    outside.put(pin, new Terminal(f.at(), pin));
                    keys.add(new Terminal(f.at(), pin));
                }
            } else {
                blocks(f, drawn, keys, shown);
            }
            for (Rail r : diagram.rails) {
                if (r.end().frame() == i) {
                    drawn.join("rail " + r.name() + r.above(), outside.getOrDefault(r.end().pin(), List.of(i, r.end().pin())));
                }
            }
            for (int w = 0; w < wires.size(); w++) {
                for (Diagram.End e : diagram.wires.get(w).ends()) {
                    if (e.frame() == i) {
                        end(drawn, wires, w, e, outside.getOrDefault(e.pin(), List.of(i, e.pin())));
                    }
                }
            }
        }
        wired.addAll(boards.keySet());
        wired.removeAll(shown);
        if (!wired.isEmpty()) {
            bad.accept("no frame shows " + wired.stream().map(BlockPos::toShortString).sorted().toList());
        }
        differ("between the boards", drawn.among(keys), there.among(keys));
    }

    private static final String SCREW = "line_";

    /** The wires of a screen, a keyboard or a port by the numbers that a diagram has for them; empty for any other block. */
    private static List<String> fitting(BlockState state) {
        List<String> own = state.getBlock() instanceof LedScreenBlock ? LedScreen.WIRES : state.getBlock() instanceof KeyboardBlock ? Keyboard.WIRES
            : state.getBlock() instanceof NetworkPortBlock ? NetworkPort.WIRES
            : state.getBlock() instanceof PortBlock<?> || state.getBlock() instanceof MagneticDrumBlock ? BusPort.WIRES : List.of();
        // the screws of its cable come first
        Stream<String> before = state.getBlock() instanceof NetworkPortBlock ? Stream.of(SCREW + "a", SCREW + "b", "VCC", "GND") : Stream.of("VCC", "GND");
        return own.isEmpty() ? own : Stream.concat(before, own.stream()).toList();
    }

    /** Joins what is on one bus by the names of its wires, as {@link Buses} does in the world. */
    private void plugIn(Groups there, Map<BlockPos, BoardDesign> boards, Set<BlockPos> wired) {
        Map<BlockPos, BlockState> at = new HashMap<>();
        machine.blocks.stream().filter(p -> p.state().getBlock() instanceof BusBlock).forEach(p -> at.put(p.pos(), p.state()));
        Set<BlockPos> drawn = diagram.frames.stream().flatMap(f -> f.drawing().parts().stream()).map(Diagram.Part::block)
            .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos seed : at.keySet()) {
            if (!((BusBlock) at.get(seed).getBlock()).carriesBus() || seen.contains(seed)) {
                continue;
            }
            Set<BlockPos> on = together(at, seed, (a, side, b) -> ((BusBlock) a.getBlock()).carriesBus() && BusBlock.joined(a, side, b));
            seen.addAll(on);
            double volts = BoardBus.volts(on.stream().filter(boards::containsKey).map(boards::get).toList());
            for (BlockPos p : on) {
                if (boards.containsKey(p)) {
                    BoardDesign d = boards.get(p);
                    for (int i = 0; i < d.pins().size(); i++) {
                        there.join(new Terminal(p, i), List.of(seed, BoardBus.wireOf(d, d.pins().get(i))));
                    }
                }
                List<String> wires = fitting(at.get(p));
                if (wires.isEmpty()) {
                    continue;
                }
                // a screen is of many blocks, and the diagram has one of them
                Set<BlockPos> whole = together(at, p, (a, side, b) -> a.is(b.getBlock()));
                BlockPos home = whole.stream().filter(drawn::contains).findFirst().orElseGet(() -> Collections.min(whole));
                wired.add(home);
                for (int i = 0; i < wires.size(); i++) {
                    if (wires.get(i).startsWith(SCREW)) {
                        continue;
                    }
                    String wire = wires.get(i).equals("VCC") ? BoardBus.supplyWire(volts) : wires.get(i);
                    there.join(new Terminal(home, i), List.of(seed, wire));
                }
            }
        }
    }

    private interface Joined {
        boolean test(BlockState a, Direction side, BlockState b);
    }

    private static Set<BlockPos> together(Map<BlockPos, BlockState> at, BlockPos seed, Joined joined) {
        Set<BlockPos> all = new LinkedHashSet<>(List.of(seed));
        Deque<BlockPos> next = new ArrayDeque<>(all);
        while (!next.isEmpty()) {
            BlockPos p = next.poll();
            for (Direction side : Direction.values()) {
                BlockState beside = at.get(p.relative(side));
                if (beside != null && joined.test(at.get(p), side, beside) && all.add(p.relative(side))) {
                    next.add(p.relative(side));
                }
            }
        }
        return all;
    }

    /** Follows a wire away from a pin: onto its line, or to the one of a bus's strands that its number says. */
    private void end(Groups drawn, List<Lines> wires, int w, Diagram.End e, Object pin) {
        int[] edge = diagram.edge(e);
        Diagram.Wire wire = diagram.wires.get(w);
        if (edge == null) {
            bad.accept("a wire goes to pin " + e.pin() + " of frame " + e.frame() + ", which has none");
        } else if (wire.isBus()) {
            int[] tap = diagram.tap(e);
            Object there = new Point(tap[0], tap[1]);
            touch(drawn, wires, tap[0], tap[1], there);
            if (wire.lines().pieces().length == 0 || drawn.of(there) != drawn.of(new Piece(w, 0))) {
                bad.accept("pin " + e.pin() + " of " + diagram.frames.get(e.frame()).title() + " misses its bus");
            }
            drawn.join(pin, new Strand(w, e.strand()));
        } else {
            touch(drawn, wires, edge[0], edge[1], pin);
        }
    }

    /** The frame of what isn't a board: its blocks' terminals, and which of the frame's ports they come out at. */
    private void blocks(Frame f, Groups drawn, Set<Object> keys, Set<BlockPos> shown) {
        int frame = diagram.frames.indexOf(f);
        Groups inside = read(f.drawing());
        List<Object> all = new ArrayList<>();
        for (Diagram.Part p : f.drawing().parts()) {
            MachineFile.Placed block = machine.blocks.stream().filter(b -> b.pos().equals(p.block())).findFirst().orElse(null);
            if (block == null || !BuiltInRegistries.BLOCK.getKey(block.state().getBlock()).toString().equals(p.kind())
                || !shown.add(p.block())) {
                bad.accept(f.title() + ": there is no " + p.kind() + " at " + p.block() + ", or it is there twice");
                continue;
            }
            List<String> wires = fitting(block.state());
            for (int i = 0; i < p.terminals().length; i++) {
                int t = p.terminals()[i];
                all.add(new Terminal(p.block(), t));
                if (!wires.isEmpty() && !wires.get(t).equals(p.leads().get(i).name())) {
                    bad.accept(f.title() + ": wire " + t + " of " + p.name() + " is " + wires.get(t) + ", not " + p.leads().get(i).name());
                }
            }
        }
        keys.addAll(all);
        f.drawing().ports().forEach(p -> all.add(new BoardPin(p.pin())));
        f.drawing().signs().forEach(s -> all.add("rail " + f.drawing().nets().get(s.net()).rail() + s.above()));
        for (Set<Object> group : inside.among(all)) {
            Object first = null;
            for (Object o : group) {
                Object at = o instanceof BoardPin p ? List.of(frame, p.pin) : o;
                if (first != null) {
                    drawn.join(first, at);
                }
                first = at;
            }
        }
    }
}
