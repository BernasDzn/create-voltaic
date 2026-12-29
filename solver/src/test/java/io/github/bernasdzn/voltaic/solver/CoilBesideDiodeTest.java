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
package io.github.bernasdzn.voltaic.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SineSource;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

/** A diode anywhere in a circuit has its steps begin from a forecast of the voltages: a coil is not to take that for what was. */
class CoilBesideDiodeTest {
    private static final double OHMS = 150, HENRIES = 4.5e-3, STEP = 2e-4;

    /** A coil in series with a resistor on a sine, with steps several of its time constants long. */
    private static double[] amps(boolean diode) {
        Circuit c = new Circuit();
        c.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        c.setStepBounds(1e-9, STEP, STEP);
        int in = c.addNode(), mid = c.addNode();
        c.add(new SineSource(0, in, 10, 50, 0));
        c.add(new Resistor(in, mid, OHMS));
        Inductor coil = c.add(new Inductor(mid, 0, HENRIES));
        if (diode) {
            int supply = c.addNode(), lit = c.addNode();
            c.add(new VoltageSource(0, supply, 5));
            c.add(new Resistor(supply, lit, 1000));
            c.add(Diode.rectifier(lit, 0));
        }
        double[] amps = new double[400];
        for (int k = 0; k < amps.length; k++) {
            c.advance(STEP, Long.MAX_VALUE);
            amps[k] = coil.current();
        }
        return amps;
    }

    @Test
    void aCoilCarriesTheSameWithADiodeInTheCircuit() {
        double[] with = amps(true), without = amps(false);
        double w = 2 * Math.PI * 50, lag = Math.atan(w * HENRIES / OHMS), most = 10 * Math.sqrt(2) / Math.hypot(OHMS, w * HENRIES);
        for (int k = 50; k < with.length; k++) {
            double exact = most * Math.sin(w * (k + 1) * STEP - lag);
            assertEquals(exact, without[k], 0.002 * most, "without a diode, step " + k);
            assertEquals(exact, with[k], 0.002 * most, "with a diode, step " + k);
        }
    }
}
