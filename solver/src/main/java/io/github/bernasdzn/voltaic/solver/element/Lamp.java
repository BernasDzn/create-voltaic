/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * Incandescent lamp with a tungsten filament whose resistance rises with
 * temperature. Follows the approach of CircuitJS1's {@code LampElm}: the
 * resistance is fixed within a timestep and updated from a thermal model
 * between timesteps.
 *
 * <p>A cold filament has about 1/14 of its hot resistance, so lamps draw an
 * inrush current when switched on, and dim visibly when the supply sags.
 */
public class Lamp extends Element {
    public static final double AMBIENT_K = 300;
    public static final double RATED_FILAMENT_K = 2800;
    /** Tungsten resistance scales roughly as T^1.2. */
    private static final double TEMP_EXPONENT = 1.2;

    private final double ratedVoltage;
    private final double ratedPower;
    private final double coldResistance;
    private final double radiationCoefficient;
    private final double thermalTimeConstant;
    private double temperature = AMBIENT_K;
    private double light;
    private double lastPower;
    private double lightSpan;
    private double resistance;
    private boolean broken;

    public Lamp(int a, int b, double ratedVoltage, double ratedPower) {
        this(a, b, ratedVoltage, ratedPower, 0.08);
    }

    /**
     * @param thermalTimeConstant seconds for the filament to approach a new temperature
     */
    public Lamp(int a, int b, double ratedVoltage, double ratedPower, double thermalTimeConstant) {
        super(a, b);
        if (!(ratedVoltage > 0) || !(ratedPower > 0) || !(thermalTimeConstant > 0)) {
            throw new IllegalArgumentException("bad lamp rating");
        }
        this.ratedVoltage = ratedVoltage;
        this.ratedPower = ratedPower;
        this.thermalTimeConstant = thermalTimeConstant;
        double hotResistance = ratedVoltage * ratedVoltage / ratedPower;
        this.coldResistance = hotResistance / resistanceFactor(RATED_FILAMENT_K);
        // radiated power = k (T^4 - Tamb^4); at rated power the filament sits at RATED_FILAMENT_K
        this.radiationCoefficient = ratedPower / (Math.pow(RATED_FILAMENT_K, 4) - Math.pow(AMBIENT_K, 4));
        this.resistance = coldResistance;
    }

    private static double resistanceFactor(double kelvin) {
        return Math.pow(kelvin / AMBIENT_K, TEMP_EXPONENT);
    }

    public double ratedVoltage() {
        return ratedVoltage;
    }

    public double ratedPower() {
        return ratedPower;
    }

    /** Filament temperature in kelvin. */
    public double temperature() {
        return temperature;
    }

    /** Restores the filament temperature, e.g. after the network was rebuilt. */
    public void setTemperature(double kelvin) {
        this.temperature = Math.max(AMBIENT_K, kelvin);
        this.resistance = coldResistance * resistanceFactor(temperature);
    }

    public double resistance() {
        return broken ? 1e9 : resistance;
    }

    private double carrierPower;

    /** Power a radio-frequency current puts into the filament beside what the baseband does (watts). */
    public void setCarrierPower(double watts) {
        carrierPower = Math.max(0, watts);
    }

    /**
     * Relative light output: 1.0 at rated voltage. Visible light rises steeply with
     * filament temperature (roughly T^8 in the incandescent range), and is zero
     * below a dull red glow.
     */
    public double brightness() {
        if (temperature < 900) {
            return 0;
        }
        return Math.pow(temperature / RATED_FILAMENT_K, 8);
    }

    @Override
    public boolean isNonLinear() {
        // the resistance changes every timestep, so the matrix must be refactored
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        resistance = coldResistance * resistanceFactor(temperature);
    }

    /** Whether the filament has burnt through. */
    public boolean isBroken() {
        return broken;
    }

    /** Burns the filament through: from now on the lamp is an open circuit. */
    public void breakFilament() {
        broken = true;
        requestRestamp();
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampResistor(node(0), node(1), broken ? 1e9 : resistance);
    }

    @Override
    protected void stepFinished(double dt) {
        // heat balance of the filament: C dT/dt = P - k (T^4 - Tamb^4), with the heat
        // capacity set so it settles in the thermal time constant near its rated
        // temperature. Stepped semi-implicitly, so long steps stay stable, and driven by
        // the instantaneous power, so on AC it flickers a little at twice the frequency
        // (the power over the step by the trapezoid rule: adaptive steps crowd where the
        // wave bends, and sampling one end of each would bias the heating)
        double now = Math.max(0, power()) + carrierPower;
        double power = 0.5 * (now + lastPower);
        lastPower = now;
        double c = 4 * radiationCoefficient * Math.pow(RATED_FILAMENT_K, 3) * thermalTimeConstant;
        double t3 = temperature * temperature * temperature;
        double net = power - radiationCoefficient * (t3 * temperature - Math.pow(AMBIENT_K, 4));
        temperature += dt * net / c / (1 + dt * 4 * radiationCoefficient * t3 / c);
        temperature = Math.max(AMBIENT_K, temperature);
        light += brightness() * dt;
        lightSpan += dt;
    }

    /**
     * Mean light output since the last call (what an eye sees through the 100 Hz
     * flicker), or the present output if no step was taken since.
     */
    public double takeMeanBrightness() {
        double mean = lightSpan > 0 ? light / lightSpan : brightness();
        light = 0;
        lightSpan = 0;
        return mean;
    }

    @Override
    public double current() {
        return voltageDiff() / (broken ? 1e9 : resistance);
    }
}
