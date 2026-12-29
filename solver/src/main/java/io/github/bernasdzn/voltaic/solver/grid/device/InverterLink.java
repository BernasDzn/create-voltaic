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
package io.github.bernasdzn.voltaic.solver.grid.device;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.BoostConverter;
import io.github.bernasdzn.voltaic.solver.element.Bridge;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * An inverter: DC on one side, AC on the other, and power either way. On the {@linkplain #dcSide() DC side} a
 * {@link BoostConverter} keeps a link of capacitors full, whatever the line's volts; on the {@linkplain #acSide() AC side}
 * a {@link Bridge} of transistors makes sine waves of what the link holds. The two have nothing in common but the energy in
 * the link, so they are devices of their own, in networks of their own, that settle what went through once a tick.
 *
 * <p>What the bridge does is up to its {@link Duty}:
 * <ul>
 *   <li>{@link Duty#SUPPLY}: mains, 240 V on one phase. It gives its line a little less frequency the more it is loaded,
 *   as the governor of an alternator does, and so shares a load with whatever else feeds the line. Set below the line's
 *   frequency it takes power from the line and puts it into the DC side. Before it joins a live line it gets in step.</li>
 *   <li>{@link Duty#DRIVE}: three phases for a motor, any frequency up to {@value #MOST_HZ} Hz in either sequence, with volts
 *   in proportion so that the motor's iron stays as magnetized as at its rating; past its rated frequency the volts have no
 *   further to go. It goes from one speed to the next no faster than its transistors can stand.</li>
 * </ul>
 */
public final class InverterLink {
    public enum Duty {
        SUPPLY(1, 10_000, 2.5, 0.01, 0.1), DRIVE(3, 12_000, 1.8, 0.01, 0.02);

        final int lines;
        /** What it is good for without end, volt-amperes. */
        public final double va;
        /** The most amps for a moment, of the rated ones. */
        final double most;
        final double ohmsPu, reactancePu;

        Duty(int lines, double va, double most, double ohmsPu, double reactancePu) {
            this.lines = lines;
            this.va = va;
            this.most = most;
            this.ohmsPu = ohmsPu;
            this.reactancePu = reactancePu;
        }

        /** Rated volts over a line's switches, RMS: what the line has against the middle. */
        double phaseVolts() {
            return lines == 1 ? VOLTS : VOLTS / Math.sqrt(3);
        }

        /** Rated amps in a line, RMS. */
        public double ratedAmps() {
            return va / lines / phaseVolts();
        }
    }

    /** What it is doing, or why it isn't. */
    public enum Status {
        /** Nothing on the DC side, or too little. */
        NO_SUPPLY,
        /** More on the DC side than it stands. */
        OVER_VOLTS,
        /** Its capacitors are filling. */
        FILLING,
        /** Switched off, or told to stand still. */
        AT_REST,
        /** There is something on its line already, and it gets in step with it. */
        MATCHING,
        /** It gives power, or would. */
        RUNNING,
        /** It takes power from its AC side and puts it into the DC side. */
        FEEDING_BACK,
        /** At its limit: the volts give way. */
        LIMITING,
        /** It switched itself off, and tries again in a moment: too much for too long, */
        OVERLOADED,
        /** too hot, */
        HOT,
        /** or its supply couldn't keep up. */
        STARVED
    }

    /** Rated volts on the AC side, RMS, between two lines. */
    public static final double VOLTS = 240;
    /** Rated frequency, up to which a drive raises the volts. */
    public static final double HZ = 50;
    /** What a supply can be set to. */
    public static final double LEAST_SUPPLY_HZ = 45, MOST_SUPPLY_HZ = 65;
    /** The most that a drive goes up to. */
    public static final double MOST_HZ = 100;
    /** Below this the contactor on the DC side doesn't pull in; above that it would let the line straight into the link. */
    public static final double LEAST_VOLTS = 100, MOST_VOLTS = 2500;
    /** Frequency that a supply gives up at full load, of its own: what alternators have too. */
    public static final double DROOP = 0.04;

    private static final double LINK_VOLTS = 2600, LINK_JOULES = 6000;
    private static final double LINK_FARADS = 2 * LINK_JOULES / (LINK_VOLTS * LINK_VOLTS);
    private static final double CHOKE_HENRIES = 2e-3, CHOKE_OHMS = 0.02;
    private static final double CHARGE_AMPS = 15;
    private static final double IDLE_WATTS = 40;
    /** What a pair of switches drops, volts, and with it watts for every ampere of a line. */
    private static final double SWITCH_VOLTS = 2;
    private static final double BLEED_OHMS = 50_000, TIE_OHMS = 200_000;
    /** The link's volts, of the full ones: from where it starts, and where it gives up. */
    private static final double STARTS = 0.93, GIVES_UP = 0.6;
    private static final double AMBIENT_C = 20, RISE_C = 60, HOTTEST_C = 120, HEATS_SECONDS = 30;

    private final Duty duty;
    private final DcSide dc;
    private final AcSide ac;
    /** Joules that the bridge took out of the link since the beginning, less what it brought. */
    private volatile double taken;
    private volatile double share;
    private volatile boolean dcLive, dcOver;

    public InverterLink(long dcId, long acId, Duty duty) {
        this.duty = duty;
        dc = new DcSide(dcId);
        ac = new AcSide(acId);
    }

    public Duty duty() {
        return duty;
    }

    public DcSide dcSide() {
        return dc;
    }

    public AcSide acSide() {
        return ac;
    }

    /** The link's volts, of the full ones. */
    public double linkShare() {
        return share;
    }

    public Status status() {
        return ac.status();
    }

    /** What it was saved with. */
    public void restore(double joules, double temperatureC, double angle, double hertz, double peak, boolean closed) {
        dc.joules = Math.max(0, joules);
        share = Math.sqrt(dc.joules / LINK_JOULES);
        dcLive = share > GIVES_UP;
        ac.temperatureC = temperatureC;
        ac.state.angle = angle;
        ac.state.omega = 2 * Math.PI * hertz;
        ac.state.peak = peak;
        ac.state.closed = closed;
        ac.ready = closed;
        ac.pace = 2 * Math.PI * hertz; // a drive goes on from there, its motor turning and magnetized
        ac.stands = AcSide.MAGNETIZES_SECONDS;
    }

    // ---- the DC side ---------------------------------------------------------------

    /** Terminals: 0 the line's +, 1 its &minus;; the other way round does no harm. */
    public final class DcSide extends Device {
        private BoostConverter element;
        private Signal lineVolts, lineAmps;
        private double joules;
        private double settled;
        private double restVolts;
        private double chargeVolts = 1.1;
        private double volts, amps, burnt;

        DcSide(long id) {
            super(id);
        }

        public InverterLink link() {
            return InverterLink.this;
        }

        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        public boolean hearsSwings() {
            return false;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            BoostConverter was = element;
            element = circuit.add(new BoostConverter(t[0], t[1], CHOKE_HENRIES, CHOKE_OHMS, LINK_FARADS, LINK_VOLTS));
            element.setJoules(joules);
            element.setClosed(was != null && was.isClosed());
            circuit.add(new Resistor(t[0], t[1], BLEED_OHMS));
            lineVolts = measure(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]));
            lineAmps = measure(element::current);
        }

        /**
         * The volts at which it stops charging what feeds it, for each volt that a battery there is called by: 1.1 is
         * 132 V on 120 V. It takes the nearest number of 120 V batteries in series for what is there.
         */
        public void setChargeVolts(double perVolt) {
            chargeVolts = Math.max(1, Math.min(1.25, perVolt));
        }

        public double chargeVolts() {
            return chargeVolts;
        }

        @Override
        protected void beforeStep(double dt) {
            double v = Math.abs(volts);
            boolean on = v >= LEAST_VOLTS * (element.isClosed() ? 0.6 : 1) && v <= MOST_VOLTS;
            element.setClosed(on);
            dcLive = on;
            dcOver = v > MOST_VOLTS;
            double load = (taken - settled) / dt;
            // (its own load pulls the line down, and what it gives back lifts it)
            if (Math.abs(load) < 0.05 * duty.va && (amps() > -0.05 || v < restVolts)) {
                restVolts = v;
            }
            double nominal = 120 * Math.max(1, Math.rint(restVolts / 120));
            boolean idles = on && joules > 0.01 * LINK_JOULES;
            element.setLoad(load + (idles ? IDLE_WATTS : 0));
            double most = duty.va * 1.4 / Math.max(LEAST_VOLTS, v);
            element.setLimits(most, most, Math.min(CHARGE_AMPS, most), 0.7 * restVolts, Math.max(chargeVolts * nominal, restVolts));
            asked = load;
        }

        private double asked;

        @Override
        protected void afterStep(double dt) {
            settled += asked * dt;
            volts = lineVolts.mean();
            amps = lineAmps.mean();
            joules = element.joules();
            burnt = element.takeBurnt() / dt;
            share = Math.sqrt(joules / LINK_JOULES);
        }

        /** Of the line, over the last tick. */
        public double volts() {
            return volts;
        }

        /** What it draws from the line; negative when it gives some back. */
        public double amps() {
            return amps * (volts < 0 ? -1 : 1);
        }

        public double watts() {
            return volts * amps;
        }

        /** Watts that its braking resistor burns, as nobody on the line takes them. */
        public double burning() {
            return burnt;
        }

        public double joules() {
            return joules;
        }
    }

    // ---- the AC side ---------------------------------------------------------------

    /**
     * Terminals of a supply: 0 the line, 1 the neutral. Of a drive: 0, 1 and 2 the three lines, and 3 that is not there.
     */
    public final class AcSide extends Device implements Bridge.Brain {
        private final Bridge.State state = new Bridge.State(duty.lines);
        private Bridge bridge;
        private final PowerMeter[] meters = new PowerMeter[duty.lines];
        private final double rated = Math.sqrt(2) * duty.phaseVolts(), ratedAmps = Math.sqrt(2) * duty.ratedAmps();

        // what is asked of it
        private boolean on = true;
        private double hertz = duty == Duty.SUPPLY ? HZ : 0;

        private boolean ready;
        private Status stopped;
        private double wait;
        private double overdone;
        private double temperatureC = AMBIENT_C;
        /** A supply's: watts and vars smoothed, how far it still is from its own frequency after getting in step. */
        private double watts, vars, away, relief;
        /** While it is open: the line's frequency as it makes it out, rad/s, and how long it has been in step or dead. */
        private double line, agrees, dead, alive;
        /** A drive's: how long it has stood still with current in the motor, and its load, smoothed. */
        private double stands, active;
        /** How long it finds a line dead before it takes it on, seconds: not the same for all, or two on one line would start against each other. */
        private final double deadline;
        // readings
        private double volts, amps, power, limited, peakAmps;

        AcSide(long id) {
            super(id);
            deadline = 0.3 + 0.1 * ((id * 0x9E3779B97F4A7C15L >>> 40) % 10);
        }

        public InverterLink link() {
            return InverterLink.this;
        }

        @Override
        public int terminalCount() {
            return duty.lines == 1 ? 2 : 4;
        }

        @Override
        public Domain domain() {
            return Domain.AC;
        }

        @Override
        public boolean hearsSwings() {
            return false;
        }

        @Override
        public double sourceFrequency() {
            return state.closed ? hertz() : 0;
        }

        @Override
        public double frequencyWeight() {
            return state.closed ? duty.va : 1e-9;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            double ohms = duty.phaseVolts() / duty.ratedAmps();
            int[] lines = duty.lines == 1 ? new int[] {t[0]} : new int[] {t[0], t[1], t[2]};
            int middle = duty.lines == 1 ? t[1] : circuit.addNode();
            bridge = circuit.add(new Bridge(lines, middle, duty.ohmsPu * ohms, duty.reactancePu * ohms / (2 * Math.PI * HZ),
                duty.most * ratedAmps, state, this));
            for (int n = 0; n < lines.length; n++) {
                int k = n;
                circuit.add(new Resistor(lines[n], middle, TIE_OHMS));
                meters[n] = measurePower(() -> circuit.nodeVoltage(lines[k]) - circuit.nodeVoltage(middle), () -> bridge.current(k));
            }
            if (duty.lines == 3) {
                circuit.add(new Resistor(t[3], middle, TIE_OHMS));
            }
        }

        /** Switches it on or off. */
        public void setOn(boolean on) {
            this.on = on;
        }

        public boolean isOn() {
            return on;
        }

        /** The frequency to give: for a supply without load, for a drive with the other sequence below 0. */
        public void setHertz(double hertz) {
            double was = this.hertz;
            this.hertz = duty == Duty.SUPPLY ? Math.max(LEAST_SUPPLY_HZ, Math.min(MOST_SUPPLY_HZ, hertz))
                : Math.max(-MOST_HZ, Math.min(MOST_HZ, hertz));
            if (state.closed) {
                away += 2 * Math.PI * (was - this.hertz); // it goes there smoothly
            }
        }

        public double setHertz() {
            return hertz;
        }

        // ---- once a tick

        @Override
        protected void beforeStep(double dt) {
            wait = Math.max(0, wait - dt);
            if (!ready && share >= STARTS && dcLive) {
                ready = true;
            } else if (ready && share < GIVES_UP) {
                ready = false;
                if (state.closed && dcLive) {
                    trip(Status.STARVED, 3);
                }
            }
            if (overdone > 1) {
                trip(Status.OVERLOADED, 4);
            } else if (temperatureC > HOTTEST_C) {
                trip(Status.HOT, 10);
            }
            if (wait == 0) {
                stopped = null;
            }
            if (!allowed() && state.closed) {
                state.drop();
                bridge.quit();
            }
            state.limited = 0;
        }

        private void trip(Status why, double seconds) {
            stopped = why;
            wait = seconds;
            overdone = 0;
        }

        private boolean allowed() {
            return on && ready && stopped == null;
        }

        @Override
        protected void afterStep(double dt) {
            taken += state.joules;
            state.joules = 0;
            limited = state.limited / dt;
            double v = 0, squares = 0, p = 0, peak = 0;
            for (PowerMeter m : meters) {
                v += m.voltage().rms() / meters.length;
                squares += m.current().rms() * m.current().rms() / meters.length;
                p += m.power();
                peak = Math.max(peak, m.current().peak());
            }
            power = p;
            volts = v * (duty.lines == 3 ? Math.sqrt(3) : 1);
            amps = Math.sqrt(squares);
            peakAmps = peak;
            taken += SWITCH_VOLTS * duty.lines * 0.9 * amps * dt;
            double x = amps / duty.ratedAmps();
            temperatureC += (AMBIENT_C + RISE_C * x * x - temperatureC) * (1 - Math.exp(-dt / HEATS_SECONDS));
            // held at its limit it gives what the load makes of it: a motor that starts, for a moment; a short, never
            overdone = Math.max(0, overdone + (limited > 0.2 ? volts < 0.5 * wantedVolts() ? dt : dt / 8 : -dt));
        }

        private double wantedVolts() {
            return duty == Duty.SUPPLY ? VOLTS : VOLTS * Math.min(1, Math.abs(state.peak) / rated);
        }

        // ---- after every step

        @Override
        public void stepped(Bridge b, double dt) {
            if (duty == Duty.SUPPLY) {
                supply(dt);
            } else {
                drive(dt);
            }
        }

        private void supply(double dt) {
            double set = 2 * Math.PI * hertz;
            double most = 1.15 * rated * share;
            if (!state.closed) {
                look(dt, set);
                return;
            }
            double p = state.power / duty.va, q = 0.5 * state.peak * state.lagging / duty.va;
            double k = dt / (0.04 + dt);
            watts += (p - watts) * k;
            vars += (q - vars) * k;
            double gives = DROOP * watts;
            double over = Math.abs(watts) - 1.05;
            if (over > 0) {
                gives += Math.signum(watts) * 0.12 * over;
            }
            // a link that runs full takes nothing more from the line, and one that runs empty leaves the load to others
            double link = share - 1;
            double off = Math.abs(link) < 0.02 ? 0 : link - Math.copySign(0.02, link);
            relief = Math.max(-0.1, Math.min(0.1, relief + (3 * off - relief / 5) * dt));
            double shift = relief + 0.6 * Math.max(-0.1, Math.min(0.1, off));
            away -= away * dt / 0.8;
            state.omega = set * (1 - gives + shift) + away;
            double to = Math.min(most, rated * (1 - DROOP * Math.max(-1.5, Math.min(1.5, vars))));
            double rise = rated * dt / 0.3;
            state.peak = Math.max(state.peak - rise, Math.min(state.peak + rise, to));
        }

        /** Open: is the line dead, or is there a wave on it, and does this one's own lie on top of it? */
        private void look(double dt, double set) {
            if (state.omega == 0) {
                state.omega = line = set;
            }
            if (!allowed()) {
                agrees = dead = alive = 0;
                state.omega = line = set;
                return;
            }
            double v = Math.hypot(state.linesInStep, state.linesAhead);
            if (v < 0.1 * rated) {
                dead += dt;
                agrees = alive = 0;
                state.omega = line = set;
                if (dead > deadline) {
                    begin(set, 0);
                }
                return;
            }
            dead = 0;
            alive += dt;
            double ahead = Math.atan2(state.linesAhead, state.linesInStep);
            line = Math.max(0.7 * set, Math.min(1.4 * set, line + 80 * ahead * dt));
            state.omega = line + 18 * ahead;
            boolean fits = v > 0.7 * rated && v < 1.3 * rated && Math.abs(line - set) < 0.12 * set;
            agrees = fits && Math.abs(ahead) < 0.13 ? agrees + dt : 0;
            if (agrees > 0.3) {
                begin(line, v);
            }
        }

        private void begin(double omega, double peak) {
            away = omega - 2 * Math.PI * hertz;
            state.omega = omega;
            state.peak = peak;
            state.closed = true;
            state.inStep = state.lagging = 0;
            watts = vars = relief = agrees = dead = alive = 0;
        }

        private void drive(double dt) {
            double base = 2 * Math.PI * HZ;
            double to = 2 * Math.PI * hertz;
            if (!state.closed) {
                if (allowed() && hertz != 0) {
                    state.closed = true;
                    state.omega = state.peak = state.behind = 0;
                    stands = active = pace = 0;
                }
                return;
            }
            // of the rated current: what makes torque, below 0 when it is torque backward, and all of it
            double torque = state.inStep / ratedAmps, all = Math.hypot(state.inStep, state.lagging) / ratedAmps;
            active += (torque - active) * dt / (0.15 + dt);
            boolean brakes = state.power < -0.02 * duty.va;
            // up to the speed that is asked for, no faster than the current, and the link, allow
            double rate = base / RAMP_SECONDS, off = to - pace;
            double hold = Math.max(0, Math.min(1, (LIMIT - all) / 0.15));
            double step = Math.signum(off) * Math.min(Math.abs(off), rate * hold * dt);
            boolean speedsUp = step * pace >= 0;
            if (speedsUp && share < 0.9 || !speedsUp && share > 1.05) {
                step = 0; // the supply doesn't keep up, or the brakes don't
            }
            if (stands < MAGNETIZES_SECONDS) {
                stands += dt; // the iron first
                step = 0;
            }
            pace += step;
            double excess = Math.max(all - LIMIT, share < 0.85 && !brakes ? (0.85 - share) * 4 : 0);
            if (excess > 0) { // too much: a slower field for one that pulls, a faster one for one that is pulled
                double give = Math.min(3, excess * 6) * rate * dt;
                pace = brakes ? pace + Math.signum(pace) * give : Math.signum(pace) * Math.max(0, Math.abs(pace) - give);
            }
            // The rotor falls behind the field by so much for every ampere that turns it: that is made up for, slowly.
            // And at once the field gives way a little to a pull, which is what keeps a motor from swinging on it.
            double slip = SLIP * Math.max(-1.5, Math.min(1.5, active)), sway = SWAY * Math.max(-1, Math.min(1, torque - active));
            state.omega = pace == 0 && to == 0 ? 0 : pace + base * (slip - sway);
            // Volts for the flux, whichever way it turns, and what the winding's own resistance takes of them: in step with
            // the wave for the current that makes torque, a quarter behind for the one that makes the flux.
            double pu = state.omega / base, most = Math.min(rated, 1.15 * rated * share);
            state.peak = Math.max(-most, Math.min(most, rated * pu))
                + (Math.abs(pu) < 1 ? 0.9 * WINDING * rated * Math.max(-1.5, Math.min(1.5, torque)) : 0);
            state.behind = WINDING * rated * MAGNETIZING * Math.min(1, 1 / Math.max(Math.abs(pu), 0.01));
            if (to == 0 && pace == 0) {
                rests += dt;
                if (rests > 0.4) {
                    state.closed = false;
                    rests = 0;
                }
            } else {
                rests = 0;
            }
        }

        /** From nothing to rated frequency; the most current, of the rated, that it speeds up with. */
        private static final double RAMP_SECONDS = 1.5, LIMIT = 1.45, MAGNETIZES_SECONDS = 0.3;
        /** What it takes a motor for, per unit: the slip at rated current, the resistance of a winding and of the bridge, and the current that magnetizes. */
        private static final double SLIP = 0.04, WINDING = 0.04, MAGNETIZING = 0.48, SWAY = 0.03;
        /** Where a drive is on its way to the frequency asked for, before it makes up for slip; rad/s. */
        private double pace;
        private double rests;

        // ---- readings

        public Status status() {
            if (dcOver) {
                return Status.OVER_VOLTS;
            }
            if (!dcLive && !state.closed) {
                return Status.NO_SUPPLY;
            }
            if (stopped != null) {
                return stopped;
            }
            if (!on) {
                return Status.AT_REST;
            }
            if (!ready) {
                return Status.FILLING;
            }
            if (!state.closed) {
                return duty == Duty.DRIVE ? Status.AT_REST : Status.MATCHING;
            }
            if (limited > 0.2) {
                return Status.LIMITING;
            }
            return power < -0.01 * duty.va ? Status.FEEDING_BACK : Status.RUNNING;
        }

        /** RMS, between two lines. */
        public double volts() {
            return volts;
        }

        /** RMS, in each line. */
        public double amps() {
            return amps;
        }

        /** Watts out of it; negative when it takes some. */
        public double watts() {
            return power;
        }

        public double peakAmps() {
            return peakAmps;
        }

        /** Of what it gives now; 0 while it gives nothing. */
        public double hertz() {
            return state.closed ? Math.abs(state.omega) / (2 * Math.PI) : 0;
        }

        /** The same, below 0 with the lines in the other sequence. */
        public double signedHertz() {
            return state.closed ? state.omega / (2 * Math.PI) : 0;
        }

        /** What a drive reckons its motor turns with, hertz: its field's, less the slip that it makes up for. */
        public double motorHertz() {
            return state.closed ? pace / (2 * Math.PI) : 0;
        }

        /** Amps, of the rated ones. */
        public double load() {
            return amps / duty.ratedAmps();
        }

        public double temperatureC() {
            return temperatureC;
        }

        public Bridge.State state() {
            return state;
        }

        /** Until it tries again, seconds. */
        public double waits() {
            return wait;
        }
    }
}
