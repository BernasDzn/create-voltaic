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

import io.github.bernasdzn.voltaic.client.board.look.BoardScene;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.Copper;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a board as the drafting table and the guide show it: on squared paper, copper that
 * glows brighter the higher its voltage (blue below ground), a pad wherever a part is soldered,
 * symbols for the parts, and beads running through them with the current.
 */
public final class BoardPainter {
    static final int PAPER = 0xFF1C2833;
    private static final int SQUARES = 0xFF21303D;
    private static final int FOURTHS = 0xFF283A4A;
    /** A chip's sheet: the violet of a wafer in its oxide. */
    private static final int WAFER = 0xFF262033, WAFER_SQUARES = 0xFF2C253B, WAFER_FOURTHS = 0xFF372E4A;
    /** What stands on the paper keeps the light off it, below and to the right. */
    private static final int SHADOW = 0xFF111A22;
    private static final int HOLE = 0xFF10161C;
    private static final int HALO = 0xFF56636B;
    // copper at ground, half way up to the supply, at the supply, and the supply's voltage below ground
    private static final int COPPER = 0xFF96603F;
    private static final int COPPER_MID = 0xFFD68A3E;
    private static final int COPPER_HIGH = 0xFFFFD257;
    private static final int COPPER_BELOW = 0xFF6E8CF0;
    private static final int UNSOLVED = 0xFFC98450;
    private static final int CHALK = 0xFFE8DCC0;
    private static final int BEAD = 0xFFB4ECFF;
    private static final int BAD = 0xFFE06050;
    /** Halves of a pixel, see {@link Nib}. */
    private static final int TRACE = 6, PAD = 10, DRILL = 4;
    /** The ways a trace leaves a point. */
    private static final int EAST = 1, SOUTH = 2, WEST = 4, NORTH = 8;

    private final GuiGraphics g;
    private final Font font = Minecraft.getInstance().font;
    private final BoardDesign design;
    /** The nets of the design, or null while it has none; and the same board if it runs. */
    @Nullable
    private final Board board;
    @Nullable
    private final Board live;
    /** Points along each side, and the paper it is drawn on. */
    private final int wide;
    private final int paper;
    private final int x0;
    private final int y0;
    private final int cell;
    private final int layer;
    private final double time;
    private final Predicate<Pin> high;
    /** Drawn very small: lines alone. */
    private boolean plain;

    /**
     * @param x0   left of the grid on the screen, {@code y0} its top, {@code cell} pixels a square
     * @param time seconds, for the crawling dots
     * @param high whether an input pin is driven high
     */
    public BoardPainter(GuiGraphics g, BoardDesign design, @Nullable Board board, int x0, int y0, int cell, int layer,
                        double time, Predicate<Pin> high) {
        this.g = g;
        this.design = design;
        this.board = board;
        live = board != null && board.runnable() ? board : null;
        wide = design.size();
        paper = paper(design);
        this.x0 = x0;
        this.y0 = y0;
        this.cell = cell;
        this.layer = layer;
        this.time = time;
        this.high = high;
    }

    /** What a design is drawn on. */
    static int paper(@Nullable BoardDesign design) {
        return design != null && design.isDie() ? WAFER : PAPER;
    }

    private int sx(int i) {
        return x0 + cell / 2 + i * cell;
    }

    private int sy(int j) {
        return y0 + cell / 2 + j * cell;
    }

    /** For a picture of a few pixels: the copper and the parts, without pads and shadows. */
    public BoardPainter plain() {
        plain = true;
        return this;
    }

    /** Squared paper under the points from (x, y) to (x2, y2): its lines meet where the board has its points. */
    public void paper(int x, int y, int x2, int y2) {
        int left = sx(x) - cell / 2, top = sy(y) - cell / 2, right = sx(x2) - cell / 2 + cell, bottom = sy(y2) - cell / 2 + cell;
        g.fill(left, top, right, bottom, paper);
        g.pose().pushPose();
        g.pose().scale(0.25f, 0.25f, 1);
        for (int bold = 0; bold < 2; bold++) {
            int colour = design.isDie() ? bold == 1 ? WAFER_FOURTHS : WAFER_SQUARES : bold == 1 ? FOURTHS : SQUARES;
            for (int i = x; i <= x2; i++) {
                if (i % 4 == 0 == (bold == 1)) {
                    g.fill(4 * sx(i) + 1, 4 * top, 4 * sx(i) + 3, 4 * bottom, colour);
                }
            }
            for (int j = y; j <= y2; j++) {
                if (j % 4 == 0 == (bold == 1)) {
                    g.fill(4 * left, 4 * sy(j) + 1, 4 * right, 4 * sy(j) + 3, colour);
                }
            }
        }
        g.pose().popPose();
    }

    /** Every part's symbol, on the pads its leads are soldered to. */
    public void parts() {
        for (Part p : design.parts()) {
            PartSymbols.drawCase(g, p, x0, y0, cell);
        }
        for (Part p : design.parts()) {
            pads(p);
        }
        for (int i = 0; i < design.parts().size(); i++) {
            if (design.parts().get(i).kind() != Kind.WIRE) {
                symbol(design.parts().get(i), i);
            }
        }
    }

    /** One part by itself, a trace as well. */
    public void part(Part p, int index) {
        if (p.kind() == Kind.WIRE) {
            int[][] t = p.terminals();
            trace(t[0][0], t[0][1], t[1][0], t[1][1], design.layers() > 1 ? layerColor(p.layer()) : pointColor(p.layer(), t[0][0], t[0][1]));
            return;
        }
        PartSymbols.drawCase(g, p, x0, y0, cell);
        pads(p);
        symbol(p, index);
    }

    /** A run of copper that isn't on the board yet, round at both ends. */
    void trace(int ax, int ay, int bx, int by, int colour) {
        for (int off = 1; off >= 0; off--) {
            int c = off == 1 ? SHADOW : colour;
            Nib.strip(g, sx(ax), sy(ay), sx(bx), sy(by), TRACE, off, c);
            Nib.disc(g, sx(ax), sy(ay), TRACE, off, c);
            Nib.disc(g, sx(bx), sy(by), TRACE, off, c);
        }
    }

    private void pads(Part p) {
        if (plain || p.kind() == Kind.WIRE || p.kind() == Kind.LABEL) {
            return;
        }
        for (int[] t : p.terminals()) {
            int x = sx(t[0]), y = sy(t[1]), net = displayNet(t[0], t[1]);
            Nib.disc(g, x, y, PAD, 1, SHADOW);
            Nib.disc(g, x, y, PAD, net < 0 ? UNSOLVED : netColor(net));
            Nib.disc(g, x, y, DRILL, HOLE);
        }
    }

    // ---- copper --------------------------------------------------------------------------------

    /** The ways copper leaves each point of a layer, a set of {@link #EAST} and the others. */
    private int[] arms(int l) {
        int[] arms = new int[wide * wide];
        for (Part p : design.parts()) {
            if (p.kind() != Kind.WIRE || p.layer() != l) {
                continue;
            }
            int[][] t = p.terminals();
            int dx = Integer.signum(t[1][0] - t[0][0]), dy = Integer.signum(t[1][1] - t[0][1]);
            int out = dx > 0 ? EAST : dx < 0 ? WEST : dy > 0 ? SOUTH : NORTH, back = dx > 0 ? WEST : dx < 0 ? EAST : dy > 0 ? NORTH : SOUTH;
            for (int x = t[0][0], y = t[0][1]; x != t[1][0] || y != t[1][1]; x += dx, y += dy) {
                arms[y * wide + x] |= out;
                arms[(y + dy) * wide + x + dx] |= back;
            }
        }
        return arms;
    }

    /** What colours the copper at a point. */
    private interface Ink {
        /** @return the colour, or 0 to leave it out */
        int at(int x, int y);
    }

    /** All the traces of a layer in one go: runs from point to point, round at their ends and in their bends. */
    private void copper(int[] arms, int w, int off, Ink ink) {
        for (int y = 0; y < wide; y++) {
            for (int x = 0; x < wide; x++) {
                int a = arms[y * wide + x], colour = a == 0 ? 0 : ink.at(x, y);
                if (colour == 0) {
                    continue;
                }
                int cx = sx(x), cy = sy(y);
                // the run that begins here, as far as it goes
                if ((a & EAST) != 0 && (a & WEST) == 0) {
                    int to = x + 1;
                    while ((arms[y * wide + to] & EAST) != 0) {
                        to++;
                    }
                    Nib.strip(g, cx, cy, sx(to), cy, w, off, colour);
                }
                if ((a & SOUTH) != 0 && (a & NORTH) == 0) {
                    int to = y + 1;
                    while ((arms[to * wide + x] & SOUTH) != 0) {
                        to++;
                    }
                    Nib.strip(g, cx, cy, cx, sy(to), w, off, colour);
                }
                if (a == (EAST | WEST) || a == (NORTH | SOUTH)) {
                    continue;
                }
                if (Integer.bitCount(a) < 3) {
                    Nib.disc(g, cx, cy, w, off, colour);
                }
                for (int h = -1; h <= 1; h += 2) {
                    for (int v = -1; v <= 1; v += 2) {
                        if (w >= 4 && !plain && (a & (h > 0 ? EAST : WEST)) != 0 && (a & (v > 0 ? SOUTH : NORTH)) != 0) {
                            Nib.fillet(g, cx, cy, h, v, w, off, colour);
                        }
                    }
                }
            }
        }
    }

    /**
     * The copper of every layer, the one being drawn on top and the others dimmed beneath it
     * (left out if {@code solo}), or that layer's plane if it is one: solid copper with a clearance
     * ring round each hole that isn't tied to it.
     *
     * @param lit the net to show up among the others, or -1
     */
    public void copper(boolean solo, int lit) {
        int layers = design.layers();
        int[][] arms = new int[layers][];
        for (int l = 0; l < layers; l++) {
            arms[l] = design.isPlane(l) ? null : arms(l);
        }
        if (lit >= 0 && board != null) {
            for (int l = 0; l < layers; l++) {
                int at = l;
                if (arms[l] != null && (l == layer || !solo)) {
                    copper(arms[l], TRACE + 6, 0, (x, y) -> board.netAt(at, x, y) == lit ? HALO : 0);
                }
            }
            for (Part p : design.parts()) {
                if (p.kind() != Kind.WIRE && p.kind() != Kind.LABEL) {
                    for (int[] t : p.terminals()) {
                        if (displayNet(t[0], t[1]) == lit) {
                            Nib.disc(g, sx(t[0]), sy(t[1]), PAD + 6, HALO);
                        }
                    }
                }
            }
        }
        for (int l = layers - 1; l >= 0; l--) {
            if (l != layer && !solo && arms[l] != null) {
                int colour = mix(layerColor(l), paper, 0.5);
                copper(arms[l], TRACE, 0, (x, y) -> colour);
            }
        }
        if (arms[layer] == null) {
            plane();
            return;
        }
        if (!plain) {
            copper(arms[layer], TRACE, 1, (x, y) -> SHADOW);
        }
        Ink net = (x, y) -> pointColor(layer, x, y);
        if (layers > 1) {
            // the layer's colour, with the net's voltage down the middle
            copper(arms[layer], TRACE, 0, (x, y) -> layerColor(layer));
            if (!plain) {
                copper(arms[layer], 2, 0, net);
            }
        } else {
            copper(arms[layer], plain ? 4 : TRACE, 0, net);
        }
        for (int i = 0; i < design.parts().size(); i++) {
            Part p = design.parts().get(i);
            if (p.kind() == Kind.WIRE && p.layer() == layer) {
                int[][] t = p.terminals();
                copperHeat(i, sx(t[0][0]), sy(t[0][1]), sx(t[1][0]), sy(t[1][1]));
            }
        }
    }

    private void plane() {
        g.fill(x0, y0, x0 + wide * cell, y0 + wide * cell, faded(layerColor(layer), 0x48));
        boolean[] holes = Board.holes(design);
        boolean[] tied = new boolean[holes.length];
        for (Part p : design.parts()) {
            if (p.kind() == Kind.TIE && p.layer() == layer) {
                tied[p.y() * wide + p.x()] = true;
            }
        }
        for (int k = 0; k < holes.length; k++) {
            if (holes[k] && !tied[k]) {
                Nib.disc(g, sx(k % wide), sy(k / wide), PAD + 6, paper);
            }
        }
    }

    public void pins() {
        design.pins().forEach(this::pin);
    }

    private static final int[] LAYER_COLOURS = {0xFFD04838, 0xFFD8B838, 0xFF48B858, 0xFF4880E0};

    /** A layer's colour: the top red, the bottom blue, the inner layers yellow and green. */
    static int layerColor(BoardDesign design, int l) {
        return l == 0 ? LAYER_COLOURS[0] : l == design.layers() - 1 ? LAYER_COLOURS[3] : LAYER_COLOURS[l];
    }

    private int layerColor(int l) {
        return layerColor(design, l);
    }

    static int faded(int color, int alpha) {
        return color & 0xFFFFFF | alpha << 24;
    }

    /** The net shown at a point: the active layer's, else the first signal layer's with copper there. */
    static int displayNet(BoardDesign design, @Nullable Board board, int layer, int x, int y) {
        if (board == null) {
            return -1;
        }
        if (!design.isPlane(layer)) {
            int net = board.netAt(layer, x, y);
            if (net >= 0) {
                return net;
            }
        }
        for (int l = 0; l < design.layers(); l++) {
            int net = design.isPlane(l) ? -1 : board.netAt(l, x, y);
            if (net >= 0) {
                return net;
            }
        }
        return -1;
    }

    private int displayNet(int x, int y) {
        return displayNet(design, board, layer, x, y);
    }

    private int netColor(int net) {
        if (live == null) {
            return UNSOLVED;
        }
        double f = board.netVoltage(net) / Math.max(1, design.supplyVoltage());
        f = Math.max(-1, Math.min(1, f));
        return f < 0 ? mix(COPPER, COPPER_BELOW, -f) : f < 0.5 ? mix(COPPER, COPPER_MID, 2 * f) : mix(COPPER_MID, COPPER_HIGH, 2 * f - 1);
    }

    private static int mix(int a, int b, double t) {
        return io.github.bernasdzn.voltaic.client.gui.Ink.mix(a, b, t);
    }

    private int pointColor(int x, int y) {
        return pointColor(0, x, y);
    }

    private int pointColor(int l, int x, int y) {
        int net = board == null ? -1 : board.netAt(l, x, y);
        return net < 0 ? UNSOLVED : netColor(net);
    }

    /** Copper glows from dull orange when warm towards yellow-white near melting. */
    private static int heatColor(double t) {
        double f = Math.max(0, Math.min(1, (t - 60) / (Copper.MELTING - 60)));
        return 0xC0000000 | 0xFF << 16 | lerp(0x60, 0xF0, Math.sqrt(f)) << 8 | lerp(0x10, 0xC0, f * f);
    }

    /** A trace's heat in the live board: a glow once it's warm, a charred gap once it melted. */
    private void copperHeat(int index, int ax, int ay, int bx, int by) {
        Copper c = live != null ? live.copper() : null;
        if (c == null) {
            return;
        }
        if (c.partBurnt(index)) {
            int cx = (ax + bx) / 2, cy = (ay + by) / 2;
            Nib.disc(g, cx, cy, 12, 0xFF201810);
            Nib.line(g, cx - 2, cy - 2, cx + 2, cy + 2, 2, BAD);
            Nib.line(g, cx - 2, cy + 2, cx + 2, cy - 2, 2, BAD);
            return;
        }
        double t = c.partTemperature(index);
        if (t > 60) {
            Nib.strip(g, ax, ay, bx, by, 4, heatColor(t));
        }
    }

    private static int lerp(int a, int b, double f) {
        return (int) Math.round(a + (b - a) * f);
    }

    /** Kinds drawn here; the rest are drawn by {@link PartSymbols}. */
    private static final Set<Kind> DRAWN_HERE = EnumSet.of(Kind.JUMPER, Kind.RESISTOR,
        Kind.CAPACITOR, Kind.INDUCTOR, Kind.DIODE, Kind.NMOS, Kind.PMOS, Kind.VIA, Kind.SWITCH, Kind.BUTTON, Kind.POT);

    private void symbol(Part p, int index) {
        if (PartSymbols.draw(g, p, index, live, x0, y0, cell, this::leadColor, time)) {
            return;
        }
        int[][] t = p.terminals();
        if (p.kind().isTransistor()) {
            transistor(p, t, index);
            return;
        }
        if (p.kind() == Kind.VIA || p.kind() == Kind.TIE) {
            hole(p);
            return;
        }
        if (p.kind() == Kind.POT) {
            pot(p, t, index);
            return;
        }
        if (!DRAWN_HERE.contains(p.kind())) {
            PartSymbols.drawGeneric(g, p, x0, y0, cell);
            return;
        }
        int ax = sx(t[0][0]), ay = sy(t[0][1]), bx = sx(t[1][0]), by = sy(t[1][1]);
        int ca = pointColor(t[0][0], t[0][1]), cb = pointColor(t[1][0], t[1][1]);
        int ux = Integer.signum(bx - ax), uy = Integer.signum(by - ay);
        int cx = (ax + bx) / 2, cy = (ay + by) / 2;
        // across the part
        int vx = Math.abs(uy), vy = Math.abs(ux);
        switch (p.kind()) {
            case JUMPER -> {
                // a wire link standing off the board: drawn beside the points it hops over
                int ox = uy != 0 ? 3 : 0, oy = ux != 0 ? -3 : 0;
                Nib.line(g, ax, ay, ax + ox + 2 * ux, ay + oy + 2 * uy, 2, CHALK);
                Nib.line(g, bx, by, bx + ox - 2 * ux, by + oy - 2 * uy, 2, CHALK);
                Nib.line(g, ax + ox + 2 * ux, ay + oy + 2 * uy, bx + ox - 2 * ux, by + oy - 2 * uy, 2, CHALK);
            }
            case RESISTOR -> {
                lead(ax, ay, cx - 4 * ux, cy - 4 * uy, ca);
                lead(cx + 4 * ux, cy + 4 * uy, bx, by, cb);
                resistor(cx, cy, ux, uy, 4, BoardScene.ringColours(p.value()));
            }
            case CAPACITOR -> {
                lead(ax, ay, cx - 2 * ux, cy - 2 * uy, ca);
                lead(cx + 2 * ux, cy + 2 * uy, bx, by, cb);
                for (int e = -1; e <= 1; e += 2) {
                    double px = cx + 1.5 * e * ux, py = cy + 1.5 * e * uy;
                    Nib.line(g, px - 4 * vx, py - 4 * vy, px + 4 * vx, py + 4 * vy, 3, CHALK);
                }
            }
            case INDUCTOR -> {
                lead(ax, ay, cx - 5 * ux, cy - 5 * uy, ca);
                lead(cx + 5 * ux, cy + 5 * uy, bx, by, cb);
                for (int k = -1; k <= 1; k++) {
                    Nib.circle(g, cx + 3 * k * ux, cy + 3 * k * uy, 2, 3, 0xFFF0A050);
                }
            }
            case DIODE -> {
                lead(ax, ay, cx - 3 * ux, cy - 3 * uy, ca);
                lead(cx + 3 * ux, cy + 3 * uy, bx, by, cb);
                Nib.head(g, cx + 2 * ux, cy + 2 * uy, cx - 3 * ux, cy - 3 * uy, 5.5, CHALK);
                Nib.line(g, cx + 2.5 * ux - 3.5 * vx, cy + 2.5 * uy - 3.5 * vy, cx + 2.5 * ux + 3.5 * vx, cy + 2.5 * uy + 3.5 * vy, 3, CHALK);
            }
            case SWITCH, BUTTON -> {
                boolean closed = live != null && live.control(index) >= 0.5;
                lead(ax, ay, cx - 4 * ux, cy - 4 * uy, ca);
                lead(cx + 4 * ux, cy + 4 * uy, bx, by, cb);
                int ox = -vx, oy = -vy; // the side it opens to
                if (p.kind() == Kind.SWITCH) {
                    // the blade from the first contact, flat when closed, tipped up when open
                    int lift = closed ? 0 : 4;
                    Nib.line(g, cx - 4 * ux, cy - 4 * uy, cx + (closed ? 4 : 3) * ux + lift * ox, cy + (closed ? 4 : 3) * uy + lift * oy, 3, CHALK);
                } else {
                    // a push button: a bar above the gap on a plunger, pressed onto the contacts when held
                    int off = closed ? 2 : 4;
                    Nib.line(g, cx - 4 * ux + off * ox, cy - 4 * uy + off * oy, cx + 4 * ux + off * ox, cy + 4 * uy + off * oy, 3, CHALK);
                    Nib.line(g, cx + off * ox, cy + off * oy, cx + (off + 3) * ox, cy + (off + 3) * oy, 3, CHALK);
                }
                Nib.disc(g, cx - 4 * ux, cy - 4 * uy, 6, CHALK);
                Nib.disc(g, cx + 4 * ux, cy + 4 * uy, 6, CHALK);
            }
            default -> {}
        }
        if (p.kind().hasValue() || p.kind() == Kind.SWITCH || p.kind() == Kind.BUTTON) {
            dots(ax, ay, bx, by, index);
        }
    }

    /** A part's lead, in the colour of the copper it is soldered to. */
    private void lead(int ax, int ay, int bx, int by, int colour) {
        if (ax != bx || ay != by) {
            Nib.line(g, ax, ay, bx, by, 2, mix(colour, 0xFFFFFFFF, 0.2));
        }
    }

    private int leadColor(int x, int y) {
        return mix(pointColor(x, y), 0xFFFFFFFF, 0.2);
    }

    /** A resistor's body, {@code half} pixels to each side of its middle, with the rings that tell its value. */
    private void resistor(int cx, int cy, int ux, int uy, int half, int[] rings) {
        int hx = Math.abs(ux) * half + Math.abs(uy) * 2, hy = Math.abs(uy) * half + Math.abs(ux) * 2;
        Nib.plate(g, cx, cy, hx, hy, 0, 0xFF7E5636);
        Nib.plate(g, cx, cy, hx, hy, 1, 0xFFDDB98A);
        for (int i = 0; i < rings.length; i++) {
            double at = (i - 1) * 2;
            Nib.line(g, cx + at * ux - 1.5 * Math.abs(uy), cy + at * uy - 1.5 * Math.abs(ux), cx + at * ux + 1.5 * Math.abs(uy),
                cy + at * uy + 1.5 * Math.abs(ux), 2, rings[i]);
        }
    }

    /** A plated hole; four spokes out to its plane if it is tied to one, bright when the plane is shown. */
    private void hole(Part p) {
        int x = sx(p.x()), y = sy(p.y());
        if (p.kind() == Kind.TIE) {
            int col = p.layer() == layer ? layerColor(p.layer()) : mix(layerColor(p.layer()), paper, 0.4);
            Nib.line(g, x - 5, y, x + 5, y, 4, col);
            Nib.line(g, x, y - 5, x, y + 5, 4, col);
        }
        Nib.disc(g, x, y, PAD, 0xFFD5DAE0);
        Nib.disc(g, x, y, DRILL, HOLE);
    }

    /** A potentiometer: a resistor along its ends, with the wiper's arrow pointing in at the middle point. */
    private void pot(Part p, int[][] t, int index) {
        int ax = sx(t[0][0]), ay = sy(t[0][1]), wx = sx(t[1][0]), wy = sy(t[1][1]), bx = sx(t[2][0]), by = sy(t[2][1]);
        int ux = Integer.signum(bx - ax), uy = Integer.signum(by - ay);
        int sx = uy != 0 ? 1 : 0, sy = ux != 0 ? -1 : 0;
        lead(ax, ay, wx - 7 * ux, wy - 7 * uy, pointColor(t[0][0], t[0][1]));
        lead(wx + 7 * ux, wy + 7 * uy, bx, by, pointColor(t[2][0], t[2][1]));
        // the track lies beside the middle lead, so that the lead can be seen
        int mx = wx - 4 * sx, my = wy - 4 * sy;
        lead(wx - 7 * ux, wy - 7 * uy, mx - 7 * ux, my - 7 * uy, pointColor(t[0][0], t[0][1]));
        lead(wx + 7 * ux, wy + 7 * uy, mx + 7 * ux, my + 7 * uy, pointColor(t[2][0], t[2][1]));
        resistor(mx, my, ux, uy, 7, new int[0]);
        // the wiper: where it stands along the track, an arrow onto it from its lead
        double f = live != null ? live.control(index) : 0.5;
        double px = mx + (f - 0.5) * 11 * ux, py = my + (f - 0.5) * 11 * uy;
        Nib.line(g, wx, wy, px + 4 * sx, py + 4 * sy, 2, CHALK);
        Nib.head(g, px + 1.5 * sx, py + 1.5 * sy, px + 6 * sx, py + 6 * sy, 4, CHALK);
        dots(ax, ay, wx, wy, index);
    }

    /** A MOSFET: the gate's plate beside a channel from drain to source, an arrow at the source, out of the channel for N and into it for P. */
    private void transistor(Part p, int[][] t, int index) {
        int px = sx(p.x()), py = sy(p.y());
        int gx = sx(t[0][0]), gy = sy(t[0][1]);
        int ux = Integer.signum(gx - px), uy = Integer.signum(gy - py), vx = Math.abs(uy), vy = Math.abs(ux);
        Nib.circle(g, px, py, 7.5, 2, 0xFF8C8A7C);
        lead(gx, gy, px + 5 * ux, py + 5 * uy, pointColor(t[0][0], t[0][1]));
        Nib.line(g, px + 5 * ux - 3 * vx, py + 5 * uy - 3 * vy, px + 5 * ux + 3 * vx, py + 5 * uy + 3 * vy, 3, CHALK);
        for (int i = 1; i <= 2; i++) {
            int qx = sx(t[i][0]), qy = sy(t[i][1]), colour = pointColor(t[i][0], t[i][1]);
            int ax = px + 3 * Integer.signum(qx - px), ay = py + 3 * Integer.signum(qy - py);
            lead(qx, qy, ax, ay, colour);
            lead(ax, ay, ax + 2 * ux, ay + 2 * uy, colour);
        }
        Nib.line(g, px + 3 * ux - 4.5 * vx, py + 3 * uy - 4.5 * vy, px + 3 * ux + 4.5 * vx, py + 3 * uy + 4.5 * vy, 3, CHALK);
        int ax = px + 3 * Integer.signum(sx(t[2][0]) - px), ay = py + 3 * Integer.signum(sy(t[2][1]) - py);
        if (p.kind() == Kind.NMOS) {
            Nib.head(g, ax - 0.5 * ux, ay - 0.5 * uy, ax + 5 * ux, ay + 5 * uy, 3, 0xFF7CB8FF);
        } else {
            Nib.head(g, ax + 2 * ux, ay + 2 * uy, ax - 5 * ux, ay - 5 * uy, 3, 0xFFFFA860);
        }
        dots(sx(t[1][0]), sy(t[1][1]), sx(t[2][0]), sy(t[2][1]), index, px, py);
    }

    private void dots(int ax, int ay, int bx, int by, int index) {
        dots(ax, ay, bx, by, index, (ax + bx) / 2, (ay + by) / 2);
    }

    /**
     * Beads of current running from (ax, ay) through (mx, my) to (bx, by): faster for more
     * current, backwards for negative current.
     */
    private void dots(int ax, int ay, int bx, int by, int index, int mx, int my) {
        if (live == null) {
            return;
        }
        double i = live.partCurrent(index);
        double a = Math.abs(i);
        if (!(a > 1e-6)) {
            return;
        }
        // in steps, or a current that wavers would throw them back and forth
        double speed = Math.max(0.15, Math.min(2.0, Math.round(Math.log10(a / 1e-6) * 2) / 6.0)) * Math.signum(i);
        double l1 = Math.abs(mx - ax) + Math.abs(my - ay), l2 = Math.abs(bx - mx) + Math.abs(by - my);
        double total = l1 + l2;
        int beads = total > cell * 1.5 ? 2 : 1;
        for (int k = 0; k < beads; k++) {
            double f = ((time * speed + k * 0.5) % 1 + 1) % 1;
            double d = f * total;
            double x, y;
            if (d <= l1) {
                double s = l1 == 0 ? 0 : d / l1;
                x = ax + (mx - ax) * s;
                y = ay + (my - ay) * s;
            } else {
                double s = (d - l1) / l2;
                x = mx + (bx - mx) * s;
                y = my + (by - my) * s;
            }
            Nib.disc(g, x, y, 4, BEAD);
        }
    }

    public void pin(Pin p) {
        int x = sx(p.x()), y = sy(p.y());
        String label;
        int bg;
        switch (p.kind()) {
            case VCC -> {
                label = p.index() > 1 ? "+" + p.index() : "+";
                bg = 0xFFB03020;
            }
            case GND -> {
                label = p.index() > 1 ? "G" + p.index() : "G";
                bg = 0xFF303030;
            }
            case IN -> {
                label = "I" + p.index();
                bg = live != null && high.test(p) ? 0xFF40A0F0 : 0xFF2060A0;
            }
            case AERIAL -> {
                label = p.index() > 1 ? "A" + p.index() : "A";
                bg = 0xFFA85A2A;
            }
            case EARTH -> {
                label = p.index() > 1 ? "E" + p.index() : "E";
                bg = 0xFF2F7A3A;
            }
            default -> {
                label = "O" + p.index();
                bg = 0xFFA07020;
            }
        }
        Nib.plate(g, x, y, 5, 4, 0, HOLE);
        Nib.plate(g, x, y, 5, 4, 2, bg);
        g.pose().pushPose();
        g.pose().translate(x - font.width(label) * 0.25f + 0.5f, y - 1.5f, 0);
        g.pose().scale(0.5f, 0.5f, 1);
        g.drawString(font, label, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
    }
}
