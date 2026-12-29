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
package io.github.bernasdzn.voltaic.solver.telephone;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A coil on a line (a relay's winding, a bell's), with the contact that puts it there: resistance and inductance in
 * series, or nothing at all while the contact is open. The spark at the opening contact takes what was in the coil.
 *
 * <p>Backward Euler always: something switches it off all the time, and its inductance is there to keep speech out
 * of the battery, not to shape it.
 */
final class RelayWinding extends Element {
    private final double ohms;
    private final double henries;
    private boolean connected;
    private double before;
    private double current;
    private double conductance;
    private double history;

    RelayWinding(int a, int b, double ohms, double henries, boolean connected, double amps) {
        super(a, b);
        this.ohms = ohms;
        this.henries = henries;
        this.connected = connected;
        this.before = connected ? amps : 0;
        this.current = before;
    }

    void connect(boolean connected) {
        if (this.connected != connected) {
            this.connected = connected;
            if (!connected) {
                before = 0;
                current = 0;
            }
            requestRestamp();
        }
    }

    /** Takes over the current of the coil it stands for from before the network was made anew. */
    void carry(double amps) {
        before = amps;
        current = amps;
    }

    boolean isConnected() {
        return connected;
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        conductance = connected ? 1 / (ohms + henries / dt) : 0;
        if (connected) {
            s.stampConductance(node(0), node(1), conductance);
        }
    }

    @Override
    protected void startIteration(double dt) {
        history = conductance * henries / dt * before;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        if (connected) {
            s.stampCurrentSource(node(0), node(1), history);
        }
    }

    @Override
    protected void calculateCurrent() {
        current = connected ? conductance * voltageDiff() + history : 0;
    }

    @Override
    protected void stepFinished(double dt) {
        before = current;
    }

    @Override
    protected void rollback() {
        current = before;
    }

    @Override
    public double current() {
        return current;
    }
}
