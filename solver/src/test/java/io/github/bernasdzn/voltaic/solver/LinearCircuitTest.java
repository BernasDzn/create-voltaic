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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.CurrentSource;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

class LinearCircuitTest {
    static final double DT = 0.05; // one game tick
    static final int G = Circuit.GROUND;

    @Test
    void voltageDivider() {
        Circuit c = new Circuit();
        int top = c.addNode();
        int mid = c.addNode();
        VoltageSource src = c.add(new VoltageSource(G, top, 12));
        Resistor r1 = c.add(new Resistor(top, mid, 1000));
        Resistor r2 = c.add(new Resistor(mid, G, 2000));

        assertTrue(c.step(DT).ok());
        assertEquals(12, c.nodeVoltage(top), 1e-9);
        assertEquals(8, c.nodeVoltage(mid), 1e-6);
        assertEquals(0.004, r1.current(), 1e-9);
        assertEquals(0.004, r2.current(), 1e-9);
        // the source delivers the current: positive by convention, absorbs negative power
        assertEquals(0.004, src.current(), 1e-9);
        assertEquals(-0.048, src.power(), 1e-9);
    }

    @Test
    void currentSourceIntoResistor() {
        Circuit c = new Circuit();
        int n = c.addNode();
        c.add(new CurrentSource(G, n, 2));
        c.add(new Resistor(n, G, 5));
        assertTrue(c.step(DT).ok());
        assertEquals(10, c.nodeVoltage(n), 1e-9);
    }

    @Test
    void wheatstoneBridgeBalanced() {
        Circuit c = new Circuit();
        int top = c.addNode(), left = c.addNode(), right = c.addNode();
        c.add(new VoltageSource(G, top, 10));
        c.add(new Resistor(top, left, 100));
        c.add(new Resistor(left, G, 200));
        c.add(new Resistor(top, right, 50));
        c.add(new Resistor(right, G, 100));
        Resistor bridge = c.add(new Resistor(left, right, 1));
        assertTrue(c.step(DT).ok());
        assertEquals(0, bridge.current(), 1e-9);
    }

    @Test
    void floatingNodeDoesNotBreakTheSolve() {
        Circuit c = new Circuit();
        int top = c.addNode();
        int floatA = c.addNode();
        int floatB = c.addNode();
        c.add(new VoltageSource(G, top, 5));
        c.add(new Resistor(top, G, 10));
        c.add(new Resistor(floatA, floatB, 10)); // island with no path to ground
        StepResult r = c.step(DT);
        assertTrue(r.ok());
        assertEquals(5, c.nodeVoltage(top), 1e-9);
        assertEquals(0, c.nodeVoltage(floatA), 1e-9);
    }

    @Test
    void parallelIdealSourcesAreSingular() {
        Circuit c = new Circuit();
        int top = c.addNode();
        c.add(new VoltageSource(G, top, 5));
        c.add(new VoltageSource(G, top, 6));
        StepResult r = c.step(DT);
        assertFalse(r.ok());
    }

    @Test
    void rcChargingFollowsExponential() {
        // R = 1k, C = 1 mF -> tau = 1 s. Backward Euler with 1 ms steps.
        Circuit c = new Circuit();
        int top = c.addNode(), cap = c.addNode();
        c.add(new VoltageSource(G, top, 10));
        c.add(new Resistor(top, cap, 1000));
        Capacitor cp = c.add(new Capacitor(cap, G, 1e-3));
        double dt = 1e-3;
        for (int i = 0; i < 1000; i++) {
            assertTrue(c.step(dt).ok());
        }
        double expected = 10 * (1 - Math.exp(-1));
        assertEquals(expected, cp.voltageDiff(), 0.01);
        assertEquals(1.0, c.time(), 1e-9);
    }

    @Test
    void rcAtGameTimestepIsStableAndConverges() {
        // tau (1 ms) is much shorter than a tick (50 ms); backward Euler must not ring
        Circuit c = new Circuit();
        int top = c.addNode(), cap = c.addNode();
        c.add(new VoltageSource(G, top, 10));
        c.add(new Resistor(top, cap, 1));
        Capacitor cp = c.add(new Capacitor(cap, G, 1e-3));
        double prev = 0;
        for (int i = 0; i < 20; i++) {
            c.step(DT);
            double v = cp.voltageDiff();
            assertTrue(v >= prev - 1e-12 && v <= 10 + 1e-9, "monotonic, no overshoot");
            prev = v;
        }
        assertEquals(10, prev, 1e-6);
    }

    @Test
    void rlCurrentRise() {
        // R = 10, L = 1 H -> tau = 0.1 s
        Circuit c = new Circuit();
        int top = c.addNode(), mid = c.addNode();
        c.add(new VoltageSource(G, top, 10));
        c.add(new Resistor(top, mid, 10));
        Inductor l = c.add(new Inductor(mid, G, 1));
        double dt = 1e-4;
        for (int i = 0; i < 1000; i++) {
            c.step(dt);
        }
        assertEquals(1 - Math.exp(-1), l.current(), 0.005);
    }

    @Test
    void switchTogglesAndRestamps() {
        Circuit c = new Circuit();
        int top = c.addNode(), mid = c.addNode();
        c.add(new VoltageSource(G, top, 12));
        Switch sw = c.add(new Switch(top, mid, false));
        Resistor load = c.add(new Resistor(mid, G, 6));
        c.step(DT);
        assertEquals(0, load.current(), 1e-6);
        sw.setClosed(true);
        c.step(DT);
        assertEquals(2, load.current(), 1e-3);
        sw.toggle();
        c.step(DT);
        assertEquals(0, load.current(), 1e-6);
    }

    @Test
    void sourceVoltageCanChangeWithoutRestamp() {
        Circuit c = new Circuit();
        int top = c.addNode();
        VoltageSource src = c.add(new VoltageSource(G, top, 1));
        Resistor r = c.add(new Resistor(top, G, 1));
        c.step(DT);
        assertEquals(1, r.current(), 1e-9);
        src.setVoltage(7);
        c.step(DT);
        assertEquals(7, r.current(), 1e-9);
    }

    @Test
    void rejectsUnknownNodes() {
        Circuit c = new Circuit();
        assertThrows(IllegalArgumentException.class, () -> c.add(new Resistor(0, 5, 1)));
    }

    @Test
    void elementCanOnlyBelongToOneCircuit() {
        Circuit a = new Circuit();
        Circuit b = new Circuit();
        int na = a.addNode();
        b.addNode();
        Resistor r = a.add(new Resistor(na, G, 1));
        assertThrows(IllegalStateException.class, () -> b.add(r));
    }

    @Test
    void largeLadderSolves() {
        // 500-section resistor ladder: checks scaling and numerical stability
        Circuit c = new Circuit();
        int prev = c.addNode();
        c.add(new VoltageSource(G, prev, 100));
        for (int i = 0; i < 500; i++) {
            int n = c.addNode();
            c.add(new Resistor(prev, n, 1));
            c.add(new Resistor(n, G, 1000));
            prev = n;
        }
        assertTrue(c.step(DT).ok());
        double last = c.nodeVoltage(prev);
        assertTrue(last > 0 && last < 100);
    }
}
