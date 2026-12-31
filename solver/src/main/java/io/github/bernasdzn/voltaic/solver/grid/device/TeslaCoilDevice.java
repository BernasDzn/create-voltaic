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
import io.github.bernasdzn.voltaic.solver.element.BridgeRectifier;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SaturableInductor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import io.github.bernasdzn.voltaic.solver.grid.Signal;
import io.github.bernasdzn.voltaic.solver.tesla.Burst;
import io.github.bernasdzn.voltaic.solver.tesla.Catcher;
import io.github.bernasdzn.voltaic.solver.tesla.Channel;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;

/**
 * A Tesla coil as its supply sees it: a high-voltage transformer with a rectifier fills a tank capacitor through a
 * choke, which swings it up to nearly twice the rectifier's volts, and a valve keeps it there until the wheel of electrodes
 * comes round and empties it, as many times a second as they pass each other. So every spark is as strong as the last.
 *
 * <p>The network solves the transformer, the rectifier and what smooths it. Behind that, a tick's sparks are worked out one
 * by one with the volts that were there, and what they took is drawn from the smoothing capacitor over the next tick. What the tank held then goes through the
 * coils (see {@link Burst}). All that the network sees is reckoned on the transformer's low side.
 *
 * <p>Terminals: 0 and 1, the AC line. A contactor lets go while the wheel stands still.
 */
public class TeslaCoilDevice extends Device {
    public static final double VOLTS = 240, HZ = 50, VA = 10_000;
    /** The transformer's turns ratio: 8.4 kV on the high side, 12 kV of DC, twice that on the tank. */
    public static final double RATIO = 35;
    /** The tank capacitor. */
    public static final double TANK_FARADS = 0.15e-6;
    /** Electrodes on the wheel, and how much faster than the shaft it turns. */
    public static final int ELECTRODES = 16;
    public static final double GEAR = 6;
    /** Below this many RPM the contactor lets go. */
    public static final double LEAST_RPM = 4;
    /** Volts that it takes to jump between the electrodes as they pass. */
    static final double GAP_JUMPS = 2500;
    /** The transformer: its windings, their leakage, its core. */
    private static final double SERIES_OHMS = 0.08, LEAKAGE_HENRIES = 1.5e-3, IRON_OHMS = 1200, CORE_HENRIES = 1.2;
    private static final double KNEE_FLUX = 1.25 * Math.sqrt(2) * VOLTS / (2 * Math.PI * HZ);
    /** Behind the rectifier: what smooths it, and the choke that the tank is filled through. */
    private static final double SMOOTHING_FARADS = 1e-6, CHOKE_HENRIES = 3.2, CHOKE_OHMS = 120, BLEED_OHMS = 5e6;
    /** Volts across the valves of the rectifier together, on the low side. */
    private static final double VALVE_VOLTS = 4;
    /** Radius of the wheel at its electrodes and how wide those are, metres. */
    private static final double WHEEL_RADIUS = 0.3, ELECTRODE = 0.01;
    /** Ohms of a coil's return to the ground without an earth: only what the soil under its feet gives it. */
    public static final double UNEARTHED_OHMS = 5000;

    // what the world says
    private double rpm;
    private boolean on = true;
    private int blocks;
    private boolean toroid;
    private boolean point = true;
    private double turns = 5;
    private double earthOhms = UNEARTHED_OHMS;
    private Burst.Target target;
    private Catcher[] catchers = new Catcher[0];

    private Burst.Coil coil;
    private final Channel channel = new Channel();

    private Switch contactor;
    private BridgeRectifier rectifier;
    private SaturableInductor core;
    private Signal smoothed;
    private PowerMeter meter;
    private double leakageAmps, flux, smoothVolts;
    /** The tank, how far the wheel is from one pass to the next (0 to 1), seconds since the last spark, and where the swing began. */
    private double tankVolts, turned, sinceFired, swingsFrom;
    /** Charge that the last tick's sparks took from the smoothing capacitor, coulombs on the high side. */
    private double drawn;

    // one tick's doings
    private int bangs, hits;
    private double peak, air, struck, lost, rings, fired;
    private double seconds;
    // readings
    private double volts, amps, watts, vars, saturation;

    public TeslaCoilDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public Domain domain() {
        return Domain.AC;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    // ---- what the world does to it ------------------------------------------------------

    /** Speed of its shaft, either way. */
    public void setRpm(double rpm) {
        this.rpm = Math.abs(rpm);
    }

    public void setOn(boolean on) {
        this.on = on;
    }

    /** What stands on it: blocks of winding, whether there is a toroid on them, and whether its point is up. */
    public void setTower(int blocks, boolean toroid, boolean point) {
        if (blocks != this.blocks || toroid != this.toroid || point != this.point) {
            this.blocks = Math.max(0, Math.min(CoilShape.MOST_BLOCKS, blocks));
            this.toroid = toroid;
            this.point = point;
            coil = null;
        }
    }

    /** Turns of the primary in use. */
    public void setTurns(double turns) {
        turns = Math.max(CoilShape.LEAST_TURNS, Math.min(CoilShape.MOST_TURNS, turns));
        if (turns != this.turns) {
            this.turns = turns;
            coil = null;
        }
    }

    /** Ohms between the foot of the winding and the earth. */
    public void setEarthOhms(double ohms) {
        ohms = Math.min(UNEARTHED_OHMS, Math.max(1, ohms));
        if (Math.abs(ohms - earthOhms) > 0.02 * earthOhms) {
            earthOhms = ohms;
            coil = null;
        }
    }

    /** What its sparks go for in the next tick, or null. */
    public void setTarget(Burst.Target target) {
        this.target = target;
    }

    /** Coils that stand in its field, for the next tick. What they caught is in them afterwards. */
    public void setCatchers(Catcher... catchers) {
        this.catchers = catchers;
    }

    // ---- the coil by itself ---------------------------------------------------------------

    public double turns() {
        return turns;
    }

    public int blocks() {
        return blocks;
    }

    public boolean hasToroid() {
        return toroid;
    }

    public boolean hasPoint() {
        return point;
    }

    public double earthOhms() {
        return earthOhms;
    }

    /** The coil as it stands, or null without a winding. */
    public Burst.Coil coil() {
        if (coil == null && blocks > 0) {
            coil = coilOf(turns, blocks, toroid, point, earthOhms);
        }
        return coil;
    }

    public static Burst.Coil coilOf(double turns, int blocks, boolean toroid, boolean point, double earthOhms) {
        double hz = CoilShape.windingHertz(blocks, toroid);
        return new Burst.Coil(TANK_FARADS, CoilShape.primaryHenries(turns), CoilShape.windingHenries(blocks), CoilShape.topFarads(blocks, toroid),
            CoilShape.mutualHenries(turns, blocks), CoilShape.windingOhms(blocks, hz) + earthOhms, CoilShape.breakoutVolts(toroid, point));
    }

    /** Turns of the primary at which it rings as the winding does, to a hundredth: where one starts to tune. */
    public static double matchingTurns(int blocks, boolean toroid) {
        double lo = CoilShape.LEAST_TURNS, hi = CoilShape.MOST_TURNS, hz = CoilShape.windingHertz(Math.max(1, blocks), toroid);
        while (hi - lo > 0.01) {
            double mid = (lo + hi) / 2;
            if (tankHertz(mid) > hz) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return (lo + hi) / 2;
    }

    /** What the primary rings at, hertz. */
    public static double tankHertz(double turns) {
        return CoilShape.hertz(CoilShape.primaryHenries(turns), TANK_FARADS);
    }

    /** Sparks a second at {@code rpm}. */
    public static double bangsPerSecond(double rpm) {
        return Math.abs(rpm) / 60 * GEAR * ELECTRODES;
    }

    // ---- solving --------------------------------------------------------------------------

    private boolean wants() {
        return on && rpm >= LEAST_RPM;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        int k = circuit.addNode();
        double z = RATIO * RATIO;
        contactor = circuit.add(new Switch(t[0], k, wants(), 0.01, 1e8));
        core = circuit.add(new SaturableInductor(k, t[1], CORE_HENRIES, KNEE_FLUX, TransformerDevice.SATURATION_EXPONENT, flux));
        circuit.add(new Resistor(k, t[1], IRON_OHMS));
        rectifier = circuit.add(new BridgeRectifier(k, t[1], SERIES_OHMS, LEAKAGE_HENRIES, SMOOTHING_FARADS * z, VALVE_VOLTS,
            smoothVolts / RATIO, leakageAmps));
        smoothed = measure(rectifier::volts);
        meter = measurePower(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]), contactor::current);
    }

    @Override
    protected void beforeStep(double dt) {
        contactor.setClosed(wants());
        rectifier.setLoad((smoothVolts > 100 ? drawn / dt : 0) * RATIO + smoothVolts / BLEED_OHMS * RATIO);
    }

    @Override
    protected void afterStep(double dt) {
        leakageAmps = rectifier.current();
        smoothVolts = Math.max(0, rectifier.volts() * RATIO);
        flux = core.flux();
        volts = meter.voltage().reading();
        amps = meter.current().reading();
        watts = meter.power();
        vars = meter.reactivePower();
        saturation = core.saturation();
        turn(dt, Math.max(0, smoothed.mean() * RATIO));
    }

    /** The sparks of {@code dt} seconds. */
    private void turn(double dt, double supply) {
        bangs = hits = 0;
        peak = air = struck = lost = rings = fired = drawn = 0;
        seconds = dt;
        double per = bangsPerSecond(rpm);
        if (!wants()) {
            tankVolts *= Math.exp(-dt / (BLEED_OHMS * TANK_FARADS));
            channel.rest(dt);
            return;
        }
        double at = 0;
        while (true) {
            double wait = (1 - turned) / per;
            if (at + wait > dt) {
                charge(dt - at, supply);
                turned += (dt - at) * per;
                return;
            }
            at += wait;
            turned = 0;
            charge(wait, supply);
            if (Math.abs(tankVolts) > GAP_JUMPS) {
                bang(tankVolts);
            }
        }
    }

    /**
     * {@code dt} seconds of filling the tank: through the choke it swings past the supply's volts as far as it was short
     * of them, but for what the choke's wire takes, and the valve keeps it there.
     */
    private void charge(double dt, double supply) {
        channel.rest(dt);
        double damp = CHOKE_OHMS / (2 * CHOKE_HENRIES), w = Math.sqrt(1 / (CHOKE_HENRIES * TANK_FARADS) - damp * damp);
        if (tankVolts < supply) {
            // (a swing lasts two thousandths of a second, less than there ever is between two sparks)
            if (w * sinceFired >= Math.PI) {
                sinceFired = 0; // the supply has come up since
            }
            double full = Math.min(Math.PI, w * (sinceFired + dt)), done = Math.min(Math.PI, w * sinceFired);
            if (sinceFired == 0) {
                swingsFrom = tankVolts;
            }
            double to = supply + (swingsFrom - supply) * Math.exp(-damp * full / w) * Math.cos(full);
            if (full > done && to > tankVolts) {
                drawn += TANK_FARADS * (to - tankVolts);
                tankVolts = to;
            }
        }
        sinceFired += dt;
    }

    private void bang(double volts) {
        Burst.Coil c = coil();
        bangs++;
        fired = Math.max(fired, Math.abs(volts));
        double left = 0;
        if (c == null) {
            lost += TANK_FARADS * volts * volts / 2; // nothing up there: it dies down between the electrodes
        } else {
            double tip = 2 * Math.PI * WHEEL_RADIUS * rpm / 60 * GEAR;
            Burst.Outcome o = Burst.fire(c, volts, Math.max(5e-5, 2 * ELECTRODE / Math.max(0.1, tip)), channel, target, catchers);
            left = o.left();
            peak = Math.max(peak, o.peak());
            air += o.air();
            struck += o.target();
            lost += o.tank();
            rings += o.rings() * o.peak();
            hits += o.hit() ? 1 : 0;
        }
        tankVolts = left;
        sinceFired = 0;
    }

    // ---- readings, of the last tick ---------------------------------------------------------

    public double volts() {
        return volts;
    }

    public double amps() {
        return amps;
    }

    public double watts() {
        return watts;
    }

    public double vars() {
        return vars;
    }

    public double saturation() {
        return saturation;
    }

    /** Whether its contactor is in and there is something on the line. */
    public boolean isLive() {
        return wants() && volts > 20;
    }

    /** How many times it fired. */
    public int bangs() {
        return bangs;
    }

    public double bangsPerSecond() {
        return bangsPerSecond(rpm);
    }

    /** The most that was on the tank when it fired, volts. */
    public double firedAt() {
        return fired;
    }

    /** The most on top, volts. */
    public double topVolts() {
        return peak;
    }

    /** Metres of its sparks. */
    public double sparkLength() {
        return bangs == 0 ? 0 : channel.length();
    }

    /** Watts that went into the air as sparks, and into what they hit. */
    public double airWatts() {
        return seconds > 0 ? air / seconds : 0;
    }

    public double struckJoules() {
        return struck;
    }

    /** Watts that the gap and the tank keep. */
    public double lostWatts() {
        return seconds > 0 ? lost / seconds : 0;
    }

    /** How many of its sparks got to the target. */
    public int hits() {
        return hits;
    }

    /** Mean of the volts on top over the tick, whichever way they were: what lights a gas tube nearby. */
    public double meanTopVolts() {
        return seconds > 0 ? rings / seconds : 0;
    }
}
