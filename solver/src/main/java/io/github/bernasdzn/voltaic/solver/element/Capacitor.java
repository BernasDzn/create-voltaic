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
 * Capacitor using a companion model (resistor in parallel with a current source).
 * Ported from CircuitJS1's {@code CapacitorElm}.
 *
 * <p>Backward Euler is the default: at game timesteps (50&nbsp;ms) trapezoidal
 * integration rings badly when switches open and close, as CircuitJS1 notes.
 */
public class Capacitor extends Element {
    private double capacitance;
    /** TRUE or FALSE when fixed by the caller; null follows the circuit's integration method. */
    private final Boolean trapezoidal;
    private double compResistance;
    private double voltdiff;
    private double current;
    // state at the end of the last finished step
    private double committedVoltdiff;
    private double committedCurrent;
    private double curSourceValue;

    public Capacitor(int a, int b, double capacitance) {
        this(a, b, capacitance, 0, null);
    }

    /** A capacitor charged to {@code initialVoltage} that integrates the way its circuit does. */
    public Capacitor(int a, int b, double capacitance, double initialVoltage) {
        this(a, b, capacitance, initialVoltage, null);
    }

    public Capacitor(int a, int b, double capacitance, double initialVoltage, Boolean trapezoidal) {
        super(a, b);
        if (!(capacitance > 0)) {
            throw new IllegalArgumentException("capacitance must be positive: " + capacitance);
        }
        this.capacitance = capacitance;
        this.voltdiff = initialVoltage;
        this.committedVoltdiff = initialVoltage;
        this.trapezoidal = trapezoidal;
    }

    public double capacitance() {
        return capacitance;
    }

    /** Changes the capacitance (a variable capacitor turned), keeping its charge. Only between advances. */
    public void setCapacitance(double c) {
        if (c > 0 && c != capacitance) {
            voltdiff *= capacitance / c;
            committedVoltdiff = voltdiff;
            capacitance = c;
            requestRestamp();
        }
    }

    /**
     * Sets the voltage across it between sub-steps (charge moved by an event, such as a
     * spark gap handing it to the carrier band). Call {@code Circuit#discontinuity} with it.
     */
    public void setVoltage(double v) {
        voltdiff = v;
        committedVoltdiff = v;
        current = 0;
        committedCurrent = 0;
    }

    /** Stored energy, &frac12;CV&sup2;, in joules. */
    public double energy() {
        return 0.5 * capacitance * voltdiff * voltdiff;
    }

    private boolean trap() {
        return trapezoidal != null ? trapezoidal : trapezoidalStep();
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        compResistance = trap() ? dt / (2 * capacitance) : dt / capacitance;
        s.stampResistor(node(0), node(1), compResistance);
    }

    @Override
    protected void startIteration(double dt) {
        curSourceValue = trap()
            ? -voltdiff / compResistance - current
            : -voltdiff / compResistance;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampCurrentSource(node(0), node(1), curSourceValue);
    }

    @Override
    protected void calculateCurrent() {
        voltdiff = volts(0) - volts(1);
        if (compResistance > 0) {
            current = voltdiff / compResistance + curSourceValue;
        }
    }

    @Override
    protected double stepErrorCurrent(double part) {
        return trap() ? Double.NaN : part * (current - committedCurrent);
    }

    @Override
    protected void stepFinished(double dt) {
        committedVoltdiff = voltdiff;
        committedCurrent = current;
    }

    @Override
    protected void rollback() {
        voltdiff = committedVoltdiff;
        current = committedCurrent;
    }

    @Override
    public double voltageDiff() {
        return voltdiff;
    }

    @Override
    public double current() {
        return current;
    }
}
