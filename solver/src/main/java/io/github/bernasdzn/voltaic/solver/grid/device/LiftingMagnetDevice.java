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
import io.github.bernasdzn.voltaic.solver.element.EpmCore;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.Varistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * An electro-permanent lifting magnet, as cranes use: an NdFeB and an AlNiCo magnet in parallel
 * between steel poles, with two windings round the AlNiCo (see {@link EpmCore} for the magnetic
 * circuit and the hysteresis). A current pulse through the <b>grab</b> winding (ports 0: terminals 0, 1)
 * magnetises the AlNiCo along the NdFeB: the fluxes add and leave through the face, which then holds
 * iron with no power at all. A pulse through the <b>release</b> winding (port 1: terminals 2, 3), wound
 * the opposite way, reverses the AlNiCo: the two magnets' flux circulates inside and the face lets go.
 * It starts released (m = -1).
 * <ul>
 *   <li><b>Pulse.</b> The windings are 4.8 &Omega; each (copper, 20 &deg;C) for {@link #RATED_VOLTAGE} 120 V,
 *   about 25 A. The inductance is ~0.7 H with nothing at the face and ~1.8 H with iron on it, so the
 *   current rises with a time constant of 0.15 to 0.4 s: a pulse of half a second magnetises fully,
 *   one tick of 50 ms does not reach the AlNiCo's coercive field.</li>
 *   <li><b>Switching off.</b> A varistor across each winding (varistor voltage three times the rated
 *   voltage) takes the stored energy, so opening a switch on a winding does not arc.</li>
 *   <li><b>Heat.</b> One lumped node for both windings (pulse-rated coils: {@link #HEAT_CAPACITY},
 *   {@link #R_TH}), heated by the mean I&sup2;R over each tick, updated exactly once a tick. Above
 *   {@link #BURN_TEMPERATURE} both windings burn open until {@link #repair()}. A burnt magnet
 *   keeps the magnetisation it had, so a magnet that burnt while holding goes on holding, and one that
 *   burnt released cannot be grabbed. A burnt winding is an open switch in series: the circuit is not
 *   rebuilt by a device on its own.</li>
 * </ul>
 * Force on iron at the face is the Maxwell pull of the flux through the gaps,
 * {@code &Phi;_gap&sup2;/(&mu;0 A_p)} (two pole faces).
 */
public class LiftingMagnetDevice extends Device implements FaceMagnetDevice {
    public static final double RATED_VOLTAGE = 120;
    /** Resistance of each winding at 20 &deg;C, ohms. */
    public static final double WINDING_RESISTANCE = 4.8;
    public static final double ALPHA = 0.00393;
    public static final double AMBIENT = 20;
    /** Heat capacity of the windings, J/K. */
    public static final double HEAT_CAPACITY = 6000;
    /** Thermal resistance to ambient, K/W. */
    public static final double R_TH = 0.5;
    public static final double BURN_TEMPERATURE = 200;
    public static final double CLAMP_RATIO = 3;
    public static final double G = 9.81;

    private final EpmCore.Geometry geo;

    private double heldM = -1;
    private double heldI1;
    private double heldI2;
    private double temperature = AMBIENT;
    private boolean burnt;
    private double loadGap = 1;
    private double loadFill;

    private EpmCore core;
    private Switch grabFuse;
    private Switch releaseFuse;
    private Signal grabSignal;
    private Signal releaseSignal;
    private Signal faceSignal;
    private Signal gapSignal;
    private Signal forceSignal;
    private Signal heatSignal;
    private Signal voltageSignal;

    private double grabCurrent;
    private double releaseCurrent;
    private double faceField;
    private double gapField;
    private double loadForce;
    private double peakVoltage;

    public LiftingMagnetDevice(long id) {
        this(id, EpmCore.Geometry.DEFAULT);
    }

    public LiftingMagnetDevice(long id, EpmCore.Geometry geo) {
        super(id);
        this.geo = geo;
    }

    public EpmCore.Geometry geometry() {
        return geo;
    }

    /** Restores saved state before the first build: magnetisation, temperature in &deg;C, burnt-out flag. */
    public void restore(double magnetisation, double temperature, boolean burnt) {
        this.heldM = Math.max(-1, Math.min(1, magnetisation));
        this.temperature = temperature;
        this.burnt = burnt;
        heldI1 = 0;
        heldI2 = 0;
        if (core != null) {
            core.setMagnetisation(heldM);
        }
        apply();
    }

    /** Winding resistance at {@code celsius}. */
    public static double resistanceAt(double celsius) {
        return WINDING_RESISTANCE * (1 + ALPHA * (celsius - 20));
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public Domain domain() {
        return Domain.DC;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        int m1 = circuit.addNode();
        int m2 = circuit.addNode();
        double r = resistanceAt(temperature);
        grabFuse = circuit.add(new Switch(t[0], m1, !burnt));
        releaseFuse = circuit.add(new Switch(t[2], m2, !burnt));
        core = circuit.add(new EpmCore(m1, t[1], m2, t[3], geo, r, r, heldM, heldI1, heldI2));
        core.initialLoad(loadGap, loadFill);
        Varistor clampGrab = circuit.add(new Varistor(t[0], t[1], CLAMP_RATIO * RATED_VOLTAGE));
        Varistor clampRelease = circuit.add(new Varistor(t[2], t[3], CLAMP_RATIO * RATED_VOLTAGE));
        EpmCore c = core;
        double ap = geo.poleArea();
        voltageSignal = measure(() -> Math.max(Math.abs(clampGrab.voltageDiff()), Math.abs(clampRelease.voltageDiff())));
        grabSignal = measure(() -> burnt ? 0 : c.current1());
        releaseSignal = measure(() -> burnt ? 0 : c.current2());
        heatSignal = measure(() -> {
            double a = c.current1();
            double b = c.current2();
            return burnt ? 0 : a * a * c.grabResistance() + b * b * c.releaseResistance();
        });
        faceSignal = measure(() -> c.openFlux() / ap);
        gapSignal = measure(() -> c.gapFlux() / ap);
        forceSignal = measure(() -> {
            double f = c.gapFlux();
            return f * f / (EpmCore.MU0 * ap);
        });
    }

    private void apply() {
        if (grabFuse != null) {
            grabFuse.setClosed(!burnt);
            releaseFuse.setClosed(!burnt);
        }
        if (core != null) {
            double r = resistanceAt(temperature);
            core.setGrabResistance(r);
            core.setReleaseResistance(r);
        }
    }

    /**
     * Puts iron at the face: the gap to it in metres and the fraction of the face it covers. Game
     * thread, between ticks.
     */
    public void setLoad(double gapMetres, double fill) {
        loadGap = gapMetres;
        loadFill = fill;
        if (core != null) {
            core.setLoad(gapMetres, fill);
        }
    }

    @Override
    protected void afterStep(double dt) {
        heldM = core.magnetisation();
        heldI1 = burnt ? 0 : core.current1();
        heldI2 = burnt ? 0 : core.current2();
        grabCurrent = grabSignal.reading();
        releaseCurrent = releaseSignal.reading();
        peakVoltage = voltageSignal.peak();
        faceField = faceSignal.rms();
        gapField = gapSignal.rms();
        loadForce = forceSignal.timeMean();
        advanceThermal(heatSignal.timeMean(), dt);
    }

    /**
     * Advances the thermal model by {@code dt} seconds at a constant heating {@code watts} (exact
     * exponential step) and burns the windings out above {@link #BURN_TEMPERATURE}. {@link #afterStep}
     * calls it once a tick; tests may call it to age a magnet quickly.
     */
    public void advanceThermal(double watts, double dt) {
        temperature = thermalStep(temperature, watts, dt);
        if (temperature > BURN_TEMPERATURE) {
            burnt = true;
        }
        apply();
    }

    /** One exact step of the lumped thermal node: new temperature (&deg;C) after {@code dt} at {@code watts}. */
    public static double thermalStep(double temperature, double watts, double dt) {
        double inf = AMBIENT + watts * R_TH;
        return inf + (temperature - inf) * Math.exp(-dt / (R_TH * HEAT_CAPACITY));
    }

    /** Rewinds the coils: clears the burn-out and cools to ambient. */
    public void repair() {
        burnt = false;
        temperature = AMBIENT;
        apply();
    }

    /** Burns the windings open now (a surge went through their insulation). */
    public void burnOut() {
        burnt = true;
        apply();
    }

    public boolean isBurnt() {
        return burnt;
    }

    /** Winding temperature, &deg;C. */
    public double temperature() {
        return temperature;
    }

    /** AlNiCo magnetisation, -1 (released) to +1 (grabbing). */
    public double magnetisation() {
        return heldM;
    }

    /** Grab winding current over the last tick, amps. */
    public double grabCurrent() {
        return grabCurrent;
    }

    /** Release winding current over the last tick, amps. */
    public double releaseCurrent() {
        return releaseCurrent;
    }

    /** Largest voltage across either winding's terminals during the last tick, volts. */
    public double peakVoltage() {
        return peakVoltage;
    }

    /** RMS over the last tick of the field at the pole face reaching into open air, tesla. */
    public double faceField() {
        return faceField;
    }

    /** RMS over the last tick of the field in the gap to iron at the face, tesla. */
    public double gapField() {
        return gapField;
    }

    /** Mean pull on iron at the face over the last tick, newtons. */
    public double loadForce() {
        return loadForce;
    }

    public boolean holdsLoad(double massKg) {
        return loadForce >= massKg * G;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }
}
