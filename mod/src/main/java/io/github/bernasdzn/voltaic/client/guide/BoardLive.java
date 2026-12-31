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
package io.github.bernasdzn.voltaic.client.guide;

import io.github.bernasdzn.voltaic.client.board.BoardPainter;
import io.github.bernasdzn.voltaic.client.board.DraftingTableScreen;
import io.github.bernasdzn.voltaic.client.board.PartSymbols;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.Bench;
import io.github.bernasdzn.voltaic.guide.BoardBench;
import io.github.bernasdzn.voltaic.guide.Fields;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.LiveSpec;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** A circuit board running on the page, drawn as the drafting table draws it, with its parts named. */
final class BoardLive extends Live {
    private static final int CELL = 12;
    /** Parts that speak for themselves, or are only copper. */
    private static final Set<Kind> UNNAMED = EnumSet.of(Kind.WIRE, Kind.JUMPER, Kind.VIA, Kind.TIE, Kind.LABEL);

    private BoardBench board;
    /** The part of the grid that is used: first and last column and row. */
    private int x0;
    private int y0;
    private int x1;
    private int y1;
    private float zoom = 1;
    private int left;
    private int top;
    private final List<Label> labels = new ArrayList<>();
    private int release;

    BoardLive(PageMaker maker, String key, LiveSpec spec) {
        super(maker, key, spec);
    }

    @Override
    void built(Bench b) {
        board = (BoardBench) b;
        x0 = y0 = Integer.MAX_VALUE;
        x1 = y1 = 0;
        BoardDesign d = board.design();
        for (Part p : d.parts()) {
            reach(p.x(), p.y());
            for (int[] t : p.terminals()) {
                reach(t[0], t[1]);
            }
        }
        d.pins().forEach(p -> reach(p.x(), p.y()));
        x0 = Math.max(0, x0 - 1);
        y0 = Math.max(0, y0 - 1);
        x1 = Math.min(d.size() - 1, x1 + 1);
        y1 = Math.min(d.size() - 1, y1 + 1);
    }

    private void reach(int x, int y) {
        x0 = Math.min(x0, x);
        y0 = Math.min(y0, y);
        x1 = Math.max(x1, x);
        y1 = Math.max(y1, y);
    }

    @Override
    int stageHeight(int width) {
        if (board == null) {
            return 40;
        }
        int cw = (x1 - x0 + 1) * CELL, ch = (y1 - y0 + 1) * CELL;
        // whole window pixels, so the drawing stays sharp
        int scale = maker().scale();
        double most = Math.min(2.0, Math.min((width - 8.0) / cw, 230.0 / ch));
        zoom = Math.max(board.design().isDie() ? 1f / scale : 1, (float) (Math.floor(most * scale) / scale));
        place(Math.max(0, ((width - 4) / zoom - cw) / 2));
        return Math.round(ch * zoom) + 8;
    }

    @Override
    double nothing() {
        return 1e-9;
    }

    @Override
    void drawStage(Canvas c, int x, int y, int w, int h) {
        BoardDesign d = board.design();
        Board b = board.board();
        int gw = Math.round((x1 - x0 + 1) * CELL * zoom), gh = Math.round((y1 - y0 + 1) * CELL * zoom);
        left = x + (w - gw) / 2;
        top = y + (h - gh) / 2;
        if (release > 0 && --release == 0) {
            board.letGo();
        }
        c.clip(x, y, w, h);
        c.fill(left, top, gw, gh, 0xFF1C2833);
        c.g.pose().pushPose();
        c.g.pose().translate(left, top, 0);
        c.g.pose().scale(zoom, zoom, 1);
        BoardPainter p = new BoardPainter(c.g, d, b, -x0 * CELL, -y0 * CELL, CELL, 0, c.time,
            pin -> high(b, d.pins().indexOf(pin)));
        c.g.drawManaged(() -> {
            p.paper(x0, y0, x1, y1);
            p.copper(false, -1);
            p.parts();
            p.pins();
        });
        names(c);
        c.g.pose().popPose();
        if (board.melted()) {
            Component text = Component.translatable("voltaic.guide.melted");
            c.fill(x, y + h - 14, w, 14, 0xC0301410);
            c.centred(text, x + w / 2, y + h - 11, Look.BAD);
        }
        c.unclip();
        if (c.over(x, y, w, h)) {
            hover(c, d, b);
        }
    }

    private static boolean high(Board b, int pin) {
        return b.runnable() && b.pinVoltage(pin) > 0.5 * b.design().supplyVoltage();
    }

    /** A part's name and value where there is room for them: in board pixels, {@code k} times letter size. */
    private record Label(String name, String value, double x, double y, float k, boolean stacked) {}

    /**
     * Finds each label a place clear of the copper, the other parts and the labels before it. Named pins come first
     * and may use the {@code margin} beside the grid, then the parts the widget speaks of. Where there is no room
     * the value goes, and then the name: pointing at a part tells both.
     */
    private void place(double margin) {
        labels.clear();
        BoardDesign d = board.design();
        Rectangle2D all = new Rectangle2D.Double(-margin, 0, (x1 - x0 + 1) * CELL + 2 * margin,
            (y1 - y0 + 1) * CELL);
        List<Rectangle2D> taken = new ArrayList<>();
        for (Part p : d.parts()) {
            Rectangle2D r = box(p);
            taken.add(grown(r, p.kind() == Kind.WIRE ? 1.5 : p.terminals().length == 2 ? 3 : 2));
        }
        for (Pin p : d.pins()) {
            taken.add(grown(new Rectangle2D.Double(px(p.x()), py(p.y()), 0, 0), 6));
        }
        for (Pin p : d.pins()) {
            if (!p.name().isEmpty()) {
                Rectangle2D at = grown(new Rectangle2D.Double(px(p.x()), py(p.y()), 0, 0), 3);
                place(p.name(), "", at, taken, all, 2 * p.x() < x0 + x1);
            }
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < d.parts().size(); i++) {
            Kind k = d.parts().get(i).kind();
            // a chip has its type written on it
            if (!UNNAMED.contains(k) && !k.code.matches("U\\d+")) {
                order.add(i);
            }
        }
        Set<String> spoken = spoken();
        order.sort(Comparator.comparing(i -> !spoken.contains(BoardBench.designator(d, i))));
        for (int i : order) {
            Part p = d.parts().get(i);
            String name = BoardBench.designator(d, i);
            String value = p.kind().hasValue() && p.kind() != Kind.LED && p.kind() != Kind.PROM
                ? Numbers.of(p.value(), p.kind().unit) : "";
            Rectangle2D by = box(p);
            // a body can be wider than its leads: a lamp a little, a transistor or a chip more
            if (place(name, value, grown(by, p.terminals().length > 2 ? 4 : 2), taken, all, false)) {
                continue;
            }
            if (!place(name, value, by, taken, all, false) && !value.isEmpty()) {
                place(name, "", by, taken, all, false);
            }
        }
    }

    /** Every word in the widget's controls, readings, goals and caption: the names of parts among them. */
    private Set<String> spoken() {
        Set<String> words = new HashSet<>();
        for (Fields.Field f : spec.fields.all()) {
            if (List.of("slider", "toggle", "read", "plot", "goal", "caption").contains(f.key())) {
                words.addAll(Arrays.asList(f.value().split("[^A-Za-z0-9]+")));
            }
        }
        return words;
    }

    /** Places a label by a part or a pin, as large as fits; false if there is no room at any size. */
    private boolean place(String name, String value, Rectangle2D by, List<Rectangle2D> taken, Rectangle2D all,
                          boolean leftFirst) {
        for (float k : new float[] {1 / zoom, 0.5f}) {
            Label label = place(name, value, k, by, taken, all, leftFirst);
            if (label != null) {
                labels.add(label);
                taken.add(box(label));
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Label place(String name, String value, float k, Rectangle2D part,
                               List<Rectangle2D> taken, Rectangle2D all, boolean leftFirst) {
        for (boolean stacked : value.isEmpty() ? new boolean[] {false} : new boolean[] {true, false}) {
            Rectangle2D size = box(new Label(name, value, 0, 0, k, stacked));
            double w = size.getWidth(), h = size.getHeight();
            double midX = part.getCenterX() - w / 2, midY = part.getCenterY() - h / 2;
            double[] right = {part.getMaxX() + 5, midY}, left = {part.getMinX() - 5 - w, midY};
            double[][] spots = {leftFirst ? left : right, leftFirst ? right : left,
                {midX, part.getMinY() - 5 - h}, {midX, part.getMaxY() + 5},
                {part.getMaxX() + 3, part.getMinY() - 2 - h}, {part.getMaxX() + 3, part.getMaxY() + 2},
                {part.getMinX() - 3 - w, part.getMinY() - 2 - h}, {part.getMinX() - 3 - w, part.getMaxY() + 2}};
            for (double[] s : spots) {
                Rectangle2D r = new Rectangle2D.Double(s[0], s[1], w, h);
                if (all.contains(r) && taken.stream().noneMatch(r::intersects)) {
                    return new Label(name, value, s[0], s[1], k, stacked);
                }
            }
        }
        return null;
    }

    private static Rectangle2D box(Label l) {
        net.minecraft.client.gui.Font f = net.minecraft.client.Minecraft.getInstance().font;
        int n = f.width(l.name), v = f.width(l.value);
        return new Rectangle2D.Double(l.x, l.y, (l.stacked ? Math.max(n, v) : v == 0 ? n : n + 4 + v) * l.k,
            (l.stacked ? 18 : 8) * l.k);
    }

    /** The box around a part's leads and body, in board pixels. */
    private Rectangle2D box(Part p) {
        Rectangle2D r = new Rectangle2D.Double(px(p.x()), py(p.y()), 0, 0);
        int[][] t = p.terminals();
        if (t.length > 0) {
            r = new Rectangle2D.Double(px(t[0][0]), py(t[0][1]), 0, 0);
            for (int[] q : t) {
                r.add(px(q[0]), py(q[1]));
            }
        }
        if (p.kind() == Kind.LED || p.kind() == Kind.PHOTODIODE || p.kind() == Kind.PHOTOCELL) {
            // its arrows of light, up or to the right of it
            r.add(r.getWidth() == 0 ? r.getX() + 11 : r.getX(), r.getWidth() == 0 ? r.getY() : r.getY() - 11);
        }
        return r;
    }

    private static Rectangle2D grown(Rectangle2D r, double by) {
        return new Rectangle2D.Double(r.getX() - by, r.getY() - by, r.getWidth() + 2 * by,
            r.getHeight() + 2 * by);
    }

    private double px(int column) {
        return (column - x0 + 0.5) * CELL;
    }

    private double py(int row) {
        return (row - y0 + 0.5) * CELL;
    }

    private void names(Canvas c) {
        for (Label l : labels) {
            c.g.pose().pushPose();
            c.g.pose().translate(Math.round(l.x * zoom) / zoom, Math.round(l.y * zoom) / zoom, 0);
            c.g.pose().scale(l.k, l.k, 1);
            c.text(l.name, 0, 0, Look.BRIGHT);
            c.text(l.value, l.stacked ? 0 : c.font.width(l.name) + 4, l.stacked ? 10 : 0, Look.DIM);
            c.g.pose().popPose();
        }
    }

    // ---- the mouse ------------------------------------------------------------------------

    private double gx(double mx) {
        return (mx - left) / zoom / CELL + x0 - 0.5;
    }

    private double gy(double my) {
        return (my - top) / zoom / CELL + y0 - 0.5;
    }

    private int pinAt(double mx, double my) {
        List<Pin> pins = board.design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (Math.abs(gx(mx) - pins.get(i).x()) < 0.5 && Math.abs(gy(my) - pins.get(i).y()) < 0.45) {
                return i;
            }
        }
        return -1;
    }

    /** The part nearest the mouse: by its body, or for one with many leads anywhere among them. */
    private int partAt(double mx, double my) {
        double x = gx(mx), y = gy(my);
        int best = -1;
        double near = 0.75;
        List<Part> parts = board.design().parts();
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            if (p.kind() == Kind.WIRE || p.kind() == Kind.LABEL) {
                continue;
            }
            int[][] t = p.terminals();
            double lx = p.x(), ly = p.y(), hx = p.x(), hy = p.y();
            if (t.length > 1) {
                lx = ly = Double.POSITIVE_INFINITY;
                hx = hy = Double.NEGATIVE_INFINITY;
            }
            for (int[] q : t) {
                lx = Math.min(lx, q[0]);
                ly = Math.min(ly, q[1]);
                hx = Math.max(hx, q[0]);
                hy = Math.max(hy, q[1]);
            }
            double off = Math.hypot(Math.max(0, Math.max(lx - x, x - hx)), Math.max(0, Math.max(ly - y, y - hy)))
                + 0.02 * Math.hypot(x - (lx + hx) / 2, y - (ly + hy) / 2);
            if (off < near) {
                near = off;
                best = i;
            }
        }
        return best;
    }

    private void hover(Canvas c, BoardDesign d, Board b) {
        int pin = pinAt(c.mx, c.my);
        List<Component> tip = new ArrayList<>();
        if (pin >= 0) {
            Pin p = d.pins().get(pin);
            tip.add(head(p.name().isEmpty() ? p.label() : p.name()));
            if (b.runnable()) {
                tip.add(dim(volts(b.pinVoltage(pin)) + "   " + Numbers.of(b.pinCurrent(pin), "A")));
            }
            if (p.kind() == PinKind.IN) {
                tip.add(act("voltaic.guide.act.flip"));
            }
            c.tip(tip);
            return;
        }
        int i = partAt(c.mx, c.my);
        if (i >= 0) {
            Part p = d.parts().get(i);
            tip.add(head(BoardBench.designator(d, i) + "  " + PartSymbols.describe(p, i, b.runnable() ? b : null,
                DraftingTableScreen.labelKeyOf(p.kind()))));
            if (b.runnable() && !b.partFailed(i)) {
                leads(tip, p, b);
            }
            if (board.melted() || b.partFailed(i)) {
                tip.add(act("voltaic.guide.act.replace"));
            } else if (p.kind().isContinuousControl()) {
                tip.add(act("voltaic.guide.act.turn"));
            } else if (p.kind().isControl() || p.kind() == Kind.REDSTONE_RELAY) {
                tip.add(act("voltaic.guide.act.work"));
            }
            tip.add(act("voltaic.guide.act.read"));
            c.tip(tip);
            return;
        }
        int x = (int) Math.round(gx(c.mx)), y = (int) Math.round(gy(c.my));
        if (b.runnable() && x >= 0 && y >= 0 && x < board.design().size() && y < board.design().size()) {
            int net = b.netAt(0, x, y);
            if (net >= 0) {
                c.tip(dim(volts(b.netVoltage(net))));
            }
        }
    }

    /** The voltage at each lead, by its name. */
    private static void leads(List<Component> tip, Part p, Board b) {
        int[][] t = p.terminals();
        String[] names = p.leadNames();
        StringBuilder line = new StringBuilder();
        for (int k = 0; k < t.length; k++) {
            int net = b.netAt(0, t[k][0], t[k][1]);
            if (net < 0) {
                continue;
            }
            String name = k < names.length && names[k] != null ? names[k] : String.valueOf(k + 1);
            line.append(line.isEmpty() ? "" : "   ").append(name).append(' ')
                .append(volts(b.netVoltage(net)));
            if (line.length() > 40) {
                tip.add(dim(line.toString()));
                line.setLength(0);
            }
        }
        if (!line.isEmpty()) {
            tip.add(dim(line.toString()));
        }
    }

    static Component head(String s) {
        return Component.literal(s).withStyle(st -> st.withColor(Look.BRASS & 0xFFFFFF));
    }

    static Component dim(String s) {
        return Component.literal(s).withStyle(st -> st.withColor(Look.TEXT & 0xFFFFFF));
    }

    static Component act(String key) {
        return Component.translatable(key).withStyle(st -> st.withColor(Look.DIM & 0xFFFFFF).withItalic(true));
    }

    @Override
    boolean pressStage(double mx, double my, int button) {
        int pin = pinAt(mx, my);
        if (pin >= 0) {
            if (button == 0 && board.pokePin(pin)) {
                press();
                return true;
            }
            return false;
        }
        int i = partAt(mx, my);
        if (i < 0) {
            return false;
        }
        if (button == 1) {
            GuidePage p = GuideClient.book().pageFor(board.design().parts().get(i).kind());
            if (p != null) {
                maker().follow("guide:" + p.id);
            }
            return p != null;
        }
        if (board.isKnob(i)) {
            knob = i;
            knobAt = board.knob(i);
            knobX = mx;
            knobY = my;
            return true;
        }
        boolean replaces = board.melted() || board.board().partFailed(i);
        if (board.poke(i)) {
            if (replaces) {
                rewarm();
            }
            press();
            release = board.holding() ? -1 : 0;
            return true;
        }
        return false;
    }

    /** The knob in hand, or -1; where it stood when taken, and where the mouse took it. */
    private int knob = -1;
    private double knobAt, knobX, knobY;
    /** How far the mouse drags a knob from one end to the other, in pixels. */
    private static final double KNOB_TRAVEL = 120;

    @Override
    void dragStage(double mx, double my, int button) {
        if (board.isKnob(knob)) {
            board.turn(knob, knobAt + (mx - knobX - (my - knobY)) / KNOB_TRAVEL);
        }
    }

    @Override
    void releaseStage() {
        knob = -1;
        // a quick tap still holds the button down long enough to see
        if (board.holding()) {
            release = 12;
        }
    }

    /** A voltage as a probe would read it: under a microvolt is what the solver leaves of nothing. */
    private static String volts(double v) {
        return Numbers.of(Math.abs(v) < 1e-6 ? 0 : v, "V");
    }
}
