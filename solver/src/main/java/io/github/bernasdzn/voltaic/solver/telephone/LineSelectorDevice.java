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
package io.github.bernasdzn.voltaic.solver.telephone;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import java.util.List;

/**
 * One line's switch in a step-by-step exchange, after Strowger: a shaft with wipers that every pulse of the dial moves
 * by one step, up for the first digit and round for the second, onto one of a hundred contacts. Nothing in it decides
 * anything but relays, and these are all there is to them:
 *
 * <pre>
 *  A  in the loop of the line: pulled in while the handset is up, falls out with every pulse
 *  B  through a contact of A, slugged: outlasts pulses, so it is the call. When it falls out all is over
 *  C  through B and not A, slugged: outlasts the pause between two pulses, so it is the digit
 *  E  the first digit is over: pulses go to the rotary magnet instead of the vertical one
 *  H  the second digit is over and the line it leads to is free: cuts the wipers through
 *  G  it isn't, or the other side has hung up: engaged tone
 *  F  trips the ringing when the handset at the other end comes up, and joins the two lines
 *  D  in the loop of the line that was called
 *  J  that one has answered
 *  K  somebody else's selector is on this line: takes A off it
 *  V, R, Z   the magnets: up, round, and let go
 * </pre>
 *
 * Coils, contacts, line and speech are one circuit with all the telephones: a weak battery makes for relays that don't
 * pull in, a long line for a faint voice. Terminals: 0 and 1 the line's wires a and b, 2 and 3 the battery's + and -.
 */
public class LineSelectorDevice extends Device {
    static final int A = 0, B = 1, C = 2, D = 3, E = 4, F = 5, G = 6, H = 7, J = 8, K = 9, V = 10, R = 11, Z = 12;
    public static final int RELAYS = 13;
    /** The battery it is made for, V. */
    public static final double VOLTS = 48;
    private static final double FEED_OHMS = 200, FEED_HENRIES = 1;
    private static final double RELAY_OHMS = 2000, MAGNET_OHMS = 60;
    private static final double[] OHMS = new double[RELAYS], HENRIES = new double[RELAYS];
    /** Farads in each of the two wires between the speakers, for speech to pass and the battery not. */
    private static final double BRIDGE = 4e-6;
    /** Seconds that the shaft takes back for each step. */
    private static final double HOMING = 0.012;
    /** The bell rings for so long, and is quiet for so long. */
    private static final double RING = 1, PAUSE = 2;
    /** Seconds a line may stay open without a digit before it gets the engaged tone, and that before it is left to itself. */
    private static final double PATIENCE = 30, SCOLDS = 30;

    static {
        for (int k = 0; k < RELAYS; k++) {
            boolean magnet = k >= V;
            OHMS[k] = magnet ? MAGNET_OHMS : RELAY_OHMS;
            HENRIES[k] = OHMS[k] * (magnet ? 2e-3 : 4e-3);
        }
    }

    /** Whether it has stood in its place for a while: a newcomer beside it is the one that gets another number. Not saved. */
    public boolean stands;
    Exchange exchange;
    private int number;
    private final Armature[] relays = new Armature[RELAYS];
    private int level;
    private int place;
    /** Seconds since the last thing that changed what tone there is, and since the bell began to ring. */
    private double toneClock, ringClock, homeClock;
    /** What the line that was called up on is, once switched to; and whether there is no such line. */
    private LineSelectorDevice called;
    private boolean noSuchLine;
    private int stepsMade, clicks;

    private Works works;
    private CoilBank coils;
    private double[] coilAmps = new double[RELAYS];
    private final boolean[] on = new boolean[RELAYS];
    private RelayWinding feedA, feedB, answerA, answerB;
    private double feedAmpsA, feedAmpsB, answerAmpsA, answerAmpsB;
    private Capacitor bridgeA, bridgeB;
    private double bridgeVoltsA, bridgeVoltsB;
    private Switch speechA, speechB;
    private PoleChanger ringing;
    private Wipers wipers;
    private ToneFeed tone;
    private double volts;
    private double amps;

    public LineSelectorDevice(long id, int number) {
        super(id);
        this.number = number;
        double nominal = VOLTS / RELAY_OHMS, magnet = VOLTS / MAGNET_OHMS;
        relays[A] = new Armature(14e-3, 7e-3, 3e-3, 4e-3);
        relays[B] = new Armature(0.45 * nominal, 0.2 * nominal, 6e-3, 0.18);
        relays[C] = new Armature(0.45 * nominal, 0.2 * nominal, 6e-3, 0.09);
        relays[D] = new Armature(14e-3, 7e-3, 5e-3, 0.12);
        relays[F] = new Armature(25e-3, 5e-3, 15e-3, 15e-3);
        for (int k = 0; k < RELAYS; k++) {
            if (relays[k] == null) {
                relays[k] = k >= V ? new Armature(0.45 * magnet, 0.2 * magnet, 6e-3, 6e-3)
                    : new Armature(0.45 * nominal, 0.2 * nominal, 6e-3, 6e-3);
            }
        }
        Exchange.of(List.of(this));
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    public Exchange exchange() {
        return exchange;
    }

    @Override
    public Device[] linkedDevices() {
        return exchange.selectors().toArray(new Device[0]);
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        int a = t[0], b = t[1], plus = t[2], minus = t[3];
        List<LineSelectorDevice> all = exchange.selectors();
        int[] bank = new int[2 + 2 * all.size()];
        int wa = bank[0] = circuit.addNode(), wb = bank[1] = circuit.addNode();
        for (int k = 0; k < all.size(); k++) {
            int[] line = terminalNodesOf(all.get(k));
            bank[2 + 2 * k] = line[0];
            bank[3 + 2 * k] = line[1];
            if (k > 0 && all.get(k) == this) { // the battery's bars run along the whole exchange
                int[] before = terminalNodesOf(all.get(k - 1));
                circuit.add(new Resistor(plus, before[2], 2e-3));
                circuit.add(new Resistor(minus, before[3], 2e-3));
            }
        }
        wipers = circuit.add(new Wipers(bank));
        feedA = circuit.add(new RelayWinding(plus, a, FEED_OHMS, FEED_HENRIES, !is(K), feedAmpsA));
        feedB = circuit.add(new RelayWinding(b, minus, FEED_OHMS, FEED_HENRIES, !is(K), feedAmpsB));
        answerA = circuit.add(new RelayWinding(plus, wa, FEED_OHMS, FEED_HENRIES, false, 0));
        answerB = circuit.add(new RelayWinding(wb, minus, FEED_OHMS, FEED_HENRIES, false, 0));
        int ca = circuit.addNode(), cb = circuit.addNode();
        bridgeA = circuit.add(new Capacitor(a, ca, BRIDGE, bridgeVoltsA));
        bridgeB = circuit.add(new Capacitor(b, cb, BRIDGE, bridgeVoltsB));
        speechA = circuit.add(new Switch(ca, wa, false, 0.1, 1e9));
        speechB = circuit.add(new Switch(cb, wb, false, 0.1, 1e9));
        ringing = circuit.add(new PoleChanger(plus, minus, wa, wb));
        tone = circuit.add(new ToneFeed(a, b));
        coils = circuit.add(new CoilBank(plus, minus, OHMS, HENRIES, on, coilAmps));
        works = circuit.add(new Works(plus, minus));
        works.contacts();
        if (answerA.isConnected()) { // the network was made anew in the middle of a call
            answerA.carry(answerAmpsA);
            answerB.carry(answerAmpsB);
        }
    }

    // ---- the works --------------------------------------------------------------

    private boolean is(int relay) {
        return relays[relay].operated();
    }

    /** The line it has switched itself to, or is switching to, or null. */
    LineSelectorDevice holds() {
        return on[H] || is(H) ? called : null;
    }

    private boolean isBusy(LineSelectorDevice line) {
        return line == this || line.is(A) || line.is(B) || line.is(K) || exchange.isHeld(line, this);
    }

    private boolean isHome() {
        return level == 0 && place == 0;
    }

    /** Moves the armatures, the shaft and the clocks along after each step of the circuit, and with them all contacts. */
    private final class Works extends Element {
        private int known = -1;
        private final double[] through = new double[RELAYS];
        private boolean steady;

        Works(int plus, int minus) {
            super(plus, minus);
        }

        @Override
        protected void stepFinished(double dt) {
            boolean changed = false;
            steady = true;
            for (int k = 0; k < RELAYS; k++) {
                double i = switch (k) {
                    case A -> 0.5 * (feedA.current() + feedB.current());
                    case D -> 0.5 * (answerA.current() + answerB.current());
                    case F -> Math.max(Math.abs(ringing.current()), 2 * coils.amps(F));
                    default -> coils.amps(k);
                };
                steady &= Math.abs(i - through[k]) <= 0.02 * Math.abs(i) + 1e-5;
                through[k] = i;
                if (i == 0 && relays[k].isAtRest()) {
                    continue;
                }
                if (relays[k].step(i, dt)) {
                    changed = true;
                    clicks++;
                    moved(k);
                }
            }
            boolean time = runClocks(dt);
            if (changed || time || known != exchange.news) {
                contacts();
            }
        }

        /** An armature has changed over: what hangs on it by levers and pawls. */
        private void moved(int relay) {
            toneClock = 0;
            if (!is(relay)) {
                return;
            }
            if (relay == V && level < 10) {
                level++;
                stepsMade++;
            } else if (relay == R && place < 10) {
                place++;
                stepsMade++;
            } else if (relay == Z) {
                homeClock = 0;
            } else if (relay == H) {
                ringClock = 0;
            }
        }

        /** Whether anything came due. */
        private boolean runClocks(double dt) {
            double tone = toneClock, ring = ringClock;
            toneClock += dt;
            ringClock += dt;
            if (is(Z) && !isHome()) {
                homeClock += dt;
                while (homeClock >= HOMING - 1e-9 && !isHome()) {
                    homeClock -= HOMING;
                    if (place > 0) {
                        place--;
                    } else {
                        level--;
                    }
                }
                return true;
            }
            return edge(tone) <= dt + 1e-9 || is(H) && !is(F) && edgeOfRing(ring) <= dt + 1e-9;
        }

        /** Whether the relays' springs let current through each coil now, and what is on the line and the wipers. */
        void contacts() {
            boolean call = is(B), ahead = !is(H) && !is(G);
            on[B] = is(A) && (call || isHome() && !on[Z]);
            on[C] = call && !is(A) && ahead;
            on[V] = call && !is(A) && !is(E) && ahead;
            on[R] = call && !is(A) && is(E) && ahead;
            on[E] = call && (is(E) || level > 0 && is(A) && !is(C));
            boolean dialled = call && is(E) && place > 0 && is(A) && !is(C);
            boolean gaveUp = is(J) && !is(D);
            if (!call) {
                called = null;
                noSuchLine = false;
            } else if (dialled && called == null && !noSuchLine) {
                LineSelectorDevice line = exchange.line(level % 10 * 10 + place % 10);
                noSuchLine = line == null;
                if (line != null && !isBusy(line)) {
                    called = line;
                }
            }
            on[H] = call && called != null && !is(G) && !gaveUp;
            boolean forgotten = call && !is(E) && level == 0 && toneClock >= PATIENCE;
            on[G] = call && (is(G) || gaveUp || dialled && called == null || forgotten);
            on[F] = is(H) && is(F);
            on[J] = is(H) && (is(J) || is(F) && is(D));
            on[Z] = !call && !isHome();
            on[K] = exchange.isHeld(LineSelectorDevice.this, LineSelectorDevice.this);
            for (int k = 0; k < RELAYS; k++) {
                coils.close(k, on[k]);
            }
            feedA.connect(!is(K));
            feedB.connect(!is(K));
            answerA.connect(is(H) && is(F));
            answerB.connect(is(H) && is(F));
            if (speechA.isClosed() != (is(H) && is(F))) {
                speechA.setClosed(is(H) && is(F));
                speechB.setClosed(is(H) && is(F));
            }
            boolean rings = is(H) && !is(F);
            boolean loud = ringClock % (RING + PAUSE) < RING - 1e-9;
            ringing.set(!rings ? 0 : loud && Math.floor((ringClock + 1e-9) * 2 * PoleChanger.HERTZ) % 2 == 0 ? -1 : 1);
            wipers.on(is(H) && called != null ? exchange.selectors().indexOf(called) : -1);
            tone.sound(call && is(A) && sounds(rings && loud));
            int state = (is(A) ? 1 : 0) | (is(B) ? 2 : 0) | (is(K) ? 4 : 0) | (on[H] || is(H) ? 8 : 0);
            if (state != shown) {
                shown = state;
                exchange.news++;
            }
            known = exchange.news;
        }

        private int shown;

        private boolean sounds(boolean rings) {
            if (is(G)) {
                double beat = noSuchLine ? 0.2 : 0.5;
                return toneClock < SCOLDS && toneClock % (2 * beat) < beat - 1e-9;
            }
            return rings || level == 0 && !is(C) && !is(H);
        }

        /** Seconds from {@code clock} to the next moment the engaged tone goes on or off, or patience ends. */
        private double edge(double clock) {
            if (is(G)) {
                double beat = noSuchLine ? 0.2 : 0.5;
                return clock > SCOLDS ? Double.POSITIVE_INFINITY : beat - clock % beat;
            }
            return is(B) && level == 0 && clock < PATIENCE ? PATIENCE - clock : Double.POSITIVE_INFINITY;
        }

        private double edgeOfRing(double clock) {
            double in = clock % (RING + PAUSE), half = 0.5 / PoleChanger.HERTZ;
            return in < RING - 1e-9 ? half - (in + 1e-9) % half + 1e-9 : RING + PAUSE - in;
        }

        @Override
        protected double nextBreakpoint(double time) {
            if (known != exchange.news) {
                return time + 1e-4;
            }
            double next = Math.min(edge(toneClock), is(H) && !is(F) ? edgeOfRing(ringClock) : Double.POSITIVE_INFINITY);
            if (is(Z) && !isHome()) {
                next = Math.min(next, HOMING - homeClock);
            }
            boolean moves = false;
            for (int k = 0; k < RELAYS; k++) {
                if (through[k] == 0 && relays[k].isAtRest()) {
                    continue;
                }
                double change = relays[k].untilChange(through[k]);
                moves |= change < Double.POSITIVE_INFINITY;
                next = Math.min(next, change);
            }
            if (!steady && (moves || !is(H))) {
                next = Math.min(next, 0.004);
            }
            return time + Math.max(next, 1e-6);
        }

        @Override
        public double current() {
            return 0;
        }
    }

    // ---- what one sees ----------------------------------------------------------

    @Override
    protected void afterStep(double dt) {
        coilAmps = coils.amps();
        feedAmpsA = feedA.current();
        feedAmpsB = feedB.current();
        answerAmpsA = answerA.current();
        answerAmpsB = answerB.current();
        bridgeVoltsA = bridgeA.voltageDiff();
        bridgeVoltsB = bridgeB.voltageDiff();
        volts = network().meanPortVoltage(this, 1);
        double sum = coils.current() + Math.abs(feedA.current()) + Math.abs(answerA.current()) + Math.abs(ringing.current());
        amps = sum;
    }

    /** The number of its line, 0 to 99: two digits, tens first. */
    public int number() {
        return number;
    }

    public void setNumber(int number) {
        this.number = Math.floorMod(number, 100);
        exchange.news++;
    }

    /** How many steps up the shaft stands, 0 to 10. */
    public int level() {
        return level;
    }

    /** And how many round. */
    public int place() {
        return place;
    }

    /** Which relays are pulled in: a bit for each, A the lowest, in the order of the alphabet and the magnets last. */
    public int relays() {
        int bits = 0;
        for (int k = 0; k < RELAYS; k++) {
            bits |= is(k) ? 1 << k : 0;
        }
        return bits;
    }

    /** What its line is doing. */
    public enum State {
        IDLE, DIALLING, RINGING, TALKING, ENGAGED, NO_SUCH_LINE, CALLED
    }

    public State state() {
        if (is(K)) {
            return State.CALLED;
        }
        if (!is(B)) {
            return State.IDLE;
        }
        if (is(G)) {
            return noSuchLine ? State.NO_SUCH_LINE : State.ENGAGED;
        }
        return is(H) ? is(F) ? State.TALKING : State.RINGING : State.DIALLING;
    }

    /** The number its wipers are switched through to, or -1. */
    public int calling() {
        LineSelectorDevice line = is(H) ? called : null;
        return line == null ? -1 : line.number;
    }

    /** Steps the shaft made since the last call. */
    public int takeSteps() {
        int n = stepsMade;
        stepsMade = 0;
        return n;
    }

    /** Relays that pulled in or fell out since the last call. */
    public int takeClicks() {
        int n = clicks;
        clicks = 0;
        return n;
    }

    /** The battery's voltage, V. */
    public double volts() {
        return volts;
    }

    /** What it takes from it, A. */
    public double amps() {
        return amps;
    }
}
