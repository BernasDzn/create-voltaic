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
package io.github.bernasdzn.voltaic.solver.telecontrol;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * An outstation's end of the pair: it takes a steady current whatever the volts and whichever way round it is wired, so
 * that the control room can tell from the current alone when one of them takes more to be heard. Below a few volts it
 * is only a resistor.
 */
final class StationTap extends Element {
    /** What an outstation lives on, and what it takes besides to send a space, amps. */
    static final double QUIET = 1.5e-3, LOUD = 15e-3;
    private static final double KNEE = 6, SLOPE = 1e-7;

    interface Ear {
        double ampsAt(double time);

        void heard(double time, double volts);
    }

    private final Ear ear;
    private int region;
    private double set, amps;

    StationTap(int a, int b, Ear ear) {
        super(a, b);
        this.ear = ear;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        set = ear.ampsAt(stepTime());
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = volts(0) - volts(1);
        int r = v > KNEE ? 1 : v < -KNEE ? -1 : 0;
        if (r != region) {
            region = r;
            it.jacobianMoved();
        }
        double g = r == 0 ? QUIET / KNEE : SLOPE;
        double i = r == 0 ? g * v : r * (set - SLOPE * KNEE) + SLOPE * v;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
        amps = i;
    }

    @Override
    protected void stepFinished(double dt) {
        ear.heard(stepTime(), Math.abs(volts(0) - volts(1)));
    }

    @Override
    public double current() {
        return amps;
    }
}
