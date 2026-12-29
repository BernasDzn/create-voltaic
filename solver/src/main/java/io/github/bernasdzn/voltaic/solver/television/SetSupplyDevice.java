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
package io.github.bernasdzn.voltaic.solver.television;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

/**
 * The power supply of a television set, a camera or a transmitter: valve heaters in one string straight across the mains, and
 * a rectifier with two smoothing capacitors for the anodes. Such sets had no transformer so that they would run on direct
 * mains as well as on alternating, and so does this, whichever way round it is wired.
 */
public final class SetSupplyDevice extends Device {
    /** Points of the supply's direct voltage over a tick that are kept. */
    public static final int POINTS = 64;
    /** Seconds until its heaters are two thirds of the way to where they are going. */
    private static final double WARMING = 2.2;
    /** Of the rated volts: for this long over this much, the fuse goes. */
    private static final double TOO_MUCH = 1.4, TOO_LONG = 0.5;
    /** The direct voltage at rated mains, of the mains' effective value: between what direct and alternating mains make. */
    private static final double DIRECT = 0.86;
    /** Of the watts that go through the rectifier: what gets as far as the anodes. The rest warms the valves and resistors. */
    private static final double PAST_RECTIFIER = 0.65;

    private final double volts, watts;
    private boolean on, blown;
    private double heat, over;
    private double first, second;
    private Switch mains;
    private Capacitor reservoir, smoothing;
    private PowerMeter meter;
    private double drawn, rms;

    private final float[] wave = new float[POINTS];
    private float[] direct = new float[POINTS];
    private double at;
    private int filled;

    /** {@code watts}: a third of it for the heaters. */
    public SetSupplyDevice(long id, double volts, double watts, boolean on) {
        super(id);
        this.volts = volts;
        this.watts = watts;
        this.on = on;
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
        int a = circuit.addNode(), b = t[1], p = circuit.addNode(), n = circuit.addNode(), q = circuit.addNode(), d = circuit.addNode();
        mains = circuit.add(new Switch(t[0], a, on && !blown, 0.05, 1e9));
        circuit.add(new Resistor(a, b, volts * volts / (watts / 3)));
        double load = volts * DIRECT * volts * DIRECT / (watts * 2 / 3 * PAST_RECTIFIER);
        // rectifier valves: some 12 V at the current they are for
        double n1 = 25, is = volts * DIRECT / load / Math.exp(12 / (n1 * Diode.VT));
        circuit.add(new Diode(a, d, is, n1, 0));
        circuit.add(new Diode(b, d, is, n1, 0));
        circuit.add(new Diode(n, a, is, n1, 0));
        circuit.add(new Diode(n, b, is, n1, 0));
        // the resistor before the reservoir keeps alternating mains from charging it to their peak
        circuit.add(new Resistor(d, p, load * 0.10));
        reservoir = circuit.add(new Capacitor(p, n, 0.08 / load, first));
        circuit.add(new Resistor(p, q, load * 0.05));
        smoothing = circuit.add(new Capacitor(q, n, 0.08 / load, second));
        circuit.add(new Resistor(q, n, load));
        meter = measurePower(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]), mains::current);
    }

    @Override
    protected boolean samplesSubSteps() {
        return true;
    }

    @Override
    protected void beforeStep(double dt) {
        at = 0;
        filled = 0;
    }

    @Override
    protected void subStep(double time, double dt) {
        at += dt;
        float v = (float) (smoothing.voltageDiff() / (volts * DIRECT));
        while (filled < POINTS && at >= (filled + 0.999) * 0.05 / POINTS) {
            wave[filled++] = v;
        }
    }

    @Override
    protected void afterStep(double dt) {
        first = reservoir.voltageDiff();
        second = smoothing.voltageDiff();
        float last = (float) (second / (volts * DIRECT));
        while (filled < POINTS) {
            wave[filled++] = last;
        }
        direct = wave.clone();
        rms = meter.voltage().rms();
        drawn = meter.power();
        double hot = on && !blown ? Math.min(1.2, rms / volts) : 0;
        heat += (hot - heat) * (1 - Math.exp(-dt / WARMING));
        over = on && !blown && rms > TOO_MUCH * volts ? over + dt : 0;
        if (over > TOO_LONG) {
            blown = true;
            mains.setClosed(false);
        }
    }

    public void setOn(boolean on) {
        this.on = on;
        if (!on) {
            blown = false; // whoever switches it off sees to the fuse
        }
        if (mains != null) {
            mains.setClosed(on && !blown);
        }
    }

    public boolean isOn() {
        return on;
    }

    public boolean isBlown() {
        return blown;
    }

    public double ratedVolts() {
        return volts;
    }

    public double ratedWatts() {
        return watts;
    }

    /** How warm the heaters are, 1 at rated volts. */
    public double heat() {
        return heat;
    }

    public void restore(double heat, boolean blown) {
        this.heat = heat;
        this.blown = blown;
    }

    /** The direct voltage over the last tick, of what it is at rated mains. */
    public float[] direct() {
        return direct;
    }

    /** Effective volts at its terminals, and watts drawn, over the last tick. */
    public double mainsVolts() {
        return rms;
    }

    public double power() {
        return drawn;
    }

    /** How well what it feeds can work, 0 to 1: warm cathodes and enough volts. */
    public double vigour() {
        double emission = Math.max(0, Math.min(1, 2 * heat - 1)), v = direct[POINTS - 1];
        return emission * Math.max(0, Math.min(1.1, 1.6 * v - 0.5));
    }
}
