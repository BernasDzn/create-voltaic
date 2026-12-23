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

import io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlockEntity;
import io.github.bernasdzn.voltaic.content.scope.ScopeHistory;
import io.github.bernasdzn.voltaic.content.scope.ScopeMath;
import io.github.bernasdzn.voltaic.content.scope.ScopeProbe;
import io.github.bernasdzn.voltaic.content.scope.ScopeSettings;
import io.github.bernasdzn.voltaic.network.ScopeActionPayload;
import io.github.bernasdzn.voltaic.network.ScopeActionPayload.Action;
import io.github.bernasdzn.voltaic.network.ScopeDataPayload;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The oscilloscope's front panel. Left: the tube, ten by eight divisions, with the
 * traces, ground markers for each channel, the trigger level and point. Right: run and
 * capture buttons, a row per channel (on/off, volts per division, position, unplug),
 * the math trace, timebase, trigger and display mode. Below the tube: readouts.
 *
 * <p>Scroll over the tube to change the timebase, over a channel row to change its
 * scale. When stopped, drag the tube to look back through the five minutes of history.
 */
public class OscilloscopeScreen extends Screen {
    private static final int DIV = 22;
    private static final int GW = DIV * ScopeSettings.DIVS_X;
    private static final int GH = DIV * ScopeSettings.DIVS_Y;
    private static final int W = 6 + GW + 8 + 128 + 6;
    private static final int H = 16 + GH + 4 + 30 + 4;
    private static final int GX = 6;
    private static final int GY = 16;
    private static final int PX = GX + GW + 8;

    // Create's palette
    private static final int WOOD = 0xFF3A2411;
    private static final int BRASS = 0xFFCEA05A;
    private static final int BRASS_LIGHT = 0xFFF7CB6C;
    private static final int BRASS_DARK = 0xFF724731;
    private static final int CREAM = 0xFFF3E9C6;
    private static final int ANDESITE = 0xFF828784;
    private static final int PANEL = 0xFF4A3220;
    private static final int TUBE_EDGE = 0xFF1B2620;

    private static ScopeHistory history = new ScopeHistory();
    @Nullable
    private static BlockPos dataPos;
    private static double serverViewEnd;

    private final BlockPos pos;
    private final List<Btn> buttons = new ArrayList<>();
    private int left;
    private int top;
    /** Seconds the view is dragged back from where the scope stopped. */
    private double pan;
    private double dragStartX = Double.NaN;
    private double dragStartPan;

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
        super(Component.translatable("block.voltaic.oscilloscope"));
        this.pos = pos;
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
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (dataPos == null || !dataPos.equals(pos)) {
            history = new ScopeHistory();
            dataPos = null;
        }
        PacketDistributor.sendToServer(new ScopeActionPayload(pos, Action.OPEN));
        buildButtons();
    }

    @Override
    public void removed() {
        PacketDistributor.sendToServer(new ScopeActionPayload(pos, Action.CLOSE));
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (scope() == null || minecraft.player == null
            || minecraft.player.distanceToSqr(pos.getCenter()) > 10 * 10) {
            onClose();
        }
    }

    // ---- buttons -------------------------------------------------------------------

    private record Btn(int x, int y, int w, int h, Supplier<String> label, Runnable action, BooleanSupplier lit,
                       int color, @Nullable Supplier<Component> tip) {}

    private void btn(int x, int y, int w, String label, Runnable action) {
        buttons.add(new Btn(x, y, w, 11, () -> label, action, () -> false, CREAM, null));
    }

    private void btn(int x, int y, int w, Supplier<String> label, Runnable action, BooleanSupplier lit, int color,
                     @Nullable Supplier<Component> tip) {
        buttons.add(new Btn(x, y, w, 11, label, action, lit, color, tip));
    }

    private void buildButtons() {
        buttons.clear();
        int x = PX, y = GY;
        btn(x, y, 40, () -> settings().running ? "RUN" : "STOP", () -> action(Action.RUN_STOP),
            () -> settings().running, 0xFF8FE07A, () -> Component.translatable("voltaic.scope.tip.run"));
        btn(x + 43, y, 40, () -> "SINGLE", () -> action(Action.SINGLE),
            () -> settings().trigMode == ScopeSettings.TriggerMode.SINGLE && settings().running, BRASS_LIGHT,
            () -> Component.translatable("voltaic.scope.tip.single"));
        btn(x + 86, y, 42, () -> "AUTO", () -> action(Action.AUTOSET), () -> false, CREAM,
            () -> Component.translatable("voltaic.scope.tip.autoset"));
        y += 16;
        for (int c = 0; c < ScopeSettings.CHANNELS; c++) {
            final int ch = c;
            btn(x, y, 22, () -> "CH" + (ch + 1), () -> change(s -> s.on[ch] = !s.on[ch]), () -> settings().on[ch]
                && hasProbe(ch), ScopeColors.trace(ch), () -> probeTip(ch));
            btn(x + 24, y, 9, "-", () -> change(s -> s.scale[ch] = Math.max(0, s.scale[ch] - 1)));
            btn(x + 79, y, 9, "+", () -> change(s -> s.scale[ch] = Math.min(ScopeSettings.SCALE_COUNT - 1,
                s.scale[ch] + 1)));
            btn(x + 90, y, 9, "▲", () -> change(s -> s.offset[ch] = Math.min(ScopeSettings.OFFSET_LIMIT,
                s.offset[ch] + 1)));
            btn(x + 101, y, 9, "▼", () -> change(s -> s.offset[ch] = Math.max(-ScopeSettings.OFFSET_LIMIT,
                s.offset[ch] - 1)));
            btn(x + 116, y, 12, () -> "✕", () -> {
                if (hasProbe(ch)) {
                    send(new ScopeActionPayload(pos, Action.DETACH, ch, new net.minecraft.nbt.CompoundTag()));
                }
            }, () -> false, 0xFFE06050, () -> Component.translatable("voltaic.scope.tip.unplug"));
            y += 21;
        }
        btn(x, y, 30, () -> switch (settings().math) {
            case OFF -> "MATH";
            case CH1_X_CH2 -> "1×2";
            case CH3_X_CH4 -> "3×4";
        }, () -> change(s -> s.math = ScopeSettings.MathMode.values()[(s.math.ordinal() + 1)
            % ScopeSettings.MathMode.values().length]), () -> settings().math != ScopeSettings.MathMode.OFF,
            ScopeColors.trace(ScopeMath.MATH), () -> Component.translatable("voltaic.scope.tip.math"));
        btn(x + 33, y, 9, "-", () -> change(s -> s.mathScale = Math.max(0, s.mathScale - 1)));
        btn(x + 92, y, 9, "+", () -> change(s -> s.mathScale = Math.min(ScopeSettings.SCALE_COUNT - 1,
            s.mathScale + 1)));
        y += 16;
        btn(x + 33, y, 9, "-", () -> change(s -> s.timebase = Math.max(0, s.timebase - 1)));
        btn(x + 92, y, 9, "+", () -> change(s -> s.timebase = Math.min(ScopeSettings.TIMEBASES.length - 1,
            s.timebase + 1)));
        btn(x + 104, y, 24, () -> settings().wave ? "WAVE" : "RMS", () -> change(s -> s.wave = !s.wave),
            () -> true, CREAM, () -> Component.translatable("voltaic.scope.tip.wave"));
        y += 16;
        btn(x + 33, y, 26, () -> settings().trigSource < 0 ? "OFF" : "CH" + (settings().trigSource + 1),
            () -> change(s -> s.trigSource = s.trigSource + 1 >= ScopeSettings.CHANNELS ? -1 : s.trigSource + 1),
            () -> settings().trigSource >= 0, settings().trigSource >= 0 ? CREAM : ANDESITE,
            () -> Component.translatable("voltaic.scope.tip.trigger_source"));
        btn(x + 62, y, 12, () -> settings().trigFalling ? "↘" : "↗",
            () -> change(s -> s.trigFalling = !s.trigFalling), () -> true, CREAM,
            () -> Component.translatable("voltaic.scope.tip.slope"));
        btn(x + 77, y, 51, () -> switch (settings().trigMode) {
            case AUTO -> "AUTO";
            case NORMAL -> "NORMAL";
            case SINGLE -> "SINGLE";
        }, () -> change(s -> s.trigMode = ScopeSettings.TriggerMode.values()[(s.trigMode.ordinal() + 1)
            % ScopeSettings.TriggerMode.values().length]), () -> true, CREAM,
            () -> Component.translatable("voltaic.scope.tip.trigger_mode"));
        y += 14;
        btn(x + 33, y, 9, "-", () -> change(s -> s.trigLevel -= trigStep(s)));
        btn(x + 92, y, 9, "+", () -> change(s -> s.trigLevel += trigStep(s)));
        btn(x + 104, y, 24, "0", () -> change(s -> s.trigLevel = 0));
    }

    private static double trigStep(ScopeSettings s) {
        int src = Math.max(0, s.trigSource);
        return ScopeSettings.scaleValue(s.scale[src]) / 4;
    }

    private boolean hasProbe(int ch) {
        OscilloscopeBlockEntity be = scope();
        return be != null && be.probe(ch) != null;
    }

    @Nullable
    private Component probeTip(int ch) {
        OscilloscopeBlockEntity be = scope();
        ScopeProbe p = be == null ? null : be.probe(ch);
        return p == null ? Component.translatable("voltaic.scope.tip.no_probe") : p.text();
    }

    private void change(java.util.function.Consumer<ScopeSettings> edit) {
        ScopeSettings s = settings();
        edit.accept(s);
        send(new ScopeActionPayload(pos, Action.SETTINGS, 0, s.save()));
    }

    private void action(Action a) {
        if (a == Action.RUN_STOP || a == Action.SINGLE) {
            pan = 0;
        }
        send(new ScopeActionPayload(pos, a));
    }

    private void send(ScopeActionPayload payload) {
        PacketDistributor.sendToServer(payload);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, 0.25f));
    }

    // ---- input ---------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (Btn b : buttons) {
                if (inside(mx, my, left + b.x, top + b.y, b.w, b.h)) {
                    b.action.run();
                    return true;
                }
            }
            if (inside(mx, my, left + GX, top + GY, GW, GH) && !settings().running) {
                dragStartX = mx;
                dragStartPan = pan;
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!Double.isNaN(dragStartX)) {
            double secondsPerPixel = settings().window() / GW;
            pan = Math.max(0, dragStartPan + (mx - dragStartX) * secondsPerPixel);
            pan = Math.min(pan, ScopeHistory.CAPACITY * ScopeHistory.DT);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragStartX = Double.NaN;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0) { // a sideways swipe
            return false;
        }
        int step = sy > 0 ? -1 : 1;
        if (inside(mx, my, left + GX, top + GY, GW, GH)) {
            change(s -> s.timebase = Mth.clamp(s.timebase + step, 0, ScopeSettings.TIMEBASES.length - 1));
            return true;
        }
        for (int c = 0; c < ScopeSettings.CHANNELS; c++) {
            if (inside(mx, my, left + PX, top + GY + 16 + c * 21, 128, 20)) {
                final int ch = c;
                change(s -> s.scale[ch] = Mth.clamp(s.scale[ch] + step, 0, ScopeSettings.SCALE_COUNT - 1));
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- drawing -------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        // brass case on dark wood, like Create's own panels
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, BRASS_DARK);
        g.fill(left - 1, top - 1, left + W + 1, top + H + 1, BRASS);
        g.fill(left, top, left + W, top + H, WOOD);
        g.fill(left + PX - 3, top + GY - 2, left + W - 3, top + H - 4, PANEL);
        g.fill(left + GX - 2, top + GY - 2, left + GX + GW + 2, top + GY + GH + 2, BRASS_DARK);
        g.fill(left + GX - 1, top + GY - 1, left + GX + GW + 1, top + GY + GH + 1, TUBE_EDGE);
        g.fill(left + GX, top + GY, left + GX + GW, top + GY + GH, ScopeColors.SCREEN);
        g.fill(left + GX - 2, top + GY + GH + 4, left + GX + GW + 2, top + H - 4, PANEL);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        OscilloscopeBlockEntity be = scope();
        if (be == null) {
            return;
        }
        ScopeSettings s = be.settings();
        boolean[] has = be.hasProbes();
        g.drawString(font, title, left + 6, top + 4, CREAM, false);

        double end = (s.running ? serverViewEnd : serverViewEnd - pan);
        int gx = left + GX, gy = top + GY, cy = gy + GH / 2;

        // graticule
        for (int i = 0; i <= ScopeSettings.DIVS_X; i++) {
            int x = gx + i * DIV;
            g.fill(x, gy, x + 1, gy + GH, i == ScopeSettings.DIVS_X / 2 ? 0xFF2F5A48 : 0xFF1E3A30);
        }
        for (int j = 0; j <= ScopeSettings.DIVS_Y; j++) {
            int y = gy + j * DIV;
            g.fill(gx, y, gx + GW, y + 1, j == ScopeSettings.DIVS_Y / 2 ? 0xFF2F5A48 : 0xFF1E3A30);
        }
        for (int i = 0; i < ScopeSettings.DIVS_X * 5; i++) { // minor ticks on the centre lines
            int x = gx + i * DIV / 5;
            g.fill(x, cy - 1, x + 1, cy + 2, 0xFF2F5A48);
        }
        for (int j = 0; j < ScopeSettings.DIVS_Y * 5; j++) {
            int y = gy + j * DIV / 5;
            g.fill(gx + GW / 2 - 1, y, gx + GW / 2 + 2, y + 1, 0xFF2F5A48);
        }

        g.enableScissor(gx, gy, gx + GW, gy + GH);
        for (int src = ScopeMath.MATH; src >= 0; src--) {
            if (!ScopeMath.enabled(s, src, has)) {
                continue;
            }
            boolean[] env = new boolean[GW];
            float[] tr = ScopeMath.trace(history, s, src, end, GW, env);
            int color = ScopeColors.trace(src);
            int band = (color & 0x00FFFFFF) | 0x50000000;
            for (int c = 0; c < GW; c++) {
                float lo = tr[c * 2], hi = tr[c * 2 + 1];
                if (Float.isNaN(lo)) {
                    continue;
                }
                int y0 = (int) Math.round(cy - hi * DIV), y1 = (int) Math.round(cy - lo * DIV);
                y0 = Mth.clamp(y0, gy - 1, gy + GH);
                y1 = Mth.clamp(Math.max(y1, y0), gy - 1, gy + GH);
                if (env[c]) {
                    // many cycles per pixel: a translucent band between the peaks, edges bright
                    g.fill(gx + c, y0, gx + c + 1, y1 + 1, band);
                    g.fill(gx + c, y0, gx + c + 1, y0 + 1, color);
                    g.fill(gx + c, y1, gx + c + 1, y1 + 1, color);
                } else {
                    g.fill(gx + c, y0, gx + c + 1, y1 + 1, color);
                }
            }
        }
        g.disableScissor();

        // ground markers on the left edge, trigger level on the right
        for (int c = 0; c < ScopeSettings.CHANNELS; c++) {
            if (s.on[c] && has[c]) {
                int y = Mth.clamp((int) Math.round(cy - s.offset[c] / 4.0 * DIV), gy, gy + GH - 1);
                g.fill(gx - 6, y - 3, gx - 1, y + 4, ScopeColors.trace(c));
                g.drawString(font, String.valueOf(c + 1), gx - 6 + 0, y - 3, 0xFF1B1209, false);
            }
        }
        boolean triggered = false;
        if (s.trigSource >= 0 && has[s.trigSource]) {
            double ty = cy - (s.trigLevel / ScopeMath.scale(s, s.trigSource) + s.offset[s.trigSource] / 4.0) * DIV;
            int y = Mth.clamp((int) Math.round(ty), gy, gy + GH - 1);
            int col = ScopeColors.trace(s.trigSource);
            g.fill(gx + GW + 1, y - 2, gx + GW + 3, y + 3, col);
            g.fill(gx + GW + 3, y - 1, gx + GW + 5, y + 2, col);
            triggered = s.running ? serverViewEnd < history.endTime() - 1e-9 : true;
            if (triggered) {
                double tx = gx + GW / 2.0 + pan * GW / s.window();
                if (tx <= gx + GW) {
                    g.drawString(font, "T", (int) tx - 2, gy - 9, col, false);
                }
            }
        }

        // status line on the tube
        String status = !s.running ? "STOP" : s.trigSource < 0 || !has[s.trigSource] ? "ROLL"
            : triggered ? "TRIG'D" : s.trigMode == ScopeSettings.TriggerMode.AUTO ? "AUTO" : "WAIT";
        int statusColor = !s.running ? 0xFFE06050 : status.equals("TRIG'D") ? 0xFF8FE07A : BRASS_LIGHT;
        g.drawString(font, status, gx + 3, gy + 3, statusColor, false);
        String tb = time(s.secondsPerDiv()) + "/div";
        g.drawString(font, tb, gx + GW - 3 - font.width(tb), gy + 3, CREAM, false);
        if (!s.running && pan > 0) {
            String back = "-" + time(pan);
            g.drawString(font, back, gx + GW - 3 - font.width(back), gy + GH - 11, ANDESITE, false);
        }
        boolean anyProbe = false;
        for (boolean b : has) {
            anyProbe |= b;
        }
        if (!anyProbe) {
            Component hint = Component.translatable("voltaic.scope.hint");
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(hint, GW - 40);
            for (int i = 0; i < lines.size(); i++) {
                g.drawCenteredString(font, lines.get(i), gx + GW / 2, cy - lines.size() * 5 + i * 10, ANDESITE);
            }
        }

        drawPanel(g, s, has, mouseX, mouseY);
        drawReadouts(g, s, has, end);
    }

    private void drawPanel(GuiGraphics g, ScopeSettings s, boolean[] has, int mouseX, int mouseY) {
        int x = left + PX, y = top + GY + 16;
        for (int c = 0; c < ScopeSettings.CHANNELS; c++) {
            OscilloscopeBlockEntity be = scope();
            ScopeProbe p = be == null ? null : be.probe(c);
            String unit = p == null ? "V" : p.kind().unit;
            String sc = Units.si(ScopeSettings.scaleValue(s.scale[c]), unit).replace(".0 ", " ");
            g.drawCenteredString(font, sc, x + 56, y + 2, has[c] ? CREAM : ANDESITE);
            Component label = p == null ? Component.translatable("voltaic.scope.empty") : p.text();
            String text = font.plainSubstrByWidth(label.getString(), 126);
            g.drawString(font, text, x + 1, y + 12, has[c] ? 0xFFB8A888 : 0xFF6E6458, false);
            y += 21;
        }
        String mathUnit = mathUnit(s);
        g.drawCenteredString(font, Units.si(ScopeSettings.scaleValue(s.mathScale), mathUnit).replace(".0 ", " "),
            x + 67, y + 2, s.math != ScopeSettings.MathMode.OFF ? CREAM : ANDESITE);
        y += 16;
        g.drawString(font, "TIME", x + 1, y + 2, ANDESITE, false);
        g.drawCenteredString(font, time(s.secondsPerDiv()), x + 67, y + 2, CREAM);
        y += 16;
        g.drawString(font, "TRIG", x + 1, y + 2, ANDESITE, false);
        y += 14;
        g.drawString(font, "LEVEL", x + 1, y + 2, ANDESITE, false);
        String lvlUnit = s.trigSource >= 0 && scope() != null && scope().probe(s.trigSource) != null
            ? scope().probe(s.trigSource).kind().unit : "V";
        g.drawCenteredString(font, Units.si(s.trigLevel, lvlUnit), x + 67, y + 2, CREAM);

        Component tip = null;
        for (Btn b : buttons) {
            int bx = left + b.x, by = top + b.y;
            boolean hover = inside(mouseX, mouseY, bx, by, b.w, b.h);
            boolean lit = b.lit.getAsBoolean();
            g.fill(bx, by, bx + b.w, by + b.h, hover ? BRASS_LIGHT : BRASS);
            g.fill(bx + 1, by + 1, bx + b.w, by + b.h, BRASS_DARK);
            g.fill(bx + 1, by + 1, bx + b.w - 1, by + b.h - 1, lit ? 0xFF5A3D24 : 0xFF2E1E10);
            String label = b.label.get();
            int color = lit ? b.color : (b.color == CREAM ? CREAM : ANDESITE);
            g.drawCenteredString(font, label, bx + b.w / 2, by + 2, color);
            if (hover && b.tip != null) {
                tip = b.tip.get();
            }
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    private String mathUnit(ScopeSettings s) {
        OscilloscopeBlockEntity be = scope();
        if (be == null || s.math == ScopeSettings.MathMode.OFF) {
            return "W";
        }
        ScopeProbe a = be.probe(s.math.a), b = be.probe(s.math.b);
        if (a == null || b == null) {
            return "W";
        }
        if (a.kind() != b.kind()) {
            return "W";
        }
        return a.kind() == ScopeProbe.Kind.VOLTAGE ? "V²" : "A²";
    }

    private void drawReadouts(GuiGraphics g, ScopeSettings s, boolean[] has, double end) {
        int x0 = left + GX + 2, y0 = top + GY + GH + 6;
        int colW = GW / 2;
        int ref = -1;
        for (int c = 0; c < ScopeSettings.CHANNELS; c++) {
            if (has[c]) {
                ref = c;
                break;
            }
        }
        OscilloscopeBlockEntity be = scope();
        ScopeMath.Measure[] ms = new ScopeMath.Measure[ScopeSettings.CHANNELS];
        for (int c = 0; c < ScopeSettings.CHANNELS; c++) {
            if (has[c]) {
                ms[c] = ScopeMath.measure(history, s, c, end);
            }
        }
        for (int c = 0; c < ScopeSettings.CHANNELS; c++) {
            int x = x0 + (c % 2) * colW, y = y0 + (c / 2) * 10;
            if (!has[c] || be == null) {
                continue;
            }
            String unit = be.probe(c).kind().unit;
            ScopeMath.Measure m = ms[c];
            String text;
            if (!m.valid()) {
                text = (c + 1) + ": " + Component.translatable("voltaic.scope.no_signal").getString();
            } else if (m.ac()) {
                text = (c + 1) + ": " + Units.si(m.rms(), unit) + "~";
                if (m.freq() > 0) {
                    text += String.format(Locale.ROOT, " %.1fHz", m.freq());
                }
                double ph = c != ref && ref >= 0 ? ScopeMath.phase(m, ms[ref]) : Double.NaN;
                if (!Double.isNaN(ph)) {
                    long deg = Math.round(ph);
                    text += " " + (deg > 0 ? "+" : "") + deg + "\u00B0";
                }
            } else if (m.max() - m.min() > Math.abs(m.mean()) * 0.02 + 1e-9) {
                text = (c + 1) + ": " + Units.si(m.mean(), unit) + " (" + Units.si(m.min(), "") + "\u2026"
                    + Units.si(m.max(), "") + ")";
            } else {
                text = (c + 1) + ": " + Units.si(m.mean(), unit) + " DC";
            }
            g.drawString(font, font.plainSubstrByWidth(text, colW - 4), x, y, ScopeColors.trace(c), false);
        }
        int y = y0 + 20;
        if (ScopeMath.enabled(s, ScopeMath.MATH, has) && be != null) {
            double p = ScopeMath.meanPower(history, s, end);
            ScopeMath.Measure ma = ms[s.math.a], mb = ms[s.math.b];
            double va = ma != null && mb != null && ma.valid() && mb.valid() ? ma.rms() * mb.rms() : Double.NaN;
            boolean vi = be.probe(s.math.a).kind() != be.probe(s.math.b).kind();
            String text;
            if (Double.isNaN(p)) {
                text = "M: " + Component.translatable("voltaic.scope.no_signal").getString();
            } else if (vi && !Double.isNaN(va) && va > 1e-9) {
                double pf = Mth.clamp(p / va, -1, 1);
                text = String.format(Locale.ROOT, "P %s  S %s  PF %.2f", Units.si(p, "W"), Units.si(va, "VA"), pf);
            } else {
                text = "M: " + Units.si(p, mathUnit(s)) + " avg";
            }
            g.drawString(font, font.plainSubstrByWidth(text, GW - 4), x0, y, ScopeColors.trace(ScopeMath.MATH), false);
        }
    }

    private static String time(double seconds) {
        if (seconds >= 1) {
            return String.format(Locale.ROOT, "%.0f s", seconds);
        }
        if (seconds >= 1e-3) {
            return String.format(Locale.ROOT, "%.0f ms", seconds * 1e3);
        }
        return String.format(Locale.ROOT, "%.0f µs", seconds * 1e6);
    }
}
