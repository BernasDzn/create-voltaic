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
import io.github.bernasdzn.voltaic.solver.element.Battery;

/** A lead-acid battery. Terminal 0 is negative, terminal 1 positive. */
public class BatteryDevice extends TwoTerminalDevice<Battery> {
    private final double nominalVoltage;
    private final double capacityAh;
    private final double internalResistance;
    private double stateOfCharge;

    public BatteryDevice(long id, double nominalVoltage, double capacityAh, double internalResistance,
                         double stateOfCharge) {
        super(id);
        this.nominalVoltage = nominalVoltage;
        this.capacityAh = capacityAh;
        this.internalResistance = internalResistance;
        this.stateOfCharge = stateOfCharge;
    }

    public double stateOfCharge() {
        return stateOfCharge;
    }

    public void setStateOfCharge(double soc) {
        this.stateOfCharge = soc;
        if (element != null) {
            element.setStateOfCharge(soc);
        }
    }

    public double nominalVoltage() {
        return nominalVoltage;
    }

    public double internalResistance() {
        return internalResistance;
    }

    public double capacityAh() {
        return capacityAh;
    }

    // terminal 0 is the negative pole
    @Override
    public int positiveTerminal(int port) {
        return 1;
    }

    @Override
    public int negativeTerminal(int port) {
        return 0;
    }

    /** Terminal voltage, positive minus negative. */
    public double terminalVoltage() {
        return -voltage();
    }

    @Override
    protected Battery createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new Battery(a, b, nominalVoltage, capacityAh, internalResistance, stateOfCharge));
        return e;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        stateOfCharge = element.stateOfCharge();
    }

    /** Nothing it does follows audio: a source. */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
