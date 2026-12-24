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
 * Ideal DC voltage source: V(positive) - V(negative) = voltage.
 * Ported from CircuitJS1's {@code VoltageElm} (DC waveform).
 *
 * <p>{@link #current()} is the current through the source from the negative to
 * the positive terminal, i.e. positive while it delivers power.
 */
public class VoltageSource extends Element {
    private double voltage;
    private double current;

    public VoltageSource(int negative, int positive, double voltage) {
        super(negative, positive);
        this.voltage = voltage;
    }

    public double voltage() {
        return voltage;
    }

    /** Changes the source voltage. Only the right-hand side changes, so no restamp is needed. */
    public void setVoltage(double voltage) {
        this.voltage = voltage;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        s.stampVoltageSource(node(0), node(1), vs(0));
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.updateVoltageSource(vs(0), voltage);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.current = current;
    }

    @Override
    public double current() {
        return current;
    }
}
