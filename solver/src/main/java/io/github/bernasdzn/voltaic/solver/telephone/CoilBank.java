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
 * The relay coils and magnets of one selector that hang between the two sides of the exchange battery, each behind the
 * contacts of others. A coil with an open contact is not there. All of them see the same voltage, so they are one
 * branch to the circuit, while each keeps its own current.
 */
final class CoilBank extends Element {
    private final double[] ohms;
    private final double[] henries;
    private final boolean[] closed;
    private final double[] before;
    private final double[] now;
    private double conductance;
    private double history;

    /** @param amps the current in each as it begins: taken over from the bank before the network was rebuilt */
    CoilBank(int plus, int minus, double[] ohms, double[] henries, boolean[] closed, double[] amps) {
        super(plus, minus);
        this.ohms = ohms;
        this.henries = henries;
        this.closed = closed.clone();
        this.before = amps.clone();
        this.now = amps.clone();
    }

    void close(int coil, boolean on) {
        if (closed[coil] != on) {
            closed[coil] = on;
            if (!on) {
                before[coil] = 0;
                now[coil] = 0;
            }
            requestRestamp();
        }
    }

    double amps(int coil) {
        return now[coil];
    }

    double[] amps() {
        return before.clone();
    }

    private double g(int k, double dt) {
        return 1 / (ohms[k] + henries[k] / dt);
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        conductance = 0;
        for (int k = 0; k < closed.length; k++) {
            conductance += closed[k] ? g(k, dt) : 0;
        }
        if (conductance > 0) {
            s.stampConductance(node(0), node(1), conductance);
        }
    }

    private double step;

    @Override
    protected void startIteration(double dt) {
        step = dt;
        history = 0;
        for (int k = 0; k < closed.length; k++) {
            history += closed[k] ? g(k, dt) * henries[k] / dt * before[k] : 0;
        }
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampCurrentSource(node(0), node(1), history);
    }

    @Override
    protected void stepFinished(double dt) {
        double v = voltageDiff();
        for (int k = 0; k < closed.length; k++) {
            now[k] = closed[k] ? g(k, dt) * (v + henries[k] / dt * before[k]) : 0;
            before[k] = now[k];
        }
    }

    @Override
    public double current() {
        return step > 0 ? conductance * voltageDiff() + history : 0;
    }
}
