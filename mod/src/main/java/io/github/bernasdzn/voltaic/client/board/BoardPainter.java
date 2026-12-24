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
 * Draws a board as the drafting table and the guide show it: copper tinted by its voltage
 * (green above ground, red below), symbols for the parts, dots crawling with the current.
 */
public final class BoardPainter {
    private static final int PAPER = 0xFF1C2833;
    private static final int DOT = 0xFF3D5366;
    private static final int UNSOLVED = 0xFFB8C4D0;
    private static final int BAD = 0xFFE06050;

    private final GuiGraphics g;
    private final Font font = Minecraft.getInstance().font;
    private final BoardDesign design;
    /** The nets of the design, or null while it has none; and the same board if it runs. */
    @Nullable
    private final Board board;
    @Nullable
    private final Board live;
    private final int x0;
    private final int y0;
    private final int cell;
    private final int layer;
    private final double time;
    private final Predicate<Pin> high;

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
        this.x0 = x0;
        this.y0 = y0;
        this.cell = cell;
        this.layer = layer;
        this.time = time;
        this.high = high;
    }

    private int sx(int i) {
        return x0 + cell / 2 + i * cell;
    }

    private int sy(int j) {
        return y0 + cell / 2 + j * cell;
    }

    /** The grid's points from (x, y) to (x2, y2), the copper ones in their net's colour. */
    public void points(int x, int y, int x2, int y2) {
        for (int i = x; i <= x2; i++) {
            for (int j = y; j <= y2; j++) {
                int net = displayNet(i, j);
                if (net >= 0) {
                    g.fill(sx(i) - 1, sy(j) - 1, sx(i) + 2, sy(j) + 2, netColor(net));
                } else {
                    g.fill(sx(i), sy(j), sx(i) + 1, sy(j) + 1, DOT);
                }
            }
        }
    }

    /** Every part, but only the active layer's traces. */
    public void parts() {
        for (int i = 0; i < design.parts().size(); i++) {
            Part p = design.parts().get(i);
            if (p.kind() != Kind.WIRE || p.layer() == layer) {
                part(p, i);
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

    /**
     * The copper not on the active layer, dimmed beneath it (bottom first), and the
     * active layer's plane if it is one: solid copper with a clearance ring round each
     * hole not tied to it.
     */
    public void copperBeneath(boolean solo) {
        if (design.layers() == 1) {
            return;
        }
        for (int l = design.layers() - 1; l >= 0; l--) {
            if (l == layer || solo || design.isPlane(l)) {
                continue;
            }
            int col = faded(layerColor(l), 0x70);
            for (Part p : design.parts()) {
                if (p.kind() == Kind.WIRE && p.layer() == l) {
                    int[][] t = p.terminals();
                    line(g, sx(t[0][0]), sy(t[0][1]), sx(t[1][0]), sy(t[1][1]), col, 2);
                }
            }
        }
        if (design.isPlane(layer)) {
            g.fill(x0, y0, x0 + BoardDesign.WIDTH * cell, y0 + BoardDesign.HEIGHT * cell,
                faded(layerColor(layer), 0x48));
            boolean[] holes = Board.holes(design);
            boolean[] tied = new boolean[holes.length];
            for (Part p : design.parts()) {
                if (p.kind() == Kind.TIE && p.layer() == layer) {
                    tied[p.y() * BoardDesign.WIDTH + p.x()] = true;
                }
            }
            for (int k = 0; k < holes.length; k++) {
                if (holes[k] && !tied[k]) {
                    int x = sx(k % BoardDesign.WIDTH), y = sy(k / BoardDesign.WIDTH);
                    g.fill(x - 3, y - 3, x + 4, y + 4, PAPER);
                }
            }
        }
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
        int gray = 0x8A;
        if (f >= 0) {
            return argb(lerp(gray, 0x30, f), lerp(gray, 0xF0, f), lerp(gray, 0x50, f));
        }
        return argb(lerp(gray, 0xF0, -f), lerp(gray, 0x40, -f), lerp(gray, 0x40, -f));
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
            g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFF201810);
            g.fill(cx - 2, cy, cx + 3, cy + 1, BAD);
            g.fill(cx, cy - 2, cx + 1, cy + 3, BAD);
            return;
        }
        double t = c.partTemperature(index);
        if (t > 60) {
            line(g, ax, ay, bx, by, heatColor(t), 2);
        }
    }

    private static int lerp(int a, int b, double f) {
        return (int) Math.round(a + (b - a) * f);
    }

    private static int argb(int r, int g, int b) {
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** An axis-aligned line, {@code w} pixels thick. */
    static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color, int w) {
        int lo = -(w - 1) / 2, hi = w / 2 + 1;
        if (y0 == y1) {
            g.fill(Math.min(x0, x1), y0 + lo, Math.max(x0, x1) + 1, y0 + hi, color);
        } else {
            g.fill(x0 + lo, Math.min(y0, y1), x0 + hi, Math.max(y0, y1) + 1, color);
        }
    }

    /** Kinds drawn here; the rest are drawn by {@link PartSymbols}. */
    private static final Set<Kind> DRAWN_HERE = EnumSet.of(Kind.WIRE, Kind.JUMPER, Kind.RESISTOR,
        Kind.CAPACITOR, Kind.INDUCTOR, Kind.DIODE, Kind.NMOS, Kind.PMOS, Kind.VIA, Kind.SWITCH, Kind.BUTTON, Kind.POT);

    public void part(Part p, int index) {
        if (PartSymbols.draw(g, p, index, live, x0, y0, cell,
            this::pointColor, time)) {
            return;
        }
        int[][] t = p.terminals();
        if (p.kind().isTransistor()) {
            transistor(p, t, index);
            return;
        }
        if (p.kind() == Kind.VIA) {
            g.renderOutline(sx(p.x()) - 2, sy(p.y()) - 2, 5, 5, 0xFFC8CED6);
            return;
        }
        if (p.kind() == Kind.TIE) {
            // a plated hole with four spokes out to its plane (bright when the plane is shown)
            int x = sx(p.x()), y = sy(p.y());
            int col = p.layer() == layer ? layerColor(p.layer()) : faded(layerColor(p.layer()), 0x90);
            line(g, x - 5, y, x - 3, y, col, 1);
            line(g, x + 3, y, x + 5, y, col, 1);
            line(g, x, y - 5, x, y - 3, col, 1);
            line(g, x, y + 3, x, y + 5, col, 1);
            g.renderOutline(x - 2, y - 2, 5, 5, 0xFFC8CED6);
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
        switch (p.kind()) {
            case WIRE -> {
                if (design.layers() > 1) {
                    // the layer's colour, with the net's voltage tint down the middle
                    line(g, ax, ay, bx, by, layerColor(p.layer()), 3);
                    line(g, ax, ay, bx, by, pointColor(p.layer(), t[0][0], t[0][1]), 1);
                } else {
                    line(g, ax, ay, bx, by, ca, 2);
                }
                copperHeat(index, ax, ay, bx, by);
            }
            case JUMPER -> {
                // a wire link standing off the board: drawn beside the points it hops over
                int ox = uy != 0 ? 3 : 0, oy = ux != 0 ? -3 : 0;
                line(g, ax, ay, ax + ox, ay + oy, ca, 1);
                line(g, bx, by, bx + ox, by + oy, cb, 1);
                line(g, ax + ox, ay + oy, bx + ox, by + oy, 0xFFD8C8A0, 1);
                g.fill(ax - 1, ay - 1, ax + 2, ay + 2, ca);
                g.fill(bx - 1, by - 1, bx + 2, by + 2, cb);
            }
            case RESISTOR -> {
                line(g, ax, ay, cx - 3 * ux, cy - 3 * uy, ca, 1);
                line(g, cx + 3 * ux, cy + 3 * uy, bx, by, cb, 1);
                g.fill(Math.min(cx - 3 * ux - uy * 2, cx + 3 * ux + uy * 2), Math.min(cy - 3 * uy - ux * 2, cy + 3 * uy + ux * 2),
                    Math.max(cx - 3 * ux - uy * 2, cx + 3 * ux + uy * 2) + 1, Math.max(cy - 3 * uy - ux * 2, cy + 3 * uy + ux * 2) + 1,
                    0xFFC8A060);
            }
            case CAPACITOR -> {
                line(g, ax, ay, cx - ux, cy - uy, ca, 1);
                line(g, cx + ux, cy + uy, bx, by, cb, 1);
                plate(g, cx - ux, cy - uy, ux, uy, 4, 0xFFD0D8E0);
                plate(g, cx + ux, cy + uy, ux, uy, 4, 0xFFD0D8E0);
            }
            case INDUCTOR -> {
                line(g, ax, ay, cx - 4 * ux, cy - 4 * uy, ca, 1);
                line(g, cx + 4 * ux, cy + 4 * uy, bx, by, cb, 1);
                for (int k = -1; k <= 1; k++) {
                    int hx = cx + 3 * k * ux, hy = cy + 3 * k * uy;
                    g.fill(hx - 1, hy - 1, hx + 2, hy + 2, 0xFFE09040);
                }
            }
            case DIODE -> {
                line(g, ax, ay, cx - 3 * ux, cy - 3 * uy, ca, 1);
                line(g, cx + 3 * ux, cy + 3 * uy, bx, by, cb, 1);
                for (int k = 0; k < 4; k++) {
                    plate(g, cx + (k - 3) * ux, cy + (k - 3) * uy, ux, uy, 3 - k, 0xFFE8E8E8);
                }
                plate(g, cx + 2 * ux, cy + 2 * uy, ux, uy, 3, 0xFFE8E8E8);
            }
            case SWITCH, BUTTON -> {
                boolean closed = live != null && live.control(index) >= 0.5;
                line(g, ax, ay, cx - 3 * ux, cy - 3 * uy, ca, 1);
                line(g, cx + 3 * ux, cy + 3 * uy, bx, by, cb, 1);
                g.fill(cx - 3 * ux - 1, cy - 3 * uy - 1, cx - 3 * ux + 2, cy - 3 * uy + 2, ca);
                g.fill(cx + 3 * ux - 1, cy + 3 * uy - 1, cx + 3 * ux + 2, cy + 3 * uy + 2, cb);
                int blade = 0xFFE8E8E8;
                if (p.kind() == Kind.SWITCH) {
                    // the blade from the first contact, flat when closed, tipped up when open
                    int ex = cx + 3 * ux, ey = cy + 3 * uy;
                    if (!closed) {
                        if (ux != 0) {
                            ey -= 3;
                        } else {
                            ex += 3;
                        }
                    }
                    for (int k = 0; k <= 6; k++) {
                        int px = cx - 3 * ux + (ex - (cx - 3 * ux)) * k / 6, py = cy - 3 * uy + (ey - (cy - 3 * uy)) * k / 6;
                        g.fill(px, py, px + 1, py + 1, blade);
                    }
                } else {
                    // a push button: a bar above the gap on a plunger, pressed onto the contacts when held
                    int off = closed ? 1 : 3;
                    plate(g, cx - (ux != 0 ? 0 : off), cy - (uy != 0 ? 0 : off), uy, ux, 4, blade);
                    line(g, cx - (ux != 0 ? 0 : off), cy - (uy != 0 ? 0 : off), cx - (ux != 0 ? 0 : off + 3),
                        cy - (uy != 0 ? 0 : off + 3), blade, 1);
                }
            }
            default -> {}
        }
        if (p.kind().hasValue() || p.kind() == Kind.SWITCH || p.kind() == Kind.BUTTON) {
            dots(ax, ay, bx, by, index);
        }
    }

    /** A potentiometer: a resistor along its ends, with the wiper's arrow pointing in at the middle point. */
    private void pot(Part p, int[][] t, int index) {
        int ax = sx(t[0][0]), ay = sy(t[0][1]), wx = sx(t[1][0]), wy = sy(t[1][1]), bx = sx(t[2][0]), by = sy(t[2][1]);
        int ux = Integer.signum(bx - ax), uy = Integer.signum(by - ay);
        line(g, ax, ay, wx - 5 * ux, wy - 5 * uy, pointColor(t[0][0], t[0][1]), 1);
        line(g, wx + 5 * ux, wy + 5 * uy, bx, by, pointColor(t[2][0], t[2][1]), 1);
        g.fill(Math.min(wx - 5 * ux - uy * 2, wx + 5 * ux + uy * 2), Math.min(wy - 5 * uy - ux * 2, wy + 5 * uy + ux * 2),
            Math.max(wx - 5 * ux - uy * 2, wx + 5 * ux + uy * 2) + 1, Math.max(wy - 5 * uy - ux * 2, wy + 5 * uy + ux * 2) + 1,
            0xFFC8A060);
        // the wiper: where it stands along the track, an arrow onto it from the side
        double f = live != null ? live.control(index) : 0.5;
        int px = (int) Math.round(wx + (f - 0.5) * 8 * ux), py = (int) Math.round(wy + (f - 0.5) * 8 * uy);
        int sx = uy != 0 ? 1 : 0, sy = ux != 0 ? -1 : 0;
        line(g, px + sx * 3, py + sy * 3, px + sx * 6, py + sy * 6, 0xFFE8E8E8, 1);
        g.fill(px + sx * 3 - 1, py + sy * 3 - 1, px + sx * 3 + 2, py + sy * 3 + 2, 0xFFE8E8E8);
        g.fill(wx - 1, wy - 1, wx + 2, wy + 2, pointColor(t[1][0], t[1][1]));
        dots(ax, ay, wx, wy, index);
    }

    /** A bar across the line direction (ux, uy), {@code half} pixels each side of (x, y). */
    private static void plate(GuiGraphics g, int x, int y, int ux, int uy, int half, int color) {
        if (ux != 0) {
            g.fill(x, y - half, x + 1, y + half + 1, color);
        } else {
            g.fill(x - half, y, x + half + 1, y + 1, color);
        }
    }

    private void transistor(Part p, int[][] t, int index) {
        int px = sx(p.x()), py = sy(p.y());
        int gx = sx(t[0][0]), gy = sy(t[0][1]);
        int ux = Integer.signum(gx - px), uy = Integer.signum(gy - py);
        // drain and source leads meet at the channel, a bar beside the body
        line(g, sx(t[1][0]), sy(t[1][1]), px, py, pointColor(t[1][0], t[1][1]), 1);
        line(g, sx(t[2][0]), sy(t[2][1]), px, py, pointColor(t[2][0], t[2][1]), 1);
        // gate lead stops short, then the gate plate
        int gc = pointColor(t[0][0], t[0][1]);
        line(g, gx, gy, px + 4 * ux, py + 4 * uy, gc, 1);
        plate(g, px + 3 * ux, py + 3 * uy, ux, uy, 4, gc);
        boolean n = p.kind() == Kind.NMOS;
        g.fill(px - 1, py - 1, px + 2, py + 2, n ? 0xFF60A0F0 : 0xFFF0A050);
        if (!n) {
            g.fill(px + 5 * ux - (uy != 0 ? 1 : 0), py + 5 * uy - (ux != 0 ? 1 : 0),
                px + 5 * ux + 1, py + 5 * uy + 1, 0xFFFFFFFF); // the bubble of a P-channel gate
        }
        dots(sx(t[1][0]), sy(t[1][1]), sx(t[2][0]), sy(t[2][1]), index, px, py);
    }

    private void dots(int ax, int ay, int bx, int by, int index) {
        dots(ax, ay, bx, by, index, (ax + bx) / 2, (ay + by) / 2);
    }

    /**
     * Current dots crawling from (ax, ay) through (mx, my) to (bx, by): faster for more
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
        double speed = Math.max(0.15, Math.min(2.0, Math.log10(a / 1e-6) / 3)) * Math.signum(i);
        double l1 = Math.abs(mx - ax) + Math.abs(my - ay), l2 = Math.abs(bx - mx) + Math.abs(by - my);
        double total = l1 + l2;
        for (int k = 0; k < 2; k++) {
            double f = ((time * speed + k * 0.5) % 1 + 1) % 1;
            double d = f * total;
            int x, y;
            if (d <= l1) {
                double s = l1 == 0 ? 0 : d / l1;
                x = (int) Math.round(ax + (mx - ax) * s);
                y = (int) Math.round(ay + (my - ay) * s);
            } else {
                double s = (d - l1) / l2;
                x = (int) Math.round(mx + (bx - mx) * s);
                y = (int) Math.round(my + (by - my) * s);
            }
            g.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFE040);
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
        g.fill(x - 5, y - 4, x + 6, y + 5, 0xFF000000);
        g.fill(x - 4, y - 3, x + 5, y + 4, bg);
        g.pose().pushPose();
        g.pose().translate(x - font.width(label) * 0.25f + 0.5f, y - 1.5f, 0);
        g.pose().scale(0.5f, 0.5f, 1);
        g.drawString(font, label, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
    }
}
