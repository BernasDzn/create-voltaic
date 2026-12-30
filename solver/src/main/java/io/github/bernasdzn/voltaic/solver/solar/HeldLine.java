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
package io.github.bernasdzn.voltaic.solver.solar;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * One side of a switching converter, averaged over its switching: it holds its line at a voltage for as long as that takes a
 * current between a least and a most, and past them it holds the current. Set to take only, it is what a
 * solar panel feeds; set to give only, it is a battery charger. {@link #current()} runs from terminal 0 to terminal 1.
 */
public final class HeldLine extends Element {
    /** How stiffly it holds its voltage, siemens. */
    private static final double STIFFNESS = 10;
    private static final double LEAK = 1e-7;

    private double volts, least, most;
    private int region;

    public HeldLine(int positive, int negative) {
        super(positive, negative);
    }

    /** @param least amps into terminal 0, negative for those it gives; and {@code most} at or above it */
    public void set(double volts, double least, double most) {
        this.volts = volts;
        this.least = least;
        this.most = most;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = voltageDiff(), i = STIFFNESS * (v - volts);
        int now = i < least ? -1 : i > most ? 1 : 0;
        if (now * region < 0) {
            now = 0; // by way of holding it, which tells on which side it ends; else it would go to and fro
        }
        if (now != region) {
            region = now;
            it.jacobianMoved();
            it.notConverged();
        }
        double g = now == 0 ? STIFFNESS : LEAK;
        i = now == 0 ? i : (now < 0 ? least : most) + LEAK * v;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
    }

    @Override
    public double current() {
        return region == 0 ? STIFFNESS * (voltageDiff() - volts) : (region < 0 ? least : most) + LEAK * voltageDiff();
    }

    /** Whether it is at its most or its least and not at its voltage. */
    public boolean atLimit() {
        return region != 0;
    }
}
