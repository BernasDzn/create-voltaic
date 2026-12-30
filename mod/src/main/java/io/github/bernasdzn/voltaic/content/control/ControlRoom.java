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
package io.github.bernasdzn.voltaic.content.control;

import io.github.bernasdzn.voltaic.content.control.ControlView.Unit;
import io.github.bernasdzn.voltaic.content.control.Entry.What;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.telecontrol.ControlRoomLink;
import io.github.bernasdzn.voltaic.solver.telecontrol.Order;
import io.github.bernasdzn.voltaic.solver.telecontrol.OutstationDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * The cabinet's brains, on the server. What it knows of the machines is what their outstations said on the line, and all it can do is
 * to order: this is the part that watches, keeps the log, shares the load among the generators and gives up feeders when there
 * isn't enough.
 */
final class ControlRoom {
    /** Ticks between two looks, two surveys, two turns at the knobs. */
    static final int LOOK = 5, SURVEY = 100, SHARE = 60;
    /** Ticks after an order in which what happens is taken for what was ordered. */
    private static final int AWAITED = 120;
    /** Ticks for which a touched station stays armed. */
    private static final int ARMED = 100;

    private static final double[] USUAL = {12, 24, 48, 60, 120, 240, 480, 600, 1000, 1500, 2400, 3000};
    /** Parts of the right volts: under LOW a feeder has to go, at WELL one may come back. */
    private static final double LOW = 0.9, WELL = 0.955;
    /** Less than this isn't low, it is off: something before the feeder is open. */
    private static final double DEAD = 0.35;
    /** What counts as all that machines can give together, and how far their volts may be turned down then. */
    private static final double FULL = 0.97, SAG = 0.03;
    private static final int LOW_TICKS = 40, OVERLOAD_TICKS = 100, WELL_TICKS = 300, BETWEEN = 40;

    final ControlView view = new ControlView();
    private final Map<Integer, Outpost> posts = new TreeMap<>();
    /** What each was ordered last, and until when it is awaited. */
    private final Map<Integer, Long> awaited = new HashMap<>();
    private final Deque<Integer> shed = new ArrayDeque<>();
    /** What each of them drew when it was given up. */
    private final Map<Integer, Double> drew = new HashMap<>();
    /** Those it works by itself: the log says why, and needn't say that it happened. */
    private final Set<Integer> quiet = new HashSet<>();
    /** Whether the view has changed beyond its readings. */
    boolean changed = true;

    private boolean surveyed;
    private int lowFor, overFor, wellFor, rest, drainsFor;
    /** It has to go well for so long before a feeder is tried again; longer each time that proves too early. */
    private int patience = WELL_TICKS;
    private long restoredAt = Long.MIN_VALUE / 2;
    private boolean lowTold, overTold, batteryTold;
    private boolean wasShorted;
    private Boolean wasFed;

    void look(ServerLevel level, LevelGrid grid, ControlRoomLink link) {
        long now = level.getGameTime();
        ControlRoomLink.Status status = link.status();
        ControlRoomLink.Supply supply = link.supply();
        view.status = status;
        view.onMains = supply.onMains();
        view.overVolts = supply.overVolts();
        view.reserve = (float) supply.reserve();
        view.watts = (float) supply.watts();
        view.supplyVolts = (float) supply.volts();
        view.lineVolts = (float) link.line().lineVolts();
        view.lineAmps = (float) link.line().lineAmps();
        view.round = (float) link.line().roundSeconds();
        view.armed = Math.max(0, view.armed - LOOK);
        boolean on = status != ControlRoomLink.Status.OFF;
        if (!on) {
            wasFed = null;
            view.units().forEach(u -> u.known = false);
            return;
        }
        if (wasFed != null && wasFed != view.onMains) {
            log(level, view.onMains ? What.ON_MAINS : What.ON_BATTERY, null, Double.NaN, Double.NaN);
        }
        wasFed = view.onMains;
        boolean shorted = status == ControlRoomLink.Status.SHORTED;
        if (shorted != wasShorted) {
            log(level, shorted ? What.LINE_SHORT : What.LINE_WELL, null, Double.NaN, Double.NaN);
            wasShorted = shorted;
        }
        boolean joined = stations(level, grid, link);
        for (Unit u : view.units()) {
            hear(level, link, u, now);
        }
        if (joined || !surveyed || now % SURVEY < LOOK) {
            survey(grid);
        }
        balance(level, link, now);
        if (view.sharing && now % SHARE < LOOK) {
            share(link);
        }
        for (Unit u : view.units()) {
            Outpost p = posts.get(u.number);
            if (p != null) {
                label(u, p);
            }
        }
    }

    // ---- who is there --------------------------------------------------------------------------

    /** Brings the list of stations up to date with the line's; whether there is a new one, or one less. */
    private boolean stations(ServerLevel level, LevelGrid grid, ControlRoomLink link) {
        boolean news = false;
        ControlRoomLink.Line line = link.line();
        Network net = line.network();
        if (net != null) {
            for (Device d : net.devices()) {
                if (d instanceof OutstationDevice o && o.number() > 0 && o.key() == line.key()) {
                    ControlRoomLink.Station s = line.station(o.number());
                    Outpost p = s == null || s.serial() != o.serial() ? null : grid.telecontrol().at(BlockPos.of(o.id()));
                    if (p != null && posts.put(o.number(), p) != p) {
                        news = true;
                    }
                }
            }
        }
        for (ControlRoomLink.Station s : line.stations()) {
            Unit u = view.unit(s.number());
            if (u == null || u.serial != s.serial()) {
                u = new Unit(s.number(), s.serial());
                view.map().put(s.number(), u);
                u.shed = shed.contains(s.number());
                news = true;
            }
            Outpost p = posts.get(s.number());
            if (s.lost() && p != null && grid.telecontrol().at(p.pos()) != p) {
                // it was taken away, so nobody waits for it any more
                log(level, What.GONE, u, Double.NaN, Double.NaN);
                line.forget(s.number());
                posts.remove(s.number());
                view.map().remove(s.number());
                news = true;
            }
        }
        if (view.map().keySet().removeIf(n -> line.station(n) == null)) {
            posts.keySet().removeIf(n -> line.station(n) == null);
            news = true;
        }
        return news;
    }

    private void label(Unit u, Outpost p) {
        if (!u.name.equals(p.name()) || !u.block.equals(p.blockId()) || u.shares != p.shares() || u.gives != p.gives()) {
            u.name = p.name();
            u.block = p.blockId();
            u.shares = p.shares();
            u.gives = p.gives();
            changed = true;
        }
    }

    private void survey(LevelGrid grid) {
        surveyed = true;
        Map<Integer, Outpost> there = new TreeMap<>();
        posts.forEach((n, p) -> {
            if (grid.telecontrol().at(p.pos()) == p && view.unit(n) != null) {
                there.put(n, p);
            }
        });
        Survey.of(grid, there).forEach((n, j) -> {
            Unit u = view.unit(n);
            Knob knob = Instruments.knob(there.get(n).block(), grid.device(there.get(n).target()));
            if (u.between != j.between() || u.a != j.a() || u.b != j.b() || u.hand != j.hand() || !u.knob.equals(knob)) {
                u.between = j.between();
                u.a = j.a();
                u.b = j.b();
                u.hand = j.hand();
                u.knob = knob;
                changed = true;
            }
            u.ohms = j.ohms();
        });
    }

    // ---- what they say -------------------------------------------------------------------------

    private void hear(ServerLevel level, ControlRoomLink link, Unit u, long now) {
        ControlRoomLink.Station s = link.line().station(u.number);
        if (s == null) {
            return;
        }
        Reading old = u.reading, r = s.reading();
        boolean before = u.known, lost = s.lost();
        if (lost != u.lost && u.known) {
            u.lost = lost;
            log(level, lost ? What.LOST : What.BACK, u, Double.NaN, Double.NaN);
        }
        u.lost = lost;
        if (!s.known()) {
            return;
        }
        u.reading = r;
        u.known = true;
        if (!before) {
            if (old == Reading.NONE) {
                log(level, What.FOUND, u, Double.NaN, Double.NaN);
            }
            return;
        }
        if (r.kind() != old.kind()) {
            surveyed = false; // something else stands there now
            return;
        }
        if (r.kind() != Kind.SWITCH) {
            return;
        }
        boolean closed = r.is(Reading.CLOSED);
        if (r.is(Reading.TRIPPED) && !old.is(Reading.TRIPPED)) {
            log(level, What.TRIPPED, u, r.faultAmps(), blocks(u, r));
        } else if (r.is(Reading.BROKEN) && !old.is(Reading.BROKEN)) {
            log(level, What.BLOWN, u, Double.NaN, Double.NaN);
        } else if (closed != old.is(Reading.CLOSED)) {
            Long until = awaited.remove(u.number);
            boolean ordered = until != null && now <= until;
            if (closed && u.shed) {
                u.shed = false;
                shed.remove(u.number);
            }
            if (!quiet.remove(u.number)) {
                log(level, closed ? ordered ? What.ORDERED_CLOSED : What.CLOSED : ordered ? What.ORDERED_OPEN : What.OPENED, u, Double.NaN, Double.NaN);
            }
        }
        if (closed && u.alarm && !old.is(Reading.CLOSED)) {
            u.alarm = false;
        }
    }

    /** How far away what a breaker tripped for is: the resistance there and back by that of a metre of the wire. */
    static double blocks(Unit u, Reading r) {
        double d = r.faultOhms() / (2 * u.ohms);
        return d >= 0 && d < 5000 ? d : Double.NaN;
    }

    void log(ServerLevel level, What what, @Nullable Unit u, double x, double y) {
        Component who = u == null ? null : name(u);
        view.log().addFirst(new Entry(level.getDayTime(), what, who, x, y));
        while (view.log().size() > ControlView.LOG) {
            view.log().removeLast();
        }
        if (what.alarm) {
            view.alarms = Math.min(99, view.alarms + 1);
            if (u != null) {
                u.alarm = true;
            }
        }
        changed = true;
    }

    private Component name(Unit u) {
        Outpost p = posts.get(u.number);
        if (p != null) {
            label(u, p);
        }
        return u.name();
    }

    void acknowledge() {
        view.alarms = 0;
        view.units().forEach(u -> u.alarm = false);
    }

    // ---- orders ----------------------------------------------------------------------------------

    void order(ControlRoomLink link, Unit u, Order order, long now) {
        if (!view.isOn()) {
            return;
        }
        if (order.what() != Order.What.TURN) {
            if (!u.reading.is(Reading.WORKS)) {
                return;
            }
            awaited.put(u.number, now + AWAITED);
        }
        link.line().order(u.number, order);
    }

    /** A hand on the board: the first touch chooses a station, the second works its switch. Whether anything came of it. */
    boolean touch(ControlRoomLink link, int station, long now) {
        Unit u = view.unit(station);
        if (u == null || !view.isOn()) {
            return false;
        }
        if (view.selected == station && view.armed > 0 && u.reading.is(Reading.WORKS)) {
            order(link, u, new Order(u.reading.is(Reading.CLOSED) ? Order.What.OPEN : Order.What.CLOSE, 0), now);
            view.armed = 0;
        } else {
            view.selected = station;
            view.armed = u.reading.is(Reading.WORKS) ? ARMED : 0;
        }
        return true;
    }

    @Nullable
    Outpost post(int station) {
        return posts.get(station);
    }

    /** Whose knob works a station's machine: null for whichever its wires say. */
    void setHand(int station, int hand) {
        Outpost p = posts.get(station), h = posts.get(hand);
        if (p != null) {
            p.setHand(h == null ? null : h.pos());
            surveyed = false;
        }
    }

    // ---- sharing the load ------------------------------------------------------------------------

    private double hold() {
        return view.hold > 0 ? view.hold : view.nominal;
    }

    private List<Unit> sources() {
        return view.units().stream().filter(u -> u.heard() && u.reading.kind() == Kind.SOURCE && Math.abs(u.reading.volts()) > 1).toList();
    }

    /** The volts of the machines, those that carry most counting most; NaN if there are none. */
    private double volts() {
        double sum = 0, weight = 0;
        for (Unit u : view.units()) {
            Kind k = u.reading.kind();
            if (u.heard() && (k == Kind.SOURCE || k == Kind.STORE) && !Double.isNaN(u.reading.volts()) && !u.reading.is(Reading.ASLEEP)) {
                double w = 0.01 + Math.abs(Double.isNaN(u.reading.watts()) ? 0 : u.reading.watts());
                sum += w * Math.abs(u.reading.volts());
                weight += w;
            }
        }
        return weight == 0 ? Double.NaN : sum / weight;
    }

    /**
     * Turns the knobs of all machines that share: one that carries more than its part down, the others up, and all of them together so
     * that the volts stay where they should.
     */
    private void share(ControlRoomLink link) {
        double right = hold();
        List<Unit> all = sources().stream().filter(u -> u.shares && u.reading.rated() > 0 && view.turned(u) != null).toList();
        if (all.isEmpty() || right <= 0) {
            return;
        }
        double carried = 0, could = 0, volts = 0;
        for (Unit u : all) {
            carried += Math.max(0, part(u)) * u.reading.rated();
            could += u.reading.rated();
            volts += Math.abs(u.reading.volts()) / all.size();
        }
        double mean = carried / could, low = (right - volts) / right;
        if (mean > FULL) {
            // they give all they have: a little less voltage, and a battery stops charging. No lower than lamps can bear.
            low = low < SAG ? Math.min(low, 0.3 * (FULL - mean)) : 0;
        }
        for (Unit u : all) {
            Unit knob = view.turned(u);
            Reading r = knob.reading;
            double off = all.size() > 1 ? mean - part(u) : 0;
            boolean speed = knob.knob.unit().equals("RPM");
            if (Math.abs(off) < 0.03 && Math.abs(low) < 0.006 || u.reading.is(Reading.ALTERNATING) && !speed && all.size() > 1 && Math.abs(low) < 0.006) {
                continue;
            }
            // so much more of its rated volts (or speed): what an even share takes is about a machine's own drop
            double more = u.reading.is(Reading.ALTERNATING) && !speed ? 0.5 * low : speed && u.reading.is(Reading.ALTERNATING) ? 0.03 * off : 0.03 * off + 0.5 * low;
            double one = knob.knob.unit().equals("%") ? knob.knob.by() / 100 : knob.knob.by() / Math.max(1, Math.abs(knob.knob.value(r.dial())));
            int steps = (int) Math.max(-8, Math.min(8, Math.round(more / one)));
            int to = Math.max(0, Math.min(r.dialLast(), r.dial() + steps));
            if (to != r.dial()) {
                link.line().order(knob.number, new Order(Order.What.TURN, to));
            }
        }
    }

    /** How much of what it could it carries. Between alternators only real power can be shared by their shafts. */
    private static double part(Unit u) {
        Reading r = u.reading;
        return r.is(Reading.ALTERNATING) && r.volts() > 1 ? r.watts() / (r.volts() * r.rated()) : r.amps() / r.rated();
    }

    // ---- when there isn't enough -----------------------------------------------------------------

    private void balance(ServerLevel level, ControlRoomLink link, long now) {
        double volts = volts();
        if (Double.isNaN(volts)) {
            lowFor = overFor = wellFor = drainsFor = 0;
            return;
        }
        if (view.nominal == 0 && volts > 8) {
            view.nominal = (float) usual(volts);
        }
        double right = hold();
        if (right <= 0) {
            return;
        }
        double carried = 0, could = 0;
        for (Unit u : sources()) {
            if (u.reading.rated() > 0) {
                carried += Math.max(0, u.reading.amps());
                could += u.reading.rated();
            }
        }
        double load = could == 0 ? 0 : carried / could;
        // what counts is what arrives at the feeders, each by the volts that are usual there
        double least = Double.NaN;
        for (Unit u : view.units()) {
            double v = volts(u);
            if (!on(u) || Double.isNaN(v)) {
                continue;
            }
            if (Math.abs(v / usual(v) - 1) < 0.1) {
                u.usual = Math.max(u.usual, usual(v));
            }
            double part = part(u, right);
            if (part > DEAD && !(part >= least)) {
                least = part;
                volts = v;
            }
        }
        if (Double.isNaN(least)) {
            least = volts / right;
        }
        // with volts to spare and knobs to turn down, sharing puts an overload right by itself
        boolean spare = view.sharing && least > 1 - 0.8 * SAG && sources().stream().anyMatch(u -> u.shares && view.turned(u) != null && view.turned(u).reading.dial() > 0);
        boolean low = least < LOW, over = load > 1.12 && !spare;
        lowFor = low ? lowFor + LOOK : 0;
        overFor = over ? overFor + LOOK : 0;
        wellFor = least > WELL && load < 0.9 ? wellFor + LOOK : 0;
        rest = Math.max(0, rest - LOOK);
        if (lowFor >= LOW_TICKS != lowTold && (!lowTold || least > WELL)) {
            lowTold = !lowTold;
            log(level, lowTold ? What.LOW_VOLTS : What.VOLTS_BACK, null, volts, Double.NaN);
        }
        if (overFor >= OVERLOAD_TICKS && !overTold) {
            overTold = true;
            Unit most = sources().stream().max(Comparator.comparingDouble((Unit u) -> Double.isNaN(u.reading.load()) ? 0 : u.reading.load())).orElseThrow();
            log(level, What.OVERLOAD, most, most.reading.load(), Double.NaN);
        } else if (load < 1) {
            overTold = false;
        }
        double fullness = view.units().stream().filter(u -> u.heard() && u.reading.kind() == Kind.STORE && u.reading.level() >= 0)
            .mapToDouble(u -> u.reading.level()).average().orElse(1);
        if (fullness < 0.2 && !batteryTold) {
            batteryTold = true;
            log(level, What.BATTERY_LOW, view.units().stream().filter(u -> u.reading.kind() == Kind.STORE)
                .min(Comparator.comparingDouble(u -> u.reading.level())).orElse(null), fullness, Double.NaN);
        } else if (fullness > 0.3) {
            batteryTold = false;
        }
        // what is left in the batteries is for the feeders that matter most
        boolean drains = batteryTold && view.units().stream().anyMatch(u -> u.heard() && u.reading.kind() == Kind.STORE && u.reading.amps() > 0.05);
        drainsFor = drains ? drainsFor + LOOK : 0;
        if (view.shedding && rest == 0) {
            if (lowFor >= LOW_TICKS || overFor >= OVERLOAD_TICKS || drainsFor >= OVERLOAD_TICKS) {
                drainsFor = 0;
                shedOne(level, link, now, lowFor >= LOW_TICKS && !over ? right : Double.NaN);
            } else if (wellFor >= patience && !shed.isEmpty() && !drains) {
                restoreOne(level, link, now, carried, could);
            }
        }
    }

    private static double usual(double volts) {
        double best = USUAL[0];
        for (double u : USUAL) {
            best = Math.abs(u - volts) / u < Math.abs(best - volts) / best ? u : best;
        }
        return best;
    }

    /** A feeder that is on. */
    private static boolean on(Unit u) {
        return u.heard() && u.reading.is(Reading.WORKS) && u.reading.is(Reading.CLOSED);
    }

    private static double volts(Unit u) {
        double a = Math.abs(u.reading.volts()), b = Math.abs(u.reading.beyond());
        return Double.isNaN(b) ? a : Double.isNaN(a) ? b : Math.max(a, b);
    }

    /** How much of the volts that are right for a feeder it has. */
    private double part(Unit u, double right) {
        return u.usual == 0 ? Double.NaN : volts(u) / (u.usual == view.nominal ? right : u.usual);
    }

    /** @param right the volts of the network when they are too low somewhere: then it is one of the feeders that suffer; NaN: any */
    private void shedOne(ServerLevel level, ControlRoomLink link, long now, double right) {
        Unit least = view.units().stream().filter(u -> on(u) && u.gives > 0 && !(Math.abs(u.reading.amps()) < 0.02) && (Double.isNaN(right) || !(part(u, right) > LOW)))
            .min(Comparator.comparingInt((Unit u) -> u.gives).thenComparingInt(u -> u.number)).orElse(null);
        if (least == null) {
            return;
        }
        patience = now - restoredAt < 400 ? Math.min(8 * WELL_TICKS, 2 * patience) : WELL_TICKS;
        order(link, least, new Order(Order.What.OPEN, 0), now);
        quiet.add(least.number);
        least.shed = true;
        drew.put(least.number, Math.abs(least.reading.amps()));
        shed.remove(least.number);
        shed.push(least.number);
        log(level, What.SHED, least, Double.NaN, Double.NaN);
        rest = BETWEEN;
        wellFor = 0;
    }

    private void restoreOne(ServerLevel level, ControlRoomLink link, long now, double carried, double could) {
        while (!shed.isEmpty()) {
            Unit u = view.unit(shed.peek());
            if (u == null || !u.shed || !u.heard()) {
                shed.pop();
                continue;
            }
            if (could > 0 && carried + drew.getOrDefault(u.number, 0.0) > could) {
                return; // there would be too much again
            }
            shed.pop();
            order(link, u, new Order(Order.What.CLOSE, 0), now);
            quiet.add(u.number);
            u.shed = false;
            u.alarm = false;
            log(level, What.RESTORED, u, Double.NaN, Double.NaN);
            restoredAt = now;
            rest = BETWEEN;
            wellFor = patience - Math.min(patience, BETWEEN * 2);
            return;
        }
    }

    /** What it gave up, for the save. */
    int[] shedNow() {
        return shed.stream().mapToInt(i -> i).toArray();
    }

    void restoreShed(int[] numbers) {
        for (int n : numbers) {
            shed.add(n);
        }
    }
}
