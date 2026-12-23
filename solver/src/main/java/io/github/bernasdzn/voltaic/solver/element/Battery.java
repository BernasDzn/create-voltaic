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
 * <p>Over most of the charge the EMF moves by a few percent only. The last few percent are
 * the knee every flat battery falls off: the acid in the plates runs out, the EMF collapses
 * to nothing and the resistance climbs, so a flat battery stops delivering (it can't give
 * more than was put in) and takes its first charge gently.
 *
 * <p>{@link #current()} is positive while discharging. Charging is 85% efficient.
 */
public class Battery extends Element {
    public static final double CELL_VOLTS = 2.0;
    private static final double CHARGE_EFFICIENCY = 0.85;
    /** State of charge over which the EMF collapses and the resistance climbs at the end. */
    private static final double KNEE = 0.02;
    /** How many times its resistance a dead flat battery adds. */
    private static final double FLAT_RESISTANCE = 15;

    private final int cells;
    private final double capacityAh;
    private final double internalResistance;
    private double stateOfCharge;
    private double current;
    private double lastCurrent; // at the end of the last finished step
    private double stampedResistance;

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
        this.stampedResistance = resistance();
    }

    private static double clamp(double soc) {
        return Math.max(0, Math.min(1, soc));
    }

    public double stateOfCharge() {
        return stateOfCharge;
    }

    public void setStateOfCharge(double soc) {
        this.stateOfCharge = clamp(soc);
        followResistance();
    }

    /** Internal resistance now: the rating, and many times that once the battery is flat. */
    public double resistance() {
        return internalResistance * (1 + FLAT_RESISTANCE * Math.exp(-stateOfCharge / KNEE));
    }

    /** Restamps when the resistance has moved by a twentieth (only near flat). */
    private void followResistance() {
        double r = resistance();
        if (Math.abs(r - stampedResistance) > 0.05 * stampedResistance) {
            stampedResistance = r;
            requestRestamp();
        }
    }

    public double capacityAh() {
        return capacityAh;
    }

    /**
     * Open-circuit voltage: 2.12 V per cell when full, about 1.97 V with a tenth left, and
     * from there it falls off to nothing as the last of the charge goes.
     */
    public double openCircuitVoltage() {
        return cells * (1.95 + 0.17 * stateOfCharge) * -Math.expm1(-stateOfCharge / KNEE);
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
        s.stampResistor(node(2), node(1), stampedResistance);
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
        double ah = stepMean(lastCurrent, current) * dt / 3600;
        lastCurrent = current;
        if (ah < 0) {
            ah *= CHARGE_EFFICIENCY;
        }
        stateOfCharge = clamp(stateOfCharge - ah / capacityAh);
        followResistance();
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
