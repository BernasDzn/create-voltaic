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
import io.github.bernasdzn.voltaic.solver.element.LongStator;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * The power station of a maglev guideway: DC in, and out of it the three-phase current that runs in the winding
 * of the guideway under the train, at the frequency the train's speed asks for. A {@link BoostConverter} brings
 * whatever the line has up to {@value #LINK_VOLTS} V, so that the volts of the supply don't limit the speed; what the
 * supply can give, and the wires carry, does. {@link LongStator} is the motor.
 *
 * <p>Terminals: 0 the line's +, 1 its &minus;; the other way round does no harm.
 */
public class GuidewayStationDevice extends Device {
    public static final double LINK_VOLTS = 2700;
    /** The most phase volts that an inverter makes of it, peak, with something in hand. */
    private static final double PHASE_VOLTS = 0.96 * LINK_VOLTS / Math.sqrt(3);
    /** What its switches carry without end, and for as long as a train needs to get going; amps, peak. */
    public static final double RATED_AMPS = 500, MOST_AMPS = 800;
    /** What it draws from the line at most, and what it does until it is set to something else: what a heavy wire carries. */
    public static final double MOST_LINE_AMPS = 600, USUAL_LINE_AMPS = 100;
    /** Below this the contactor doesn't pull in; above that it would let the line straight into the link. */
    public static final double LEAST_VOLTS = 100, MOST_VOLTS = 2500;
    private static final double LINK_FARADS = 5e-3;
    private static final double CHOKE_HENRIES = 2e-3, CHOKE_OHMS = 4e-3;
    private static final double CHARGE_AMPS = 25;
    /** Fans, lamps and the controller, watts. */
    private static final double IDLE_WATTS = 150;
    /** What the switches drop, all told: watts for an ampere. */
    private static final double SWITCH_VOLTS = 6;
    /** Of its volts without the train, how far the line may be pulled down. */
    private static final double SAGS_TO = 0.7;
    private static final double BLEED_OHMS = 20_000, TIE_OHMS = 1e6;
    /** How much more current from one tick to the next, of the most. */
    private static final double RISE = 0.15;
    private static final double AMBIENT_C = 20, RISE_C = 60, HOT_C = 90, HOTTEST_C = 120, HEATS_SECONDS = 60;

    private BoostConverter element;
    private Signal lineVolts, lineAmps;
    private double joules;

    // what is asked of it
    private double wanted, speed, distance, others;
    private int bogeys;
    // what it does about it
    private double phaseAmps;
    private double given;
    /** What it lets the train have, watts: as much as the line turns out to bear. */
    private double allowed = 1e6;
    private double lineSetting = USUAL_LINE_AMPS;
    private double backAmps = USUAL_LINE_AMPS;
    private double restVolts;
    private double temperatureC = AMBIENT_C;
    // readings
    private double volts, meanAmps, force, burnt;

    public GuidewayStationDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 4; // the line's two, the cable to the track, and one that is not there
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
        // what the cable carries is worked out apart from the line: here it only needs somewhere to be
        circuit.add(new Resistor(t[2], t[1], TIE_OHMS));
        circuit.add(new Resistor(t[3], t[1], TIE_OHMS));
        lineVolts = measure(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]));
        lineAmps = measure(element::current);
    }

    /**
     * What the train on its guideway wants for the next tick: newtons forward, or back to brake it (0 for nothing).
     *
     * @param speed    the train's, m/s, whichever way
     * @param bogeys   how many of its bogeys have magnets
     * @param distance metres of cable and guideway to it
     * @param others   amps that other stations send through the winding under it, below 0 when they brake it
     */
    public void drive(double newtons, double speed, int bogeys, double distance, double others) {
        this.wanted = newtons;
        this.speed = Math.abs(speed);
        this.bogeys = bogeys;
        this.distance = Math.max(0, distance);
        this.others = others;
    }

    /** The most that it may take from the line, or give back into it, amps. */
    public void setLineAmps(double most) {
        lineSetting = Math.max(1, Math.min(MOST_LINE_AMPS, most));
    }

    /** The most that any station can push a train of so many bogeys with, newtons. */
    public static double strongestPush(int bogeys) {
        return bogeys * LongStator.BOGEY_NEWTONS_PER_AMP * MOST_AMPS;
    }

    @Override
    protected void beforeStep(double dt) {
        double v = Math.abs(volts);
        boolean on = v >= LEAST_VOLTS * (element.isClosed() ? 0.8 : 1) && v <= MOST_VOLTS;
        element.setClosed(on);
        if (Math.abs(given) < 1000) { // (its own brakes may run the volts up, and its pull down)
            restVolts = v;
        }
        double full = element.linkVolts() / LINK_VOLTS;
        // the line sags under what it draws: past some way down, more current is less power
        if (given > 0 && (v < SAGS_TO * restVolts || full < 0.9)) {
            allowed = Math.max(500, Math.min(allowed, given) * 0.94);
        } else {
            allowed = Math.min(1e6, allowed * 1.015 + 200);
        }
        backAmps = v > 1.15 * restVolts ? backAmps * 0.7 : Math.min(lineSetting, backAmps * 1.1 + 2);

        double amps = on && full > (phaseAmps == 0 ? 0.93 : 0.8) && bogeys > 0 ? phase(v, full) : 0;
        if (Math.abs(amps) > Math.abs(phaseAmps)) {
            amps = Math.max(phaseAmps - RISE * MOST_AMPS, Math.min(phaseAmps + RISE * MOST_AMPS, amps));
        }
        phaseAmps = amps;
        given = watts(amps);
        element.setLoad(on && full > 0.1 ? IDLE_WATTS + given : 0); // (the controller lives off the link)
        element.setLimits(lineSetting, backAmps, Math.min(CHARGE_AMPS, lineSetting), (SAGS_TO - 0.05) * restVolts, 1.2 * restVolts);
        wanted = 0; // unless the train asks again
    }

    private double watts(double amps) {
        return amps == 0 ? 0 : new LongStator(bogeys, distance, speed, others).watts(amps) + SWITCH_VOLTS * Math.abs(amps);
    }

    /** The current for the push that is wanted, within what the volts, the line and its own heat allow. */
    private double phase(double v, double full) {
        LongStator motor = new LongStator(bogeys, distance, speed, others);
        double most = MOST_AMPS * Math.max(0.5, Math.min(1, (HOTTEST_C - temperatureC) / (HOTTEST_C - HOT_C)));
        double i = Math.min(most, Math.abs(wanted) / motor.newtonsPerAmp());
        if (wanted > 0) {
            i = Math.min(i, motor.mostAmps(PHASE_VOLTS));
            // a link that gets less than it gives sinks, and with it what is given
            double left = Math.min(allowed, 0.98 * lineSetting * v * Math.max(0.2, Math.min(1, 1 + 5 * (full - 0.97))) - IDLE_WATTS);
            return Math.min(i, motor.ampsFor(Math.max(0, left), SWITCH_VOLTS));
        }
        i = -Math.min(i, Math.min(motor.bestBrakingAmps(), motor.mostBrakingAmps(PHASE_VOLTS)));
        // too slow to bring anything in: the brakes on its skids do the rest
        return motor.watts(i) + SWITCH_VOLTS * -i < 0 ? i : 0;
    }

    @Override
    protected void afterStep(double dt) {
        volts = lineVolts.mean();
        meanAmps = lineAmps.mean();
        joules = element.joules();
        burnt = element.takeBurnt() / dt;
        force = phaseAmps * bogeys * LongStator.BOGEY_NEWTONS_PER_AMP;
        double x = phaseAmps / RATED_AMPS;
        temperatureC += (AMBIENT_C + RISE_C * x * x - temperatureC) * (1 - Math.exp(-dt / HEATS_SECONDS));
    }

    // ---- readings ------------------------------------------------------------------

    /** Of the line, over the last tick. */
    public double volts() {
        return volts;
    }

    /** What it draws from the line; negative when it gives some back. */
    public double amps() {
        return meanAmps * (volts < 0 ? -1 : 1);
    }

    public double watts() {
        return volts * meanAmps;
    }

    /** What the train was pushed with over the last tick, newtons; negative when it was braked. */
    public double force() {
        return force;
    }

    /** What it sends through the winding under the train, amps, peak; below 0 when it brakes it. */
    public double phaseAmps() {
        return phaseAmps;
    }

    /** Volts that it puts on the winding for that, peak, from each core to the middle. */
    public double phaseVolts() {
        return bogeys == 0 || phaseAmps == 0 ? 0 : new LongStator(bogeys, distance, speed, others).volts(phaseAmps);
    }

    /** Cycles a second of that current. */
    public double hertz() {
        return phaseAmps == 0 ? 0 : speed / (2 * LongStator.POLE_PITCH);
    }

    /** Watts that the braking resistor burns, as nobody on the line takes them. */
    public double burning() {
        return burnt;
    }

    /** Whether it has a line and its link is full: ready for a train. */
    public boolean isLive() {
        double v = Math.abs(volts);
        return v >= 0.8 * LEAST_VOLTS && v <= MOST_VOLTS && linkShare() > 0.8;
    }

    public boolean isOverVolts() {
        return Math.abs(volts) > MOST_VOLTS;
    }

    /** The link's volts, of what they should be. */
    public double linkShare() {
        return Math.sqrt(joules * 2 / LINK_FARADS) / LINK_VOLTS;
    }

    public double joules() {
        return joules;
    }

    public double temperatureC() {
        return temperatureC;
    }

    /** What it was saved with. */
    public void restore(double joules, double temperatureC) {
        this.joules = Math.max(0, joules);
        this.temperatureC = temperatureC;
        if (element != null) {
            element.setJoules(this.joules);
        }
    }
}
