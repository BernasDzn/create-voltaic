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

import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A hot-cathode gas thyratron with a negative control characteristic. Off, it passes
 * nothing; it fires once the anode is past its ionisation voltage and the grid is above
 * the critical grid voltage, {@code -Va / controlRatio}. Fired, the gas carries an arc
 * that drops about {@link #ARC_VOLTS} whatever the current, and the grid has lost all
 * control: only bringing the anode current below {@link #HOLD_CURRENT} (or the cathode
 * going cold) puts it out. Terminals: anode, grid, cathode, heater, heater.
 */
public class Thyratron extends VacuumTube {
    public static final double ARC_VOLTS = 15;
    public static final double ARC_RESISTANCE = 2;
    /** Below this anode voltage the gas can't ionise whatever the grid does. */
    public static final double IONISATION_VOLTS = 25;
    public static final double HOLD_CURRENT = 5e-3;
    /** Smoothing of the arc's knee, in volts. */
    private static final double KNEE = 0.5;

    private final double controlRatio;
    private boolean fired;
    private boolean lastSmooth;
    private double ia;

    public Thyratron(int anode, int grid, int cathode, int heaterA, int heaterB, double controlRatio) {
        super(6.3, 0.6, anode, grid, cathode, heaterA, heaterB);
        if (!(controlRatio > 0)) {
            throw new IllegalArgumentException("bad control ratio");
        }
        this.controlRatio = controlRatio;
    }

    public boolean fired() {
        return fired;
    }

    @Override
    protected void stampElectrodes(Stamper s, Iteration it, double emission) {
        int a = node(0), k = node(2);
        double v = volts(0) - volts(2);
        double i = LEAK * v, g = LEAK;
        boolean conducting = fired && v > ARC_VOLTS - 4 * KNEE;
        if (fired) {
            double u = (v - ARC_VOLTS) / KNEE;
            i += KNEE * Linear.softplus(u) / ARC_RESISTANCE;
            g += Linear.logistic(u) / ARC_RESISTANCE;
        }
        if (conducting != lastSmooth) {
            it.jacobianMoved();
        }
        lastSmooth = conducting;
        s.stampConductance(a, k, g);
        s.stampCurrentSource(a, k, i - g * v);
        ia = i;
        // the grid of a gas tube draws only leakage here
        s.stampConductance(node(1), k, LEAK);
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        double va = volts(0) - volts(2);
        double vg = volts(1) - volts(2);
        if (!fired) {
            if (emission() > 0.5 && va > IONISATION_VOLTS && vg > -va / controlRatio) {
                fired = true;
                requestRestamp();
            }
        } else if (ia < HOLD_CURRENT || emission() < 0.3) {
            fired = false;
            requestRestamp();
        }
    }

    /** Anode current, anode to cathode. */
    @Override
    public double current() {
        return ia;
    }

    @Override
    public double voltageDiff() {
        return volts(0) - volts(2);
    }

    @Override
    public double electrodePower() {
        return ia * (volts(0) - volts(2));
    }

    @Override
    public double power() {
        return electrodePower();
    }
}
