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
package io.github.bernasdzn.voltaic.client.board;

import io.github.bernasdzn.voltaic.solver.AdvanceResult;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign;
import io.github.bernasdzn.voltaic.solver.board.Copper;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * The drawing on a drafting table: the design, the layer being drawn on, what can be undone, and
 * the circuit, which runs live as it is drawn on the same solver a placed board uses.
 */
final class Drawing {
    private static final int UNDO_STEPS = 200;

    private BoardDesign design;
    /** Tells the player why something can't be done. */
    private final Consumer<Component> refused;

    @Nullable
    private Board preview;
    private boolean broken;
    /** A trace melted open; any change starts the circuit again. */
    private boolean melted;
    /** Input pins switched high, by point (x << 16 | y); the rest are low. */
    private final Set<Long> high = new HashSet<>();
    /** Push buttons held down: part index to the time they let go. */
    private final Map<Integer, Double> pressed = new HashMap<>();
    private double time;
    private double speed = 1;

    /** The copper layer being drawn on: 0 is the top, {@code layers - 1} the bottom. */
    private int layer;
    /** Points with a hole through the board (leads, pins, vias, ties). */
    private boolean[] holes = {};

    /** Earlier drawings (in the design's text form), the latest first, and those undone. */
    private final Deque<String> undo = new ArrayDeque<>();
    private final Deque<String> redo = new ArrayDeque<>();
    /** The drawing as of the last look: what the next change is undone to. */
    private String seen;
    /** The field being typed in: all that is typed into it at one go is one step. */
    @Nullable
    private Object typedIn;

    Drawing(BoardDesign design, Consumer<Component> refused) {
        this.design = design;
        this.refused = refused;
        seen = design.encode();
        rebuild();
    }

    BoardDesign design() {
        return design;
    }

    int layer() {
        return layer;
    }

    void layer(int l) {
        layer = l;
    }

    /** The circuit, if it runs. */
    @Nullable
    Board live() {
        return preview != null && preview.runnable() ? preview : null;
    }

    /** The circuit's nets, even while something keeps it from running. */
    @Nullable
    Board nets() {
        return preview;
    }

    boolean broken() {
        return broken;
    }

    boolean melted() {
        return melted;
    }

    /** How fast the circuit runs against real time, 1 when it keeps up. */
    double speed() {
        return speed;
    }

    double time() {
        return time;
    }

    /** The design changed: start the circuit again. */
    void rebuild() {
        melted = false;
        layer = Math.max(0, Math.min(design.layers() - 1, layer));
        holes = Board.holes(design);
        pressed.clear();
        try {
            preview = new Board(design);
            broken = false;
        } catch (RuntimeException e) {
            preview = null;
            broken = true;
        }
    }

    int holeCount() {
        int n = 0;
        for (boolean h : holes) {
            n += h ? 1 : 0;
        }
        return n;
    }

    // ---- the circuit -----------------------------------------------------------------

    void tick() {
        time += 0.05;
        Board b = live();
        if (b == null || melted) {
            return;
        }
        double vcc = design.supplyVoltage();
        b.setSupplyVoltage(vcc);
        pressed.entrySet().removeIf(e -> {
            if (time < e.getValue()) {
                return false;
            }
            b.setControl(e.getKey(), 0);
            return true;
        });
        for (int i = 0; i < design.pins().size(); i++) {
            Pin pin = design.pins().get(i);
            if (pin.kind() == PinKind.IN) {
                b.setInput(i, isHigh(pin) ? vcc : 0);
            } else if (pin.kind() == PinKind.OUT) {
                b.setPinDrive(i, 0, Board.OPEN);
            }
        }
        try {
            AdvanceResult r = b.circuit().advance(0.05, System.nanoTime() + 10_000_000L);
            speed += (r.covered() / 0.05 - speed) * 0.3;
            b.takeIndicators(); // what LEDs, needles and relays show, for PartSymbols
            // the copper warms with the current it carried; a trace that melts stops the circuit
            Copper copper = b.copper();
            if (copper != null && r.covered() > 0 && copper.update(r.covered()).length > 0) {
                melted = true;
                refused.accept(Component.translatable("voltaic.drafting.melted"));
            }
        } catch (RuntimeException e) {
            broken = true;
            preview = null;
        }
    }

    boolean isHigh(Pin pin) {
        return high.contains((long) pin.x() << 16 | pin.y());
    }

    void flip(Pin pin) {
        long key = (long) pin.x() << 16 | pin.y();
        if (!high.remove(key)) {
            high.add(key);
        }
    }

    /** Works a switch, button or key as a hand would on the placed board. Knobs are turned with {@link Board#setControl}. */
    void work(Part p) {
        Board b = live();
        int index = design.parts().indexOf(p);
        if (b == null || index < 0) {
            return;
        }
        switch (p.kind()) {
            case SWITCH, SLIDE_SWITCH -> b.setControl(index, b.control(index) >= 0.5 ? 0 : 1);
            case BUTTON, KEY -> {
                b.setControl(index, 1);
                pressed.put(index, time + (p.kind() == Kind.KEY ? 0.25 : 0.5));
            }
            default -> {}
        }
    }

    /**
     * A click on a part that isn't worked by hand: a redstone relay stands in for the placed board's
     * redstone signal, a failed part is swapped for a new one. Returns whether it did anything.
     */
    boolean poke(Part p) {
        Board b = live();
        int index = design.parts().indexOf(p);
        if (b == null || index < 0) {
            return false;
        }
        if (melted || b.partFailed(index)) {
            rebuild(); // try again from cold
            return true;
        }
        if (p.kind() == Kind.REDSTONE_RELAY) {
            b.setRedstone(!b.redstone());
            return true;
        }
        return false;
    }

    // ---- changing it -----------------------------------------------------------------

    /** An empty design with this one's name, supply, layers and planes. */
    private BoardDesign blankLike() {
        BoardDesign d = design.isDie() ? BoardDesign.forChip() : new BoardDesign();
        d.setName(design.name());
        d.setSupplyVoltage(design.supplyVoltage());
        if (!d.isDie()) {
            d.setLayers(design.layers());
        }
        for (int l = 0; l < design.layers(); l++) {
            if (design.isPlane(l)) {
                d.setPlane(l, true);
            }
        }
        return d;
    }

    void clear() {
        design = blankLike();
        rebuild();
    }

    /** Puts another drawing on the table. */
    void show(BoardDesign d) {
        design = d;
        rebuild();
    }

    /** Puts a layout on the table with every input low. */
    void load(BoardDesign d) {
        high.clear();
        show(d);
    }

    /** Changes a part in its place in the list, so that hand controls keep their state. */
    void replace(Part old, Part next) {
        List<Part> parts = new ArrayList<>(design.parts());
        int i = parts.indexOf(old);
        BoardDesign d = blankLike();
        for (int j = 0; j < parts.size(); j++) {
            d.addPart(j == i ? next : parts.get(j));
        }
        for (Pin p : design.pins()) {
            d.addPin(p);
        }
        design = d;
        rebuild();
    }

    void add(Part p) {
        design.addPart(p);
        rebuild();
    }

    /** Puts the chip {@code to} (its text) in place of every {@code from}. Returns whether they all fit. */
    boolean renew(String from, String to) {
        Kind kind = ChipDesign.of(to).kind();
        List<Part> parts = new ArrayList<>(design.parts());
        parts.replaceAll(p -> p.kind().isCustom() && p.text().equals(from) ? new Part(kind, p.x(), p.y(), p.dir(), p.value(), p.layer(), to) : p);
        if (!parts.stream().allMatch(design::holds)) {
            return false;
        }
        BoardDesign d = blankLike();
        parts.forEach(d::addPart);
        design.pins().forEach(d::addPin);
        design = d;
        rebuild();
        return true;
    }

    void remove(Part p) {
        design.removePart(p);
        rebuild();
    }

    /** Lays a two-lead part of one step in place of whatever part was on that edge. */
    void addOnEdge(Part laid) {
        int[] far = laid.terminals()[1];
        Part old = onEdge(laid.x(), laid.y(), far[0], far[1], 0);
        if (old != null) {
            design.removePart(old);
        }
        design.addPart(laid);
        rebuild();
    }

    /**
     * A two-terminal part already lying on the edge between two points, either way round: a trace
     * on {@code onLayer}, or (for layer 0, where parts sit) any other part.
     */
    @Nullable
    private Part onEdge(int ax, int ay, int bx, int by, int onLayer) {
        for (Part p : design.parts()) {
            if (DraftingTableScreen.placedByClick(p.kind()) || (p.kind() == Kind.WIRE ? p.layer() != onLayer : onLayer != 0)) {
                continue;
            }
            int[][] t = p.terminals();
            if (t.length != 2 || p.kind() == Kind.JUMPER) {
                continue;
            }
            if (t[0][0] == ax && t[0][1] == ay && t[1][0] == bx && t[1][1] == by
                || t[0][0] == bx && t[0][1] == by && t[1][0] == ax && t[1][1] == ay) {
                return p;
            }
        }
        return null;
    }

    static int dirOf(int dx, int dy) {
        for (int d = 0; d < 4; d++) {
            if (Integer.signum(dx) == BoardDesign.DX[d] && Integer.signum(dy) == BoardDesign.DY[d]) {
                return d;
            }
        }
        return -1;
    }

    /** Lays trace on the active layer along a straight run of points, keeping what's already there. */
    void trace(int x0, int y0, int x1, int y1) {
        int dir = dirOf(x1 - x0, y1 - y0);
        if (dir < 0 || design.isPlane(layer)) {
            return;
        }
        int steps = Math.abs(x1 - x0) + Math.abs(y1 - y0);
        boolean laid = false;
        for (int s = 0; s < steps; s++) {
            int ax = x0 + BoardDesign.DX[dir] * s, ay = y0 + BoardDesign.DY[dir] * s;
            Part old = onEdge(ax, ay, ax + BoardDesign.DX[dir], ay + BoardDesign.DY[dir], layer);
            if (old != null && old.kind() == Kind.WIRE) {
                continue;
            }
            if (old != null) {
                design.removePart(old);
            }
            design.addPart(new Part(Kind.WIRE, ax, ay, dir, Kind.WIRE.defaultValue, layer));
            laid = true;
        }
        if (laid) {
            rebuild();
        }
    }

    /** Lays the trace as far as (x1, y1), drops a via there and goes on to the next layer. Returns whether there is one. */
    boolean traceDown(int x0, int y0, int x1, int y1) {
        int next = nextSignalLayer();
        if (next == layer) {
            return false;
        }
        trace(x0, y0, x1, y1);
        if (!holes[y1 * design.size() + x1]) {
            design.addPart(new Part(Kind.VIA, x1, y1, 0, 0));
        }
        layer = next;
        rebuild();
        return true;
    }

    /** Puts a via (or a plane tie) at a point, or takes away the one already there. */
    void hole(Kind kind, int x, int y) {
        int tieTo = kind == Kind.TIE ? tieLayer() : 0;
        if (tieTo < 0) {
            refused.accept(Component.translatable("voltaic.drafting.tie_which_plane"));
            return;
        }
        Part there = null;
        Part via = null;
        for (Part p : design.parts()) {
            if (p.x() == x && p.y() == y && p.kind() == kind && (kind == Kind.VIA || p.layer() == tieTo)) {
                there = p;
            } else if (p.x() == x && p.y() == y && p.kind() == Kind.VIA) {
                via = p;
            }
        }
        if (there != null) {
            design.removePart(there);
        } else {
            if (via != null) {
                design.removePart(via); // a tie is a via that also joins the plane
            }
            design.addPart(new Part(kind, x, y, 0, 0, kind == Kind.TIE ? tieTo : 0));
        }
        rebuild();
    }

    /** Lays a pin, or takes away one of the same kind already there. */
    void pin(PinKind kind, int x, int y) {
        Pin there = design.pinAt(x, y);
        if (there != null && there.kind() == kind) {
            design.removePin(there);
        } else if (design.addPin(new Pin(kind, 0, x, y)) == null) {
            refused.accept(Component.translatable("voltaic.drafting.too_many_pins", design.maxPins()));
        }
        rebuild();
    }

    void remove(Pin pin) {
        design.removePin(pin);
        rebuild();
    }

    // ---- copper layers ---------------------------------------------------------------

    /** The next layer traces can go on after the active one, round the stack (planes skipped). */
    int nextSignalLayer() {
        for (int k = 1; k <= design.layers(); k++) {
            int l = (layer + k) % design.layers();
            if (!design.isPlane(l)) {
                return l;
            }
        }
        return layer;
    }

    /**
     * Makes the board {@code n} layers thick. The top and bottom stay the top and bottom, inner
     * layers come or go; refused while copper is drawn on a layer it would drop, or vias sit on a
     * board going single-sided.
     */
    boolean layers(int n) {
        int from = design.layers();
        if (n == from) {
            return false;
        }
        int[] map = new int[from];
        for (int l = 0; l < from; l++) {
            map[l] = l == 0 ? 0 : l == from - 1 ? (n > 1 ? n - 1 : -1) : l < n - 1 ? l : -1;
        }
        for (Part p : design.parts()) {
            if (p.kind().isLayered() && map[p.layer()] < 0 || n == 1 && p.kind().isHole()) {
                refused.accept(Component.translatable("voltaic.drafting.layers_refused"));
                return false;
            }
        }
        BoardDesign d = new BoardDesign();
        d.setName(design.name());
        d.setSupplyVoltage(design.supplyVoltage());
        d.setLayers(n);
        for (Part p : design.parts()) {
            d.addPart(p.kind().isLayered() ? new Part(p.kind(), p.x(), p.y(), p.dir(), p.value(), map[p.layer()], p.text()) : p);
        }
        for (Pin pin : design.pins()) {
            d.addPin(pin);
        }
        layer = map[layer] < 0 ? 0 : map[layer];
        design = d;
        rebuild();
        return true;
    }

    /** Pours the active inner layer as a copper plane, or makes it a signal layer again. */
    void togglePlane() {
        if (!design.canBePlane(layer)) {
            return;
        }
        boolean plane = design.isPlane(layer);
        if (design.setPlane(layer, !plane)) {
            rebuild();
        } else {
            refused.accept(Component.translatable(plane ? "voltaic.drafting.plane_has_ties" : "voltaic.drafting.plane_has_traces"));
        }
    }

    /** The plane a tie goes to: the active layer if it's a plane, else the board's only plane, else -1. */
    private int tieLayer() {
        if (design.isPlane(layer)) {
            return layer;
        }
        int found = -1;
        for (int l = 0; l < design.layers(); l++) {
            if (design.isPlane(l)) {
                if (found >= 0) {
                    return -1;
                }
                found = l;
            }
        }
        return found;
    }

    // ---- undo ------------------------------------------------------------------------

    /** Notes any change since the last look as a step that can be undone; {@code field} is what is being typed in. */
    void remember(@Nullable Object field) {
        String now = design.encode();
        if (!now.equals(seen)) {
            if (field == null || !field.equals(typedIn)) {
                undo.push(seen);
                if (undo.size() > UNDO_STEPS) {
                    undo.removeLast();
                }
            }
            typedIn = field;
            redo.clear();
            seen = now;
        } else if (typedIn != null && !typedIn.equals(field)) {
            typedIn = null;
        }
    }

    boolean canUndo() {
        return !undo.isEmpty();
    }

    boolean canRedo() {
        return !redo.isEmpty();
    }

    void undo() {
        step(undo, redo);
    }

    void redo() {
        step(redo, undo);
    }

    private void step(Deque<String> from, Deque<String> to) {
        remember(null);
        if (from.isEmpty()) {
            return;
        }
        to.push(seen);
        seen = from.pop();
        show(BoardDesign.decode(seen));
    }
}
