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
package io.github.bernasdzn.voltaic.client.control;

import com.mojang.blaze3d.platform.Window;
import com.mojang.math.Axis;
import io.github.bernasdzn.voltaic.client.gui.Front;
import io.github.bernasdzn.voltaic.client.gui.Ink;
import io.github.bernasdzn.voltaic.client.gui.Key;
import io.github.bernasdzn.voltaic.client.gui.PanelScreen;
import io.github.bernasdzn.voltaic.client.gui.Scroll;
import io.github.bernasdzn.voltaic.client.gui.Spot;
import io.github.bernasdzn.voltaic.content.control.ControlCabinetBlockEntity;
import io.github.bernasdzn.voltaic.content.control.ControlView;
import io.github.bernasdzn.voltaic.content.control.ControlView.Unit;
import io.github.bernasdzn.voltaic.content.control.Entry;
import io.github.bernasdzn.voltaic.content.control.Outpost;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.network.ControlOrderPayload;
import io.github.bernasdzn.voltaic.network.ControlOrderPayload.What;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * The control cabinet's front, opened up: the same drawing as on the board, to move and zoom, the station that is chosen with its
 * readings, name and knobs, and the log underneath.
 */
public class ControlRoomScreen extends PanelScreen {
    private static final int SIDE = 158, LOG = 58, ROW = 10;
    private static final double CLOSEST = 2;

    private final BlockPos pos;
    private final Scroll log = new Scroll();
    /** How the drawing lies in its window: units there to pixels here, and its corner. Null scale: it fits itself. */
    private double zoom, shiftX, shiftY;
    private boolean moved, dragging;
    /** A knob that has just been turned here, until the station says the same. */
    private int turning, turnedTo;
    private long trusted;

    public static void open(ControlCabinetBlockEntity be) {
        Minecraft.getInstance().setScreen(new ControlRoomScreen(be.getBlockPos()));
    }

    private ControlRoomScreen(BlockPos pos) {
        super(Component.translatable("block.voltaic.control_cabinet"), Front.BRASS);
        this.pos = pos;
    }

    @Override
    public String guidePage() {
        return "power/control_cabinet";
    }

    @Override
    protected int scaleFor(Window w) {
        return filling(w);
    }

    @Nullable
    private ControlCabinetBlockEntity be() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof ControlCabinetBlockEntity be ? be : null;
    }

    @Override
    public void tick() {
        if (be() == null || minecraft.player == null || minecraft.player.distanceToSqr(pos.getCenter()) > 10 * 10) {
            onClose();
        }
    }

    @Override
    public void removed() {
        stopTyping(true);
    }

    private void tell(What what, int station, int value) {
        tell(what, station, value, "");
    }

    private void tell(What what, int station, int value, String text) {
        PacketDistributor.sendToServer(new ControlOrderPayload(pos, what, station, value, text));
    }

    private static Component words(String key, Object... args) {
        return Component.translatable("voltaic.control." + key, args);
    }

    // ---- the whole front -------------------------------------------------------------------------

    @Override
    protected void draw() {
        ControlCabinetBlockEntity be = be();
        if (be == null) {
            return;
        }
        ControlView view = be.view();
        int w = Math.min(wide - 6, 640), h = Math.min(high - 6, 372), x = (wide - w) / 2, y = (high - h) / 2;
        front(x, y, w, h, title);
        int left = x + RAIL + 6, top = y + RAIL + HEAD + 2, right = x + w - RAIL - 6, bottom = y + h - RAIL - 6;
        state(view, x + RAIL + 24 + c.font.width(title), y + RAIL + 6, x + w - RAIL - 46);
        int dw = right - left - SIDE - 6, dh = bottom - top - LOG - 6;
        sheet(view, left, top, dw, dh);
        log(view, left, bottom - LOG, dw, LOG);
        Unit u = view.unit(view.selected());
        int sx = right - SIDE;
        int room = roomHeight();
        if (u == null) {
            group(sx, top, SIDE, bottom - top - room - 4);
            int ty = top + 10;
            for (FormattedCharSequence line : c.wrap(words(view.units().isEmpty() ? "none" : "choose"), SIDE - 18)) {
                write(line, sx + 9, ty, front.ink);
                ty += 10;
            }
        } else {
            station(view, u, sx, top, SIDE, bottom - top - room - 4);
        }
        room(view, sx, bottom - room, SIDE, room);
    }

    /** One line in the head: how the room itself does. */
    private void state(ControlView view, int x, int y, int to) {
        Component s = switch (view.status()) {
            case OFF -> words(view.overVolts() ? "state.over_volts" : "state.off");
            case SHORTED -> words("state.shorted");
            case ALONE -> words("state.alone");
            case RUNNING -> view.onMains() ? words("state.running", view.units().stream().filter(Unit::heard).count(), String.format(Locale.ROOT, "%.1f", view.round()))
                : words("on_battery", Math.round(100 * view.reserve()));
        };
        lamp(x, y - 1, switch (view.status()) {
            case OFF, SHORTED -> "red";
            case ALONE -> "amber";
            case RUNNING -> view.onMains() ? "green" : "amber";
        }, view.isOn() || view.overVolts());
        write(c.fit(s, Math.max(20, to - x - 14)), x + 13, y, front.faint);
    }

    // ---- the drawing ----------------------------------------------------------------------------------

    private void sheet(ControlView view, int x, int y, int w, int h) {
        well(x, y, w, h);
        int ix = x + 3, iy = y + 3, iw = w - 6, ih = h - 6;
        c.fill(ix, iy, iw, ih, 0xFF20292B);
        SingleLine drawing = view.drawing();
        double fit = Math.min(1.35, Math.min((iw - 16.0) / Math.max(1, drawing.width()), (ih - 16.0) / Math.max(1, drawing.height())));
        if (!moved) {
            zoom = fit;
            shiftX = (iw - zoom * drawing.width()) / 2;
            shiftY = (ih - zoom * drawing.height()) / 2;
        }
        Spot s = spot("sheet", ix, iy, iw, ih).quiet();
        s.wheel(n -> {
            double to = Mth.clamp(zoom * Math.pow(1.15, n), Math.min(fit, 0.5), CLOSEST), k = to / zoom, mx = c.mx - ix, my = c.my - iy;
            shiftX = mx - (mx - shiftX) * k;
            shiftY = my - (my - shiftY) * k;
            zoom = to;
            moved = to != fit;
        });
        s.press(() -> dragging = false).drag((dx, dy, mx, my) -> {
            shiftX += dx;
            shiftY += dy;
            moved = true;
            dragging = true;
        }).release(() -> {
            if (!dragging) {
                int item = drawing.at((atX - ix - shiftX) / zoom, (atY - iy - shiftY) / zoom);
                tell(What.SELECT, item < 0 ? 0 : view.drawn(item).number, 0);
                click(1.2f, 0.2f);
            }
        });
        c.clip(ix, iy, iw, ih);
        c.g.flush();
        c.g.pose().pushPose();
        c.g.pose().translate(ix + shiftX, iy + shiftY, 0);
        c.g.pose().scale((float) zoom, (float) zoom, 1);
        NetworkPainter.draw(view, new Page());
        c.g.flush();
        c.g.pose().popPose();
        c.unclip();
        if (moved) {
            new Key(this, "fit", x + w - 23, y + 5, 17, 15).icon("reset").tip(words("fit"), null).press(() -> moved = false);
        }
    }

    /** The drawing's paper in this window. */
    private final class Page implements Sheet {
        @Override
        public boolean readable() {
            return true;
        }

        @Override
        public void layer() {
            c.g.flush();
        }

        private void quad(org.joml.Matrix4f m, float x0, float y0, float x1, float y1, int argb) {
            var vc = c.g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
            vc.addVertex(m, x0, y0, 0).setColor(argb);
            vc.addVertex(m, x0, y1, 0).setColor(argb);
            vc.addVertex(m, x1, y1, 0).setColor(argb);
            vc.addVertex(m, x1, y0, 0).setColor(argb);
        }

        @Override
        public void fill(double x0, double y0, double x1, double y1, int argb) {
            quad(c.g.pose().last().pose(), (float) x0, (float) y0, (float) x1, (float) y1, argb);
        }

        @Override
        public void bar(double x, double y, double length, double width, double angle, int argb) {
            c.g.pose().pushPose();
            c.g.pose().translate(x, y, 0);
            c.g.pose().mulPose(Axis.ZP.rotation((float) angle));
            quad(c.g.pose().last().pose(), (float) (-width / 2), (float) (-length / 2), (float) (width / 2), (float) (length / 2), argb);
            c.g.pose().popPose();
        }

        @Override
        public void text(FormattedCharSequence s, double x, double y, double size, int argb) {
            c.g.pose().pushPose();
            c.g.pose().translate(x, y, 0);
            c.g.pose().scale((float) size, (float) size, 1);
            c.g.drawString(c.font, s, 0, 0, argb, false);
            c.g.pose().popPose();
        }
    }

    // ---- the log ----------------------------------------------------------------------------------------

    private void log(ControlView view, int x, int y, int w, int h) {
        well(x, y, w, h);
        int ix = x + 5, iy = y + 5, iw = w - 10, ih = h - 10;
        log.bar(this, "log_bar", x + w - 11, iy, ih, view.log().size() * ROW, dt);
        spot("log", ix, iy, iw - 8, ih).quiet().wheel(n -> log.by(-3 * ROW * n));
        c.clip(ix, iy, iw - 8, ih);
        int ty = iy + 1 - log.at();
        for (Entry e : view.log()) {
            if (c.visible(ty, ROW)) {
                c.text(e.clock(), ix + 1, ty, Ink.DIM);
                c.text(c.fit(e.text(), iw - 46), ix + 36, ty, e.what().alarm ? Ink.BAD : Ink.CREAM);
            }
            ty += ROW;
        }
        c.unclip();
        if (view.log().isEmpty()) {
            c.text(words("log.empty"), ix + 1, iy + 1, Ink.FAINT);
        }
    }

    // ---- one station --------------------------------------------------------------------------------------

    private void station(ControlView view, Unit u, int x, int y, int w, int h) {
        group(x, y, w, h);
        int left = x + 8, room = w - 16, ty = y + 8;
        field("name" + u.number, left, ty, room, 15, u.givenName(), u.name(), false, s -> tell(What.NAME, u.number, 0, cut(s)));
        tip(left, ty, room, 15, words("name"), words("name.note", u.number));
        ty += 20;
        Reading r = u.reading();
        if (!u.heard()) {
            write(c.fit(words(u.lost() ? "no_answer.note" : "waiting"), room), left, ty, u.lost() ? 0xFFA02A18 : front.ink);
            return;
        }
        ty = readings(view, u, r, left, ty, room);
        if (r.is(Reading.WORKS)) {
            boolean closed = r.is(Reading.CLOSED);
            int half = (room - 4) / 2;
            new Key(this, "open", left, ty, half, 18).label(words("key.open")).works(closed || r.is(Reading.TRIPPED)).press(() -> tell(What.OPEN, u.number, 0));
            new Key(this, "close", left + half + 4, ty, half, 18).label(words("key.close")).cream().works(!closed).press(() -> tell(What.CLOSE, u.number, 0));
            ty += 22;
            row(left, ty, room, words("gives"), words("gives.note"));
            new Key(this, "less", left + room - 58, ty, 15, 15).icon("minus").works(u.gives() > 0).press(() -> tell(What.GIVES, u.number, u.gives() - 1));
            reading(left + room - 42, ty, 25, 15, u.gives() == 0 ? "-" : String.valueOf(u.gives()), false, Ink.VOLTS);
            new Key(this, "more", left + room - 16, ty, 15, 15).icon("plus").works(u.gives() < 9).press(() -> tell(What.GIVES, u.number, u.gives() + 1));
            ty += 19;
        }
        Unit t = view.turned(u);
        if (t != null) {
            setting(u, t, left, ty, room);
            ty += 34;
        }
        if (r.kind() == Kind.SOURCE) {
            new Key(this, "shares", left, ty, room, 16).label(words("shares")).on(u.shares()).works(t != null)
                .tip(words("shares"), words("shares.note")).press(() -> tell(What.SHARES, u.number, u.shares() ? 0 : 1));
            ty += 19;
            List<Unit> hands = new ArrayList<>(view.units().stream().filter(o -> o.reading().kind() == Kind.KNOB).toList());
            if (!hands.isEmpty() && ty + 16 < y + h) {
                int now = 0;
                for (int i = 0; i < hands.size(); i++) {
                    now = hands.get(i).number == u.hand() ? i + 1 : now;
                }
                int next = (now + 1) % (hands.size() + 1);
                Component by = now == 0 ? words("hand.own") : words("hand.by", hands.get(now - 1).name());
                new Key(this, "hand", left, ty, room, 16).label(by).tip(words("hand"), words("hand.note"))
                    .press(() -> tell(What.HAND, u.number, next == 0 ? 0 : hands.get(next - 1).number));
            }
        }
    }

    private static String cut(String s) {
        return s.length() > Outpost.LONGEST_NAME ? s.substring(0, Outpost.LONGEST_NAME) : s;
    }

    private void row(int x, int y, int w, Component name, Component note) {
        write(name, x, y + 4);
        tip(x, y, w - 60, 14, name, note);
    }

    private int readings(ControlView view, Unit u, Reading r, int x, int y, int w) {
        int half = (w - 4) / 2, n = 0;
        List<Object[]> all = new ArrayList<>();
        if (!Double.isNaN(r.volts())) {
            all.add(new Object[] {"volts", NetworkPainter.volts(r.volts()).getString(), Ink.VOLTS});
        }
        if (!Double.isNaN(r.beyond())) {
            all.add(new Object[] {"beyond", NetworkPainter.volts(r.beyond()).getString(), Ink.VOLTS});
        }
        if (!Double.isNaN(r.amps())) {
            all.add(new Object[] {"amps", Numbers.steady(Math.abs(r.amps()) < 0.005 ? 0 : u.between() ? Math.abs(r.amps()) : r.amps(), "A"), r.load() > 1.02 ? Ink.BAD : Ink.AMPS});
        }
        if (!Double.isNaN(r.watts())) {
            all.add(new Object[] {"watts", Numbers.steady(Math.abs(r.watts()) < 0.5 ? 0 : u.between() ? Math.abs(r.watts()) : r.watts(), "W"), Ink.WATTS});
        }
        if (!Double.isNaN(r.level())) {
            all.add(new Object[] {"level", Math.round(100 * r.level()) + " %", Ink.GOOD});
        }
        if (!Double.isNaN(r.hertz())) {
            all.add(new Object[] {"hertz", String.format(Locale.ROOT, "%.2f Hz", r.hertz()), Ink.OTHER});
        }
        if (r.rated() > 0) {
            all.add(new Object[] {"load", Math.round(100 * r.load()) + " %", r.load() > 1.02 ? Ink.BAD : Ink.OTHER});
        }
        if (!Double.isNaN(r.faultAmps())) {
            all.add(new Object[] {"fault", Numbers.of(r.faultAmps(), "A"), Ink.BAD});
        }
        for (Object[] v : all) {
            int rx = x + n % 2 * (half + 4), ry = y + n / 2 * 19;
            reading(rx, ry, half, 17, (String) v[1], false, (Integer) v[2]);
            tip(rx, ry, half, 17, words("reads." + v[0]), null);
            n++;
        }
        int below = y + (n + 1) / 2 * 19 + 2;
        if (r.kind() == Kind.SWITCH && Double.isNaN(r.volts())) {
            for (FormattedCharSequence line : c.wrap(words("lead"), w)) {
                write(line, x, below, front.faint);
                below += 10;
            }
            below += 2;
        }
        if (r.is(Reading.ASLEEP)) {
            write(c.fit(words("asleep"), w), x, below, front.faint);
            below += 12;
        }
        return below;
    }

    /** The knob that works it, wherever that is. */
    private void setting(Unit u, Unit t, int x, int y, int w) {
        Reading r = t.reading();
        long now = net.minecraft.Util.getMillis();
        if (turning != t.number || now > trusted || r.dial() == turnedTo) {
            turning = t.number;
            turnedTo = now > trusted ? r.dial() : turnedTo;
        }
        int at = turnedTo, last = r.dialLast();
        java.util.function.IntConsumer to = v -> {
            turning = t.number;
            turnedTo = Mth.clamp(v, 0, last);
            trusted = net.minecraft.Util.getMillis() + 3000;
            tell(What.TURN, u.number, turnedTo);
        };
        knob("knob" + t.number, x + 15, y + 15, false, (double) at / last, false, true, n -> to.accept(at + n * (hasShiftDown() ? 10 : 1)), () -> to.accept(last / 2));
        number("set" + t.number, x + 38, y + 6, w - 38, 18, t.knob().text(at), true, Ink.VOLTS, true, String.valueOf((float) t.knob().value(at)), s -> {
            try {
                to.accept(t.knob().position(Double.parseDouble(s.trim().replace(',', '.'))));
            } catch (NumberFormatException ignored) {
                // not a number: it stays as it is
            }
        }, n -> to.accept(at + n * (hasShiftDown() ? 10 : 1)));
        tip(x + 38, y + 6, w - 38, 18, t == u ? words("knob") : words("knob.of", t.name()), words("knob.note"));
    }

    // ---- the room -------------------------------------------------------------------------------------------

    private static int roomHeight() {
        return 78;
    }

    private void room(ControlView view, int x, int y, int w, int h) {
        group(x, y, w, h);
        int left = x + 8, room = w - 16, half = (room - 4) / 2;
        boolean loud = view.alarms() > 0;
        new Key(this, "ack", left, y + 7, room, 18).icon("check").label(loud ? words("acknowledge", view.alarms()) : words("no_alarms")).cream().works(loud)
            .press(() -> tell(What.ACKNOWLEDGE, 0, 0));
        new Key(this, "sharing", left, y + 29, half, 16).label(words("sharing")).on(view.sharing()).tip(words("sharing"), words("sharing.note"))
            .press(() -> tell(What.SHARING, 0, view.sharing() ? 0 : 1));
        new Key(this, "shedding", left + half + 4, y + 29, half, 16).label(words("shedding")).on(view.shedding()).tip(words("shedding"), words("shedding.note"))
            .press(() -> tell(What.SHEDDING, 0, view.shedding() ? 0 : 1));
        row(left, y + 51, room, words("hold"), words("hold.note"));
        float hold = view.hold() > 0 ? view.hold() : view.nominal();
        number("hold", left + room - 62, y + 50, 62, 17, hold == 0 ? "-- V" : Numbers.of(hold, "V"), false, Ink.VOLTS, view.hold() > 0, hold == 0 ? "" : String.valueOf(hold), s -> {
            try {
                tell(What.HOLD, 0, s.isBlank() ? 0 : Math.max(0, (int) Math.round(10 * Double.parseDouble(s.trim().replace(',', '.')))));
            } catch (NumberFormatException ignored) {
                // not a number: it stays as it is
            }
        }, n -> tell(What.HOLD, 0, Math.max(0, Math.round(10 * hold) + 10 * n)));
    }

    @Override
    protected boolean lowScrews() {
        return false;
    }
}
