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
 * Inductor using a companion model. Ported from CircuitJS1's {@code Inductor}.
 * Backward Euler by default (see {@link Capacitor}).
 */
public class Inductor extends Element {
    private double inductance;
    /** TRUE or FALSE when fixed by the caller; null follows the circuit's integration method. */
    private final Boolean trapezoidal;
    private double compResistance;
    private double current;
    private double committed; // current at the end of the last finished step
    private double committedVolts; // and the voltage across it then
    private double curSourceValue;

    public Inductor(int a, int b, double inductance) {
        this(a, b, inductance, 0, null);
    }

    /** An inductor carrying {@code initialCurrent} that integrates the way its circuit does. */
    public Inductor(int a, int b, double inductance, double initialCurrent) {
        this(a, b, inductance, initialCurrent, null);
    }

    public Inductor(int a, int b, double inductance, double initialCurrent, Boolean trapezoidal) {
        super(a, b);
        if (!(inductance > 0)) {
            throw new IllegalArgumentException("inductance must be positive: " + inductance);
        }
        this.inductance = inductance;
        this.current = initialCurrent;
        this.committed = initialCurrent;
        this.curSourceValue = initialCurrent;
        this.trapezoidal = trapezoidal;
    }

    public double inductance() {
        return inductance;
    }

    /** Changes the inductance (a tuning coil turned). Only between advances. */
    public void setInductance(double l) {
        if (l > 0 && l != inductance) {
            inductance = l;
            requestRestamp();
        }
    }

    /** Stored energy, &frac12;LI&sup2;, in joules. */
    public double energy() {
        return 0.5 * inductance * current * current;
    }

    /** Has step control judge this coil's current to {@code amps} instead of what it judges coils by (see {@link io.github.bernasdzn.voltaic.solver.Circuit#setCoilTolerance}). */
    public void setStepTolerance(double amps) {
        stepTolerance = amps;
    }

    /** The error a step may make in its current, A (0: as the circuit has it for all). */
    public double stepTolerance() {
        return stepTolerance;
    }

    private double stepTolerance;

    private boolean trap() {
        return trapezoidal != null ? trapezoidal : trapezoidalStep();
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        compResistance = trap() ? 2 * inductance / dt : inductance / dt;
        s.stampResistor(node(0), node(1), compResistance);
    }

    @Override
    protected void startIteration(double dt) {
        // (the voltage kept from the last step: with a nonlinear part anywhere in the circuit, its nodes already hold a
        // forecast of this one, and a coil that starts from that rings harder with every step)
        curSourceValue = trap() ? committedVolts / compResistance + current : current;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampCurrentSource(node(0), node(1), curSourceValue);
    }

    @Override
    protected void calculateCurrent() {
        if (compResistance > 0) {
            current = voltageDiff() / compResistance + curSourceValue;
        }
    }

    @Override
    protected double stepErrorCurrent(double part) {
        return trap() ? Double.NaN : -part * (voltageDiff() - committedVolts) / compResistance;
    }

    @Override
    protected void stepFinished(double dt) {
        committed = current;
        committedVolts = voltageDiff();
    }

    @Override
    protected void rollback() {
        current = committed;
    }

    @Override
    public double current() {
        return current;
    }
}
