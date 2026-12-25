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
package io.github.bernasdzn.voltaic.client.scope;

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.client.gui.Figures;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.client.gui.Spot;
import io.github.bernasdzn.voltaic.client.gui.Trace;
import io.github.bernasdzn.voltaic.content.creative.CreativeParam;
import io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlockEntity;
import io.github.bernasdzn.voltaic.content.scope.ScopeHistory;
import io.github.bernasdzn.voltaic.content.scope.ScopeMath;
import io.github.bernasdzn.voltaic.content.scope.ScopeProbe;
import io.github.bernasdzn.voltaic.content.scope.ScopeSettings;
import io.github.bernasdzn.voltaic.content.scope.ScopeSettings.MathMode;
import io.github.bernasdzn.voltaic.content.scope.ScopeSettings.TriggerMode;
import io.github.bernasdzn.voltaic.network.ScopeActionPayload;
import io.github.bernasdzn.voltaic.network.ScopeActionPayload.Action;
import io.github.bernasdzn.voltaic.network.ScopeDataPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The oscilloscope's front. The tube is ten divisions by eight, with a tag on its left edge for
 * each channel's zero and one on its right for the trigger level: both can be dragged. Beside it
 * a strip for each channel, the timebase, the trigger and the math trace; below it a card for each
 * channel with what it reads.
 *
 * <p>With the mouse on the tube, cross hairs read each trace there and the wheel turns the
 * timebase. While stopped, dragging the tube looks back through five minutes of history.
 */
public class OscilloscopeScreen extends PanelScreen {
    private static final int X = ScopeSettings.DIVS_X, Y = ScopeSettings.DIVS_Y;
    private static final int HOOD = 7;

    private static ScopeHistory history = new ScopeHistory();
    @Nullable
    private static BlockPos dataPos;
    private static double serverViewEnd;

    private final BlockPos pos;
    /** Seconds the view is dragged back from where the scope stopped. */
    private double pan;
    /** Settings the server hasn't heard of yet: a knob can go through several steps in a tick. */
    private boolean unsent;
    /** How far a tag has been dragged that hasn't moved it yet, in quarter divisions. */
    private double pulled;

    // this frame's layout
    private boolean roomy;
    private int div;
    private int gx;
    private int gy;

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new OscilloscopeScreen(pos));
    }

    /** Samples from the server for the open screen. */
    public static void onData(ScopeDataPayload payload) {
        if (Minecraft.getInstance().screen instanceof OscilloscopeScreen s && s.pos.equals(payload.pos())) {
            if (payload.reset()) {
                history = new ScopeHistory();
                dataPos = payload.pos();
            }
            if (payload.pos().equals(dataPos)) {
                payload.apply(history);
                serverViewEnd = payload.viewEnd();
            }
        }
    }

    protected OscilloscopeScreen(BlockPos pos) {
        super(Component.translatable("block.voltaic.oscilloscope"), Front.BRASS);
        this.pos = pos;
    }

    @Override
    public String guidePage() {
        return "instruments/oscilloscope";
    }

    @Override
    protected boolean lowScrews() {
        return false;
    }

    @Override
    protected int scaleFor(Window w) {
        return filling(w);
    }

    @Nullable
    private OscilloscopeBlockEntity scope() {
        return minecraft != null && minecraft.level != null
            && minecraft.level.getBlockEntity(pos) instanceof OscilloscopeBlockEntity be ? be : null;
    }

    private ScopeSettings settings() {
        OscilloscopeBlockEntity be = scope();
        return be == null ? new ScopeSettings() : be.settings();
    }

    @Override
    protected void init() {
        super.init();
        if (dataPos == null || !dataPos.equals(pos)) {
            history = new ScopeHistory();
            dataPos = null;
        }
        PacketDistributor.sendToServer(new ScopeActionPayload(pos, Action.OPEN));
    }

    @Override
    public void removed() {
        stopTyping(true);
        send();
        PacketDistributor.sendToServer(new ScopeActionPayload(pos, Action.CLOSE));
    }

    @Override
    public void tick() {
        send();
        if (scope() == null || minecraft.player == null
            || minecraft.player.distanceToSqr(pos.getCenter()) > 10 * 10) {
            onClose();
        }
    }

    // ---- changing settings ---------------------------------------------------------------

    private void change(Consumer<ScopeSettings> edit) {
        edit.accept(settings());
        unsent = true;
    }

    private void send() {
        if (unsent) {
            unsent = false;
            PacketDistributor.sendToServer(new ScopeActionPayload(pos, Action.SETTINGS, 0, settings().save()));
        }
    }

    private void act(Action a) {
        send();
        if (a == Action.RUN_STOP || a == Action.SINGLE) {
            pan = 0;
        }
        PacketDistributor.sendToServer(new ScopeActionPayload(pos, a));
    }

    private static int scaled(int i, int by) {
        return Mth.clamp(i + by, 0, ScopeSettings.SCALE_COUNT - 1);
    }

    private static double levelStep(ScopeSettings s) {
        return ScopeSettings.scaleValue(s.scale[Math.max(0, s.trigSource)]) / 4;
    }

    private void moveLevel(int by) {
        change(s -> {
            double step = levelStep(s);
            // on whole steps, so that it comes back to nought
            s.trigLevel = Math.round(s.trigLevel / step + by) * step;
        });
    }

    /** Which setting of a 1-2-5 switch is nearest a value typed in. */
    private static int nearest(double value, int count, java.util.function.IntToDoubleFunction of) {
        int best = 0;
        for (int i = 1; i < count; i++) {
            if (Math.abs(Math.log(of.applyAsDouble(i) / value)) < Math.abs(Math.log(of.applyAsDouble(best) / value))) {
                best = i;
            }
        }
        return best;
    }

    private static Consumer<String> typed(String unit, boolean positive, DoubleConsumer set) {
        return text -> {
            double v = CreativeParam.parse(text, unit);
            if (!Double.isNaN(v) && (v > 0 || !positive)) {
                set.accept(v);
            }
        };
    }

    // ---- layout --------------------------------------------------------------------------

    @Override
    protected void draw() {
        OscilloscopeBlockEntity be = scope();
        if (be == null) {
            return;
        }
        ScopeSettings s = be.settings();
        boolean[] has = be.hasProbes();
        int w = Math.min(wide - 6, 660), h = Math.min(high - 6, 372);
        int x = (wide - w) / 2, y = (high - h) / 2;
        roomy = w >= 560 && h >= 310;
        int gap = roomy ? 6 : 3, side = RAIL + (roomy ? 8 : 5);
        int inner = w - 2 * side, top = y + RAIL + HEAD, bottom = y + h - side;
        int cards = roomy ? 44 : 23;
        int room = bottom - top - cards - gap;
        int least = roomy ? 272 : 164;
        div = Math.min((room - 2 * HOOD) / Y, (inner - gap - least - 2 * HOOD) / X);
        gx = x + side + HOOD;
        gy = top + HOOD;

        front(x, y, w, h, title);
        state(s, has, gx + div * X + HOOD, y + RAIL + 6);
        double end = s.running ? serverViewEnd : serverViewEnd - pan;
        // the wheel over the tube turns the timebase; while stopped it can be dragged back in time
        Spot glass = spot("tube", gx, gy, div * X, div * Y).quiet()
            .wheel(n -> change(q -> q.timebase = Mth.clamp(q.timebase - n, 0, ScopeSettings.TIMEBASES.length - 1)));
        if (!s.running) {
            glass.drag((dx, dy, mx, my) -> pan = Mth.clamp(pan + dx * s.window() / (div * X), 0,
                ScopeHistory.CAPACITY * ScopeHistory.DT));
        }
        tube(gx, gy, div * X, div * Y, () -> picture(s, has, end, glass.hot));
        tags(s, has);

        int px = gx + div * X + HOOD + gap, pw = x + w - side - px;
        controls(s, be, has, px, top, pw, room, gap);
        cards(s, be, has, end, x + side, bottom - cards, inner, cards, gap);
    }

    /** A lamp and a word for what the trigger is doing. */
    private void state(ScopeSettings s, boolean[] has, int right, int y) {
        boolean source = s.trigSource >= 0 && has[s.trigSource];
        boolean triggered = triggered(s, has);
        String word = !s.running ? "stopped" : !source ? "rolling" : triggered ? "triggered" : s.trigMode == TriggerMode.AUTO ? "auto" : "waiting";
        Component text = Component.translatable("voltaic.scope.state." + word);
        int tx = right - c.font.width(text);
        write(text, tx, y);
        lamp(tx - 13, y - 1, !s.running ? "red" : triggered ? "green" : "amber", true);
    }

    private static boolean triggered(ScopeSettings s, boolean[] has) {
        return s.trigSource >= 0 && has[s.trigSource] && (!s.running || serverViewEnd < history.endTime() - 1e-9);
    }

    // ---- the tube ------------------------------------------------------------------------

    private void picture(ScopeSettings s, boolean[] has, double end, boolean hovered) {
        int w = div * X, h = div * Y, cy = gy + h / 2;
        for (int i = 1; i < X; i++) {
            c.fill(gx + i * div, gy, 1, h, i == X / 2 ? ScopeColors.GRID_MAJOR : ScopeColors.GRID);
        }
        for (int j = 1; j < Y; j++) {
            c.fill(gx, gy + j * div, w, 1, j == Y / 2 ? ScopeColors.GRID_MAJOR : ScopeColors.GRID);
        }
        for (int i = 1; i < X * 5; i++) { // small ticks on the centre lines
            c.fill(gx + i * div / 5, cy - 1, 1, 3, ScopeColors.GRID_MAJOR);
        }
        for (int j = 1; j < Y * 5; j++) {
            c.fill(gx + w / 2 - 1, gy + j * div / 5, 3, 1, ScopeColors.GRID_MAJOR);
        }

        int fine = scale >= 2 ? 2 : 1, columns = w * fine;
        int at = Mth.clamp((int) ((c.mx - gx) * fine), 0, columns - 1);
        List<Component> read = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        for (int src = ScopeMath.MATH; src >= 0; src--) {
            if (!ScopeMath.enabled(s, src, has)) {
                continue;
            }
            boolean[] band = new boolean[columns];
            float[] tr = ScopeMath.trace(history, s, src, end, columns, band);
            float[] low = new float[columns], high = new float[columns];
            for (int i = 0; i < columns; i++) {
                low[i] = tr[2 * i];
                high[i] = tr[2 * i + 1];
            }
            new Trace(low, high, band).draw(c, gx, gy, w, h, -Y / 2.0, Y / 2.0, ScopeColors.trace(src), 1, false);
            if (hovered && !Float.isNaN(low[at])) {
                double v = ((low[at] + high[at]) / 2 - ScopeMath.offsetDivs(s, src)) * ScopeMath.scale(s, src);
                String unit = src == ScopeMath.MATH ? mathUnit(s) : unit(src);
                String value = CreativeParam.si(v, unit);
                if (band[at]) {
                    value = CreativeParam.si((low[at] - ScopeMath.offsetDivs(s, src)) * ScopeMath.scale(s, src), unit) + " … "
                        + CreativeParam.si((high[at] - ScopeMath.offsetDivs(s, src)) * ScopeMath.scale(s, src), unit);
                }
                read.addFirst(Component.literal((src == ScopeMath.MATH ? "M " : (src + 1) + " ") + value));
                colours.addFirst(ScopeColors.trace(src));
            }
        }
        if (triggered(s, has)) { // where on the picture it was triggered
            double tx = gx + w / 2.0 + pan * w / s.window();
            if (tx <= gx + w) {
                c.fill((int) tx - 2, gy, 5, 1, ScopeColors.trace(s.trigSource));
                c.fill((int) tx - 1, gy + 1, 3, 1, ScopeColors.trace(s.trigSource));
                c.fill((int) tx, gy + 2, 1, 1, ScopeColors.trace(s.trigSource));
            }
        }
        if (!s.running && pan > 0) {
            Component back = Component.translatable("voltaic.scope.back", CreativeParam.si(pan, "s"));
            c.text(back, gx + w - 6 - c.font.width(back), gy + h - 13, 0xFF7FB8A0);
        }
        if (hovered && !read.isEmpty()) {
            crossHairs(s, read, colours, w, h);
        }
        boolean any = false;
        for (boolean b : has) {
            any |= b;
        }
        if (!any) {
            List<FormattedCharSequence> lines = c.wrap(Component.translatable("voltaic.scope.hint"), w - 40);
            for (int i = 0; i < lines.size(); i++) {
                c.text(lines.get(i), gx + (w - c.font.width(lines.get(i))) / 2, cy - lines.size() * 5 + i * 10, 0xFF7FB8A0);
            }
        }
    }

    /** Lines through the mouse, and what each trace is there. */
    private void crossHairs(ScopeSettings s, List<Component> read, List<Integer> colours, int w, int h) {
        int mx = (int) c.mx, my = (int) c.my;
        for (int k = gx + 1; k < gx + w; k += 3) {
            c.fill(k, my, 1, 1, 0x60C9FFE4);
        }
        for (int k = gy + 1; k < gy + h; k += 3) {
            c.fill(mx, k, 1, 1, 0x60C9FFE4);
        }
        double t = ((c.mx - gx) / w - 0.5) * s.window() - pan;
        read.addFirst(Component.literal((t > 0 ? "+" : "") + CreativeParam.si(t, "s")));
        colours.addFirst(0xFFB9E8D4);
        beside(read, colours, gx, gy, w, h);
    }

    /** The tags on the hood: each channel's zero on the left, the trigger's level on the right. */
    private void tags(ScopeSettings s, boolean[] has) {
        int h = div * Y, cy = gy + h / 2;
        List<Integer> taken = new ArrayList<>();
        for (int i = 0; i < ScopeSettings.CHANNELS; i++) {
            if (!s.on[i] || !has[i]) {
                continue;
            }
            int ch = i, colour = ScopeColors.trace(i), at = Mth.clamp(cy - (int) Math.round(s.offset[i] / 4.0 * div), gy, gy + h);
            int y = clear(at, taken, gy + h);
            taken.add(y);
            Spot spot = spot("zero" + i, gx - 9, y - 5, 14, 11).quiet().press(() -> pulled = 0)
                .drag((dx, dy, mx, my) -> pull(dy, n -> change(q -> q.offset[ch] = Mth.clamp(q.offset[ch] + n,
                    -ScopeSettings.OFFSET_LIMIT, ScopeSettings.OFFSET_LIMIT))))
                .second(() -> change(q -> q.offset[ch] = 0));
            boolean hot = spot.hot || held("zero" + i);
            c.fill(gx - 8, y - 5, 9, 11, 0xFF14100C);
            c.fill(gx - 7, y - 4, 8, 9, hot ? Ink.mix(colour, 0xFFFFFFFF, 0.45) : colour);
            for (int k = 0; k < 4; k++) {
                c.fill(gx + 1 + k, y - 3 + k, 1, 7 - 2 * k, hot ? Ink.mix(colour, 0xFFFFFFFF, 0.45) : colour);
            }
            c.text(String.valueOf(i + 1), gx - 5, y - 3, 0xFF1B1209);
            tip(gx - 9, y - 5, 14, 11, Component.translatable("voltaic.scope.tip.zero", i + 1), null);
        }
        if (s.trigSource >= 0 && has[s.trigSource]) {
            int colour = ScopeColors.trace(s.trigSource), right = gx + div * X;
            double divs = s.trigLevel / ScopeMath.scale(s, s.trigSource) + s.offset[s.trigSource] / 4.0;
            int y = Mth.clamp(cy - (int) Math.round(divs * div), gy, gy + h);
            Spot spot = spot("level", right - 5, y - 5, 14, 11).quiet().press(() -> pulled = 0)
                .drag((dx, dy, mx, my) -> pull(dy, this::moveLevel)).second(() -> change(q -> q.trigLevel = 0));
            boolean hot = spot.hot || held("level");
            int lit = hot ? Ink.mix(colour, 0xFFFFFFFF, 0.45) : colour;
            c.fill(right - 1, y - 5, 9, 11, 0xFF14100C);
            c.fill(right - 1, y - 4, 8, 9, lit);
            for (int k = 0; k < 4; k++) {
                c.fill(right - 2 - k, y - 3 + k, 1, 7 - 2 * k, lit);
            }
            c.text("T", right + 1, y - 3, 0xFF1B1209);
            if (hot) {
                for (int k = gx + 2; k < right - 4; k += 4) {
                    c.fill(k, y, 2, 1, Ink.alpha(colour, 0.6));
                }
            }
            tip(right - 5, y - 5, 14, 11, Component.translatable("voltaic.scope.tip.level"), null);
        }
    }

    /** Where a tag that belongs at {@code y} can stand without hiding those already there. */
    private static int clear(int y, List<Integer> taken, int bottom) {
        for (int away = 0; away < 60; away++) {
            for (int at : new int[] {y + away, y - away}) {
                if (at <= bottom && taken.stream().allMatch(t -> Math.abs(t - at) >= 10)) {
                    return at;
                }
            }
        }
        return y;
    }

    private void pull(double dy, java.util.function.IntConsumer quarters) {
        pulled -= dy / (div / 4.0);
        int whole = (int) pulled;
        pulled -= whole;
        if (whole != 0) {
            quarters.accept(whole);
        }
    }

    // ---- the controls ----------------------------------------------------------------------

    private void controls(ScopeSettings s, OscilloscopeBlockEntity be, boolean[] has, int x, int y, int w, int h, int gap) {
        int row = roomy ? 21 : 17, third = (w - 4) / 3;
        new Key(this, "run", x, y, third, row).icon(s.running ? "pause" : "play").tint(s.running ? 0 : Ink.GOOD)
            .label(Component.translatable(s.running ? "voltaic.scope.key.stop" : "voltaic.scope.key.run"))
            .tip(Component.translatable("voltaic.scope.key.run_stop"), Component.translatable("voltaic.scope.tip.run")).press(() -> act(Action.RUN_STOP));
        new Key(this, "single", x + third + 2, y, third, row).icon(roomy ? "single" : null).label(Component.translatable("voltaic.scope.key.single"))
            .on(s.running && s.trigMode == TriggerMode.SINGLE)
            .tip(Component.translatable("voltaic.scope.key.single"), Component.translatable("voltaic.scope.tip.single")).press(() -> act(Action.SINGLE));
        new Key(this, "auto", x + 2 * third + 4, y, w - 2 * third - 4, row).icon(roomy ? "auto" : null).cream()
            .label(Component.translatable(roomy ? "voltaic.scope.key.autoset" : "voltaic.scope.key.auto"))
            .tip(Component.translatable("voltaic.scope.key.autoset"), Component.translatable("voltaic.scope.tip.autoset")).press(() -> act(Action.AUTOSET));

        int below = roomy ? 88 : 72, ty = y + row + gap, th = h - row - below - 2 * gap;
        group(x, ty, w, th);
        int col = (w - 4) / 4;
        for (int i = 0; i < ScopeSettings.CHANNELS; i++) {
            if (i > 0) {
                c.fill(x + 2 + i * col, ty + 4, 1, th - 8, Ink.alpha(front.ink, 0.25));
            }
            strip(s, i, has[i], x + 2 + i * col + 1, ty, col - 1, th);
        }
        int by = y + h - below, narrow = roomy ? 70 : 50;
        time(s, x, by, narrow, below);
        trigger(s, has, x + narrow + gap, by, w - 2 * narrow - 2 * gap, below);
        math(s, has, x + w - narrow, by, narrow, below);
    }

    private String unit(int ch) {
        OscilloscopeBlockEntity be = scope();
        ScopeProbe p = be == null ? null : be.probe(ch);
        return p == null ? "V" : p.kind().unit;
    }

    /** One channel: its key, its scale and its place on the tube. */
    private void strip(ScopeSettings s, int ch, boolean probed, int x, int y, int w, int h) {
        int middle = x + w / 2, colour = ScopeColors.trace(ch);
        boolean on = s.on[ch] && probed;
        int spare = roomy ? Math.max(0, h - 129) / 4 : Math.max(0, h - 66) / 3;
        int at = y + 4 + spare / 2;
        new Key(this, "ch" + ch, x + 3, at, w - 6, roomy ? 18 : 15).cap(colour).on(on).works(probed)
            .label((roomy ? "CH " : "") + (ch + 1))
            .tip(Component.translatable("voltaic.scope.channel", ch + 1), probed ? Component.translatable("voltaic.scope.tip.channel")
                : Component.translatable("voltaic.scope.tip.no_probe"))
            .press(() -> change(q -> q.on[ch] = !q.on[ch]));
        at += (roomy ? 22 : 17) + spare;
        String unit = unit(ch);
        java.util.function.IntConsumer turn = n -> change(q -> q.scale[ch] = scaled(q.scale[ch], n));
        String scale = CreativeParam.si(ScopeSettings.scaleValue(s.scale[ch]), unit);
        if (roomy) {
            writeCentred(Component.translatable("voltaic.scope.per_div." + unit), middle, at, on ? front.ink : front.faint);
            at += 10;
        }
        int size = roomy ? 26 : 18;
        knob("scale" + ch, middle, at + size / 2 + 3, !roomy, s.scale[ch] / 12.0, true, probed, turn, () -> change(q -> q.scale[ch] = 12));
        tip(x, at, w, size + 6, Component.translatable("voltaic.scope.scale", ch + 1), Component.translatable("voltaic.scope.tip.scale"));
        at += size + 7;
        number("scale#" + ch, x + 2, at, w - 4, 15, scale, false, colour, on, scale.replace(" ", ""),
            typed(unit, true, v -> change(q -> q.scale[ch] = nearest(v, ScopeSettings.SCALE_COUNT, ScopeSettings::scaleValue))), turn);
        if (!roomy) {
            return; // its tag beside the tube drags the trace just as well
        }
        at += 18 + spare;
        writeCentred(Component.translatable("voltaic.scope.position"), middle, at, on ? front.ink : front.faint);
        at += 10;
        knob("place" + ch, middle, at + 12, true, (s.offset[ch] / (double) ScopeSettings.OFFSET_LIMIT + 1) / 2, false, probed,
            n -> change(q -> q.offset[ch] = Mth.clamp(q.offset[ch] + n, -ScopeSettings.OFFSET_LIMIT, ScopeSettings.OFFSET_LIMIT)),
            () -> change(q -> q.offset[ch] = 0));
        tip(x, at, w, 24, Component.translatable("voltaic.scope.position"), Component.translatable("voltaic.scope.tip.position"));
    }

    private void time(ScopeSettings s, int x, int y, int w, int h) {
        group(x, y, w, h);
        int middle = x + w / 2, at = y + 4;
        if (roomy) {
            writeCentred(Component.translatable("voltaic.scope.per_div.s"), middle, at, front.ink);
            at += 9;
        }
        int size = roomy ? 26 : 18;
        java.util.function.IntConsumer turn = n -> change(q -> q.timebase = Mth.clamp(q.timebase + n, 0, ScopeSettings.TIMEBASES.length - 1));
        knob("time", middle, at + size / 2 + 3, !roomy, s.timebase / (ScopeSettings.TIMEBASES.length - 1.0), false, true, turn,
            () -> change(q -> q.timebase = 4));
        tip(x, at, w, size + 6, Component.translatable("voltaic.scope.time"), Component.translatable("voltaic.scope.tip.time"));
        at += size + 7;
        String value = CreativeParam.si(s.secondsPerDiv(), "s");
        number("time#", x + 3, at, w - 6, 15, value, false, Ink.OTHER, true, value.replace(" ", ""),
            typed("s", true, v -> change(q -> q.timebase = nearest(v, ScopeSettings.TIMEBASES.length, i -> ScopeSettings.TIMEBASES[i]))), turn);
        at += 18;
        int half = (w - 6) / 2;
        new Key(this, "wave", x + 3, at, half, h - (at - y) - 4).icon("sine").on(s.wave)
            .tip(Component.translatable("voltaic.scope.key.wave"), Component.translatable("voltaic.scope.tip.wave")).press(() -> change(q -> q.wave = true));
        new Key(this, "rms", x + 3 + half, at, w - 6 - half, h - (at - y) - 4).icon("chart").on(!s.wave)
            .tip(Component.translatable("voltaic.scope.key.rms"), Component.translatable("voltaic.scope.tip.rms")).press(() -> change(q -> q.wave = false));
    }

    private void trigger(ScopeSettings s, boolean[] has, int x, int y, int w, int h) {
        group(x, y, w, h);
        int row = roomy ? 17 : 15, at = y + 4;
        Component name = Component.translatable("voltaic.scope.trigger");
        if (roomy) {
            write(name, x + 6, at);
            at += 11;
        }
        int cell = (w - 6) / 5;
        for (int i = 0; i < ScopeSettings.CHANNELS; i++) {
            int src = i;
            new Key(this, "src" + i, x + 3 + i * cell, at, cell - 1, row).cap(ScopeColors.trace(i)).on(s.trigSource == i)
                .label(String.valueOf(i + 1)).works(has[i] || s.trigSource == i)
                .tip(name, Component.translatable("voltaic.scope.tip.trigger_source", i + 1)).press(() -> change(q -> q.trigSource = src));
        }
        new Key(this, "roll", x + 3 + 4 * cell, at, w - 6 - 4 * cell, row).icon("roll").on(s.trigSource < 0)
            .tip(Component.translatable("voltaic.scope.key.roll"), Component.translatable("voltaic.scope.tip.roll"))
            .press(() -> change(q -> q.trigSource = -1));
        at += row + 3;
        boolean on = s.trigSource >= 0;
        String unit = on ? unit(s.trigSource) : "V";
        // only an empty scope has a scale of its own; the level turns with the trace it is on
        double span = 8 * levelStep(s) * 4;
        knob("level~", x + (roomy ? 20 : 15), at + 12, true, 0.5 + s.trigLevel / (2 * span) * 0.9, false, on, this::moveLevel,
            () -> change(q -> q.trigLevel = 0));
        tip(x + 3, at, 30, 24, Component.translatable("voltaic.scope.level"), Component.translatable("voltaic.scope.tip.level_knob"));
        int nx = x + (roomy ? 38 : 29);
        String level = CreativeParam.si(s.trigLevel, unit);
        number("level#", nx, at + 4, x + w - 3 - nx, 16, level, false, on ? ScopeColors.trace(s.trigSource) : Ink.OTHER, on,
            level.replace(" ", ""), typed(unit, false, v -> change(q -> q.trigLevel = v)), this::moveLevel);
        at += 27;
        int kh = h - (at - y) - 4, fifth = (w - 6) / 6;
        new Key(this, "rise", x + 3, at, fifth, kh).icon("rising").on(on && !s.trigFalling).works(on)
            .tip(Component.translatable("voltaic.scope.key.rising"), Component.translatable("voltaic.scope.tip.slope")).press(() -> change(q -> q.trigFalling = false));
        new Key(this, "fall", x + 3 + fifth, at, fifth, kh).icon("falling").on(on && s.trigFalling).works(on)
            .tip(Component.translatable("voltaic.scope.key.falling"), Component.translatable("voltaic.scope.tip.slope")).press(() -> change(q -> q.trigFalling = true));
        int mx = x + 5 + 2 * fifth, mw = (x + w - 3 - mx) / 2;
        new Key(this, "free", mx, at, mw, kh).label(Component.translatable("voltaic.scope.key.free")).on(on && s.trigMode == TriggerMode.AUTO).works(on)
            .tip(Component.translatable("voltaic.scope.key.free"), Component.translatable("voltaic.scope.tip.free")).press(() -> change(q -> q.trigMode = TriggerMode.AUTO));
        new Key(this, "hold", mx + mw, at, x + w - 3 - mx - mw, kh).label(Component.translatable("voltaic.scope.key.hold")).on(on && s.trigMode == TriggerMode.NORMAL).works(on)
            .tip(Component.translatable("voltaic.scope.key.hold"), Component.translatable("voltaic.scope.tip.hold")).press(() -> change(q -> q.trigMode = TriggerMode.NORMAL));
    }

    private void math(ScopeSettings s, boolean[] has, int x, int y, int w, int h) {
        group(x, y, w, h);
        boolean on = s.math != MathMode.OFF;
        int middle = x + w / 2, at = y + 4, size = roomy ? 26 : 18;
        if (roomy) {
            writeCentred(Component.translatable("voltaic.scope.math"), middle, at, on ? front.ink : front.faint);
            at += 9;
        }
        java.util.function.IntConsumer turn = n -> change(q -> q.mathScale = scaled(q.mathScale, n));
        knob("math", middle, at + size / 2 + 3, !roomy, s.mathScale / 12.0, true, on, turn, () -> change(q -> q.mathScale = 15));
        tip(x, at, w, size + 6, Component.translatable("voltaic.scope.math"), Component.translatable("voltaic.scope.tip.math"));
        at += size + 7;
        String value = CreativeParam.si(ScopeSettings.scaleValue(s.mathScale), mathUnit(s));
        number("math#", x + 3, at, w - 6, 15, value, false, ScopeColors.trace(ScopeMath.MATH), on, value.replace(" ", ""),
            typed(mathUnit(s), true, v -> change(q -> q.mathScale = nearest(v, ScopeSettings.SCALE_COUNT, ScopeSettings::scaleValue))), turn);
        at += 18;
        int half = (w - 6) / 2, kh = h - (at - y) - 4;
        for (int i = 0; i < 2; i++) {
            MathMode m = i == 0 ? MathMode.CH1_X_CH2 : MathMode.CH3_X_CH4;
            new Key(this, "math" + i, x + 3 + i * half, at, i == 0 ? half : w - 6 - half, kh).label(i == 0 ? "1×2" : "3×4").on(s.math == m)
                .works(s.math == m || has[m.a] && has[m.b])
                .tip(Component.translatable("voltaic.scope.key.math", m.a + 1, m.b + 1), Component.translatable("voltaic.scope.tip.math"))
                .press(() -> change(q -> q.math = q.math == m ? MathMode.OFF : m));
        }
    }

    private String mathUnit(ScopeSettings s) {
        OscilloscopeBlockEntity be = scope();
        ScopeProbe a = be == null || s.math == MathMode.OFF ? null : be.probe(s.math.a);
        ScopeProbe b = be == null || s.math == MathMode.OFF ? null : be.probe(s.math.b);
        return a == null || b == null || a.kind() != b.kind() ? "W" : a.kind() == ScopeProbe.Kind.VOLTAGE ? "V²" : "A²";
    }

    // ---- what each channel reads ------------------------------------------------------------

    private void cards(ScopeSettings s, OscilloscopeBlockEntity be, boolean[] has, double end, int x, int y, int w, int h, int gap) {
        ScopeMath.Measure[] ms = new ScopeMath.Measure[ScopeSettings.CHANNELS];
        int first = -1;
        for (int i = 0; i < ms.length; i++) {
            if (has[i]) {
                ms[i] = ScopeMath.measure(history, s, i, end);
                first = first < 0 ? i : first;
            }
        }
        boolean math = ScopeMath.enabled(s, ScopeMath.MATH, has);
        int n = math ? 5 : 4, cw = (w - (n - 1) * gap) / n;
        for (int i = 0; i < 4; i++) {
            int cx = x + i * (cw + gap), ch = i;
            ScopeProbe p = be.probe(i);
            card(cx, y, cw, h, has[i] ? ScopeColors.trace(i) : 0);
            if (p == null) {
                Component none = Component.translatable("voltaic.scope.empty");
                c.text(none, cx + (cw - c.font.width(none)) / 2, y + (h - 8) / 2, Ink.FAINT);
                tip(cx, y, cw, h, Component.translatable("voltaic.scope.channel", i + 1), Component.translatable("voltaic.scope.tip.no_probe"));
                continue;
            }
            ScopeMath.Measure m = ms[i];
            String unit = p.kind().unit;
            String value = m.valid() ? CreativeParam.si(m.reading(), unit) : "- " + unit;
            String kind = !m.valid() ? "" : m.ac() ? m.freq() > 0 ? CreativeParam.si(m.freq(), "Hz") : "AC" : "DC";
            String more = "";
            if (m.valid() && m.ac() && i != first) {
                double phase = ScopeMath.phase(m, ms[first]);
                if (!Double.isNaN(phase)) {
                    long deg = Math.round(phase);
                    more = (deg > 0 ? "+" : "") + deg + "°";
                }
            } else if (m.valid() && !m.ac() && m.max() - m.min() > Math.abs(m.mean()) * 0.02 + 1e-6) {
                more = Component.translatable("voltaic.scope.ripple", CreativeParam.si(m.max() - m.min(), unit)).getString();
            }
            reading(cx, y, cw, h, ScopeColors.trace(i), value, kind, more, p.text());
            tip(cx, y, cw - 16, h, Component.translatable("voltaic.scope.channel", i + 1), p.text());
            new Key(this, "unplug" + i, cx + cw - 16, y + 3, 13, 13).icon("unplug_small").tint(Ink.DIM)
                .tip(Component.translatable("voltaic.scope.tip.unplug"), null)
                .press(() -> PacketDistributor.sendToServer(new ScopeActionPayload(pos, Action.DETACH, ch, new CompoundTag())));
        }
        if (math) {
            int cx = x + 4 * (cw + gap), colour = ScopeColors.trace(ScopeMath.MATH);
            card(cx, y, cw, h, colour);
            double p = ScopeMath.meanPower(history, s, end);
            ScopeMath.Measure a = ms[s.math.a], b = ms[s.math.b];
            boolean power = be.probe(s.math.a).kind() != be.probe(s.math.b).kind();
            double va = a.valid() && b.valid() ? a.rms() * b.rms() : Double.NaN;
            boolean both = power && !Double.isNaN(p) && va > 1e-9;
            reading(cx, y, cw, h, colour, Double.isNaN(p) ? "- W" : CreativeParam.si(p, power ? "W" : mathUnit(s)),
                both ? String.format(Locale.ROOT, "PF %.2f", Mth.clamp(p / va, -1, 1)) : "", "",
                both ? Component.translatable("voltaic.scope.apparent", CreativeParam.si(va, "VA")) : Component.translatable("voltaic.scope.mean"));
            tip(cx, y, cw, h, Component.translatable("voltaic.scope.key.math", s.math.a + 1, s.math.b + 1),
                Component.translatable("voltaic.scope.tip.math"));
        }
    }

    private void card(int x, int y, int w, int h, int colour) {
        c.sprite("window", x, y, w, h);
        c.fill(x + 2, y + 2, 3, h - 4, colour == 0 ? 0xFF2A2320 : colour);
    }

    private void reading(int x, int y, int w, int h, int colour, String value, String kind, String more, Component about) {
        String[] v = Figures.split(value);
        int at = x + 9, fw = Figures.width(v[0], roomy);
        figures(v[0], at, y + (roomy ? 6 : 7), roomy, colour);
        c.text(v[1], at + fw + 2, y + (roomy ? 13 : 10), Ink.alpha(colour, 0.85));
        int side = at + fw + 2 + c.font.width(v[1]) + 7;
        if (roomy) {
            c.text(kind, side, y + 5, Ink.CREAM);
            c.text(more, side, y + 14, Ink.DIM);
            c.text(c.fit(about, w - 14), at, y + h - 13, Ink.DIM);
        } else if (side + c.font.width(kind) < x + w - 16) {
            c.text(kind, side, y + 10, Ink.CREAM);
        }
    }
}
