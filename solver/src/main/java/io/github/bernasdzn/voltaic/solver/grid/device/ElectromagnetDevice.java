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
import io.github.bernasdzn.voltaic.solver.element.MagnetCore;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.Varistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * A lifting electromagnet: a copper winding (whose resistance rises with temperature) in series
 * with an iron-cored {@link MagnetCore} whose flux linkage is the state, all across a built-in
 * varistor. Everything the game reads comes from the solved current and flux:
 * <ul>
 *   <li><b>Inductance.</b> With nothing at the face the magnet is a few henries; iron at
 *   contact multiplies that a hundredfold, so it takes seconds to build its field, and its core
 *   saturates before the current reaches its Ohm's-law value.</li>
 *   <li><b>Switching off.</b> The stored energy goes into the varistor (clamped at three times
 *   the rated voltage) rather than an arc.</li>
 *   <li><b>Iron loss.</b> A resistor across the core stands for eddy-current and hysteresis loss, 50 W
 *   at the rated voltage on AC (nothing on steady DC, where there is no voltage across the core).</li>
 *   <li><b>Heat.</b> One lumped thermal node, heated by the mean I&sup2;R of the winding over each
 *   tick and cooled through {@link #R_TH} to ambient; the copper's resistance follows it, so a
 *   hot magnet lifts a little less. Above {@link #BURN_TEMPERATURE} (class H insulation) the
 *   winding burns open for good until {@link #repair()}. A burnt winding is modelled as an
 *   open switch in series (the circuit is never rebuilt by a device on its own), so only the
 *   varistor's leakage still conducts.</li>
 * </ul>
 * Force on iron at the face is the Maxwell pull of the flux crossing the gap,
 * {@code &Phi;_gap&sup2;/(&mu;0 A_p)}, summed over the two pole faces.
 */
public class ElectromagnetDevice extends Device implements FaceMagnetDevice {
    /** Rated voltage of the block magnet. */
    public static final double RATED_VOLTAGE = 120;
    /** Winding resistance at 20 &deg;C, ohms. */
    public static final double COLD_RESISTANCE = 4.4;
    /** Temperature coefficient of copper, per kelvin. */
    public static final double ALPHA = 0.00393;
    public static final double AMBIENT = 20;
    /** Heat capacity of coil and iron, J/K. */
    public static final double HEAT_CAPACITY = 450_000;
    /** Thermal resistance to ambient, K/W. */
    public static final double R_TH = 0.033;
    /** Insulation class H limit, &deg;C. */
    public static final double BURN_TEMPERATURE = 200;
    /** Varistor voltage as a multiple of the rated voltage. */
    public static final double CLAMP_RATIO = 3;
    /** Pole radius, m: the length scale of the fringing field in front of the face. */
    public static final double POLE_RADIUS = 0.25;
    /** Saturation magnetisation of iron, A/m. */
    public static final double IRON_MS = 1.71e6;
    public static final double IRON_DENSITY = 7874;
    public static final double G = 9.81;
    /**
     * Iron loss (eddy currents, hysteresis) at the rated voltage on AC, watts: modelled as a resistor
     * across the core. It is also what lets the solver walk the switch-off tail smoothly: without it
     * the clamp varistor, whose voltage barely falls with its current, drives the flux through zero
     * with a discontinuous slope.
     */
    public static final double CORE_LOSS_WATTS = 50;

    private final double ratedVoltage;
    private final double coldResistance;
    private final MagnetCore.Geometry geo;

    private double heldFlux;
    private double temperature = AMBIENT;
    private boolean burnt;
    private double loadGap = 1;
    private double loadFill;

    private Resistor coil;
    private Switch fuse;
    private MagnetCore core;
    private Signal coilCurrent;
    private Signal faceSignal;
    private Signal gapSignal;
    private Signal forceSignal;
    private Signal heatSignal;
    private Signal voltageSignal;

    private double current;
    private double voltage;
    private double peakVoltage;
    private double power;
    private double faceField;
    private double gapField;
    private double loadForce;
    private double saturation;

    /** The block magnet at its default rating. */
    public ElectromagnetDevice(long id) {
        this(id, RATED_VOLTAGE, COLD_RESISTANCE, MagnetCore.Geometry.DEFAULT);
    }

    public ElectromagnetDevice(long id, double ratedVoltage, double coldResistance, MagnetCore.Geometry geo) {
        super(id);
        if (!(ratedVoltage > 0) || !(coldResistance > 0)) {
            throw new IllegalArgumentException("bad magnet rating");
        }
        this.ratedVoltage = ratedVoltage;
        this.coldResistance = coldResistance;
        this.geo = geo;
    }

    /** Restores saved state: flux linkage, temperature in &deg;C, burnt-out flag. */
    public void restore(double flux, double temperature, boolean burnt) {
        this.heldFlux = flux;
        this.temperature = temperature;
        this.burnt = burnt;
        if (core != null) {
            core.setFlux(flux);
        }
        apply();
    }

    public double ratedVoltage() {
        return ratedVoltage;
    }

    public double coldResistance() {
        return coldResistance;
    }

    public MagnetCore.Geometry geometry() {
        return geo;
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public Domain domain() {
        return Domain.DC;
    }

    /** Winding resistance at {@code celsius}. */
    public double resistanceAt(double celsius) {
        return coldResistance * (1 + ALPHA * (celsius - 20));
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        int a = circuit.addNode();
        int mid = circuit.addNode();
        coil = circuit.add(new Resistor(t[0], a, resistanceAt(temperature)));
        fuse = circuit.add(new Switch(a, mid, !burnt));
        core = circuit.add(new MagnetCore(mid, t[1], geo, heldFlux));
        core.setLoad(loadGap, loadFill);
        circuit.add(new Resistor(mid, t[1], ratedVoltage * ratedVoltage / CORE_LOSS_WATTS));
        Varistor clamp = circuit.add(new Varistor(t[0], t[1], CLAMP_RATIO * ratedVoltage));
        Resistor r = coil;
        MagnetCore c = core;
        double ap = geo.poleArea();
        voltageSignal = measure(clamp::voltageDiff);
        // the coil carries the core's magnetising current plus its iron-loss current
        coilCurrent = measure(() -> burnt ? 0 : r.current());
        heatSignal = measure(() -> {
            double i = r.current();
            return burnt ? 0 : i * i * r.resistance();
        });
        faceSignal = measure(() -> c.openFlux() / ap);
        gapSignal = measure(() -> c.gapFlux() / ap);
        forceSignal = measure(() -> {
            double f = c.gapFlux();
            return f * f / (MagnetCore.MU0 * ap);
        });
    }

    private void apply() {
        if (fuse != null) {
            fuse.setClosed(!burnt);
        }
        if (coil != null) {
            coil.setResistance(resistanceAt(temperature));
        }
    }

    /**
     * Puts iron at the face: the gap to it in metres and the fraction of the face it covers.
     * Game thread, between ticks. Flux linkage is kept, so the current jumps.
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
        heldFlux = core.flux();
        current = coilCurrent.reading();
        voltage = voltageSignal.reading();
        peakVoltage = voltageSignal.peak();
        power = voltage * current;
        faceField = faceSignal.rms();
        gapField = gapSignal.rms();
        loadForce = forceSignal.timeMean();
        saturation = core.saturation();
        advanceThermal(heatSignal.timeMean(), dt);
    }

    /**
     * Advances the thermal model by {@code dt} seconds at a constant heating {@code watts}, with
     * the exact exponential step, and burns the coil out above {@link #BURN_TEMPERATURE}.
     * {@link #afterStep} calls it once a tick; tests may call it to age a magnet quickly.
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

    /** Rewinds the coil: clears the burn-out and cools to ambient. */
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

    /** Coil temperature, &deg;C. */
    public double temperature() {
        return temperature;
    }

    /** Coil current over the last tick (RMS on AC), amps. */
    public double current() {
        return current;
    }

    /** Voltage across the magnet over the last tick, volts. */
    public double voltage() {
        return voltage;
    }

    /** Largest instantaneous voltage across the magnet during the last tick (the inductive kick), volts. */
    public double peakVoltage() {
        return peakVoltage;
    }

    /** Power taken over the last tick (voltage times current reading), watts. */
    public double power() {
        return power;
    }

    /** Held flux linkage, Wb-turns. */
    public double flux() {
        return heldFlux;
    }

    /** Core flux density over the saturation density at the end of the last tick. */
    public double saturation() {
        return saturation;
    }

    /** RMS over the last tick of the field at the pole face reaching into open space, tesla. */
    public double faceField() {
        return faceField;
    }

    /** RMS over the last tick of the field in the gap to iron at the face, tesla. */
    public double gapField() {
        return gapField;
    }

    /** Mean pull on the iron at the face over the last tick, newtons. */
    public double loadForce() {
        return loadForce;
    }

    /** Whether the last tick's pull supports a block of {@code massKg}. */
    public boolean holdsLoad(double massKg) {
        return loadForce >= massKg * G;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    // ---- fringing field in front of the face ---------------------------------------

    /**
     * Flux density at distance {@code z} metres in front of the pole face on the axis, given the
     * field {@code faceField} at the face: the on-axis field of a disc of radius a = 0.25 m falls
     * as {@code B0 / (1 + (z/a)&sup2;)^1.5}. Reaches about a quarter of the face value at one pole
     * radius, a tenth at two.
     */
    public static double fieldAt(double faceField, double z) {
        double x = z / POLE_RADIUS;
        return faceField / Math.pow(1 + x * x, 1.5);
    }

    /** |dB/dz| of {@link #fieldAt}, tesla per metre: {@code B0 3z/a&sup2; / (1+(z/a)&sup2;)^2.5}. */
    public static double gradientAt(double faceField, double z) {
        double x = z / POLE_RADIUS;
        return faceField * 3 * z / (POLE_RADIUS * POLE_RADIUS) / Math.pow(1 + x * x, 2.5);
    }

    /**
     * Pull over weight on a small body of soft iron at distance {@code z} in front of the face.
     * The body magnetises to {@code M = min(chi_eff B / mu0, Ms)} with an effective susceptibility
     * of 3 (a sphere's demagnetisation limit) and is pulled with force density {@code M |dB/dz|};
     * dividing by {@code rho_fe g} and scaling by the iron share {@code ironFraction} of the
     * item's mass gives a ratio in which the volume cancels, so it holds for any item. Above 1
     * the item leaves the ground toward the magnet.
     */
    public static double liftRatio(double faceField, double z, double ironFraction) {
        double b = fieldAt(faceField, z);
        double m = Math.min(3 * b / MagnetCore.MU0, IRON_MS);
        double f = m * gradientAt(faceField, z);
        return ironFraction * f / (IRON_DENSITY * G);
    }

    /**
     * Pull over weight on a small body of a weakly magnetic mineral, from its volume
     * susceptibility {@code chi} (SI) and {@code density} (kg/m&sup3;): force density
     * {@code chi B |dB/dz| / mu0}. Magnetite (chi about 3) is caught easily, hematite (about
     * 0.005) needs a strong close field: the basis of magnetic separation of ores.
     */
    public static double weakLiftRatio(double faceField, double z, double susceptibility, double density) {
        double f = susceptibility * fieldAt(faceField, z) * gradientAt(faceField, z) / MagnetCore.MU0;
        return f / (density * G);
    }
}
