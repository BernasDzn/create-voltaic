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
package io.github.bernasdzn.voltaic.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

/** {@link Circuit#drivingPointResistances}: the resistance half of a Thevenin equivalent. */
class DrivingPointTest {
    private static double rAt(Circuit c, int a, int b, double h) {
        return c.drivingPointResistances(new int[] {a}, new int[] {b}, h)[0];
    }

    @Test
    void aDividerLooksLikeItsHalvesInParallel() {
        Circuit c = new Circuit();
        int top = c.addNode(), mid = c.addNode();
        c.add(new VoltageSource(Circuit.GROUND, top, 10));
        c.add(new Resistor(top, mid, 1000));
        c.add(new Resistor(mid, Circuit.GROUND, 1000));
        c.step(0.01);
        assertEquals(500, rAt(c, mid, Circuit.GROUND, 0.01), 1e-6);
        assertEquals(500, rAt(c, Circuit.GROUND, mid, 0.01), 1e-6);
        assertEquals(0, rAt(c, top, Circuit.GROUND, 0.01), 1e-9); // the source, at rest, is a short
    }

    @Test
    void aCapacitorCountsOverTheTimeScaleAsked() {
        Circuit c = new Circuit();
        int top = c.addNode(), mid = c.addNode();
        c.add(new VoltageSource(Circuit.GROUND, top, 10));
        c.add(new Resistor(top, mid, 1000));
        c.add(new Resistor(mid, Circuit.GROUND, 1000));
        c.add(new Capacitor(mid, Circuit.GROUND, 1e-3));
        c.step(1e-4);
        // over 0.1 s the capacitor is 100 ohms (backward Euler), in parallel with 500
        assertEquals(1 / (1 / 500.0 + 1 / 100.0), rAt(c, mid, Circuit.GROUND, 0.1), 1e-6);
    }

    @Test
    void askingChangesNothingAboutTheNextSteps() {
        Circuit probed = rc(), plain = rc();
        for (int i = 0; i < 50; i++) {
            probed.step(1e-4);
            plain.step(1e-4);
            rAt(probed, 2, Circuit.GROUND, 0.05);
            assertEquals(plain.nodeVoltage(2), probed.nodeVoltage(2), 1e-12);
            assertEquals(plain.nodeVoltage(3), probed.nodeVoltage(3), 1e-12);
        }
    }

    /** A source charging a capacitor through a diode and a resistor. */
    private static Circuit rc() {
        Circuit c = new Circuit();
        int top = c.addNode(), mid = c.addNode(), cap = c.addNode();
        c.add(new VoltageSource(Circuit.GROUND, top, 5));
        c.add(new Resistor(top, mid, 1000));
        c.add(Diode.rectifier(mid, cap));
        c.add(new Capacitor(cap, Circuit.GROUND, 1e-4));
        c.add(new Resistor(cap, Circuit.GROUND, 10_000));
        return c;
    }

    @Test
    void aConductingDiodeIsItsSmallSignalResistance() {
        Circuit c = new Circuit();
        int top = c.addNode(), mid = c.addNode();
        c.add(new VoltageSource(Circuit.GROUND, top, 5));
        c.add(new Resistor(top, mid, 1000));
        c.add(Diode.rectifier(mid, Circuit.GROUND));
        c.step(0.01);
        double r = rAt(c, mid, Circuit.GROUND, 0.01);
        // a few ohms at about 4 mA: far below the 1 kOhm feeding it
        assertTrue(r > 1 && r < 50, "diode resistance " + r);
    }

    @Test
    void aLongLadderSolvedSparseAgrees() {
        Circuit c = new Circuit();
        int n = 40;
        int[] nodes = new int[n + 1];
        nodes[0] = Circuit.GROUND;
        for (int i = 1; i <= n; i++) {
            nodes[i] = c.addNode();
            c.add(new Resistor(nodes[i - 1], nodes[i], 100));
        }
        c.add(new VoltageSource(Circuit.GROUND, nodes[n], 12));
        c.step(0.01);
        assertTrue(c.isSparse());
        // node 10: 1 kOhm down to ground, 3 kOhm up to the (shorted) source
        assertEquals(1 / (1 / 1000.0 + 1 / 3000.0), rAt(c, nodes[10], Circuit.GROUND, 0.01), 1e-3);
        assertEquals(3, c.nodeVoltage(nodes[10]), 1e-6);
    }
}
