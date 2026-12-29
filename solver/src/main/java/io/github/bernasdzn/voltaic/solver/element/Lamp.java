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
    private static final double DEFAULT_TIME_CONSTANT = 0.08;
    /** Tungsten melts here: a filament driven this hot parts at once. */
    public static final double MELTING_K = 3695;
    /**
     * Filament life falls as the 13th power of the voltage (the lamp makers' rule). With
     * R ~ T^1.2 and radiation ~ T^4 the voltage goes as T^2.6 at equilibrium, so in terms of
     * the temperature the life falls as T^-(13 x 2.6): the wear rate is (T / rated)^33.8 of the
     * rated rate. That is what makes a 10% overvoltage cost two thirds of a bulb's life and a
     * 10% undervoltage nearly quadruple it, and it applies to whatever the filament does (AC,
     * dimming, inrush) because it follows the temperature, not a voltage reading.
     */
    public static final double LIFE_EXPONENT = 13 * (4 + TEMP_EXPONENT) / 2;

    private final double ratedVoltage;
    private final double ratedPower;
    private final double coldResistance;
    private final double radiationCoefficient;
    private final double heatCapacity;
    private double temperature = AMBIENT_K;
    private double light;
    private double lastV2;
    private double lightSpan;
    private double resistance;
    private boolean broken;
    private double ratedLife = Double.POSITIVE_INFINITY;
    private double wear;

    public Lamp(int a, int b, double ratedVoltage, double ratedPower) {
        this(a, b, ratedVoltage, ratedPower, DEFAULT_TIME_CONSTANT);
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
        double hotResistance = ratedVoltage * ratedVoltage / ratedPower;
        this.coldResistance = hotResistance / resistanceFactor(RATED_FILAMENT_K);
        // radiated power = k (T^4 - Tamb^4); at rated power the filament sits at RATED_FILAMENT_K
        this.radiationCoefficient = ratedPower / (Math.pow(RATED_FILAMENT_K, 4) - Math.pow(AMBIENT_K, 4));
        this.heatCapacity = 4 * radiationCoefficient * Math.pow(RATED_FILAMENT_K, 3) * thermalTimeConstant;
        this.resistance = coldResistance;
    }

    private static double resistanceFactor(double kelvin) {
        return Math.pow(kelvin / AMBIENT_K, TEMP_EXPONENT);
    }

    /** What it takes to heat a filament of {@code watts} from {@code kelvin} until it melts, too fast to radiate any of it, joules. */
    public static double joulesToMelt(double watts, double kelvin) {
        return 4 * watts / RATED_FILAMENT_K * DEFAULT_TIME_CONSTANT * Math.max(0, MELTING_K - kelvin);
    }

    /** Its mean resistance on the way there, as a part of the running one: what decides how long a given voltage takes to do it. */
    public static double resistanceWhileMelting(double kelvin) {
        double from = Math.max(AMBIENT_K, Math.min(kelvin, MELTING_K - 1)), n = TEMP_EXPONENT + 1;
        return (Math.pow(MELTING_K, n) - Math.pow(from, n)) / (n * (MELTING_K - from) * Math.pow(RATED_FILAMENT_K, TEMP_EXPONENT));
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
        double u = temperature / RATED_FILAMENT_K;
        double u2 = u * u, u4 = u2 * u2;
        return u4 * u4;
    }

    @Override
    public boolean isNonLinear() {
        // the resistance changes every timestep, so the matrix must be refactored
        return true;
    }

    @Override
    protected boolean fixedInStep() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        resistance = coldResistance * factorAt(temperature);
    }

    // Powers of the temperature are most of what a lamp costs, some ten of them for each of the
    // thousands of steps an AC network makes in a second. The filament hardly moves in a step,
    // so the resistance is worked out from a value close by, and the others from that.
    private double nearK = AMBIENT_K;
    private double nearFactor = 1;
    private static final double RATED_FACTOR = resistanceFactor(RATED_FILAMENT_K);

    /** {@link #resistanceFactor}, to eleven digits. */
    private double factorAt(double kelvin) {
        double d = (kelvin - nearK) / nearK;
        if (!(Math.abs(d) < 0.01)) {
            nearK = kelvin;
            nearFactor = resistanceFactor(kelvin);
            return nearFactor;
        }
        // (1 + d)^1.2
        return nearFactor * (1 + d * (1.2 + d * (0.12 + d * (-0.032 + d * (0.0144 - d * 0.008064)))));
    }

    /** How many times faster than at its rated temperature the filament wears: the temperature's ratio to the {@link #LIFE_EXPONENT}. */
    private double wearRate(double kelvin) {
        double u = kelvin / RATED_FILAMENT_K;
        double u2 = u * u, u4 = u2 * u2, u8 = u4 * u4, u16 = u8 * u8;
        // u^33.8 = u^32 u^3 / u^1.2
        return u16 * u16 * u2 * u * RATED_FACTOR / factorAt(kelvin);
    }

    /**
     * Gives the filament a finite life: {@code seconds} of running at its rated temperature
     * wear it through (see {@link #LIFE_EXPONENT}), and it melts open at {@link #MELTING_K}.
     * Without this (board parts) a filament lasts for ever.
     */
    public void setRatedLife(double seconds) {
        if (!(seconds > 0)) {
            throw new IllegalArgumentException("bad lamp life");
        }
        ratedLife = seconds;
    }

    /** Fraction of the filament's life used up, 0 new to 1 worn through. */
    public double wear() {
        return wear;
    }

    public void setWear(double wear) {
        this.wear = Math.max(0, wear);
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
        // heat balance of the filament: C dT/dt = V^2 / R(T) - k (T^4 - Tamb^4), with the
        // heat capacity set so it settles in the thermal time constant near its rated
        // temperature. Integrated in sub-steps of a tenth of the filament's own response time
        // (much shorter while a cold filament takes its inrush), each by backward Euler with
        // the resistance at the new temperature: the hotter it gets the less it draws, so it
        // neither rings nor overshoots (a lamp held at double voltage settles at its true
        // 3650 K instead of passing tungsten's melting point on the way). The voltage squared
        // is taken linearly across the circuit's step, so on AC the filament flickers a
        // little at twice the frequency, and steps that crowd where the wave bends don't
        // bias the heating.
        double v = broken ? 0 : voltageDiff();
        double nowV2 = v * v;
        double startV2 = lastV2;
        lastV2 = nowV2;
        double c = heatCapacity;
        double ambient4 = AMBIENT_K * AMBIENT_K * AMBIENT_K * AMBIENT_K;
        double t = temperature;
        double p0 = Math.max(startV2, nowV2) / (coldResistance * factorAt(t)) + carrierPower;
        double rate = (4 * radiationCoefficient * t * t * t + TEMP_EXPONENT * p0 / t) / c;
        int n = (int) Math.max(1, Math.min(400, Math.ceil(dt * rate / 0.1)));
        double h = dt / n;
        for (int k = 0; k < n; k++) {
            double v2 = startV2 + (nowV2 - startV2) * (k + 0.5) / n;
            double t0 = t;
            for (int i = 0; i < 20; i++) {
                double p = v2 / (coldResistance * factorAt(t));
                double t3 = t * t * t;
                double g = t - t0 - h * (p + carrierPower - radiationCoefficient * (t3 * t - ambient4)) / c;
                double slope = 1 + h * (TEMP_EXPONENT * p / t + 4 * radiationCoefficient * t3) / c;
                double next = Math.max(AMBIENT_K, t - g / slope);
                boolean done = Math.abs(next - t) < 1e-3;
                t = next;
                if (done) {
                    break;
                }
            }
            temperature = t;
            if (!broken && ratedLife < Double.POSITIVE_INFINITY) {
                // tungsten evaporates from the hottest spot until it thins through
                wear += h * wearRate(t) / ratedLife;
                if (wear >= 1 || t >= MELTING_K) {
                    wear = Math.min(wear, 1);
                    breakFilament();
                }
            }
            light += brightness() * h;
            lightSpan += h;
        }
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
