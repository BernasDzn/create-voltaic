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

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.Diagram;
import io.github.bernasdzn.voltaic.guide.Diagram.Drawing;
import io.github.bernasdzn.voltaic.guide.Diagram.Frame;
import io.github.bernasdzn.voltaic.guide.Diagram.Lead;
import io.github.bernasdzn.voltaic.guide.Diagram.Lines;
import io.github.bernasdzn.voltaic.guide.Diagram.Part;
import io.github.bernasdzn.voltaic.guide.Diagram.Port;
import io.github.bernasdzn.voltaic.guide.Diagram.Rail;
import io.github.bernasdzn.voltaic.guide.Diagram.Sign;
import io.github.bernasdzn.voltaic.guide.Diagram.Stroke;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

/**
 * The circuit diagram of a machine, all of it on one sheet: drag to move over it, scroll to go nearer.
 * A wire lights up under the mouse wherever it goes, through every board, and stays lit with a click;
 * a part says what it is, and a click opens its page in the guide.
 *
 * <p>The sheet is drawn in the window's own pixels, at a whole number of them to each of its own once
 * one can read it, so that lines and letters stay sharp.
 */
final class DiagramScreen extends Screen {
    private static final int S = Diagram.STEP;
    private static final int EDGE = 4;
    private static final int BAR = 20;
    /** Window pixels to one of the sheet's. Words are only there from 1 up. */
    private static final double[] ZOOMS = {0.125, 0.175, 0.25, 0.35, 0.5, 0.7, 1, 2, 3, 4, 5, 6, 8};

    private static final int SHEET = 0xFF16222E;
    private static final int GRID = 0xFF1C2A38;
    private static final int RULE = 0xFF4A5F70;
    private static final int PANEL = 0xFF1B2937;
    private static final int CHIP = 0xFF263646;
    private static final int TAG = 0xFF342C1E;
    /** Wires on a board, and those between boards. */
    private static final int TRACE = Look.LINK;
    private static final int CABLE = 0xFFDE965A;
    private static final int LIT = 0xFFFFF3B0;

    private final Screen parent;
    private final Diagram diagram;
    private final Component counts;

    /** For each frame and each net of its drawing, which net of the whole machine it belongs to; and so for the wires' strands. */
    private final int[][] netOf;
    private final int[][] strandOf;
    private final List<Whole> nets = new ArrayList<>();
    private final Map<Drawing, float[][]> bounds = new IdentityHashMap<>();

    /** A net of the whole machine: what it is called, if anything, and what hangs on it by the frames' titles. */
    private static final class Whole {
        String name = "";
        final Map<String, List<String>> ends = new LinkedHashMap<>();
    }

    /** What the mouse is on: a frame's title, a part, one of its leads, a net (or -1), or a bus of them. */
    private record Spot(int frame, @Nullable Part part, @Nullable Lead lead, int net, @Nullable Diagram.Wire bus,
                        boolean title) {}

    // the view: where the sheet's corner is, in window pixels, and how large it is drawn
    private double panX;
    private double panY;
    private double zoom;
    private double goal;
    private double stillX;
    private double stillY;
    private double last;
    private boolean placed;
    @Nullable
    private BlockPos first;

    private int scale = 2;
    private int[] view = {0, 0, 1, 1};
    private final List<int[]> boxes = new ArrayList<>();
    private final List<Runnable> acts = new ArrayList<>();
    private final BitSet held = new BitSet();
    private boolean pressed;
    private boolean moved;
    private double pressX;
    private double pressY;
    private double lastX;
    private double lastY;

    // what is being drawn
    private Matrix4f pose;
    private VertexConsumer ink;
    private BitSet lit = held;

    /** @param first the board to begin at, or null for the whole sheet */
    DiagramScreen(Screen parent, Diagram diagram, @Nullable BlockPos first) {
        super(Component.translatable("voltaic.guide.diagram.title", diagram.title));
        this.parent = parent;
        this.diagram = diagram;
        this.first = first;
        netOf = new int[diagram.frames.size()][];
        strandOf = new int[diagram.wires.size()][];
        join();
        long boards = diagram.frames.stream().filter(f -> f.at() != null).count();
        long parts = diagram.frames.stream().filter(f -> f.at() != null)
            .mapToLong(f -> f.drawing().parts().stream().mapToInt(Part::index).distinct().count()).sum();
        counts = boards == 0 ? Component.empty() : Component.translatable("voltaic.guide.diagram.counts", boards, parts, diagram.wires.size());
    }

    // ---- what belongs together --------------------------------------------------------------

    private static int root(int[] up, int a) {
        while (up[a] != a) {
            a = up[a] = up[up[a]];
        }
        return a;
    }

    /** Numbers the nets of the whole machine: over the wires between frames, and by the names of its supplies. */
    private void join() {
        int n = 0;
        int[] from = new int[netOf.length];
        for (int f = 0; f < netOf.length; f++) {
            from[f] = n;
            n += diagram.frames.get(f).drawing().nets().size();
        }
        int[] strands = new int[strandOf.length];
        for (int w = 0; w < strands.length; w++) {
            strands[w] = n;
            n += diagram.wires.get(w).strands();
        }
        int[] up = new int[n];
        for (int i = 0; i < up.length; i++) {
            up[i] = i;
        }
        for (int w = 0; w < strandOf.length; w++) {
            for (Diagram.End e : diagram.wires.get(w).ends()) {
                Port p = diagram.frames.get(e.frame()).drawing().port(e.pin());
                if (p != null) {
                    up[root(up, from[e.frame()] + p.net())] = root(up, strands[w] + e.strand());
                }
            }
        }
        Map<String, Integer> rails = new HashMap<>();
        for (Rail r : diagram.rails) {
            Port p = diagram.frames.get(r.end().frame()).drawing().port(r.end().pin());
            if (p != null) {
                rail(up, rails, r.name(), from[r.end().frame()] + p.net());
            }
        }
        for (int f = 0; f < netOf.length; f++) {
            List<Diagram.Net> own = diagram.frames.get(f).drawing().nets();
            for (int i = 0; i < own.size(); i++) {
                if (own.get(i).rail() != null && !own.get(i).rail().isEmpty()) {
                    rail(up, rails, own.get(i).rail(), from[f] + i);
                }
            }
        }
        Map<Integer, Integer> ids = new HashMap<>();
        for (int f = 0; f < netOf.length; f++) {
            Frame frame = diagram.frames.get(f);
            netOf[f] = new int[frame.drawing().nets().size()];
            for (int i = 0; i < netOf[f].length; i++) {
                netOf[f][i] = id(ids, root(up, from[f] + i));
            }
        }
        for (int w = 0; w < strandOf.length; w++) {
            strandOf[w] = new int[diagram.wires.get(w).strands()];
            for (int i = 0; i < strandOf[w].length; i++) {
                strandOf[w][i] = id(ids, root(up, strands[w] + i));
            }
        }
        rails.forEach((name, at) -> nets.get(id(ids, root(up, at))).name = name);
        for (int f = 0; f < netOf.length; f++) {
            Frame frame = diagram.frames.get(f);
            for (Port p : frame.drawing().ports()) {
                Whole net = nets.get(netOf[f][p.net()]);
                if (net.name.isEmpty()) {
                    net.name = p.name();
                }
            }
            for (Part p : frame.drawing().parts()) {
                for (Lead l : p.leads()) {
                    if (l.net() >= 0) {
                        Whole net = nets.get(netOf[f][l.net()]);
                        net.ends.computeIfAbsent(frame.title(), t -> new ArrayList<>())
                            .add(p.leads().size() > 2 ? p.name() + " " + l.name() : p.name());
                    }
                }
            }
        }
    }

    private static void rail(int[] up, Map<String, Integer> rails, String name, int net) {
        Integer other = rails.putIfAbsent(name, net);
        if (other != null) {
            up[root(up, net)] = root(up, other);
        }
    }

    private int id(Map<Integer, Integer> ids, int root) {
        return ids.computeIfAbsent(root, r -> {
            nets.add(new Whole());
            return nets.size() - 1;
        });
    }

    /** The box around each part of a drawing with its words, in pixels of the sheet. */
    private float[][] bounds(Drawing d) {
        return bounds.computeIfAbsent(d, q -> {
            float[][] out = new float[d.parts().size()][];
            for (int i = 0; i < out.length; i++) {
                Part p = d.parts().get(i);
                float[] b = {1e9f, 1e9f, -1e9f, -1e9f};
                if (p.box() != null) {
                    grow(b, p.x() * S, p.y() * S);
                    grow(b, (p.x() + p.box()[0]) * S, (p.y() + p.box()[1]) * S);
                } else {
                    p.leads().forEach(l -> grow(b, l.x() * S, l.y() * S));
                    for (Stroke s : diagram.symbols.getOrDefault(p.symbol(), List.of())) {
                        for (int k = 0; k + 1 < s.points().length; k += 2) {
                            float[] at = Diagram.turned(p.turn(), s.points()[k], s.points()[k + 1]);
                            grow(b, p.x() * S + at[0], p.y() * S + at[1]);
                        }
                    }
                }
                p.words().forEach(w -> {
                    grow(b, w.x(), w.y());
                    grow(b, w.x() + Minecraft.getInstance().font.width(w.text()), w.y() + 8);
                });
                out[i] = b;
            }
            return out;
        });
    }

    private static float[] body(Part chip) {
        return new float[] {chip.x() * S, chip.y() * S, (chip.x() + chip.box()[0]) * S, (chip.y() + chip.box()[1]) * S};
    }

    private static boolean within(float[] b, double x, double y) {
        return x >= b[0] - 2 && y >= b[1] - 2 && x <= b[2] + 2 && y <= b[3] + 2;
    }

    private static void grow(float[] b, float x, float y) {
        b[0] = Math.min(b[0], x);
        b[1] = Math.min(b[1], y);
        b[2] = Math.max(b[2], x);
        b[3] = Math.max(b[3], y);
    }

    // ---- the view ---------------------------------------------------------------------------

    private double fitting(double w, double h) {
        return Math.min(view[2] / w, view[3] / h);
    }

    /** How large the whole sheet can be shown: in whole pixels, if there is room for its own. */
    private double whole() {
        double most = fitting(diagram.w * S, diagram.h * S);
        return most < 1 ? most : Math.min(2 * scale, Math.floor(most));
    }

    /** Goes to {@code to} times the size while this point of the window stays over the same of the sheet. */
    private void zoomTo(double to, double x, double y) {
        goal = Math.max(whole(), Math.min(ZOOMS[ZOOMS.length - 1], to));
        stillX = x;
        stillY = y;
    }

    private void zoomBy(int steps, double x, double y) {
        double to = goal;
        for (; steps > 0; steps--) {
            for (double z : ZOOMS) {
                if (z > to * 1.05) {
                    to = z;
                    break;
                }
            }
        }
        for (; steps < 0; steps++) {
            for (int i = ZOOMS.length - 1; i >= 0; i--) {
                if (ZOOMS[i] < to / 1.05) {
                    to = ZOOMS[i];
                    break;
                }
            }
        }
        zoomTo(to, x, y);
    }

    /** Shows this box of the sheet, in the middle of the view. */
    private void show(double x, double y, double w, double h, double to, boolean atOnce) {
        double px = view[0] + view[2] / 2.0 - (x + w / 2) * to, py = view[1] + view[3] / 2.0 - (y + h / 2) * to;
        if (atOnce || Math.abs(to / zoom - 1) < 0.01) {
            goal = zoom = to;
            panX = px;
            panY = py;
            return;
        }
        // the one point that is in the same place before and after
        double ax = (panX - px) / (to - zoom), ay = (panY - py) / (to - zoom);
        goal = to;
        stillX = panX + ax * zoom;
        stillY = panY + ay * zoom;
    }

    private void showAll(boolean atOnce) {
        show(0, 0, diagram.w * S, diagram.h * S, whole(), atOnce);
    }

    /** The largest a frame can be read at with all of it in view, or the smallest it can be read at at all. */
    private void showFrame(Frame f, boolean atOnce) {
        double to = Math.max(1, Math.floor(fitting((f.w() + 8) * S, (f.h() + 4) * S)));
        show(f.x() * S, f.y() * S, f.w() * S, f.h() * S, Math.min(to, 2 * scale), atOnce);
    }

    private void glide(double now) {
        double dt = Math.min(0.1, Math.max(0, now - last));
        last = now;
        if (zoom != goal) {
            double to = zoom * Math.pow(goal / zoom, 1 - Math.exp(-dt * 16));
            if (Math.abs(to / goal - 1) < 0.004) {
                to = goal;
            }
            panX = stillX - (stillX - panX) / zoom * to;
            panY = stillY - (stillY - panY) / zoom * to;
            zoom = to;
        }
        // the middle of the view stays on the sheet
        double mx = view[0] + view[2] / 2.0, my = view[1] + view[3] / 2.0;
        panX = Math.max(mx - diagram.w * S * zoom, Math.min(mx, panX));
        panY = Math.max(my - diagram.h * S * zoom, Math.min(my, panY));
    }

    // ---- drawing ----------------------------------------------------------------------------

    private void measure() {
        Window w = minecraft.getWindow();
        boolean all = !placed || goal <= whole() * 1.01; // in the window as it was
        scale = GuideScreen.scaleFor(w);
        int wide = w.getWidth(), high = w.getHeight();
        int[] now = {(EDGE + 2) * scale, (EDGE + BAR + 2) * scale, wide - 2 * (EDGE + 2) * scale,
            high - (2 * EDGE + BAR + 4) * scale};
        boolean resized = now[2] != view[2] || now[3] != view[3];
        view = now;
        if (!placed || resized) {
            placed = true;
            Frame f = first == null ? null
                : diagram.frames.stream().filter(q -> first.equals(q.at())).findFirst().orElse(null);
            first = null;
            if (f != null) {
                showFrame(f, true);
            } else if (all) {
                showAll(true);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        measure();
        Window w = minecraft.getWindow();
        double now = Util.getNanos() / 1e9;
        glide(now);
        double mx = minecraft.mouseHandler.xpos() * w.getWidth() / w.getScreenWidth();
        double my = minecraft.mouseHandler.ypos() * w.getHeight() / w.getScreenHeight();
        int wide = w.getWidth() / scale, high = w.getHeight() / scale;
        Canvas c = new Canvas("guide/", g, scale, wide, high, mx / scale, my / scale, partialTick, now);
        float k = (float) (scale / w.getGuiScale());
        g.pose().pushPose();
        g.pose().scale(k, k, 1);
        g.flush();
        c.sprite("window", 0, 0, wide, high);
        bar(c, wide);
        c.sprite("field", EDGE, EDGE + BAR, wide - 2 * EDGE, high - 2 * EDGE - BAR);
        int vx = EDGE + 2, vy = EDGE + BAR + 2, vw = wide - 2 * vx, vh = high - EDGE - 2 - vy;
        boolean in = c.over(vx, vy, vw, vh);
        Spot spot = in && !moved ? pick((mx - Math.round(panX)) / zoom, (my - Math.round(panY)) / zoom) : null;
        c.clip(vx, vy, vw, vh);
        g.pose().pushPose();
        g.pose().scale(1f / scale, 1f / scale, 1);
        sheet(c, spot);
        g.pose().popPose();
        c.unclip();
        g.flush();
        g.pose().popPose();
        if (c.tipLines() == null && spot != null) {
            tell(c, spot);
        }
        if (c.tipLines() != null && !moved) {
            g.renderComponentTooltip(font, c.tipLines(), mouseX, mouseY);
        }
    }

    private void bar(Canvas c, int wide) {
        boxes.clear();
        acts.clear();
        int y = EDGE + 2;
        button(c, EDGE + 6, y, "back", "voltaic.guide.diagram.back", this::onClose);
        int right = wide - EDGE - 22;
        button(c, right, y, "close", "voltaic.guide.close", this::onClose);
        double mx = view[0] + view[2] / 2.0, my = view[1] + view[3] / 2.0;
        button(c, right - 18, y, "nearer", "voltaic.guide.diagram.nearer", () -> zoomBy(1, mx, my));
        button(c, right - 36, y, "further", "voltaic.guide.diagram.further", () -> zoomBy(-1, mx, my));
        button(c, right - 54, y, "sheet", "voltaic.guide.diagram.whole", () -> showAll(false));
        int x = c.text(c.fit(title, right - 54 - 40), EDGE + 32, y + 4, Look.BRASS);
        int room = right - 66 - x;
        if (c.font.width(counts) < room) {
            x = c.text(counts, x + 10, y + 4, Look.ON_WOOD_DIM);
            Component hint = Component.translatable("voltaic.guide.diagram.hint");
            if (c.font.width(hint) + 20 < right - 66 - x) {
                c.text(hint, right - 64 - c.font.width(hint), y + 4, Look.ON_WOOD_DIM);
            }
        }
    }

    private void button(Canvas c, int x, int y, String icon, String key, Runnable act) {
        boolean over = c.over(x, y, 16, 16);
        c.sprite(over ? "button_hot" : "button", x, y, 16, 16);
        c.icon(icon, x + 2, y + 2, over ? Look.BRIGHT : Look.BRASS);
        if (over) {
            c.tip(Component.translatable(key));
        }
        boxes.add(new int[] {x, y, 16, 16});
        acts.add(act);
    }

    /** All of it: first every line and box, then every word, so that each goes out in one piece. */
    private void sheet(Canvas c, @Nullable Spot spot) {
        double px = Math.round(panX), py = Math.round(panY);
        lit = !held.isEmpty() || spot == null ? held : nets(spot);
        pose = c.g.pose().last().pose();
        ink = c.g.bufferSource().getBuffer(RenderType.gui());
        paper(px, py);
        for (int i = 0; i < diagram.wires.size(); i++) {
            wire(diagram.wires.get(i), strandOf[i], px, py);
        }
        List<Frame> frames = diagram.frames;
        for (int i = 0; i < frames.size(); i++) {
            Frame f = frames.get(i);
            double x = px + f.x() * S * zoom, y = py + f.y() * S * zoom;
            if (seen(x - 60 * zoom, y, (f.w() * S + 120) * zoom, f.h() * S * zoom)) {
                box(x, y, f.w() * S * zoom, f.h() * S * zoom, PANEL, RULE);
                circuit(i, x, y + f.head() * S * zoom, spot);
            }
        }
        for (Rail r : diagram.rails) {
            rail(r, px, py);
        }
        boolean words = readable();
        List<int[]> names = new ArrayList<>();
        if (!words) {
            int most = letters(c);
            for (int i = 0; i < frames.size(); i++) {
                names.add(plate(c, frames.get(i), px, py, most, spot != null && spot.frame() == i));
            }
        }
        c.g.flush();
        c.g.drawManaged(() -> {
            int k = Math.max(1, (int) Math.round(4 * zoom));
            write(c, diagram.title, px + 4 * S * zoom, py + 4 * S * zoom, Look.BRASS, k);
            if (words) {
                for (int i = 0; i < diagram.text.size(); i++) {
                    write(c, diagram.text.get(i), px + 4 * S * zoom, py + (4 * S + 40 + 9 * i) * zoom, Look.TEXT, zoom);
                }
                for (int i = 0; i < frames.size(); i++) {
                    words(c, i, px, py);
                }
                for (Rail r : diagram.rails) {
                    name(c, r, px, py);
                }
                for (Diagram.Wire w : diagram.wires) {
                    for (Diagram.End e : w.isBus() ? w.ends() : List.<Diagram.End>of()) {
                        int[] a = diagram.edge(e), b = diagram.tap(e);
                        write(c, diagram.strandName(w, e), px + (Math.min(a[0], b[0]) * S + (b[0] < a[0] ? 6 : 1)) * zoom,
                            py + (a[1] * S - 9) * zoom, dim(CABLE), zoom);
                    }
                }
                zones(c, px, py);
            } else {
                for (int i = 0; i < frames.size(); i++) {
                    title(c, frames.get(i), names.get(i), spot != null && spot.frame() == i);
                }
            }
        });
    }

    /**
     * Whether words are shown; from further away the frames only have their titles, and are all one can
     * point at. On a screen with small pixels one has to be nearer.
     */
    private boolean readable() {
        return zoom >= Math.max(0.9, scale / 4.5);
    }

    private boolean seen(double x, double y, double w, double h) {
        return x + w >= view[0] && y + h >= view[1] && x < view[0] + view[2] && y < view[1] + view[3];
    }

    /** The sheet itself: faint squares, and an edge with numbers along it. */
    private void paper(double px, double py) {
        double w = diagram.w * S * zoom, h = diagram.h * S * zoom;
        fill(px, py, px + w, py + h, SHEET);
        int step = zoom >= 1 ? 5 : 20;
        for (int x = step; x < diagram.w; x += step) {
            double at = Math.round(px + x * S * zoom);
            fill(at, py, at + 1, py + h, GRID);
        }
        for (int y = step; y < diagram.h; y += step) {
            double at = Math.round(py + y * S * zoom);
            fill(px, at, px + w, at + 1, GRID);
        }
        double in = 2 * S * zoom;
        frame(px, py, w, h, RULE);
        frame(px + in, py + in, w - 2 * in, h - 2 * in, RULE);
        double[] zone = zone();
        for (int i = 1; i < zone[0]; i++) {
            double x = px + w * i / zone[0];
            fill(x, py, x + 1, py + in, RULE);
            fill(x, py + h - in, x + 1, py + h, RULE);
        }
        for (int i = 1; i < zone[1]; i++) {
            double y = py + h * i / zone[1];
            fill(px, y, px + in, y + 1, RULE);
            fill(px + w - in, y, px + w, y + 1, RULE);
        }
    }

    /** How many fields the edge is divided into, along and down. */
    private double[] zone() {
        return new double[] {Math.max(2, Math.round(diagram.w / 60.0)), Math.max(2, Math.round(diagram.h / 60.0))};
    }

    private void zones(Canvas c, double px, double py) {
        double[] zone = zone();
        double w = diagram.w * S * zoom, h = diagram.h * S * zoom, in = 2 * S * zoom;
        for (int i = 0; i < zone[0]; i++) {
            String s = String.valueOf(i + 1);
            double x = px + w * (i + 0.5) / zone[0] - 3 * zoom;
            write(c, s, x, py + 2 * zoom, Look.FAINT, zoom);
            write(c, s, x, py + h - in + 2 * zoom, Look.FAINT, zoom);
        }
        for (int i = 0; i < zone[1]; i++) {
            String s = String.valueOf((char) ('A' + i));
            double y = py + h * (i + 0.5) / zone[1] - 4 * zoom;
            write(c, s, px + 4 * zoom, y, Look.FAINT, zoom);
            write(c, s, px + w - in + 4 * zoom, y, Look.FAINT, zoom);
        }
    }

    // ---- a board's circuit

    private void circuit(int frame, double x, double y, @Nullable Spot spot) {
        Drawing d = diagram.frames.get(frame).drawing();
        int[] ids = netOf[frame];
        int[] colors = new int[d.nets().size()];
        Arrays.fill(colors, TRACE);
        d.signs().forEach(s -> colors[s.net()] = s.above() ? Look.POSITIVE : Look.NEGATIVE);
        for (int i = 0; i < d.nets().size(); i++) {
            lines(d.nets().get(i).lines(), x, y, colors[i], ids[i]);
        }
        for (Sign s : d.signs()) {
            sign(x + s.x() * S * zoom, y + s.y() * S * zoom, s.dir(), s.above(), ids[s.net()]);
        }
        float[][] around = bounds(d);
        for (int i = 0; i < d.parts().size(); i++) {
            Part p = d.parts().get(i);
            float[] b = around[i];
            if (!seen(x + b[0] * zoom, y + b[1] * zoom, (b[2] - b[0]) * zoom, (b[3] - b[1]) * zoom)) {
                continue;
            }
            if (spot != null && spot.frame() == frame && spot.part() == p && spot.lead() == null) {
                float[] at = p.box() == null ? b : body(p); // a chip's name may reach far beside it
                box(x + (at[0] - 3) * zoom, y + (at[1] - 3) * zoom, (at[2] - at[0] + 6) * zoom,
                    (at[3] - at[1] + 6) * zoom, 0x30E7B95B, 0x90E7B95B);
            }
            if (p.box() != null) {
                box(x + p.x() * S * zoom, y + p.y() * S * zoom, p.box()[0] * S * zoom, p.box()[1] * S * zoom, CHIP,
                    dim(Look.TEXT));
            }
            strokes(p.symbol(), p.turn(), x + p.x() * S * zoom, y + p.y() * S * zoom);
            if (p.art() != null) {
                strokes(p.art().symbol(), 0, x + p.art().x() * S * zoom, y + p.art().y() * S * zoom);
            }
            for (Lead l : p.leads()) {
                double lx = x + l.x() * S * zoom, ly = y + l.y() * S * zoom;
                if (l.net() < 0) { // nothing hangs on it
                    double r = 2 * zoom;
                    line(lx - r, ly - r, lx + r, ly + r, dim(Look.DIM), 1);
                    line(lx - r, ly + r, lx + r, ly - r, dim(Look.DIM), 1);
                }
            }
        }
        for (Port p : d.ports()) {
            double half = 5.5 * zoom, py = y + p.y() * S * zoom;
            double from = x + (p.left() ? 0 : p.x() * S * zoom), to = x + (p.left() ? p.x() : d.w()) * S * zoom;
            boolean on = lit.get(ids[p.net()]);
            box(from, py - half, to - from, 2 * half, on ? 0xFF6B5426 : TAG, on ? LIT : dim(Look.BRASS));
        }
    }

    private void strokes(String symbol, int turn, double x, double y) {
        for (Stroke s : diagram.symbols.getOrDefault(symbol, List.of())) {
            if (s.what() == 't') {
                continue;
            }
            int color = dim(color(s.ink()));
            float[] p = s.points();
            double[] at = new double[p.length];
            for (int i = 0; i + 1 < p.length; i += 2) {
                float[] q = Diagram.turned(turn, p[i], p[i + 1]);
                at[i] = x + q[0] * zoom;
                at[i + 1] = y + q[1] * zoom;
            }
            if (s.what() == 'l') {
                for (int i = 0; i + 3 < at.length; i += 2) {
                    line(at[i], at[i + 1], at[i + 2], at[i + 3], color, 1);
                }
            } else {
                shape(at, color);
            }
        }
    }

    private static int color(char ink) {
        return switch (ink) {
            case 'c' -> 0xFFE09040;
            case 'd' -> Look.DIM;
            case 'g' -> 0xFF7FA0B4;
            case 'r' -> 0xFFE06050;
            case 'y' -> 0xFFFFE296;
            case 'b' -> Look.BRIGHT;
            case '1' -> 0xFFE04038;
            case '2' -> 0xFFF0C828;
            case '3' -> 0xFF40D850;
            case '4' -> 0xFF4682F5;
            case '5' -> 0xFFF4F6FA;
            default -> Look.TEXT;
        };
    }

    /** While a wire is held lit, all the rest steps back. */
    private int dim(int color) {
        return held.isEmpty() ? color : Look.mix(color, PANEL, 0.6) | 0xFF000000;
    }

    private static BitSet only(int net) {
        BitSet out = new BitSet();
        if (net >= 0) {
            out.set(net);
        }
        return out;
    }

    /** Which nets light up when the mouse is here. */
    private BitSet nets(Spot spot) {
        BitSet out = only(spot.net());
        if (spot.bus() != null) {
            Arrays.stream(strandOf[diagram.wires.indexOf(spot.bus())]).forEach(out::set);
        }
        return out;
    }

    /** What is wired between frames: a thin line for one net, a thick one for a bus with a tap at each of its pins. */
    private void wire(Diagram.Wire wire, int[] strands, double px, double py) {
        boolean on = Arrays.stream(strands).anyMatch(lit::get);
        lines(wire.lines(), px, py, CABLE, on, wire.isBus() ? 3 : 1);
        for (Diagram.End e : wire.isBus() ? wire.ends() : List.<Diagram.End>of()) {
            int[] a = diagram.edge(e), b = diagram.tap(e);
            int color = lit.get(strands[e.strand()]) ? LIT : dim(CABLE);
            double mx = (a[0] + b[0]) / 2.0;
            line(px + a[0] * S * zoom, py + a[1] * S * zoom, px + mx * S * zoom, py + a[1] * S * zoom, color, 1);
            line(px + mx * S * zoom, py + a[1] * S * zoom, px + b[0] * S * zoom, py + b[1] * S * zoom, color, 1);
        }
    }

    private void lines(Lines l, double x, double y, int color, int net) {
        lines(l, x, y, color, lit.get(net), 1);
    }

    /** Pieces of wire and their dots, {@code thick} times the usual line. What is lit goes thicker. */
    private void lines(Lines l, double x, double y, int color, boolean on, int thick) {
        int c = on ? LIT : dim(color);
        double one = Math.max(1, Math.round(zoom));
        double w = thick * one + (on ? Math.max(1, Math.round(zoom / 2)) : 0);
        int[] p = l.pieces();
        for (int i = 0; i < p.length; i += 4) {
            line(x + p[i] * S * zoom, y + p[i + 1] * S * zoom, x + p[i + 2] * S * zoom, y + p[i + 3] * S * zoom, c, w / one);
        }
        double r = Math.max(w * 0.5 + 0.5, 1.75 * zoom);
        int[] d = l.dots();
        for (int i = 0; i < d.length; i += 2) {
            double dx = x + d[i] * S * zoom, dy = y + d[i + 1] * S * zoom, o = odd();
            fill(dx + o - r, dy + o - r, dx + o + r, dy + o + r, c);
        }
    }

    /** The sign of a supply at the end of a wire that points {@code dir}: a bar, or ground's three. */
    private void sign(double x, double y, int dir, boolean above, int net) {
        double z = zoom;
        int color = lit.get(net) ? LIT : dim(above ? Look.POSITIVE : Look.NEGATIVE);
        double[][] pieces = above ? new double[][] {{0, 0, 6, 0}, {6, -4, 6, 4}}
            : new double[][] {{0, 0, 5, 0}, {5, -5, 5, 5}, {7.5, -3, 7.5, 3}, {10, -1, 10, 1}};
        int dx = dir == 0 ? 1 : dir == 2 ? -1 : 0, dy = dir == 1 ? 1 : dir == 3 ? -1 : 0;
        for (double[] p : pieces) {
            line(x + (p[0] * dx - p[1] * dy) * z, y + (p[0] * dy + p[1] * dx) * z,
                x + (p[2] * dx - p[3] * dy) * z, y + (p[2] * dy + p[3] * dx) * z, color, 1);
        }
    }

    private void rail(Rail r, double px, double py) {
        Frame f = diagram.frames.get(r.end().frame());
        Port p = f.drawing().port(r.end().pin());
        if (p != null) {
            sign(px + (f.x() + (p.left() ? 0 : f.w())) * S * zoom, py + (f.y() + f.head() + p.y()) * S * zoom, p.left() ? 2 : 0,
                r.above(), netOf[r.end().frame()][p.net()]);
        }
    }

    // ---- words

    private void write(Canvas c, String s, double x, double y, int color, double k) {
        if (y > view[1] + view[3] || y + 9 * k < view[1] || x > view[0] + view[2]) {
            return;
        }
        c.g.pose().pushPose();
        c.g.pose().translate(Math.round(x), Math.round(y), 0);
        float size = (float) Math.max(1, k); // letters smaller than the font's own lose their strokes
        c.g.pose().scale(size, size, 1);
        c.g.drawString(c.font, s, 0, 0, color, false);
        c.g.pose().popPose();
    }

    private void words(Canvas c, int frame, double px, double py) {
        Frame f = diagram.frames.get(frame);
        double x = px + f.x() * S * zoom, y = py + f.y() * S * zoom;
        if (!seen(x, y, f.w() * S * zoom, f.h() * S * zoom)) {
            return;
        }
        write(c, f.title(), x + 8 * zoom, y + 7 * zoom, Look.BRASS, 2 * zoom);
        for (int i = 0; i < f.text().size(); i++) {
            write(c, f.text().get(i), x + 8 * zoom, y + (26 + 9 * i) * zoom, Look.DIM, zoom);
        }
        y += f.head() * S * zoom;
        Drawing d = f.drawing();
        float[][] around = bounds(d);
        int name = dim(Look.BRIGHT), quiet = dim(Look.DIM);
        for (int i = 0; i < d.parts().size(); i++) {
            Part p = d.parts().get(i);
            float[] b = around[i];
            if (!seen(x + b[0] * zoom, y + b[1] * zoom, (b[2] - b[0]) * zoom, (b[3] - b[1]) * zoom)) {
                continue;
            }
            for (Diagram.Word w : p.words()) {
                write(c, w.text(), x + w.x() * zoom, y + w.y() * zoom, quiet, zoom);
            }
            if (p.box() != null) {
                for (Lead l : p.leads()) {
                    double ly = y + (l.y() * S - 3.5) * zoom;
                    int color = l.net() >= 0 && lit.get(netOf[frame][l.net()]) ? LIT : name;
                    if (l.dir() == 2) {
                        write(c, l.name(), x + (l.x() * S + 3) * zoom, ly, color, zoom);
                    } else if (l.dir() == 0) {
                        write(c, l.name(), x + (l.x() * S - 2 - c.font.width(l.name())) * zoom, ly, color, zoom);
                    }
                }
            }
            letters(c, p.symbol(), p.turn(), x + p.x() * S * zoom, y + p.y() * S * zoom);
            if (p.art() != null) {
                letters(c, p.art().symbol(), 0, x + p.art().x() * S * zoom, y + p.art().y() * S * zoom);
            }
        }
        for (Port p : d.ports()) {
            double from = p.left() ? 0 : p.x() * S;
            write(c, p.name(), x + (from + 4) * zoom, y + (p.y() * S - 3.5) * zoom,
                lit.get(netOf[frame][p.net()]) ? LIT : name, zoom);
        }
    }

    /** The letters that belong to a symbol. */
    private void letters(Canvas c, String symbol, int turn, double x, double y) {
        for (Stroke s : diagram.symbols.getOrDefault(symbol, List.of())) {
            if (s.what() == 't') {
                float[] at = Diagram.turned(turn, s.points()[0], s.points()[1]);
                write(c, s.word(), x + (at[0] - (c.font.width(s.word()) - 1) / 2.0) * zoom, y + (at[1] - 3.5) * zoom,
                    dim(color(s.ink())), zoom);
            }
        }
    }

    private void name(Canvas c, Rail r, double px, double py) {
        Frame f = diagram.frames.get(r.end().frame());
        Port p = f.drawing().port(r.end().pin());
        if (p == null || r.name().equals("GND")) {
            return; // ground's sign says it all
        }
        double off = r.above() ? 9 : 13;
        double x = f.x() * S + (p.left() ? -off - c.font.width(r.name()) : f.w() * S + off);
        write(c, r.name(), px + x * zoom, py + ((f.y() + f.head() + p.y()) * S - 3.5) * zoom,
            lit.get(netOf[r.end().frame()][p.net()]) ? LIT : dim(r.above() ? Look.POSITIVE : Look.NEGATIVE), zoom);
    }

    // from afar only the frames' titles can be read, so they go across the frames

    /** Whether a frame has room for its title in letters {@code k} times their size. */
    private boolean fits(Canvas c, Frame f, int k) {
        int room = (int) (f.w() * S * zoom - 4) / k;
        return Arrays.stream(f.title().split(" ")).allMatch(s -> c.font.width(s) <= room)
            && c.font.split(Component.literal(f.title()), Math.max(1, room)).size() * 9 * k + 4 <= f.h() * S * zoom;
    }

    /** The size of letters that nearly all the titles have room for. */
    private int letters(Canvas c) {
        for (int k = scale; k > 1; k--) {
            int size = k;
            if (diagram.frames.stream().filter(f -> fits(c, f, size)).count() >= 0.8 * diagram.frames.size()) {
                return k;
            }
        }
        return 1;
    }

    /** Darkens the middle of a frame for its title; returns where that is, how large its letters are and how wide it may be. */
    private int[] plate(Canvas c, Frame f, double px, double py, int most, boolean hot) {
        double x = px + f.x() * S * zoom, y = py + f.y() * S * zoom, w = f.w() * S * zoom, h = f.h() * S * zoom;
        if (hot) {
            frame(x, y, w, h, Look.BRASS);
        }
        int k = most;
        while (k > 0 && !fits(c, f, k)) {
            k--;
        }
        if (k == 0) {
            return new int[] {0, 0, 0, 0};
        }
        int room = (int) (w - 4) / k;
        List<FormattedCharSequence> lines = c.font.split(Component.literal(f.title()), Math.max(1, room));
        int bw = lines.stream().mapToInt(c.font::width).max().orElse(0) * k + 6 * k, bh = lines.size() * 9 * k + 3 * k;
        double bx = Math.round(x + (w - bw) / 2), by = Math.round(y + (h - bh) / 2);
        fill(bx, by, bx + bw, by + bh, hot ? 0xF0342C1E : 0xD016222E);
        return new int[] {(int) bx + bw / 2, (int) by + 2 * k, k, room};
    }

    private void title(Canvas c, Frame f, int[] at, boolean hot) {
        if (at[2] == 0) {
            return;
        }
        int y = at[1];
        for (FormattedCharSequence s : c.font.split(Component.literal(f.title()), at[3])) {
            c.g.pose().pushPose();
            c.g.pose().translate(at[0] - c.font.width(s) * at[2] / 2, y, 0);
            c.g.pose().scale(at[2], at[2], 1);
            c.g.drawString(c.font, s, 0, 0, hot ? Look.BRIGHT : Look.BRASS, false);
            c.g.pose().popPose();
            y += 9 * at[2];
        }
    }

    // ---- lines

    /** Half a pixel where a line is an odd number of them wide, so that it falls on whole ones. */
    private double odd() {
        return (Math.max(1, Math.round(zoom)) & 1) / 2.0;
    }

    private void line(double x0, double y0, double x1, double y1, int color, double thick) {
        double w = Math.max(1, Math.round(zoom)), o = odd();
        w = Math.max(1, Math.round(w * thick));
        if (Math.abs(x0 - x1) < 1e-3 || Math.abs(y0 - y1) < 1e-3) {
            double ax = Math.round(Math.min(x0, x1)), bx = Math.round(Math.max(x0, x1));
            double ay = Math.round(Math.min(y0, y1)), by = Math.round(Math.max(y0, y1));
            double h = Math.floor(w / 2);
            quad(ax - h, ay - h, bx - h + w, by - h + w, color);
            return;
        }
        double dx = x1 - x0, dy = y1 - y0, len = Math.hypot(dx, dy);
        double nx = -dy / len * w / 2, ny = dx / len * w / 2, ex = dx / len * w * 0.2, ey = dy / len * w * 0.2;
        vertex(x0 + o + nx - ex, y0 + o + ny - ey, color);
        vertex(x1 + o + nx + ex, y1 + o + ny + ey, color);
        vertex(x1 + o - nx + ex, y1 + o - ny + ey, color);
        vertex(x0 + o - nx - ex, y0 + o - ny - ey, color);
    }

    private void shape(double[] p, int color) {
        double area = 0;
        int n = p.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            area += p[2 * i] * p[2 * j + 1] - p[2 * j] * p[2 * i + 1];
        }
        double o = odd();
        for (int i = 1; i + 1 < n; i++) { // the game only draws what turns one way
            int a = area < 0 ? i : i + 1, b = area < 0 ? i + 1 : i;
            vertex(p[0] + o, p[1] + o, color);
            vertex(p[2 * a] + o, p[2 * a + 1] + o, color);
            vertex(p[2 * b] + o, p[2 * b + 1] + o, color);
            vertex(p[2 * b] + o, p[2 * b + 1] + o, color);
        }
    }

    private void box(double x, double y, double w, double h, int fill, int edge) {
        fill(x, y, x + w, y + h, fill);
        frame(x, y, w, h, edge);
    }

    private void frame(double x, double y, double w, double h, int color) {
        line(x, y, x + w, y, color, 1);
        line(x, y + h, x + w, y + h, color, 1);
        line(x, y, x, y + h, color, 1);
        line(x + w, y, x + w, y + h, color, 1);
    }

    private void fill(double x0, double y0, double x1, double y1, int color) {
        quad(Math.round(x0), Math.round(y0), Math.round(x1), Math.round(y1), color);
    }

    private void quad(double x0, double y0, double x1, double y1, int color) {
        if (x1 < view[0] || y1 < view[1] || x0 > view[0] + view[2] || y0 > view[1] + view[3]) {
            return;
        }
        vertex(x0, y0, color);
        vertex(x0, y1, color);
        vertex(x1, y1, color);
        vertex(x1, y0, color);
    }

    private void vertex(double x, double y, int color) {
        ink.addVertex(pose, (float) x, (float) y, 0).setColor(color);
    }

    // ---- the mouse --------------------------------------------------------------------------

    /** What is at this pixel of the sheet, or null. */
    @Nullable
    private Spot pick(double x, double y) {
        double reach = Math.max(2.5, 4 / zoom);
        for (int i = 0; i < diagram.frames.size(); i++) {
            Frame f = diagram.frames.get(i);
            double fx = x - f.x() * S, fy = y - f.y() * S;
            if (fx < 0 || fy < 0 || fx > f.w() * S || fy > f.h() * S) {
                continue;
            }
            if (!readable() || fy < f.head() * S) {
                return new Spot(i, null, null, -1, null, true);
            }
            fy -= f.head() * S;
            double rx = fx, ry = fy;
            Drawing d = f.drawing();
            for (Port p : d.ports()) {
                if (Math.abs(fy - p.y() * S) <= 6 && (p.left() ? fx <= p.x() * S : fx >= p.x() * S)) {
                    return new Spot(i, null, null, netOf[i][p.net()], null, false);
                }
            }
            float[][] around = bounds(d);
            for (Part p : d.parts()) { // the leads of the chips, by their names
                for (Lead l : p.box() == null ? List.<Lead>of() : p.leads()) {
                    double in = l.dir() == 2 ? fx - l.x() * S : l.x() * S - fx;
                    if ((l.dir() & 1) == 0 && Math.abs(fy - l.y() * S) <= 5 && in >= -2 && in <= font.width(l.name()) + 4) {
                        return new Spot(i, p, l, l.net() < 0 ? -1 : netOf[i][l.net()], null, false);
                    }
                }
            }
            int near = -1;
            double best = reach;
            for (int n = 0; n < d.nets().size(); n++) {
                double off = distance(d.nets().get(n).lines(), fx, fy);
                if (off < best) {
                    best = off;
                    near = n;
                }
            }
            for (Sign s : d.signs()) {
                double sx = s.x() * S + (s.dir() == 0 ? 5 : s.dir() == 2 ? -5 : 0);
                double sy = s.y() * S + (s.dir() == 1 ? 5 : s.dir() == 3 ? -5 : 0);
                if (Math.max(Math.abs(fx - sx), Math.abs(fy - sy)) < 6 && best > 1.5) {
                    near = s.net();
                }
            }
            if (near >= 0) {
                return new Spot(i, null, null, netOf[i][near], null, false);
            }
            for (int k = 0; k < around.length; k++) {
                Part p = d.parts().get(k);
                if (within(p.box() == null ? around[k] : body(p), fx, fy) || p.words().stream().anyMatch(w ->
                    within(new float[] {w.x(), w.y(), w.x() + font.width(w.text()), w.y() + 8}, rx, ry))) {
                    return new Spot(i, p, null, -1, null, false);
                }
            }
            return new Spot(i, null, null, -1, null, false);
        }
        int near = -1;
        double best = reach;
        Diagram.Wire bus = null;
        for (int n = 0; n < strandOf.length; n++) {
            Diagram.Wire w = diagram.wires.get(n);
            double off = distance(w.lines(), x, y);
            if (off < best) {
                best = off;
                near = strandOf[n][0];
                bus = w.isBus() ? w : null;
            }
            for (Diagram.End e : w.isBus() ? w.ends() : List.<Diagram.End>of()) {
                int[] a = diagram.edge(e), b = diagram.tap(e);
                double in = (x - a[0] * S) / (b[0] - a[0]) / S;
                if (in >= 0 && in < 0.8 && Math.abs(y - (a[1] - Math.max(0, in * 2 - 1)) * S) <= S) {
                    return new Spot(-1, null, null, strandOf[n][e.strand()], null, false);
                }
            }
        }
        for (Rail r : diagram.rails) {
            Frame f = diagram.frames.get(r.end().frame());
            Port p = f.drawing().port(r.end().pin());
            double off = p == null ? 0 : p.left() ? f.x() * S - x : x - (f.x() + f.w()) * S;
            if (p != null && off >= 0 && off <= 14 + font.width(r.name())
                && Math.abs(y - (f.y() + f.head() + p.y()) * S) <= 5) {
                near = netOf[r.end().frame()][p.net()];
                bus = null;
            }
        }
        return near < 0 ? null : new Spot(-1, null, null, bus == null ? near : -1, bus, false);
    }

    private static double distance(Lines l, double x, double y) {
        double out = 1e9;
        int[] p = l.pieces();
        for (int i = 0; i < p.length; i += 4) {
            double dx = Math.max(0, Math.max(Math.min(p[i], p[i + 2]) * S - x, x - Math.max(p[i], p[i + 2]) * S));
            double dy = Math.max(0, Math.max(Math.min(p[i + 1], p[i + 3]) * S - y, y - Math.max(p[i + 1], p[i + 3]) * S));
            out = Math.min(out, Math.hypot(dx, dy));
        }
        return out;
    }

    @Nullable
    private static GuidePage page(Part p) {
        if (p.block() != null) {
            ResourceLocation id = ResourceLocation.tryParse(p.kind());
            return id == null ? null : GuideClient.book().pageFor(id);
        }
        return GuideClient.book().pageFor(BoardDesign.Kind.valueOf(p.kind()));
    }

    private static Component kind(Part p) {
        if (p.block() != null) {
            return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(p.kind())).getName();
        }
        return Words.part(BoardDesign.Kind.valueOf(p.kind()));
    }

    private void tell(Canvas c, Spot spot) {
        List<Component> tip = new ArrayList<>();
        if (spot.title()) {
            Frame f = diagram.frames.get(spot.frame());
            tip.add(BoardLive.head(f.title()));
            tip.addAll(Words.lines(Component.literal(String.join(" ", f.text())).withStyle(ChatFormatting.GRAY), 210));
            if (!f.drawing().name().isEmpty()) {
                tip.addAll(Words.lines(Component.translatable("voltaic.guide.diagram.layout", f.drawing().name())
                    .withStyle(ChatFormatting.DARK_GRAY), 210));
            }
            if (zoom < fitting((f.w() + 8) * S, (f.h() + 4) * S) * 0.7) {
                tip.add(BoardLive.act("voltaic.guide.diagram.act.near"));
            }
        } else if (spot.lead() != null) {
            GuidePage page = page(spot.part());
            String says = page == null ? "" : about(page.leads, spot.lead().name());
            tip.addAll(Words.tip(Component.literal(spot.part().name() + "  " + spot.lead().name()), says));
            if (spot.net() >= 0) {
                joined(tip, nets.get(spot.net()).ends);
            }
        } else if (spot.part() != null) {
            Part p = spot.part();
            GuidePage page = page(p);
            tip.addAll(Words.tip(Component.literal(p.name() + "  ").append(kind(p)), page == null ? "" : page.summary));
            if (page != null) {
                tip.add(BoardLive.act("voltaic.guide.diagram.act.read"));
            }
        } else if (spot.bus() != null) {
            int[] own = strandOf[diagram.wires.indexOf(spot.bus())];
            tip.add(BoardLive.head(nets.get(own[0]).name + " … " + nets.get(own[own.length - 1]).name));
            tip.addAll(Words.lines(Component.translatable("voltaic.guide.diagram.bus", own.length).withStyle(ChatFormatting.GRAY), 210));
            Map<String, List<String>> ends = new LinkedHashMap<>();
            for (Diagram.End e : spot.bus().ends()) {
                Port p = diagram.frames.get(e.frame()).drawing().port(e.pin());
                ends.computeIfAbsent(diagram.frames.get(e.frame()).title(), t -> new ArrayList<>()).add(p == null ? "" : p.name());
            }
            joined(tip, ends);
        } else if (spot.net() >= 0) {
            Whole net = nets.get(spot.net());
            if (!net.name.isEmpty()) {
                tip.add(BoardLive.head(net.name));
            }
            joined(tip, net.ends);
        }
        if (!tip.isEmpty()) {
            c.tip(tip);
        }
    }

    /** What a page says of a lead; one of a row (B, C, D, or D1 to D7) may be told of at the first of them. */
    private static String about(Map<String, String> leads, String name) {
        if (leads.containsKey(name)) {
            return leads.get(name);
        }
        String out = "";
        for (Map.Entry<String, String> e : leads.entrySet()) {
            String other = e.getKey();
            int same = 0;
            for (int i = 0; i < Math.min(name.length(), other.length()); i++) {
                same += name.charAt(i) == other.charAt(i) ? 1 : 0;
            }
            if (other.length() == name.length() && same == name.length() - 1 && other.compareTo(name) < 0) {
                out = other + ": " + e.getValue();
            }
        }
        return out;
    }

    /** What a net joins, board by board. */
    private void joined(List<Component> tip, Map<String, List<String>> all) {
        int left = 7;
        for (Map.Entry<String, List<String>> e : all.entrySet()) {
            if (left-- == 0) {
                tip.add(Component.translatable("voltaic.guide.diagram.more", all.size() - 7).withStyle(ChatFormatting.DARK_GRAY));
                break;
            }
            List<String> ends = e.getValue();
            String some = String.join(", ", ends.subList(0, Math.min(6, ends.size()))) + (ends.size() > 6 ? ", …" : "");
            tip.add(Component.literal(e.getKey() + ": ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(some).withStyle(ChatFormatting.DARK_AQUA)));
        }
        tip.add(BoardLive.act(held.isEmpty() ? "voltaic.guide.diagram.act.hold" : "voltaic.guide.diagram.act.let_go"));
    }

    /** Window pixels per GUI pixel. */
    private double ratio() {
        return minecraft.getWindow().getGuiScale();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double mx = x * ratio(), my = y * ratio();
        for (int i = 0; i < boxes.size(); i++) {
            int[] b = boxes.get(i);
            if (mx >= b[0] * scale && my >= b[1] * scale && mx < (b[0] + b[2]) * scale && my < (b[1] + b[3]) * scale) {
                Live.press();
                acts.get(i).run();
                return true;
            }
        }
        if (button == 3) {
            onClose();
            return true;
        }
        pressed = mx >= view[0] && my >= view[1];
        moved = false;
        pressX = lastX = mx;
        pressY = lastY = my;
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        double mx = x * ratio(), my = y * ratio();
        if (pressed && (moved || Math.hypot(mx - pressX, my - pressY) > 3 * scale)) {
            moved = true;
            goal = zoom;
            panX += mx - lastX;
            panY += my - lastY;
            lastX = mx;
            lastY = my;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (pressed && !moved) {
            Spot spot = pick((pressX - Math.round(panX)) / zoom, (pressY - Math.round(panY)) / zoom);
            if (spot != null && spot.title()) {
                showFrame(diagram.frames.get(spot.frame()), false);
            } else if (spot != null && spot.part() != null && (spot.lead() == null || button == 1)) {
                read(spot.part());
            } else {
                BitSet now = spot == null ? new BitSet() : nets(spot);
                if (now.equals(held)) {
                    now.clear();
                }
                if (!now.isEmpty()) {
                    Live.press();
                }
                held.clear();
                held.or(now);
            }
        }
        pressed = moved = false;
        return true;
    }

    /** Opens a part's page over the sheet, which is there again when the guide closes. */
    private void read(Part p) {
        GuidePage page = page(p);
        if (page != null) {
            Live.press();
            minecraft.setScreen(new GuideScreen(this, page.id, null));
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy != 0) {
            zoomBy(dy > 0 ? 1 : -1, x * ratio(), y * ratio());
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (GuideClient.KEY.matches(key, scan) || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        double mx = view[0] + view[2] / 2.0, my = view[1] + view[3] / 2.0, by = Math.min(view[2], view[3]) / 5.0;
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> move(by, 0);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> move(-by, 0);
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> move(0, by);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> move(0, -by);
            case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD, GLFW.GLFW_KEY_PAGE_UP -> zoomBy(1, mx, my);
            case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT, GLFW.GLFW_KEY_PAGE_DOWN -> zoomBy(-1, mx, my);
            case GLFW.GLFW_KEY_HOME -> showAll(false);
            case GLFW.GLFW_KEY_BACKSPACE -> onClose();
            default -> {
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    private void move(double dx, double dy) {
        goal = zoom;
        panX += dx;
        panY += dy;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
