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
import io.github.bernasdzn.voltaic.solver.element.BatteryRating;
import io.github.bernasdzn.voltaic.solver.element.BatteryState;

/** A storage battery (see {@link Battery}). Terminal 0 is negative, terminal 1 positive. */
public class BatteryDevice extends TwoTerminalDevice<Battery> {
    private final BatteryRating rating;
    private final BatteryState state;
    private double ambient = 20;
    private double gassing;
    private double frozen;

    /** A lead-acid battery, evenly charged. */
    public BatteryDevice(long id, double nominalVoltage, double capacityAh, double internalResistance,
                         double stateOfCharge) {
        this(id, BatteryRating.leadAcid(nominalVoltage, capacityAh, internalResistance), new BatteryState(stateOfCharge));
    }

    public BatteryDevice(long id, BatteryRating rating, BatteryState state) {
        super(id);
        this.rating = rating;
        this.state = state;
    }

    public BatteryRating rating() {
        return rating;
    }

    /** Its condition. Call {@link #stateChanged} after changing it. */
    public BatteryState state() {
        return state;
    }

    /** Takes up a {@link #state} that was changed from outside. */
    public void stateChanged() {
        if (element != null) {
            element.stateChanged();
        }
    }

    /** Charge held, 0 to 1 of what it can hold now. */
    public double stateOfCharge() {
        return state.charge(rating.chemistry());
    }

    public void setStateOfCharge(double soc) {
        state.setCharge(soc);
        stateChanged();
    }

    /** Pours in {@code ml} of water. */
    public void addWater(double ml) {
        state.addWater(ml / rating.waterMl());
        // the plates that come under it again bring no charge of their own: the next slow step sees to it
    }

    /** Room for water, ml. */
    public double waterRoom() {
        return (1 - state.water()) * rating.waterMl();
    }

    /** Temperature of what is round it, &deg;C. */
    public void setAmbient(double celsius) {
        ambient = celsius;
        if (element != null) {
            element.setAmbient(celsius);
        }
    }

    public double ambient() {
        return ambient;
    }

    /** Current that goes into gas instead of charge, amps. */
    public double gassingCurrent() {
        return gassing;
    }

    /** How much of the electrolyte is ice, 0 to 1. */
    public double frozen() {
        return frozen;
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
        Battery e = circuit.add(new Battery(a, b, rating, state));
        e.setAmbient(ambient);
        return e;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        gassing = element.gassingCurrent();
        frozen = element.frozen();
    }

    /** Nothing it does follows audio: a source. */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
