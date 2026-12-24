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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A glass-bead NTC thermistor: a sintered metal-oxide semiconductor whose carriers are
 * thermally activated, so its resistance falls exponentially with body temperature
 * (the B-parameter law):
 *
 * <pre>
 *   R(T) = R25 exp(B (1/T - 1/298.15))        B = 3950 K
 * </pre>
 *
 * The bead is small and in air: its temperature follows a heat balance, not the
 * ambient directly,
 *
 * <pre>
 *   C dT/dt = P + (Tamb - T) / Rth
 * </pre>
 *
 * with {@code P} the electrical power in it, a dissipation constant of 1.5 mW/K
 * ({@code Rth} about 667 K/W) and a time constant of 10 s ({@code C = tau / Rth}). So it
 * lags the air by seconds, and a current through it warms it (self-heating), which on an
 * NTC lowers its resistance and can run away. Above {@link #LIMIT_KELVIN} the glass
 * cracks and the bead goes open.
 */
public class Thermistor extends Element {
    /** Material constant, K. */
    public static final double B = 3950;
    /** Reference temperature of the rated resistance, K (25 degrees C). */
    public static final double T25 = 298.15;
    /** Dissipation constant, W/K. */
    public static final double DISSIPATION = 1.5e-3;
    /** Thermal time constant in still air, s. */
    public static final double TIME_CONSTANT = 10;
    /** Body temperature above which the glass fails, K (300 degrees C). */
    public static final double LIMIT_KELVIN = 573.15;
    private static final double OPEN = 1e9;

    private final double r25;
    private double ambient = 293.15;
    private double body = 293.15;
    private double resistance;
    private double lastPower;
    private boolean open;
    private boolean aged;

    public Thermistor(int a, int b, double ohmsAt25) {
        super(a, b);
        if (!(ohmsAt25 > 0)) {
            throw new IllegalArgumentException("bad thermistor");
        }
        this.r25 = ohmsAt25;
        this.resistance = resistanceAt(body);
    }

    /** Resistance of this bead at {@code kelvin}. */
    public double resistanceAt(double kelvin) {
        return r25 * Math.exp(B * (1 / kelvin - 1 / T25));
    }

    /**
     * Sets the air temperature, in degrees Celsius. Before the bead has ever been stepped it
     * is taken to have been there for good, so a board placed in a hot room starts hot.
     */
    public void setAmbient(double celsius) {
        ambient = Math.max(1, celsius + 273.15);
        if (!aged) {
            body = ambient;
            resistance = resistanceAt(body);
        }
    }

    /** Body temperature, degrees Celsius. */
    public double bodyCelsius() {
        return body - 273.15;
    }

    public boolean isOpen() {
        return open;
    }

    /** Cracks the bead open for good. */
    public void breakOpen() {
        open = true;
        requestRestamp();
    }

    @Override
    public boolean isNonLinear() {
        return true; // its resistance follows its temperature
    }

    @Override
    protected boolean fixedInStep() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        resistance = resistanceAt(body);
    }

    @Override
    protected void doStep(Stamper s, io.github.bernasdzn.voltaic.solver.Iteration it) {
        s.stampResistor(node(0), node(1), open ? OPEN : resistance);
    }

    @Override
    protected void stepFinished(double dt) {
        aged = true;
        double now = open ? 0 : Math.max(0, power());
        double p = 0.5 * (now + lastPower);
        lastPower = now;
        // C dT/dt = P + (Tamb - T) / Rth, backward Euler
        double k = dt / TIME_CONSTANT;
        body = (body + k * (p / DISSIPATION + ambient)) / (1 + k);
    }

    @Override
    public double current() {
        return voltageDiff() / (open ? OPEN : resistance);
    }
}
