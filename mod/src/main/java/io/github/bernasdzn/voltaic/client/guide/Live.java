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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.Bench;
import io.github.bernasdzn.voltaic.guide.LiveSpec;
import io.github.bernasdzn.voltaic.guide.Numbers;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

/**
 * A circuit that runs on the page: its picture, the knobs and switches the page gives the
 * reader, meters, plots and things to try. It only runs while it can be seen.
 */
abstract class Live extends Element {
    private static final int BAR = 16;
    private static final int SIDE = 156;
    private static final int GAP = 8;
    private static final int STRIP = 72;
    /** Most real time spent on one frame's worth of circuit. */
    private static final long BUDGET_NANOS = 7_000_000L;
    private static final int POINTS = 400;

    private final PageMaker maker;
    private final String key;
    final LiveSpec spec;
    @Nullable
    private Bench bench;
    private String error = "";
    private boolean paused;
    private double lastFrame = Double.NaN;
    private double warming;
    /** Circuit seconds asked for and run lately, to say so when it can't keep up. */
    private double asked;
    private double ran;

    private List<Bench.Slider> sliders = List.of();
    private List<Bench.Toggle> toggles = List.of();
    private List<Bench.Reading> readings = List.of();
    private List<Bench.Goal> goals = List.of();
    private final Map<String, List<Integer>> strips = new LinkedHashMap<>();
    private List<Bench.Reading> plots = List.of();
    private final double span;
    private final double[] clock = new double[POINTS * 2];
    private double[][] traces = new double[0][];
    private int filled;

    @Nullable
    private Bench.Slider held;
    private final Map<Bench.Slider, int[]> tracks = new LinkedHashMap<>();
    private final Map<Bench.Toggle, int[]> buttons = new LinkedHashMap<>();
    private int[] playBox = {0, 0, 0, 0};
    private int[] resetBox = {0, 0, 0, 0};
    private int[] stage = {0, 0, 0, 0};
    private boolean stageHeld;

    private Flow caption;
    private boolean beside;
    private int bodyHeight;

    Live(PageMaker maker, String key, LiveSpec spec) {
        this.maker = maker;
        this.key = key;
        this.spec = spec;
        span = spec.span > 0 ? spec.span : 6 * spec.speed;
        above = 9;
        build();
    }

    // ---- the circuit ----------------------------------------------------------------------

    @Nullable
    final Bench bench() {
        return bench;
    }

    /** Starts the circuit afresh, as the page first shows it. */
    final void build() {
        try {
            bench = spec.build();
            sliders = spec.sliders(bench);
            toggles = spec.toggles();
            readings = spec.readings(bench);
            plots = spec.plots(bench);
            goals = spec.goals();
            if (!bench.problems().isEmpty()) {
                error = bench.problems().get(0);
            }
            built(bench);
        } catch (RuntimeException e) {
            Voltaic.LOGGER.error("guide {}", key, e);
            bench = null;
            error = String.valueOf(e.getMessage());
        }
        strips.clear();
        for (int i = 0; i < plots.size(); i++) {
            strips.computeIfAbsent(plots.get(i).unit(), u -> new ArrayList<>()).add(i);
        }
        traces = new double[plots.size()][POINTS * 2];
        filled = 0;
        warming = spec.warm;
        asked = ran = 0;
    }

    /** Something burnt was replaced, and the circuit with it: that one has to warm up as the first did. */
    final void rewarm() {
        warming = spec.warm;
    }

    /** A fresh circuit is in place: the picture shows that one from now on. */
    abstract void built(Bench b);

    private void run(double now) {
        double dt = Double.isNaN(lastFrame) ? 0 : Math.min(0.1, now - lastFrame);
        lastFrame = now;
        if (bench == null || !error.isEmpty()) {
            return;
        }
        long deadline = System.nanoTime() + BUDGET_NANOS;
        try {
            if (warming > 0) {
                warming = spec.warmUp(bench, warming, deadline);
                return;
            }
            if (paused || dt <= 0) {
                return;
            }
            double due = dt * spec.speed;
            double start = bench.time();
            double grain = plots.isEmpty() ? due : span / POINTS;
            for (double left = due; left > 1e-12 && System.nanoTime() < deadline; left -= grain) {
                bench.advance(Math.min(left, grain), deadline);
                sample();
            }
            asked = asked * 0.97 + due;
            ran = ran * 0.97 + bench.time() - start;
        } catch (RuntimeException e) {
            Voltaic.LOGGER.error("guide {}", key, e);
            error = String.valueOf(e.getMessage());
        }
    }

    private void sample() {
        if (plots.isEmpty()) {
            return;
        }
        double t = bench.time();
        if (filled > 0 && t <= clock[filled - 1]) {
            return;
        }
        if (filled == clock.length) {
            int keep = POINTS;
            System.arraycopy(clock, filled - keep, clock, 0, keep);
            for (double[] trace : traces) {
                System.arraycopy(trace, filled - keep, trace, 0, keep);
            }
            filled = keep;
        }
        clock[filled] = t;
        for (int i = 0; i < traces.length; i++) {
            traces[i][filled] = plots.get(i).expr().eval(bench::get);
        }
        filled++;
    }

    /** What a met goal is remembered by: its page and its words, wherever it moves on the page. */
    private String name(Bench.Goal g) {
        return key.substring(0, key.lastIndexOf(':')) + "#" + g.text();
    }

    @Override
    void tick() {
        if (bench == null || warming > 0) {
            return;
        }
        for (Bench.Goal g : goals) {
            if (!GuideClient.state().done(name(g)) && g.done().holds(bench::get)) {
                GuideClient.state().finish(name(g));
                Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.4f, 0.5f));
            }
        }
    }

    // ---- layout ---------------------------------------------------------------------------

    /** Height of the picture when it may be {@code width} wide. */
    abstract int stageHeight(int width);

    /** Below this many volts or amps a reading is only what the solver leaves of nothing. */
    abstract double nothing();

    abstract void drawStage(Canvas c, int x, int y, int w, int h);

    /** A press on the picture, {@link #drag} and {@link #release} after it. */
    abstract boolean pressStage(double mx, double my, int button);

    void dragStage(double mx, double my, int button) {}

    void releaseStage() {}

    @Override
    protected int layout(int width) {
        int side = sideHeight();
        beside = width >= 380 && side > 0;
        int stageWidth = beside ? width - SIDE - GAP - 2 : width - 2;
        int stageTall = stageHeight(stageWidth);
        bodyHeight = beside ? Math.max(stageTall, side) : stageTall + side;
        stage = new int[] {0, 0, stageWidth, beside ? bodyHeight : stageTall};
        caption = spec.caption.isEmpty() ? null : new Flow(Words.of(spec.caption), width - 12);
        return BAR + bodyHeight + stripsHeight() + goalsHeight() + 2 + (caption == null ? 0 : caption.height() + 4);
    }

    /** Plots that share a unit share a strip, which then needs room for their names. */
    private static int stripHeight(List<Integer> which) {
        return which.size() > 1 ? STRIP + 14 : STRIP;
    }

    private int stripsHeight() {
        return strips.values().stream().mapToInt(Live::stripHeight).sum();
    }

    private int goalsHeight() {
        return goals.isEmpty() ? 0 : goals.size() * 14 + 6;
    }

    private int sideHeight() {
        int n = toggles.size() * 18 + sliders.size() * 24 + readings.size() * 12;
        return n == 0 ? 0 : n + 12 + (readings.isEmpty() || toggles.isEmpty() && sliders.isEmpty() ? 0 : 6);
    }

    // ---- drawing --------------------------------------------------------------------------

    @Override
    void draw(Canvas c) {
        run(c.time);
        int panel = BAR + bodyHeight + stripsHeight() + goalsHeight() + 2;
        c.sprite("well", x, y, w, panel);
        bar(c);
        int by = y + BAR;
        stage[0] = x + 1;
        stage[1] = by;
        c.fill(stage[0], by - 1, w - 2, 1, 0xFF33475A);
        if (!error.isEmpty()) {
            c.g.drawWordWrap(c.font, Component.literal(error), x + 8, by + 8, w - 16, Look.BAD);
        } else {
            drawStage(c, stage[0], stage[1], stage[2], stage[3]);
        }
        if (bench != null && sideHeight() > 0) {
            if (beside) {
                c.fill(x + w - SIDE - GAP, by, SIDE + GAP - 1, bodyHeight, 0xFF17212B);
                c.fill(x + w - SIDE - GAP, by, 1, bodyHeight, Look.LINE);
                side(c, x + w - SIDE, by + 6, SIDE - 8);
            } else {
                side(c, x + 8, by + stage[3] + 6, w - 16);
            }
        }
        int sy = by + bodyHeight;
        for (Map.Entry<String, List<Integer>> e : strips.entrySet()) {
            strip(c, e.getKey(), e.getValue(), sy);
            sy += stripHeight(e.getValue());
        }
        if (!goals.isEmpty()) {
            c.fill(x + 1, sy, w - 2, 1, Look.LINE);
            sy += 4;
            for (Bench.Goal g : goals) {
                boolean done = GuideClient.state().done(name(g));
                c.icon(done ? "check" : "todo", x + 6, sy, done ? Look.GOOD : Look.BRASS);
                c.text(Words.of(g.text()), x + 22, sy + 2, done ? Look.DIM : Look.BRIGHT);
                sy += 14;
            }
        }
        if (caption != null) {
            caption.draw(c, x + 6, y + panel + 4, Look.DIM);
        }
    }

    private void bar(Canvas c) {
        playBox = new int[] {x + 3, y + 2, 13, 13};
        resetBox = new int[] {x + 18, y + 2, 13, 13};
        iconButton(c, paused ? "play" : "pause", playBox, paused ? "voltaic.guide.play" : "voltaic.guide.pause");
        iconButton(c, "reset", resetBox, "voltaic.guide.reset");
        Component state;
        int color = Look.DIM;
        // a big board's first moments are all solver and hardly any circuit time: no speed to speak of yet
        if (warming > 0 || !paused && ran < 0.01 * asked) {
            state = Component.translatable("voltaic.guide.settling");
        } else if (paused) {
            state = Component.translatable("voltaic.guide.paused");
            color = Look.BRASS;
        } else {
            double speed = spec.speed * (asked > 0 && ran < 0.9 * asked ? ran / asked : 1);
            state = speed > 0.95 && speed < 1.05 ? Component.translatable("voltaic.guide.live")
                : speed < 1 ? Component.translatable("voltaic.guide.slower", Numbers.plain(round(1 / speed)))
                : Component.translatable("voltaic.guide.faster", Numbers.plain(round(speed)));
        }
        c.text(state, x + 36, y + 5, color);
        if (bench != null) {
            String t = Numbers.steady(bench.time(), "s");
            c.text(t, x + w - 6 - c.font.width(t), y + 5, Look.FAINT);
        }
    }

    private static double round(double v) {
        double p = Math.pow(10, Math.floor(Math.log10(v)));
        return v / p < 1.05 ? p : Math.round(v / p * 10) / 10.0 * p;
    }

    static void iconButton(Canvas c, String icon, int[] box, String key) {
        boolean over = c.over(box[0], box[1], box[2], box[3]);
        c.icon(icon, box[0], box[1], over ? Look.BRIGHT : Look.BRASS);
        if (over) {
            c.tip(Component.translatable(key));
        }
    }

    private void side(Canvas c, int sx, int sy, int sw) {
        buttons.clear();
        tracks.clear();
        for (Bench.Toggle t : toggles) {
            boolean on = get(t.name()) > 0.5;
            boolean over = c.over(sx, sy, sw, 16);
            buttons.put(t, new int[] {sx, sy, sw, 16});
            c.sprite(on ? "button_on" : over ? "button_hot" : "button", sx, sy, sw, 16);
            label(c, t.label(), sx + 6, sy + 4, sw - 34, on ? 0xFF2A1B0C : Look.TEXT);
            Component s = Component.translatable(on ? "voltaic.guide.on" : "voltaic.guide.off");
            c.text(s, sx + sw - 6 - c.font.width(s), sy + 4, on ? 0xFF2A1B0C : Look.DIM);
            sy += 18;
        }
        for (Bench.Slider s : sliders) {
            double v = get(s.name());
            String value = Numbers.of(v, s.unit());
            int vw = c.font.width(value);
            label(c, s.label(), sx, sy + 1, sw - vw - 6, Look.TEXT);
            c.text(value, sx + sw - vw, sy + 1, Look.BRIGHT);
            boolean hot = held == s || c.over(sx - 3, sy + 9, sw + 6, 14);
            tracks.put(s, new int[] {sx, sy + 9, sw, 14});
            c.fill(sx, sy + 15, sw, 2, 0xFF0C1218);
            double p = Math.max(0, Math.min(1, s.position(v)));
            c.fill(sx, sy + 15, (int) (p * sw), 2, Look.BRASS);
            c.sprite(hot ? "knob_hot" : "knob", sx + (int) Math.round(p * (sw - 7)), sy + 10, 7, 11);
            sy += 24;
        }
        if (!readings.isEmpty() && !(toggles.isEmpty() && sliders.isEmpty())) {
            c.fill(sx, sy + 2, sw, 1, Look.LINE);
            sy += 6;
        }
        for (Bench.Reading r : readings) {
            double v;
            try {
                v = r.expr().eval(bench::get);
            } catch (RuntimeException e) {
                v = Double.NaN;
            }
            String value = r.unit().equals("?") ? Component.translatable(v > 0.5 ? "voltaic.guide.yes" : "voltaic.guide.no").getString()
                : Numbers.steady(Math.abs(v) < nothing() ? 0 : v, r.unit());
            int vw = c.font.width(value);
            label(c, r.label(), sx, sy + 2, sw - vw - 6, Look.DIM);
            c.text(value, sx + sw - vw, sy + 2, Look.BRIGHT);
            sy += 12;
        }
    }

    /** A name beside its value; one there is no room for is cut, and whole under the mouse. */
    private static void label(Canvas c, String text, int lx, int ly, int room, int color) {
        Component t = Component.literal(text);
        c.text(c.fit(t, room), lx, ly, color);
        if (c.font.width(t) > room && c.over(lx, ly, room, 9)) {
            c.tip(t);
        }
    }

    private double get(String name) {
        try {
            return bench == null ? 0 : bench.get(name);
        } catch (RuntimeException e) {
            return Double.NaN;
        }
    }

    private void strip(Canvas c, String unit, List<Integer> which, int sy) {
        c.fill(x + 1, sy, w - 2, 1, Look.LINE);
        Chart chart = new Chart();
        double end = bench == null ? 0 : bench.time();
        chart.xTo = end;
        chart.xFrom = end - span;
        chart.xNumbers = false;
        chart.xLabel = Component.translatable("voltaic.guide.last", Numbers.of(span, "s")).getString();
        chart.xUnit = "s";
        chart.yUnit = unit;
        chart.least = nothing();
        chart.yLabel = which.size() == 1 ? plots.get(which.get(0)).label() : "";
        int from = 0;
        while (from < filled - 1 && clock[from + 1] < chart.xFrom) {
            from++;
        }
        List<Chart.Series> lines = new ArrayList<>();
        for (int i : which) {
            if (!Double.isNaN(plots.get(i).low())) {
                chart.coverLow = plots.get(i).low();
                chart.coverHigh = plots.get(i).high();
            }
            lines.add(new Chart.Series(plots.get(i).label(), clock, traces[i], from, filled - from));
        }
        chart.draw(c, x + 1, sy + 2, w - 2, stripHeight(which) - 2, lines);
    }

    // ---- the mouse ------------------------------------------------------------------------

    private static boolean in(int[] b, double mx, double my) {
        return mx >= b[0] && my >= b[1] && mx < b[0] + b[2] && my < b[1] + b[3];
    }

    @Override
    boolean click(double mx, double my, int button) {
        if (in(playBox, mx, my)) {
            paused = !paused;
            press();
            return true;
        }
        if (in(resetBox, mx, my)) {
            error = "";
            build();
            press();
            return true;
        }
        for (Map.Entry<Bench.Toggle, int[]> e : buttons.entrySet()) {
            if (in(e.getValue(), mx, my)) {
                set(e.getKey().name(), get(e.getKey().name()) > 0.5 ? 0 : 1);
                press();
                return true;
            }
        }
        for (Map.Entry<Bench.Slider, int[]> e : tracks.entrySet()) {
            if (in(new int[] {e.getValue()[0] - 3, e.getValue()[1], e.getValue()[2] + 6, 14}, mx, my)) {
                held = e.getKey();
                drag(mx, my, button);
                return true;
            }
        }
        if (caption != null && caption.linkAt(mx, my) != null) {
            maker.follow(caption.linkAt(mx, my));
            return true;
        }
        if (in(stage, mx, my) && error.isEmpty() && bench != null) {
            stageHeld = pressStage(mx, my, button);
            return stageHeld;
        }
        return false;
    }

    static void press() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1, 0.25f));
    }

    private void set(String name, double v) {
        try {
            bench.set(name, v);
        } catch (RuntimeException e) {
            Voltaic.LOGGER.error("guide {}", key, e);
            error = String.valueOf(e.getMessage());
        }
    }

    @Override
    void drag(double mx, double my, int button) {
        if (held != null) {
            int[] t = tracks.get(held);
            if (t != null) {
                double p = Math.max(0, Math.min(1, (mx - t[0] - 3.5) / (t[2] - 7)));
                double v = held.at(p);
                // whole steps where the range is counted in them, else three figures
                double step = held.log() ? Math.pow(10, Math.floor(Math.log10(v)) - 1)
                    : Numbers.step(held.max() - held.min(), 100);
                v = Math.max(held.min(), Math.min(held.max(), Math.round(v / step) * step));
                set(held.name(), v);
            }
        } else if (stageHeld) {
            dragStage(mx, my, button);
        }
    }

    @Override
    void release() {
        held = null;
        if (stageHeld) {
            stageHeld = false;
            releaseStage();
        }
    }

    final int stageWidth() {
        return stage[2];
    }

    final PageMaker maker() {
        return maker;
    }
}
