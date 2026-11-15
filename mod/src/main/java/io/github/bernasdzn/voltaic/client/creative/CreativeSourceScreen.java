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
package io.github.bernasdzn.voltaic.client.creative;

import io.github.bernasdzn.voltaic.client.scope.ScopeColors;
import io.github.bernasdzn.voltaic.content.creative.CreativeKind;
import io.github.bernasdzn.voltaic.content.creative.CreativeParam;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.network.CreativeSourcePayload;
import io.github.bernasdzn.voltaic.solver.element.ElectronicLoad;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * A creative instrument's panel: a live preview of what it puts out (the waveform, or the load's
 * I-V curve), its readings, and a row per setting. Click - or + to step (shift: a decade or ten
 * steps), scroll over a row to do the same, click a number to type one ("2.2k", "50m", "10u").
 */
public class CreativeSourceScreen extends Screen {
    private static final int W = 240;
    private static final int ROW = 15;
    private static final int PREVIEW_X = 6, PREVIEW_Y = 16, PREVIEW_W = W - 12, PREVIEW_H = 52;
    private static final int READ_Y = PREVIEW_Y + PREVIEW_H + 4;
    private static final int ROWS_Y = READ_Y + 24;
    private static final int MINUS_X = 124, VALUE_X = 137, VALUE_W = 82, PLUS_X = VALUE_X + VALUE_W + 2;

    // Create's palette, as on the oscilloscope
    private static final int WOOD = 0xFF3A2411;
    private static final int BRASS = 0xFFCEA05A;
    private static final int BRASS_LIGHT = 0xFFF7CB6C;
    private static final int BRASS_DARK = 0xFF724731;
    private static final int CREAM = 0xFFF3E9C6;
    private static final int ANDESITE = 0xFF828784;
    private static final int PANEL = 0xFF4A3220;
    private static final int CREATIVE = 0xFFC69ADF;
    private static final int[] PHASE_COLORS = {0xFFFF5A4A, 0xFFF2D226, 0xFFE8E8E8};

    private final BlockPos pos;
    private CompoundTag local;
    /** Show the local copy until this game tick (the server's echo takes a moment). */
    private long holdLocalUntil;
    private int left;
    private int top;
    private int height;
    @Nullable
    private EditBox editor;
    private int editing = -1;

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new CreativeSourceScreen(pos));
    }

    protected CreativeSourceScreen(BlockPos pos) {
        super(Component.empty());
        this.pos = pos;
    }

    @Nullable
    private CreativeSourceBlockEntity be() {
        return minecraft != null && minecraft.level != null
            && minecraft.level.getBlockEntity(pos) instanceof CreativeSourceBlockEntity be ? be : null;
    }

    private CreativeKind kind() {
        CreativeSourceBlockEntity be = be();
        return be == null ? CreativeKind.DC_SOURCE : be.kind();
    }

    private List<CreativeParam> params() {
        return kind().params();
    }

    private CompoundTag settings() {
        CreativeSourceBlockEntity be = be();
        long now = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
        if (local == null || now > holdLocalUntil && be != null && editing < 0) {
            local = be == null ? kind().defaults() : be.settings();
        }
        return local;
    }

    @Override
    protected void init() {
        height = ROWS_Y + params().size() * ROW + 36;
        left = (width - W) / 2;
        top = (super.height - height) / 2;
        stopEditing(false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (be() == null || minecraft.player == null || minecraft.player.distanceToSqr(pos.getCenter()) > 10 * 10) {
            onClose();
        }
    }

    // ---- changing settings -------------------------------------------------------------

    private void set(CreativeParam p, double value) {
        CompoundTag s = settings().copy();
        s.putDouble(p.key(), p.clamp(value));
        local = kind().sanitize(s);
        holdLocalUntil = (minecraft.level == null ? 0 : minecraft.level.getGameTime()) + 20;
        PacketDistributor.sendToServer(new CreativeSourcePayload(pos, local));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f, 0.25f));
    }

    private void step(int row, int dir) {
        CreativeParam p = params().get(row);
        set(p, p.step(p.read(settings()), dir, hasShiftDown()));
    }

    private void startEditing(int row) {
        stopEditing(true);
        CreativeParam p = params().get(row);
        editing = row;
        editor = new EditBox(font, left + VALUE_X + 1, top + ROWS_Y + row * ROW + 1, VALUE_W - 2, ROW - 3,
            Component.translatable(p.translationKey()));
        editor.setBordered(false);
        editor.setTextColor(BRASS_LIGHT);
        editor.setValue(trimmed(p.format(p.read(settings()))));
        editor.setFocused(true);
        editor.moveCursorToEnd(false);
        editor.setHighlightPos(0);
        addRenderableWidget(editor);
        setFocused(editor);
    }

    private static String trimmed(String text) {
        return text.replace(" ", "");
    }

    private void stopEditing(boolean commit) {
        if (editor != null) {
            if (commit && editing >= 0 && editing < params().size()) {
                CreativeParam p = params().get(editing);
                double v = CreativeParam.parse(editor.getValue(), p.unit());
                if (!Double.isNaN(v)) {
                    set(p, v);
                }
            }
            removeWidget(editor);
        }
        editor = null;
        editing = -1;
    }

    // ---- input ---------------------------------------------------------------------------

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (editor != null) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                stopEditing(true);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                stopEditing(false);
                return true;
            }
            return editor.keyPressed(key, scan, mods) || editor.canConsumeInput() || super.keyPressed(key, scan, mods);
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) {
            return super.mouseClicked(mx, my, button);
        }
        if (editor != null && !inside(mx, my, editor.getX(), editor.getY(), editor.getWidth(), editor.getHeight())) {
            stopEditing(true);
        }
        List<CreativeParam> params = params();
        for (int r = 0; r < params.size(); r++) {
            int y = top + ROWS_Y + r * ROW;
            CreativeParam p = params.get(r);
            if (inside(mx, my, left + MINUS_X, y, 11, ROW - 2)) {
                step(r, -1);
                return true;
            }
            if (inside(mx, my, left + PLUS_X, y, 11, ROW - 2)) {
                step(r, 1);
                return true;
            }
            if (inside(mx, my, left + VALUE_X, y, VALUE_W, ROW - 2)) {
                if (p.isChoice()) {
                    step(r, 1);
                } else if (editing != r) {
                    startEditing(r);
                }
                return true;
            }
        }
        int by = top + height - 16;
        if (inside(mx, my, left + W - 66, by, 60, 12)) {
            CompoundTag d = kind().defaults();
            local = d;
            holdLocalUntil = minecraft.level.getGameTime() + 20;
            PacketDistributor.sendToServer(new CreativeSourcePayload(pos, d));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.2f, 0.25f));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0) {
            return false;
        }
        for (int r = 0; r < params().size(); r++) {
            if (inside(mx, my, left + 4, top + ROWS_Y + r * ROW, W - 8, ROW - 1)) {
                if (editing == r) {
                    stopEditing(false);
                }
                step(r, sy > 0 ? 1 : -1);
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- drawing -------------------------------------------------------------------------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        // creative casing violet rim on Create's brass and dark wood
        g.fill(left - 3, top - 3, left + W + 3, top + height + 3, 0xFF5B3A78);
        g.fill(left - 2, top - 2, left + W + 2, top + height + 2, BRASS_DARK);
        g.fill(left - 1, top - 1, left + W + 1, top + height + 1, BRASS);
        g.fill(left, top, left + W, top + height, WOOD);
        g.fill(left + PREVIEW_X - 2, top + PREVIEW_Y - 2, left + PREVIEW_X + PREVIEW_W + 2,
            top + PREVIEW_Y + PREVIEW_H + 2, BRASS_DARK);
        g.fill(left + PREVIEW_X, top + PREVIEW_Y, left + PREVIEW_X + PREVIEW_W, top + PREVIEW_Y + PREVIEW_H,
            ScopeColors.SCREEN);
        g.fill(left + 4, top + ROWS_Y - 3, left + W - 4, top + ROWS_Y + params().size() * ROW, PANEL);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        CreativeSourceBlockEntity be = be();
        if (be == null) {
            return;
        }
        CreativeKind kind = kind();
        CompoundTag s = settings();
        g.drawString(font, Component.translatable("block.voltaic." + kind.id()), left + 6, top + 4, CREATIVE, false);
        boolean live = kind.live(s, be.isPowered());
        Component state = Component.translatable(live ? "voltaic.creative.live" : "voltaic.creative.idle");
        g.drawString(font, state, left + W - 6 - font.width(state), top + 4, live ? 0xFF8FE07A : ANDESITE, false);

        drawPreview(g, kind, s, be, live);
        drawReadouts(g, kind, s, be);

        List<CreativeParam> params = params();
        Component tip = null;
        for (int r = 0; r < params.size(); r++) {
            CreativeParam p = params.get(r);
            int y = top + ROWS_Y + r * ROW;
            boolean hover = inside(mouseX, mouseY, left + 4, y, W - 8, ROW - 1);
            if (hover) {
                g.fill(left + 4, y - 1, left + W - 4, y + ROW - 2, 0x22F3E9C6);
            }
            g.drawString(font, Component.translatable(p.translationKey()), left + 9, y + 2,
                relevant(kind, s, p) ? CREAM : ANDESITE, false);
            button(g, left + MINUS_X, y, p.isChoice() ? "<" : "-", mouseX, mouseY);
            button(g, left + PLUS_X, y, p.isChoice() ? ">" : "+", mouseX, mouseY);
            g.fill(left + VALUE_X, y, left + VALUE_X + VALUE_W, y + ROW - 2, 0xFF1B1209);
            if (editing != r) {
                String text = p.isChoice()
                    ? Component.translatable("voltaic.creative.choice." + p.choices()[(int) p.read(s)]).getString()
                    : p.format(p.read(s));
                text = font.plainSubstrByWidth(text, VALUE_W - 4);
                g.drawCenteredString(font, text, left + VALUE_X + VALUE_W / 2, y + 2,
                    p.isChoice() ? CREAM : BRASS_LIGHT);
            }
            if (hover && inside(mouseX, mouseY, left + 4, y, MINUS_X - 6, ROW - 1)) {
                tip = Component.translatable(p.translationKey() + ".tip");
            }
        }
        int by = top + height - 16;
        boolean hoverDefaults = inside(mouseX, mouseY, left + W - 66, by, 60, 12);
        g.fill(left + W - 66, by, left + W - 6, by + 12, hoverDefaults ? BRASS : BRASS_DARK);
        g.drawCenteredString(font, Component.translatable("voltaic.creative.defaults"), left + W - 36, by + 2, CREAM);
        List<net.minecraft.util.FormattedCharSequence> hint = font.split(Component.translatable("voltaic.creative.hint"),
            W - 80);
        for (int i = 0; i < Math.min(2, hint.size()); i++) {
            g.drawString(font, hint.get(i), left + 6, by - 9 + i * 10, 0xFF8A7A62, false);
        }
        if (tip != null) {
            g.renderTooltip(font, font.split(tip, 200), mouseX, mouseY);
        }
    }

    /** Settings that matter for the current mode or wave read bright; the rest dim. */
    private static boolean relevant(CreativeKind kind, CompoundTag s, CreativeParam p) {
        return switch (kind) {
            case FUNCTION_GENERATOR -> !p.key().equals("duty") || kind.choiceOf(s, "wave") != 0
                && kind.choiceOf(s, "wave") != 3;
            case ELECTRONIC_LOAD -> switch (p.key()) {
                case "resistance" -> kind.choiceOf(s, "mode") == 0;
                case "current" -> kind.choiceOf(s, "mode") == 1;
                case "power" -> kind.choiceOf(s, "mode") == 2;
                default -> true;
            };
            case RF_GENERATOR -> switch (p.key()) {
                case "mod_frequency" -> kind.choiceOf(s, "modulation") != 0;
                case "depth" -> kind.choiceOf(s, "modulation") == 1;
                case "deviation" -> kind.choiceOf(s, "modulation") == 2;
                default -> true;
            };
            default -> true;
        };
    }

    private void button(GuiGraphics g, int x, int y, String label, int mx, int my) {
        boolean hover = inside(mx, my, x, y, 11, ROW - 2);
        g.fill(x, y, x + 11, y + ROW - 2, hover ? BRASS : BRASS_DARK);
        g.drawCenteredString(font, label, x + 6, y + 2, CREAM);
    }

    private void drawReadouts(GuiGraphics g, CreativeKind kind, CompoundTag s, CreativeSourceBlockEntity be) {
        int x = left + 6, y = top + READ_Y;
        String line = CreativeParam.si(be.voltage(), "V") + "   " + CreativeParam.si(be.current(), "A") + "   "
            + CreativeParam.si(Math.abs(be.power()), "W");
        if (be.isAlternating() && be.frequency() > 0) {
            line += "   " + CreativeParam.si(be.frequency(), "Hz");
        }
        g.drawString(font, Component.translatable(kind == CreativeKind.ELECTRONIC_LOAD
            ? "voltaic.creative.reading_in" : "voltaic.creative.reading_out", line), x, y, CREAM, false);
        Component warn = null;
        if (be.isLimiting()) {
            warn = Component.translatable("voltaic.creative.limiting");
        } else if (be.speed() < 0.95f) {
            warn = Component.translatable("voltaic.creative.slow", String.format(Locale.ROOT, "%.0f",
                be.speed() * 100));
        } else if (kind.fastestFrequency(s) > 2000) {
            warn = Component.translatable("voltaic.creative.fast");
        }
        if (warn != null) {
            g.drawString(font, warn, x, y + 10, be.isLimiting() || be.speed() < 0.95f ? 0xFFE06050 : 0xFFB8A888,
                false);
        }
    }

    // ---- preview -------------------------------------------------------------------------

    private void drawPreview(GuiGraphics g, CreativeKind kind, CompoundTag s, CreativeSourceBlockEntity be,
                             boolean live) {
        int gx = left + PREVIEW_X, gy = top + PREVIEW_Y;
        for (int i = 1; i < 8; i++) {
            int x = gx + i * PREVIEW_W / 8;
            g.fill(x, gy, x + 1, gy + PREVIEW_H, ScopeColors.GRID);
        }
        for (int j = 1; j < 4; j++) {
            int y = gy + j * PREVIEW_H / 4;
            g.fill(gx, y, gx + PREVIEW_W, y + 1, ScopeColors.GRID);
        }
        g.enableScissor(gx, gy, gx + PREVIEW_W, gy + PREVIEW_H);
        if (kind == CreativeKind.ELECTRONIC_LOAD) {
            drawLoadCurve(g, kind, s, be, live, gx, gy);
        } else if (kind == CreativeKind.THREE_PHASE_SOURCE) {
            double f = kind.get(s, "frequency");
            double phase = Math.toRadians(kind.get(s, "phase"));
            boolean reversed = kind.choiceOf(s, "sequence") == 1;
            double peak = Math.sqrt(2) * kind.get(s, "line_voltage") / Math.sqrt(3);
            for (int k = 0; k < 3; k++) {
                double shift = (reversed ? 1 : -1) * k * 2 * Math.PI / 3;
                Waveform w = Waveform.sineRms(peak / Math.sqrt(2), f, phase + shift);
                trace(g, w, 2 / f, -peak * 1.15, peak * 1.15, dim(PHASE_COLORS[k], live), gx, gy);
            }
            label(g, CreativeParam.si(peak, "V") + " pk", gx, gy);
        } else {
            Waveform w = kind.waveform(s);
            double window;
            if (!w.isAlternating()) {
                window = 1;
            } else if (w.modulation != Waveform.Modulation.NONE && w.modFrequency > 0) {
                window = 2 / w.modFrequency;
            } else {
                window = 2 / w.frequency;
            }
            double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
            for (int i = 0; i <= 400; i++) {
                double v = w.value(window * i / 400);
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
            lo = Math.min(lo, 0);
            hi = Math.max(hi, 0);
            double span = Math.max(hi - lo, 1e-9);
            String unit = kind == CreativeKind.CURRENT_SOURCE ? "A" : "V";
            trace(g, w, window, lo - span * 0.12, hi + span * 0.12, dim(ScopeColors.trace(0), live), gx, gy);
            label(g, CreativeParam.si(Math.max(Math.abs(hi), Math.abs(lo)), unit) + " pk   "
                + (w.isAlternating() ? CreativeParam.si(window / 8, "s") + "/div" : "DC"), gx, gy);
        }
        g.disableScissor();
    }

    private static int dim(int color, boolean live) {
        return live ? color : (color & 0x00FFFFFF) | 0x66000000;
    }

    private void label(GuiGraphics g, String text, int gx, int gy) {
        g.drawString(font, text, gx + PREVIEW_W - 3 - font.width(text), gy + PREVIEW_H - 10, 0xFF6E8A7A, false);
    }

    /** Draws {@code w} over {@code window} seconds as min-max columns, so a fast carrier shows as a band. */
    private void trace(GuiGraphics g, Waveform w, double window, double lo, double hi, int color, int gx, int gy) {
        double scale = (PREVIEW_H - 2) / (hi - lo);
        int zero = gy + PREVIEW_H - 1 - (int) Math.round((0 - lo) * scale);
        g.fill(gx, zero, gx + PREVIEW_W, zero + 1, ScopeColors.GRID_MAJOR);
        int prevY = Integer.MIN_VALUE;
        int sub = 12;
        for (int c = 0; c < PREVIEW_W; c++) {
            double cmin = Double.POSITIVE_INFINITY, cmax = Double.NEGATIVE_INFINITY;
            for (int k = 0; k <= sub; k++) {
                double v = w.value(window * (c + (double) k / sub) / PREVIEW_W);
                cmin = Math.min(cmin, v);
                cmax = Math.max(cmax, v);
            }
            int y0 = gy + PREVIEW_H - 1 - (int) Math.round((cmax - lo) * scale);
            int y1 = gy + PREVIEW_H - 1 - (int) Math.round((cmin - lo) * scale);
            if (prevY != Integer.MIN_VALUE) {
                y0 = Math.min(y0, prevY);
                y1 = Math.max(y1, prevY);
            }
            g.fill(gx + c, Mth.clamp(y0, gy, gy + PREVIEW_H - 1), gx + c + 1,
                Mth.clamp(y1, gy, gy + PREVIEW_H - 1) + 1, color);
            prevY = (y0 + y1) / 2;
        }
    }

    /** The load's current against voltage, with where it is working now. */
    private void drawLoadCurve(GuiGraphics g, CreativeKind kind, CompoundTag s, CreativeSourceBlockEntity be,
                               boolean live, int gx, int gy) {
        int mode = kind.choiceOf(s, "mode");
        double r = kind.get(s, "resistance"), iSet = kind.get(s, "current"), p = kind.get(s, "power");
        double vMax = Math.max(be.voltage() * 1.5, switch (mode) {
            case 0 -> Math.max(1, r * 1.0);
            case 1 -> 4;
            default -> Math.max(4, Math.sqrt(p * 10));
        });
        double[] is = new double[PREVIEW_W];
        double iMax = 1e-9;
        for (int c = 0; c < PREVIEW_W; c++) {
            double v = vMax * (c + 1) / PREVIEW_W;
            double i = switch (mode) {
                case 0 -> v / r;
                case 1 -> iSet * Math.tanh(v / ElectronicLoad.KNEE_VOLTS);
                default -> p * v / Math.max(v * v, ElectronicLoad.MIN_VOLTS * ElectronicLoad.MIN_VOLTS);
            };
            is[c] = i;
            iMax = Math.max(iMax, i);
        }
        iMax = Math.max(iMax, be.current()) * 1.15;
        int color = dim(ScopeColors.trace(1), live);
        int prev = Integer.MIN_VALUE;
        for (int c = 0; c < PREVIEW_W; c++) {
            int y = gy + PREVIEW_H - 1 - (int) Math.round(is[c] / iMax * (PREVIEW_H - 2));
            int a = prev == Integer.MIN_VALUE ? y : Math.min(prev, y), b = prev == Integer.MIN_VALUE ? y : Math.max(prev, y);
            g.fill(gx + c, Mth.clamp(a, gy, gy + PREVIEW_H - 1), gx + c + 1, Mth.clamp(b, gy, gy + PREVIEW_H - 1) + 1,
                color);
            prev = y;
        }
        if (live && be.voltage() > 0) {
            int x = gx + (int) Math.round(be.voltage() / vMax * PREVIEW_W);
            int y = gy + PREVIEW_H - 1 - (int) Math.round(be.current() / iMax * (PREVIEW_H - 2));
            g.fill(x - 2, y - 2, x + 3, y + 3, ScopeColors.trace(0));
        }
        g.drawString(font, "I", gx + 3, gy + 3, 0xFF6E8A7A, false);
        label(g, "V → " + CreativeParam.si(vMax, "V"), gx, gy);
    }
}
