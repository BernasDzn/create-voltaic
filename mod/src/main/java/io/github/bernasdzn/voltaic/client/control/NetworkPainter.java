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

import io.github.bernasdzn.voltaic.content.control.ControlView;
import io.github.bernasdzn.voltaic.content.control.ControlView.Unit;
import io.github.bernasdzn.voltaic.guide.Numbers;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Bar;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.End;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Place;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Way;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/**
 * Draws a control room's network, on its board and in its window alike: lines in the colour of what is on them, dashes that run the way
 * the power goes, indicators that turn with their breakers, and what each station reads.
 */
public final class NetworkPainter {
    public static final int DIRECT = 0xFFFFB23C, ALTERNATING = 0xFF62CFE6, HIGH = 0xFFD98BEA, DEAD = 0xFF626A70, UNKNOWN = 0xFF7D868C, FAULT = 0xFFFF4A34;
    static final int CREAM = 0xFFF0E6CC, DIM = 0xFFA9AFA8, GOOD = 0xFF9FE38C, WARN = 0xFFFFC24A;
    private static final int PLATE = 0xFF1C2426, RIM = 0xFFB88B4A, RIM_DARK = 0xFF6D522E, FACE = 0xFF2B3639;
    private static final double HIGH_VOLTS = 1000;
    private static final double LETTERS = 0.8;

    private enum State { UNKNOWN, DEAD, LIVE, FAULT }

    /** What a net is like: worked out from whatever stations measure in it. */
    private static final class Net {
        State state = State.UNKNOWN;
        double volts;
        boolean ac;
    }

    /** How far things have got that move or fade, kept from one frame to the next. */
    private static final class Look {
        final Map<Integer, Double> turned = new HashMap<>(), glow = new HashMap<>(), run = new HashMap<>();
        long at = Util.getMillis();
        double dt;

        double ease(Map<Integer, Double> in, int key, double to, double rate) {
            double now = in.getOrDefault(key, to);
            now += (to - now) * (1 - Math.exp(-rate * dt));
            in.put(key, now);
            return now;
        }
    }

    private static final Map<ControlView, Look> LOOKS = new WeakHashMap<>();

    private final ControlView view;
    private final Sheet on;
    private final Look look;
    private final SingleLine drawing;
    private final Map<Integer, Net> nets = new HashMap<>();
    private final Font font = Minecraft.getInstance().font;
    private final double time = Util.getMillis() / 1000.0;

    private NetworkPainter(ControlView view, Sheet on) {
        this.view = view;
        this.on = on;
        look = LOOKS.computeIfAbsent(view, v -> new Look());
        long now = Util.getMillis();
        look.dt = Math.min(0.1, (now - look.at) / 1000.0);
        look.at = now;
        drawing = view.drawing();
    }

    static void draw(ControlView view, Sheet on) {
        new NetworkPainter(view, on).draw();
    }

    private boolean blink() {
        return time * 2.4 % 1 < 0.55;
    }

    private void draw() {
        nets();
        for (Bar b : drawing.bars()) {
            int c = colour(b.net());
            on.fill(b.x0(), b.y() - 2.5, b.x1(), b.y() + 2.5, dark(c));
            on.fill(b.x0(), b.y() - 1.75, b.x1(), b.y() + 1.75, c);
        }
        for (Way w : drawing.ways()) {
            line(w);
        }
        for (End e : drawing.ends()) {
            int c = colour(e.net());
            boolean down = drawing.places().stream().anyMatch(p -> p.item() == e.item() && p.y() < e.y());
            for (int i = 0; i < 5; i++) {
                double y = down ? e.y() - 4 + i : e.y() + 4 - i;
                on.fill(e.x() - 4.5 + i, y - 0.5, e.x() + 4.5 - i, y + 0.5, c);
            }
        }
        on.layer();
        for (Way w : drawing.ways()) {
            flow(w);
        }
        on.layer();
        for (Place p : drawing.places()) {
            symbol(p, view.drawn(p.item()));
        }
    }

    // ---- what is on the wires ------------------------------------------------------------------

    private Net net(int id) {
        return nets.computeIfAbsent(id, n -> new Net());
    }

    private void tell(int id, double volts, boolean ac) {
        if (id < 0 || Double.isNaN(volts)) {
            return;
        }
        Net n = net(id);
        double v = Math.abs(volts);
        if (n.state == State.UNKNOWN || v > n.volts) {
            n.volts = v;
            n.ac = ac;
            n.state = v > Math.max(1, 0.05 * view.nominal()) ? State.LIVE : State.DEAD;
        }
    }

    private void nets() {
        List<Unit> closed = new ArrayList<>();
        for (Unit u : view.units()) {
            if (!u.heard()) {
                continue;
            }
            Reading r = u.reading();
            boolean ac = r.is(Reading.ALTERNATING);
            if (!u.between()) {
                tell(u.a(), r.volts(), ac);
                continue;
            }
            tell(u.a(), r.volts(), r.kind() == Kind.CONVERTER ? u.block().getPath().contains("rectifier") : ac);
            tell(u.b(), r.beyond(), r.kind() == Kind.CONVERTER ? r.is(Reading.ALTERNATING) || !Double.isNaN(r.hertz()) : ac);
            if (r.kind() != Kind.CONVERTER && r.is(Reading.CLOSED)) {
                closed.add(u);
            }
        }
        // on both sides of something closed there is the same
        for (int round = 0; round < closed.size(); round++) {
            boolean more = false;
            for (Unit u : closed) {
                more |= same(u.a(), u.b()) | same(u.b(), u.a());
            }
            if (!more) {
                break;
            }
        }
        for (Unit u : view.units()) {
            Reading r = u.reading();
            if (u.heard() && r.kind() == Kind.SWITCH) {
                if (r.is(Reading.TRIPPED)) {
                    net(u.b()).state = State.FAULT;
                } else if (!r.is(Reading.CLOSED) && u.b() >= 0 && net(u.b()).state == State.UNKNOWN) {
                    net(u.b()).state = State.DEAD;
                }
            }
        }
    }

    private boolean same(int from, int to) {
        if (from < 0 || to < 0 || net(from).state == State.UNKNOWN || net(to).state != State.UNKNOWN) {
            return false;
        }
        Net n = net(to), f = net(from);
        n.state = f.state;
        n.volts = f.volts;
        n.ac = f.ac;
        return true;
    }

    /** The net a line belongs to; an end that leads nowhere goes by what its station measures there. */
    private Net of(int id) {
        if (id < 1_000_000) {
            return net(id);
        }
        Net n = nets.get(id);
        if (n == null) {
            nets.put(id, n = new Net());
            Unit u = view.drawn((id - 1_000_000) / 2);
            Reading r = u.reading();
            if (u.heard()) {
                boolean b = id % 2 == 1;
                if (r.is(Reading.TRIPPED)) {
                    n.state = State.FAULT;
                } else if (r.kind() == Kind.SWITCH && !r.is(Reading.CLOSED)) {
                    n.state = State.DEAD;
                } else {
                    double v = b ? r.beyond() : r.volts();
                    Net o = b ? net(u.a()) : net(u.b());
                    if (!Double.isNaN(v)) {
                        n.state = Math.abs(v) > Math.max(1, 0.05 * view.nominal()) ? State.LIVE : State.DEAD;
                        n.volts = Math.abs(v);
                        n.ac = r.is(Reading.ALTERNATING);
                    } else if (o != null) {
                        n.state = o.state;
                        n.volts = o.volts;
                        n.ac = o.ac;
                    }
                }
            }
        }
        return n;
    }

    private int colour(int id) {
        if (!view.isOn()) {
            return 0xFF343C40;
        }
        Net n = of(id);
        double glow = look.ease(look.glow, id, n.state == State.LIVE ? 1 : 0, 9);
        int live = n.volts > HIGH_VOLTS ? HIGH : n.ac ? ALTERNATING : DIRECT;
        return switch (n.state) {
            case FAULT -> blink() ? FAULT : 0xFF7A2A20;
            case UNKNOWN -> UNKNOWN;
            case DEAD, LIVE -> mix(DEAD, live, glow);
        };
    }

    // ---- lines ---------------------------------------------------------------------------------

    private void line(Way w) {
        int c = colour(w.net());
        boolean dashed = view.isOn() && of(w.net()).state == State.UNKNOWN;
        int[] p = w.points();
        for (int k = 0; k + 3 < p.length; k += 2) {
            double x0 = Math.min(p[k], p[k + 2]), x1 = Math.max(p[k], p[k + 2]), y0 = Math.min(p[k + 1], p[k + 3]), y1 = Math.max(p[k + 1], p[k + 3]);
            boolean across = y0 == y1;
            if (dashed) {
                for (double s = across ? x0 : y0; s < (across ? x1 : y1); s += 5) {
                    double e = Math.min(s + 3, across ? x1 : y1);
                    on.fill(across ? s : x0 - 0.75, across ? y0 - 0.75 : s, across ? e : x0 + 0.75, across ? y0 + 0.75 : e, c);
                }
            } else {
                on.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, c);
            }
        }
    }

    /** Bright dashes on a line, that run as fast as the current is strong. */
    private void flow(Way w) {
        Unit u = view.drawn(w.item());
        Reading r = u.reading();
        if (!view.isOn() || !u.heard() || of(w.net()).state != State.LIVE || !on.readable()) {
            return;
        }
        double amps = r.amps(), rated = r.rated() > 0 ? r.rated() : 20;
        if (r.kind() == Kind.SWITCH && !r.is(Reading.CLOSED) || Double.isNaN(amps) || Math.abs(amps) < Math.max(0.02, 0.002 * rated)) {
            return;
        }
        // the points begin at the station: out of it on the side the current leaves by
        boolean out = switch (r.kind()) {
            case SOURCE, STORE -> amps > 0;
            case LOAD, KNOB, NOTHING -> amps < 0;
            case SWITCH, METER, CONVERTER -> amps > 0 == (w.end() == 1);
        };
        if (r.kind() == Kind.LOAD) {
            out = false;
        }
        double speed = Mth.clamp(7 + 26 * Math.sqrt(Math.abs(amps) / rated), 7, 40);
        double key = look.run.merge(w.item(), speed * look.dt / 2, Double::sum); // (both its ends ask)
        double gap = 14, at = (key % gap + gap) % gap;
        int[] p = w.points();
        double long0 = 0;
        for (int k = 0; k + 3 < p.length; k += 2) {
            double dx = Math.signum(p[k + 2] - p[k]), dy = Math.signum(p[k + 3] - p[k + 1]), len = Math.abs(p[k + 2] - p[k]) + Math.abs(p[k + 3] - p[k + 1]);
            double first = (out ? at : gap - at) - long0 % gap;
            for (double s = first - gap; s < len; s += gap) {
                double a = Math.max(0, s), b = Math.min(len, s + 4);
                if (b > a) {
                    double x0 = p[k] + dx * a, y0 = p[k + 1] + dy * a, x1 = p[k] + dx * b, y1 = p[k + 1] + dy * b;
                    on.fill(Math.min(x0, x1) - 0.5, Math.min(y0, y1) - 0.5, Math.max(x0, x1) + 0.5, Math.max(y0, y1) + 0.5, 0xFFFFF6DC);
                }
            }
            long0 += len;
        }
    }

    // ---- stations ------------------------------------------------------------------------------

    private void disc(double x, double y, double r, int c) {
        for (int i = 0; i < 2 * r; i++) {
            double dy = i + 0.5 - r, half = Math.round(Math.sqrt(r * r - dy * dy) * 2) / 2.0;
            on.fill(x - half, y - r + i, x + half, y - r + i + 1, c);
        }
    }

    private void symbol(Place p, Unit u) {
        Reading r = u.reading();
        double x = p.x(), y = p.y();
        boolean power = view.isOn(), heard = power && u.heard();
        int rim = !power ? 0xFF4A4236 : u.alarm() && blink() ? FAULT : RIM;
        int ink = !heard ? 0xFF6E767A : CREAM;
        if (power && view.selected() == u.number) {
            int c = view.armed() && !blink() ? 0xFFFFF0C0 : 0x90FFF0C0;
            double x0 = p.flat() ? x - 38 : x - 11, x1 = p.flat() ? x + 38 : x + SingleLine.WIDE - SingleLine.LINE - 5, y0 = p.flat() ? y - 11 : y - 21,
                y1 = p.flat() ? y + 39 : y + 21;
            on.fill(x0, y0, x1, y0 + 1, c);
            on.fill(x0, y1 - 1, x1, y1, c);
            on.fill(x0, y0 + 1, x0 + 1, y1 - 1, c);
            on.fill(x1 - 1, y0 + 1, x1, y1 - 1, c);
        }
        switch (r.kind()) {
            case SWITCH -> {
                disc(x, y, 7, rim);
                disc(x, y, 5.5, PLATE);
                // in line with its wires when closed, across them when open
                boolean closed = r.is(Reading.CLOSED);
                double to = p.flat() == closed ? Math.PI / 2 : 0;
                double angle = look.ease(look.turned, u.number, to, 14);
                int c = !heard ? 0xFF6E767A : r.is(Reading.TRIPPED) || r.is(Reading.BROKEN) ? blink() ? FAULT : 0xFF8A3020
                    : closed ? of(u.a() >= 0 ? u.a() : u.b() >= 0 ? u.b() : 1_000_000).state == State.LIVE ? 0xFFFFE9B0 : 0xFFC9C2AE : 0xFF8FA3A8;
                on.bar(x, y, 10, r.is(Reading.WORKS) ? 3.4 : 1.8, angle, c);
            }
            case STORE -> {
                box(x, y, 7, 7, rim, PLATE);
                double level = Double.isNaN(r.level()) ? 0 : Mth.clamp(r.level(), 0, 1);
                int c = level < 0.2 ? FAULT : level < 0.45 ? WARN : GOOD;
                on.fill(x - 4.5, y + 5 - 10 * level, x + 4.5, y + 5, heard ? c : 0xFF4E565A);
                on.fill(x - 2, y - 8, x + 2, y - 6.5, rim);
            }
            case METER -> {
                disc(x, y, 7, rim);
                disc(x, y, 5.5, 0xFFE9E2CC);
                letter(x, y, Double.isNaN(r.amps()) ? "V" : Double.isNaN(r.watts()) || !u.block().getPath().contains("watt") ? "A" : "W", 0xFF2A2420);
            }
            case CONVERTER -> {
                if (u.block().getPath().contains("transformer")) {
                    for (int k = -1; k <= 1; k += 2) {
                        double cx = p.flat() ? x + 3.5 * k : x, cy = p.flat() ? y : y + 3.5 * k;
                        disc(cx, cy, 5.5, rim);
                        disc(cx, cy, 4, k < 0 ? FACE : PLATE);
                    }
                } else {
                    box(x, y, 7, 7, rim, FACE);
                    on.bar(x, y, 15, 1, Math.PI / 4, rim);
                    letter(x - 2.5, y - 2.5, u.block().getPath().contains("rectifier") ? "~" : "=", ink);
                    letter(x + 3, y + 3, u.block().getPath().contains("rectifier") || u.block().getPath().contains("solar") ? "=" : "~", ink);
                }
            }
            case SOURCE -> {
                disc(x, y, 7, rim);
                disc(x, y, 5.5, FACE);
                String path = u.block().getPath();
                letter(x, y, path.contains("solar") || path.contains("sun") ? "☀" : r.is(Reading.ALTERNATING) ? "~" : "G", ink);
            }
            case LOAD -> {
                String path = u.block().getPath();
                if (path.contains("motor") || path.contains("lamp") || path.contains("light")) {
                    disc(x, y, 7, rim);
                    disc(x, y, 5.5, FACE);
                    letter(x, y, path.contains("motor") ? "M" : "x", ink);
                } else {
                    box(x, y, 7, 5, rim, FACE);
                }
            }
            case KNOB -> {
                disc(x, y, 7, rim);
                disc(x, y, 5.5, 0xFF3A2A20);
                double share = r.dialLast() > 0 ? (double) r.dial() / r.dialLast() : 0.5;
                double a = look.ease(look.turned, u.number, (share - 0.5) * 1.5 * Math.PI, 12);
                on.bar(x + 2 * Math.sin(a), y - 2 * Math.cos(a), 6, 1.6, a, ink);
            }
            case NOTHING -> box(x, y, 6, 6, rim, PLATE);
        }
        if (on.readable()) {
            on.layer();
            words(p, u, heard);
        }
    }

    private void box(double x, double y, double w, double h, int rim, int face) {
        on.fill(x - w, y - h, x + w, y + h, rim);
        on.fill(x - w + 1.5, y - h + 1.5, x + w - 1.5, y + h - 1.5, face);
    }

    private void letter(double x, double y, String s, int c) {
        if (on.readable()) {
            on.layer();
            on.text(FormattedCharSequence.forward(s, net.minecraft.network.chat.Style.EMPTY), x - font.width(s) * 0.5 + 0.5, y - 3.5, 1, c);
        }
    }

    /** The name, in two lines if need be, and what matters most about it underneath. */
    private void words(Place p, Unit u, boolean heard) {
        int room = (int) ((p.flat() ? SingleLine.WIDE - 10 : SingleLine.WIDE - SingleLine.LINE - 14) / LETTERS);
        List<FormattedCharSequence> name = lines(u.name(), room);
        List<FormattedCharSequence> says = new ArrayList<>();
        List<Integer> colours = new ArrayList<>();
        figures(u, heard, says, colours);
        double high = 9 * LETTERS, x = p.flat() ? p.x() - SingleLine.WIDE / 2.0 + 7 : p.x() + 11;
        double y = p.flat() ? p.y() + 11 : p.y() - (name.size() + says.size()) * high / 2 + 0.5;
        for (FormattedCharSequence s : name) {
            on.text(s, p.flat() ? p.x() - font.width(s) * LETTERS / 2 : x, y, LETTERS, view.isOn() ? CREAM : 0xFF6A6456);
            y += high;
        }
        for (int i = 0; i < says.size(); i++) {
            FormattedCharSequence s = says.get(i);
            on.text(s, p.flat() ? p.x() - font.width(s) * LETTERS / 2 : x, y, LETTERS, colours.get(i));
            y += high;
        }
    }

    private List<FormattedCharSequence> lines(Component name, int room) {
        if (font.width(name) <= room) {
            return List.of(name.getVisualOrderText());
        }
        List<FormattedText> parts = font.getSplitter().splitLines(name, room, net.minecraft.network.chat.Style.EMPTY);
        List<FormattedCharSequence> out = new ArrayList<>();
        for (FormattedText t : parts.subList(0, Math.min(2, parts.size()))) {
            out.add(net.minecraft.locale.Language.getInstance().getVisualOrder(t));
        }
        return out;
    }

    private void figures(Unit u, boolean heard, List<FormattedCharSequence> says, List<Integer> colours) {
        if (!view.isOn()) {
            return;
        }
        if (!heard) {
            say(says, colours, Component.translatable(u.lost() ? "voltaic.control.no_answer" : "voltaic.control.waiting"), u.lost() ? FAULT : DIM);
            return;
        }
        Reading r = u.reading();
        int asleep = r.is(Reading.ASLEEP) ? 0xFF808890 : 0;
        switch (r.kind()) {
            case SWITCH -> {
                if (r.is(Reading.TRIPPED)) {
                    say(says, colours, Component.translatable("voltaic.control.tripped"), FAULT);
                    if (!Double.isNaN(r.faultAmps())) {
                        say(says, colours, amps(r.faultAmps()), WARN);
                    }
                } else if (r.is(Reading.BROKEN)) {
                    say(says, colours, Component.translatable("voltaic.control.broken"), FAULT);
                } else if (!r.is(Reading.CLOSED)) {
                    say(says, colours, Component.translatable(u.shed() ? "voltaic.control.shed" : "voltaic.control.open"), u.shed() ? WARN : DIM);
                } else {
                    say(says, colours, amps(Math.abs(r.amps())), hot(r, asleep)); // (the dashes say which way)
                    if (!Double.isNaN(r.watts())) {
                        say(says, colours, watts(Math.abs(r.watts())), asleep != 0 ? asleep : DIM);
                    }
                }
            }
            case STORE -> {
                say(says, colours, Component.literal(Math.round(100 * r.level()) + " %"), r.level() < 0.2 ? FAULT : asleep != 0 ? asleep : GOOD);
                say(says, colours, amps(r.amps()), asleep != 0 ? asleep : DIM);
            }
            case SOURCE, LOAD -> {
                say(says, colours, volts(r.volts()), asleep != 0 ? asleep : 0xFFFFD98C);
                say(says, colours, amps(r.amps()), hot(r, asleep));
            }
            case METER -> {
                say(says, colours, Double.isNaN(r.amps()) ? volts(r.volts()) : amps(Math.abs(r.amps())), asleep != 0 ? asleep : 0xFFFFD98C);
                if (!Double.isNaN(r.watts())) {
                    say(says, colours, watts(Math.abs(r.watts())), asleep != 0 ? asleep : DIM);
                }
            }
            case CONVERTER -> {
                say(says, colours, volts(r.beyond()), asleep != 0 ? asleep : 0xFFFFD98C);
                say(says, colours, watts(r.watts()), hot(r, asleep));
            }
            case KNOB -> say(says, colours, Component.literal(u.knob().isNone() ? "" : u.knob().text(r.dial())), 0xFFFFD98C);
            case NOTHING -> say(says, colours, Component.translatable("voltaic.control.nothing"), FAULT);
        }
    }

    /** The colour of amps: as warm as the thing that carries them. */
    private static int hot(Reading r, int asleep) {
        double load = r.load();
        return asleep != 0 ? asleep : load > 1.02 ? FAULT : load > 0.85 ? WARN : DIM;
    }

    static Component volts(double v) {
        return Component.literal(Numbers.steady(Math.abs(v) < 0.05 ? 0 : Math.abs(v), "V"));
    }

    static Component amps(double a) {
        return Component.literal(Numbers.steady(Math.abs(a) < 0.005 ? 0 : a, "A"));
    }

    static Component watts(double w) {
        return Component.literal(Numbers.steady(Math.abs(w) < 0.5 ? 0 : w, "W"));
    }

    private static void say(List<FormattedCharSequence> says, List<Integer> colours, Component s, int c) {
        says.add(s.getVisualOrderText());
        colours.add(c);
    }

    private static int dark(int c) {
        return mix(c, 0xFF101416, 0.55);
    }

    static int mix(int a, int b, double t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            out |= (int) Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * t) << s;
        }
        return out;
    }
}
