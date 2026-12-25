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

import com.mojang.blaze3d.platform.Window;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.client.gui.Trace;
import io.github.bernasdzn.voltaic.client.scope.ScopeColors;
import io.github.bernasdzn.voltaic.content.creative.CreativeKind;
import io.github.bernasdzn.voltaic.content.creative.CreativeParam;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.network.CreativeSourcePayload;
import io.github.bernasdzn.voltaic.solver.element.ElectronicLoad;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The front of a creative instrument: what it puts out on a tube (a load shows its I-V curve),
 * what it delivers now, a key for each choice and a knob for each value. A knob is dragged or
 * scrolled (shift: a decade or ten steps), the figures under it are clicked to type a value
 * ("2.2k", "50m", "10u").
 */
public class CreativeSourceScreen extends PanelScreen {
    private static final int W = 344, H = 236;
    private static final int TUBE_W = 190, TUBE_H = 76;
    /** The strip under the trace where the scales are written. */
    private static final int FOOT = 13;
    private static final int[] PHASES = {0xFFFF6A58, 0xFFF2D226, 0xFFE8E8E8};
    private static final int WRITING = 0xFF7FB8A0;

    private final BlockPos pos;
    private CompoundTag local;
    /** Show the local copy until this game tick: the server's echo takes a moment. */
    private long holdLocalUntil;
    private boolean unsent;

    public static void open(BlockPos pos) {
        Minecraft.getInstance().setScreen(new CreativeSourceScreen(pos));
    }

    protected CreativeSourceScreen(BlockPos pos) {
        super(Component.empty(), Front.VIOLET);
        this.pos = pos;
    }

    @Override
    public String guidePage() {
        return "bench/index";
    }

    @Override
    protected int scaleFor(Window w) {
        return whole(w, W + 4, H + 4);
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

    private CompoundTag settings() {
        CreativeSourceBlockEntity be = be();
        long now = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : 0;
        if (local == null || now > holdLocalUntil && be != null && !unsent) {
            local = be == null ? kind().defaults() : be.settings();
        }
        return local;
    }

    @Override
    public void tick() {
        send();
        if (be() == null || minecraft.player == null || minecraft.player.distanceToSqr(pos.getCenter()) > 10 * 10) {
            onClose();
        }
    }

    @Override
    public void removed() {
        stopTyping(true);
        send();
    }

    // ---- changing settings -------------------------------------------------------------

    /** A knob can go through many steps in a tick: the server hears of the last one. */
    private void send() {
        if (unsent) {
            unsent = false;
            PacketDistributor.sendToServer(new CreativeSourcePayload(pos, local));
        }
    }

    private void keep(CompoundTag s) {
        local = s;
        unsent = true;
        holdLocalUntil = (minecraft.level == null ? 0 : minecraft.level.getGameTime()) + 20;
    }

    private void set(CreativeParam p, double value) {
        CompoundTag s = settings().copy();
        s.putDouble(p.key(), p.clamp(value));
        keep(kind().sanitize(s));
    }

    private void step(CreativeParam p, int dir) {
        set(p, p.step(p.read(settings()), dir, hasShiftDown()));
    }

    // ---- drawing -------------------------------------------------------------------------

    @Override
    protected void draw() {
        CreativeSourceBlockEntity be = be();
        if (be == null) {
            return;
        }
        CreativeKind kind = kind();
        CompoundTag s = settings();
        boolean live = kind.live(s, be.isPowered());
        int x = (wide - W) / 2, y = (high - H) / 2;
        front(x, y, W, H, Component.translatable("block.voltaic." + kind.id()));
        new Key(this, "defaults", x + W - RAIL - 59, y + RAIL + 3, 17, 15).icon("reset")
            .tip(Component.translatable("voltaic.creative.defaults"), Component.translatable("voltaic.creative.defaults.tip"))
            .press(() -> keep(kind.defaults()));

        int ix = x + RAIL + 8, iy = y + RAIL + HEAD, inner = W - 2 * RAIL - 16;
        tube(ix + 7, iy + 7, TUBE_W, TUBE_H, () -> picture(kind, s, be, live, ix + 7, iy + 7));
        readings(kind, be, live, ix + TUBE_W + 14 + 6, iy, inner - TUBE_W - 14 - 6);
        choices(kind, s, live, ix, iy + TUBE_H + 14 + 6, inner);
        knobs(kind, s, ix, iy + TUBE_H + 14 + 6 + 18 + 6, inner);
    }

    /** What it delivers, or takes, at this moment. */
    private void readings(CreativeKind kind, CreativeSourceBlockEntity be, boolean live, int x, int y, int w) {
        boolean ac = be.isAlternating() && be.frequency() > 0;
        String[] values = {CreativeParam.si(be.voltage(), "V"), CreativeParam.si(be.current(), "A"),
            CreativeParam.si(Math.abs(be.power()), "W"), ac ? CreativeParam.si(be.frequency(), "Hz") : "- Hz"};
        int[] colours = {Ink.VOLTS, Ink.AMPS, Ink.WATTS, Ink.OTHER};
        String[] names = {"voltage", "current", "power", "frequency"};
        for (int i = 0; i < 4; i++) {
            int top = y + i * 23;
            reading(x, top, w, 21, values[i], true, live && (i < 3 || ac) ? colours[i] : Ink.alpha(colours[i], 0.35));
            tip(x, top, w, 21, Component.translatable("voltaic.creative.reading." + names[i]
                + (i == 3 ? "" : kind == CreativeKind.ELECTRONIC_LOAD ? ".in" : ".out")), null);
        }
    }

    private void choices(CreativeKind kind, CompoundTag s, boolean live, int x, int y, int w) {
        int right = x + w;
        for (CreativeParam p : kind.params()) {
            if (!p.isChoice()) {
                continue;
            }
            boolean output = p.key().equals("output");
            Component name = Component.translatable(p.translationKey());
            boolean worded = p.key().equals("sequence") || p.key().equals("mode");
            int kw = p.key().equals("sequence") ? 58 : worded ? 36 : 23;
            int whole = c.font.width(name) + 5 + p.choices().length * (kw + 1) + (output ? 13 : 0);
            int at = output ? right - whole : x;
            if (output) {
                lamp(at, y + 4, "green", live);
                tip(at, y + 4, 9, 9, Component.translatable(live ? "voltaic.creative.live" : "voltaic.creative.idle"), null);
                at += 13;
            }
            write(name, at, y + 5);
            tip(at, y + 3, c.font.width(name), 12, name, Component.translatable(p.translationKey() + ".tip"));
            at += c.font.width(name) + 5;
            int now = (int) p.read(s);
            for (int i = 0; i < p.choices().length; i++) {
                String choice = p.choices()[i];
                int value = i;
                Key key = new Key(this, p.key() + i, at, y, kw, 18).on(now == i);
                Component label = Component.translatable("voltaic.creative.choice." + choice);
                if (worded) {
                    key.label(p.key().equals("mode") ? choice.toUpperCase(Locale.ROOT) : choice.equals("abc") ? "L1 L2 L3" : "L1 L3 L2");
                } else {
                    key.icon(choice.equals("keyed") ? "key" : choice);
                }
                key.tip(label, Component.translatableWithFallback("voltaic.creative.choice." + choice + ".tip", ""));
                key.press(() -> set(p, value));
                at += kw + 1;
            }
        }
    }

    private void knobs(CreativeKind kind, CompoundTag s, int x, int y, int w) {
        List<CreativeParam> turned = new ArrayList<>();
        for (CreativeParam p : kind.params()) {
            if (!p.isChoice()) {
                turned.add(p);
            }
        }
        group(x, y, w, 72);
        int cell = Math.min(78, (w - 4) / turned.size());
        int at = x + (w - cell * turned.size()) / 2;
        for (CreativeParam p : turned) {
            boolean on = matters(kind, s, p);
            double value = p.read(s);
            Component name = Component.translatable(p.translationKey());
            String brief = p.translationKey() + ".short";
            if (c.font.width(name) > cell - 2 && Language.getInstance().has(brief)) {
                name = Component.translatable(brief);
            }
            int middle = at + cell / 2;
            writeCentred(name, middle, y + 5, on ? front.ink : front.faint);
            tip(at, y + 3, cell, 46, Component.translatable(p.translationKey()), Component.translatable(p.translationKey() + ".tip"));
            knob(p.key(), middle, y + 32, false, turn(p, value), false, on, n -> step(p, n), () -> set(p, p.def()));
            int ww = Math.min(cell - 2, 58);
            number(p.key() + "#", middle - ww / 2, y + 52, ww, 16, p.format(value), false, Ink.VOLTS, on, p.format(value).replace(" ", ""),
                text -> {
                    double v = CreativeParam.parse(text, p.unit());
                    if (!Double.isNaN(v)) {
                        set(p, v);
                    }
                }, n -> step(p, n));
            tip(middle - ww / 2, y + 52, ww, 16, Component.translatable("voltaic.creative.type"), null);
            at += cell;
        }
    }

    /** Where a value's knob stands, 0 to 1. */
    private static double turn(CreativeParam p, double v) {
        return switch (p.kind()) {
            case LOG -> Math.log(v / p.min()) / Math.log(p.max() / p.min());
            case SIGNED_LOG -> v == 0 ? 0.5
                : 0.5 + Math.signum(v) * (0.03 + 0.47 * Math.log(Math.abs(v) / p.min()) / Math.log(p.max() / p.min()));
            default -> (v - p.min()) / (p.max() - p.min());
        };
    }

    /** Whether a setting does anything with the wave or the mode chosen; the others are dull. */
    private static boolean matters(CreativeKind kind, CompoundTag s, CreativeParam p) {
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

    // ---- the tube ------------------------------------------------------------------------

    private void picture(CreativeKind kind, CompoundTag s, CreativeSourceBlockEntity be, boolean live, int x, int y) {
        int h = TUBE_H - FOOT;
        for (int i = 1; i < 10; i++) {
            c.fill(x + i * TUBE_W / 10, y, 1, h, ScopeColors.GRID);
        }
        for (int j = 1; j < 4; j++) {
            c.fill(x, y + j * h / 4, TUBE_W, 1, ScopeColors.GRID);
        }
        c.fill(x, y + h, TUBE_W, 1, ScopeColors.GRID_MAJOR);
        String scales;
        if (kind == CreativeKind.ELECTRONIC_LOAD) {
            scales = loadCurve(kind, s, be, live, x, y, h);
        } else if (kind == CreativeKind.THREE_PHASE_SOURCE) {
            scales = threePhases(kind, s, live, x, y, h);
        } else {
            scales = wave(kind, s, live, x, y, h);
        }
        Component said = null;
        int colour = WRITING;
        if (be.isLimiting()) {
            said = Component.translatable("voltaic.creative.limiting");
            colour = Ink.BAD;
        } else if (be.speed() < 0.95f) {
            said = Component.translatable("voltaic.creative.slow");
            colour = Ink.WARN;
        } else if (!live) {
            said = Component.translatable("voltaic.creative.idle");
        }
        int fy = y + h + 3;
        c.text(scales, x + TUBE_W - 6 - c.font.width(scales), fy, WRITING);
        if (said != null) {
            c.text(c.fit(said, TUBE_W - 16 - c.font.width(scales)), x + 6, fy, colour);
        } else if (kind == CreativeKind.THREE_PHASE_SOURCE) {
            for (int k = 0; k < 3; k++) {
                c.text("L" + (k + 1), x + 6 + k * 15, fy, PHASES[k]);
            }
        }
    }

    private String threePhases(CreativeKind kind, CompoundTag s, boolean live, int x, int y, int h) {
        double f = kind.get(s, "frequency");
        double phase = Math.toRadians(kind.get(s, "phase"));
        boolean reversed = kind.choiceOf(s, "sequence") == 1;
        double peak = Math.sqrt(2) * kind.get(s, "line_voltage") / Math.sqrt(3);
        zero(x, y, h, -peak * 1.15, peak * 1.15);
        for (int k = 0; k < 3; k++) {
            double shift = (reversed ? 1 : -1) * k * 2 * Math.PI / 3;
            Waveform w = Waveform.sineRms(peak / Math.sqrt(2), f, phase + shift);
            beam(w::value, 2 / f, -peak * 1.15, peak * 1.15, PHASES[k], live, x, y, h);
        }
        return CreativeParam.si(peak, "V") + "p  " + CreativeParam.si(2 / f / 10, "s") + "/div";
    }

    private String wave(CreativeKind kind, CompoundTag s, boolean live, int x, int y, int h) {
        Waveform w = kind.waveform(s);
        double window;
        if (!w.isAlternating()) {
            window = 1;
        } else if (w.modulation != Waveform.Modulation.NONE && w.modFrequency > 0) {
            window = 2 / w.modFrequency;
        } else {
            window = 2 / w.frequency;
        }
        double lo = 0, hi = 0;
        for (int i = 0; i <= 400; i++) {
            double v = w.value(window * i / 400);
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        double span = Math.max(hi - lo, 1e-9);
        String unit = kind == CreativeKind.CURRENT_SOURCE ? "A" : "V";
        zero(x, y, h, lo - span * 0.14, hi + span * 0.14);
        beam(w::value, window, lo - span * 0.14, hi + span * 0.14, ScopeColors.trace(0), live, x, y, h);
        String peak = CreativeParam.si(Math.abs(hi) >= Math.abs(lo) ? hi : lo, unit);
        return w.isAlternating() ? peak + "p  " + CreativeParam.si(window / 10, "s") + "/div" : peak + " DC";
    }

    private void zero(int x, int y, int h, double lo, double hi) {
        c.fill(x, y + (int) Math.round(h * hi / (hi - lo)), TUBE_W, 1, ScopeColors.GRID_MAJOR);
    }

    private void beam(DoubleUnaryOperator value, double window, double lo, double hi, int color, boolean live, int x, int y, int h) {
        Trace.of(value, window, TUBE_W * 2).draw(c, x, y, TUBE_W, h, lo, hi, color, live ? 1 : 0.35, live);
    }

    /** The load's current against its voltage, with where it is working now. */
    private String loadCurve(CreativeKind kind, CompoundTag s, CreativeSourceBlockEntity be, boolean live, int x, int y, int h) {
        int mode = kind.choiceOf(s, "mode");
        double r = kind.get(s, "resistance"), set = kind.get(s, "current"), p = kind.get(s, "power");
        double vMost = Math.max(be.voltage() * 1.5, switch (mode) {
            case 0 -> Math.max(1, r);
            case 1 -> 4;
            default -> Math.max(4, Math.sqrt(p * 10));
        });
        DoubleUnaryOperator amps = v -> switch (mode) {
            case 0 -> v / r;
            case 1 -> set * Math.tanh(v / ElectronicLoad.KNEE_VOLTS);
            default -> p * v / Math.max(v * v, ElectronicLoad.MIN_VOLTS * ElectronicLoad.MIN_VOLTS);
        };
        double iMost = Math.max(1e-9, be.current());
        for (int i = 1; i <= 200; i++) {
            iMost = Math.max(iMost, amps.applyAsDouble(vMost * i / 200));
        }
        iMost *= 1.15;
        Trace.of(amps, vMost, TUBE_W * 2).draw(c, x, y, TUBE_W, h, 0, iMost, ScopeColors.trace(1), live ? 1 : 0.35, false);
        if (live && be.voltage() > 0) {
            int px = x + (int) Math.round(be.voltage() / vMost * TUBE_W), py = y + h - (int) Math.round(be.current() / iMost * h);
            c.fill(px, y, 1, h, 0x50F7CB6C);
            c.fill(x, py, TUBE_W, 1, 0x50F7CB6C);
            c.fill(px - 2, py - 1, 5, 3, ScopeColors.trace(0));
            c.fill(px - 1, py - 2, 3, 5, ScopeColors.trace(0));
        }
        return Component.translatable("voltaic.creative.load_scales", CreativeParam.si(iMost, "A"), CreativeParam.si(vMost, "V")).getString();
    }
}
