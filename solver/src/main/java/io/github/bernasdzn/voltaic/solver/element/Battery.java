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
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * Lead-acid battery: an EMF that depends on state of charge, behind an internal
 * resistance. Terminal 0 is negative, terminal 1 is positive.
 *
 * <p>{@link #current()} is positive while discharging. Charging is 85% efficient.
 */
public class Battery extends Element {
    public static final double CELL_VOLTS = 2.0;
    private static final double CHARGE_EFFICIENCY = 0.85;

    private final int cells;
    private final double capacityAh;
    private final double internalResistance;
    private double stateOfCharge;
    private double current;

    public Battery(int negative, int positive, double nominalVoltage, double capacityAh,
                   double internalResistance, double stateOfCharge) {
        super(negative, positive);
        if (!(nominalVoltage >= CELL_VOLTS) || !(capacityAh > 0) || !(internalResistance > 0)) {
            throw new IllegalArgumentException("bad battery rating");
        }
        this.cells = (int) Math.round(nominalVoltage / CELL_VOLTS);
        this.capacityAh = capacityAh;
        this.internalResistance = internalResistance;
        this.stateOfCharge = clamp(stateOfCharge);
    }

    private static double clamp(double soc) {
        return Math.max(0, Math.min(1, soc));
    }

    public double stateOfCharge() {
        return stateOfCharge;
    }

    public void setStateOfCharge(double soc) {
        this.stateOfCharge = clamp(soc);
    }

    public double capacityAh() {
        return capacityAh;
    }

    /** Open-circuit voltage: about 1.95 V per cell when flat and 2.12 V when full. */
    public double openCircuitVoltage() {
        return cells * (1.95 + 0.17 * stateOfCharge);
    }

    @Override
    protected int internalNodeCount() {
        return 1;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        // negative -> [EMF] -> internal -> [R] -> positive
        s.stampVoltageSource(node(0), node(2), vs(0));
        s.stampResistor(node(2), node(1), internalResistance);
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.updateVoltageSource(vs(0), openCircuitVoltage());
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.current = current;
    }

    @Override
    protected void stepFinished(double dt) {
        double ah = current * dt / 3600;
        if (ah < 0) {
            ah *= CHARGE_EFFICIENCY;
        }
        stateOfCharge = clamp(stateOfCharge - ah / capacityAh);
    }

    /** Positive while discharging. */
    @Override
    public double current() {
        return current;
    }

    /** Terminal voltage (positive minus negative). */
    public double terminalVoltage() {
        return -voltageDiff();
    }
}
