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
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.CurrentSource;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import io.github.bernasdzn.voltaic.solver.tesla.Catcher;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;

/**
 * The foot of a coil that catches what a Tesla coil sends: its pick-up winding, a rectifier and a smoothing capacitor. It
 * gives direct current, as much as comes through the air, at the volts that its load lets it have, up to about 130.
 * Terminal 0 is positive.
 *
 * <p>The charge that a tick brings goes out to the network over the next one.
 */
public class ReceivingCoilDevice extends Device {
    private static final double SMOOTHING_FARADS = 0.02, SMOOTHING_OHMS = 0.02, BLEED_OHMS = 20_000;
    /** Volts on its foot for each volt that it gives: what its tap can be set to. */
    public static final double[] RATIOS = {5, 8, 12, 17, 25, 40};
    public static final int USUAL_RATIO = 3;

    private int blocks;
    private boolean toroid;
    private double earthOhms = TeslaCoilDevice.UNEARTHED_OHMS;
    private int ratio = USUAL_RATIO;

    private double coulombs;
    private double stored;
    private double topVolts, topNow;
    private CurrentSource source;
    private Capacitor capacitor;
    private PowerMeter meter;
    private double volts, amps, watts;

    public ReceivingCoilDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    public void setTower(int blocks, boolean toroid) {
        this.blocks = Math.max(0, Math.min(CoilShape.MOST_BLOCKS, blocks));
        this.toroid = toroid;
    }

    public void setEarthOhms(double ohms) {
        earthOhms = Math.min(TeslaCoilDevice.UNEARTHED_OHMS, Math.max(1, ohms));
    }

    public double earthOhms() {
        return earthOhms;
    }

    /** Which of {@link #RATIOS} it is set to. */
    public void setRatio(int ratio) {
        this.ratio = Math.max(0, Math.min(RATIOS.length - 1, ratio));
    }

    public int ratio() {
        return ratio;
    }

    public int blocks() {
        return blocks;
    }

    public boolean hasToroid() {
        return toroid;
    }

    public void restore(double stored, int ratio) {
        this.stored = Math.max(0, stored);
        setRatio(ratio);
    }

    public double stored() {
        return stored;
    }

    /** It, as a coil with {@code farads} on a top {@code height} over the ground and {@code apart} metres away sees it; null without a winding. */
    public Catcher catcher(double farads, double height, double myHeight, double apart) {
        if (blocks == 0) {
            return null;
        }
        double c = CoilShape.topFarads(blocks, toroid);
        double through = Math.min(0.3 * Math.min(c, farads), CoilShape.farThrough(farads, height, c, myHeight, Math.max(1, apart)));
        return new Catcher(CoilShape.windingHenries(blocks), c,
            CoilShape.windingOhms(blocks, CoilShape.windingHertz(blocks, toroid)) + earthOhms, through, stored, RATIOS[ratio]);
    }

    /** What it caught in the tick that went by. */
    public void caught(Catcher c) {
        coulombs += c.coulombs();
        topNow = Math.max(topNow, c.peak());
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        int n = circuit.addNode();
        source = circuit.add(new CurrentSource(t[1], n, 0));
        capacitor = circuit.add(new Capacitor(n, t[1], SMOOTHING_FARADS, stored));
        Resistor lead = circuit.add(new Resistor(n, t[0], SMOOTHING_OHMS));
        circuit.add(new Resistor(n, t[1], BLEED_OHMS));
        meter = measurePower(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]), lead::current);
    }

    @Override
    protected void beforeStep(double dt) {
        source.setCurrent(coulombs / dt);
        coulombs = 0;
        topVolts = topNow;
        topNow = 0;
    }

    @Override
    protected void afterStep(double dt) {
        stored = Math.max(0, capacitor.voltageDiff());
        volts = meter.voltage().mean();
        amps = meter.current().mean();
        watts = meter.power();
    }

    public double volts() {
        return volts;
    }

    /** What it gives. */
    public double amps() {
        return amps;
    }

    public double watts() {
        return watts;
    }

    /** On its top, volts. */
    public double topVolts() {
        return topVolts;
    }
}
