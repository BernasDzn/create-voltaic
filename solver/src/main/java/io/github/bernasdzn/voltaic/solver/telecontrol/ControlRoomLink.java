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
package io.github.bernasdzn.voltaic.solver.telecontrol;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A control room's cabinet. On the {@linkplain #line() line side} it feeds one pair of wires and asks every outstation on it in turn
 * how things are; it finds new ones by itself. On the {@linkplain #supply() supply side} it is fed, from direct or alternating
 * current, and keeps a battery full that carries it through some minutes without: a control room is wanted most when the
 * lights are out. The two sides are in networks of their own.
 *
 * <p>The control room speaks in volts and hears in amps, the outstations the other way round, so neither ever hears itself.
 */
public final class ControlRoomLink {
    public enum Status {
        /** No supply, and its battery is empty. */
        OFF,
        /** The pair is shorted: it tries again now and then. */
        SHORTED,
        /** Nobody answers on the line. */
        ALONE,
        RUNNING
    }

    /** Volts of the line at rest and at a space, and the resistance they are behind. */
    public static final double MARK = 36, SPACE = 24, OHMS = 40;
    public static final double LEAST_SUPPLY = 40, MOST_SUPPLY = 280;
    /** Watts of the cabinet, and of each block of the board it lights; watts its battery is charged with; joules in that. */
    public static final double WATTS = 20, BOARD_WATTS = 2, CHARGE_WATTS = 60, RESERVE = 24_000;
    /** More than this for the line is a short circuit, amps. */
    private static final double SHORT = 0.35;
    private static final double SHORT_SECONDS = 0.1, TRY_AGAIN_SECONDS = 3;
    /** Calls missed one after another before a station counts as lost. */
    private static final int MISSES = 3;

    private final Line line;
    private final Supply supply;
    private volatile boolean alive;

    /** An outstation as the control room knows it. */
    public static final class Station {
        private final int number;
        private final int serial;
        private Reading reading = Reading.NONE;
        private boolean known;
        private int missed;
        /** Calls soon, out of turn, still to make: to see what came of an order. */
        private int soon;

        private Station(int number, int serial) {
            this.number = number;
            this.serial = serial;
        }

        public int number() {
            return number;
        }

        public int serial() {
            return serial;
        }

        /** What it said last. */
        public Reading reading() {
            return reading;
        }

        /** Whether it said anything since the control room started. */
        public boolean known() {
            return known;
        }

        /** It doesn't answer any more: the line is cut, or it is gone. */
        public boolean lost() {
            return missed >= MISSES;
        }
    }

    public ControlRoomLink(long lineId, long supplyId) {
        line = new Line(lineId);
        supply = new Supply(supplyId);
    }

    public Line line() {
        return line;
    }

    public Supply supply() {
        return supply;
    }

    public Status status() {
        return !alive ? Status.OFF : line.shorted > 0 ? Status.SHORTED
            : line.stations.values().stream().allMatch(Station::lost) ? Status.ALONE : Status.RUNNING;
    }

    // ---- the line -----------------------------------------------------------------------

    /** Terminals 0 and 1: the pair. */
    public final class Line extends Device implements LineFeed.Voice {
        private enum Doing {
            RESTING, SENDING, WAITING, COUNTING
        }

        /** Something to say, and who is to answer it (0: nobody). */
        private record Say(byte[] telegram, int station, boolean call) {}

        private final int key;
        private final Map<Integer, Station> stations = new TreeMap<>();
        private final Deque<Say> agenda = new ArrayDeque<>();
        private final Map<Integer, Deque<Order>> orders = new HashMap<>();
        private final LineCode.Listening listening = new LineCode.Listening(Telegram::lengthOfReply);

        private PowerMeter meter;
        private double shorted, over;
        private double volts, amps;

        private Doing doing = Doing.RESTING;
        private Say said;
        private LineCode.Sending sending;
        /** The bit until which it rests, or waits for an answer. */
        private long until;
        private long bit;
        /** What the line takes while everybody is still. */
        private double still;
        private boolean asked;
        /** Whether the solver goes bit by bit now: only then can anything be said. */
        private boolean fine;

        /** The search for one without a number: what of its serial is known, how many are to be found in this round. */
        private int prefix, prefixBits, firstDigit, finds;
        private boolean searching;
        private double roundBegan, roundSeconds;

        Line(long id) {
            super(id);
            key = OutstationDevice.scrambled(id) >>> 8 & 0xFFFF;
        }

        public ControlRoomLink link() {
            return ControlRoomLink.this;
        }

        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        public boolean hearsSwings() {
            return false;
        }

        public Collection<Station> stations() {
            return List.copyOf(stations.values());
        }

        public Station station(int number) {
            return stations.get(number);
        }

        /** What its outstations know it by. */
        public int key() {
            return key;
        }

        /** Has it told to a station as soon as the line is free. A later turn of the same knob takes the place of one still waiting. */
        public void order(int station, Order order) {
            Deque<Order> q = orders.computeIfAbsent(station, k -> new ArrayDeque<>());
            q.removeIf(o -> (o.what() == Order.What.TURN) == (order.what() == Order.What.TURN));
            q.add(order);
        }

        /** Forgets a station that is gone. One that is still there will be found again. */
        public void forget(int station) {
            stations.remove(station);
            orders.remove(station);
        }

        /** As it was saved: a station that will be asked for under that number. */
        public void remember(int number, int serial) {
            if (number > 0 && number <= Telegram.MOST_STATIONS) {
                stations.put(number, new Station(number, serial));
            }
        }

        public double lineVolts() {
            return volts;
        }

        public double lineAmps() {
            return amps;
        }

        /** How long it took to ask everybody once, seconds. */
        public double roundSeconds() {
            return roundSeconds;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            int plus = circuit.addNode();
            LineFeed feed = circuit.add(new LineFeed(t[1], plus, this));
            Resistor behind = circuit.add(new Resistor(plus, t[0], OHMS));
            meter = measurePower(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]), behind::current);
            // a new circuit's time begins at nothing
            agenda.clear();
            searching = false;
            asked = false;
            rest(0, 8);
        }

        @Override
        protected void beforeStep(double dt) {
            if (shorted > 0) {
                shorted -= dt;
            }
        }

        @Override
        protected void afterStep(double dt) {
            volts = Math.abs(meter.voltage().timeMean());
            amps = meter.current().timeMean();
            over = Math.abs(amps) > SHORT ? over + dt : 0;
            if (over > SHORT_SECONDS) {
                shorted = TRY_AGAIN_SECONDS;
                over = 0;
                stations.values().forEach(s -> s.missed = MISSES);
            }
        }

        private boolean feeds() {
            return alive && shorted <= 0;
        }

        @Override
        public double voltsAt(double time) {
            return !feeds() ? 0 : sending != null && sending.space(LineCode.bitAt(time)) ? SPACE : MARK;
        }

        @Override
        public boolean busy() {
            fine = feeds() && (doing != Doing.RESTING || asked || !orders.isEmpty() || bit >= until);
            return fine;
        }

        @Override
        public double restsUntil() {
            return feeds() ? until * LineCode.BIT : Double.POSITIVE_INFINITY;
        }

        private void rest(long from, int bits) {
            doing = Doing.RESTING;
            sending = null;
            until = from + bits;
        }

        @Override
        public void heard(double time, double amps) {
            bit = LineCode.bitAt(time);
            amps = Math.abs(amps);
            if (!feeds()) {
                rest(bit, 32);
                return;
            }
            switch (doing) {
                case RESTING -> {
                    // somebody pulls on the line: they have news
                    asked |= still > 0 && amps > still + StationTap.LOUD / 2;
                    if (!asked) {
                        still = amps;
                    }
                    if (fine) {
                        asked = false;
                        beginRound(time);
                        next();
                    }
                }
                case SENDING -> {
                    if (bit >= sending.end() - 1 && bit < sending.end()) {
                        still = amps; // (the last bit is a mark, and nobody speaks before the end)
                    }
                    if (bit >= sending.end()) {
                        sending = null;
                        listening.clear();
                        firstDigit = -1;
                        doing = said.call ? Doing.COUNTING : Doing.WAITING;
                        until = bit + (said.call ? 3 + (3 << Telegram.CALL_BITS) : said.station > 0 ? 12 : 3);
                        hear(amps);
                    }
                }
                case WAITING, COUNTING -> hear(amps);
            }
        }

        private void hear(double amps) {
            boolean space = amps > still + StationTap.LOUD / 2;
            if (doing == Doing.COUNTING) {
                long since = bit - sentUntil() - 1;
                if (space && firstDigit < 0 && since >= 0) {
                    firstDigit = (int) Math.min((1 << Telegram.CALL_BITS) - 1, since / 3);
                }
                if (bit >= until) {
                    counted();
                    next();
                }
                return;
            }
            if (space) {
                until = Math.max(until, bit + 14);
            }
            byte[] reply = listening.hear(bit, space);
            if (said.station > 0 && reply != null) {
                Station s = stations.get(said.station);
                boolean good = reply.length > 0 && (reply[0] & 255) == said.station;
                if (s != null) {
                    if (good) {
                        s.reading = Telegram.reading(reply, s.reading);
                        s.known = true;
                        s.missed = 0;
                    } else {
                        s.missed++;
                    }
                }
                next();
            } else if (bit >= until) {
                Station s = stations.get(said.station);
                if (s != null) {
                    s.missed = Math.min(MISSES, s.missed + 1);
                }
                next();
            }
        }

        private long sentUntil() {
            return until - 3 - (3 << Telegram.CALL_BITS);
        }

        private void say(Say what) {
            said = what;
            sending = new LineCode.Sending(what.telegram, bit + 2);
            doing = Doing.SENDING;
        }

        /** A round: whose line this is, then everybody in turn, then whether somebody new is there. */
        private void beginRound(double time) {
            if (roundBegan > 0 && time > roundBegan) {
                roundSeconds = time - roundBegan;
            }
            roundBegan = time;
            agenda.clear();
            agenda.add(new Say(Telegram.key(key), 0, false));
            for (Station s : stations.values()) {
                agenda.add(new Say(Telegram.poll(s.number, !s.known || s.missed > 0), s.number, false));
            }
            finds = 3;
            searching = stations.size() < Telegram.MOST_STATIONS;
            prefixBits = prefix = 0;
        }

        private void next() {
            Say order = ordered();
            if (order != null) {
                say(order);
                return;
            }
            if (!agenda.isEmpty()) {
                say(agenda.poll());
                return;
            }
            if (searching) {
                say(new Say(Telegram.call(prefixBits, prefix), 0, true));
                return;
            }
            for (Station s : stations.values()) {
                if (s.soon > 0) {
                    s.soon--;
                    say(new Say(Telegram.poll(s.number, false), s.number, false));
                    return;
                }
            }
            rest(bit, stations.isEmpty() ? 640 : 320);
        }

        private Say ordered() {
            for (var e : orders.entrySet()) {
                Station s = stations.get(e.getKey());
                Order o = e.getValue().poll();
                if (e.getValue().isEmpty()) {
                    orders.remove(e.getKey());
                }
                if (s != null && o != null) {
                    s.soon = 4;
                    return new Say(Telegram.order(s.number, o), s.number, false);
                }
                return ordered();
            }
            return null;
        }

        /** What a call brought: nobody, or the next digit of the serial of one of those who answered. */
        private void counted() {
            if (firstDigit < 0) {
                searching = false; // nobody, or it was a disturbance
                return;
            }
            prefix |= firstDigit << prefixBits;
            prefixBits += Telegram.CALL_BITS;
            if (prefixBits < Telegram.SERIAL_BITS) {
                return;
            }
            int found = prefix, number = numberFor(found);
            prefixBits = prefix = 0;
            searching = --finds > 0 && number > 0;
            if (number > 0) {
                stations.putIfAbsent(number, new Station(number, found));
                agenda.add(new Say(Telegram.name(found, number), number, false));
            }
        }

        /** The number a serial had before, or the lowest that is free. */
        private int numberFor(int serial) {
            for (Station s : stations.values()) {
                if (s.serial == serial) {
                    return s.number;
                }
            }
            for (int n = 1; n <= Telegram.MOST_STATIONS; n++) {
                if (!stations.containsKey(n)) {
                    return n;
                }
            }
            return 0;
        }
    }

    // ---- the supply -----------------------------------------------------------------------

    /** Terminals 0 and 1, either way round, direct or alternating current. */
    public final class Supply extends Device {
        private static final double OPEN = 1e7;
        private Resistor load;
        private PowerMeter meter;
        private double ohms = OPEN;
        private double volts, watts;
        private double reserve;
        private int boards;

        Supply(long id) {
            super(id);
        }

        public ControlRoomLink link() {
            return ControlRoomLink.this;
        }

        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        public Domain domain() {
            return Domain.ANY;
        }

        @Override
        public boolean hearsSwings() {
            return false;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            load = circuit.add(new Resistor(t[0], t[1], ohms));
            meter = measurePower(load::voltageDiff, load::current);
        }

        /** How many blocks of board it lights. */
        public void setBoards(int blocks) {
            boards = blocks;
        }

        /** Watts it needs to run. */
        public double needs() {
            return WATTS + BOARD_WATTS * boards;
        }

        private boolean fed() {
            return volts > LEAST_SUPPLY && volts < MOST_SUPPLY;
        }

        /** It draws what it needs however many volts there are: a resistor that is set anew when they change. */
        @Override
        protected void beforeStep(double dt) {
            double want = !fed() ? OPEN : volts * volts / (needs() + CHARGE_WATTS * Math.min(1, 20 * (1 - reserve / RESERVE)));
            if (Math.abs(want - ohms) > 0.03 * ohms) {
                ohms = want;
                load.setResistance(ohms);
            }
        }

        @Override
        protected void afterStep(double dt) {
            volts = meter.voltage().rms();
            watts = meter.power();
            reserve = Math.max(0, Math.min(RESERVE, reserve + (watts - needs()) * dt));
            alive = reserve > (alive ? 0 : 100);
        }

        public double volts() {
            return volts;
        }

        public double watts() {
            return watts;
        }

        /** Whether it is fed, or runs on its battery. */
        public boolean onMains() {
            return fed();
        }

        /** More volts than it takes: it keeps itself off. */
        public boolean overVolts() {
            return volts >= MOST_SUPPLY;
        }

        /** How full its battery is, 0 to 1. */
        public double reserve() {
            return reserve / RESERVE;
        }

        public void restore(double share) {
            reserve = Math.max(0, Math.min(1, share)) * RESERVE;
            alive = reserve > 0;
        }
    }
}
