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
import io.github.bernasdzn.voltaic.solver.element.ClockSource;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

/** Adaptive sub-stepping ({@link Circuit#advance}), clock edges and the MOSFET model. */
class TransientTest {
    static final int G = Circuit.GROUND;
    static final long NO_DEADLINE = Long.MAX_VALUE / 2;

    static long deadline() {
        return System.nanoTime() + NO_DEADLINE;
    }

    @Test
    void rcChargeIsAccurateInFewSteps() {
        Circuit c = new Circuit();
        int top = c.addNode();
        int out = c.addNode();
        c.add(new VoltageSource(G, top, 5));
        c.add(new Resistor(top, out, 1000));
        c.add(new Capacitor(out, G, 1e-6)); // tau = 1 ms
        AdvanceResult r = c.advance(5e-3, deadline());
        assertTrue(r.ok());
        assertEquals(5e-3, r.covered(), 1e-15);
        assertEquals(5e-3, c.time(), 1e-15);
        assertEquals(5 * (1 - Math.exp(-5)), c.nodeVoltage(out), 0.05);
        assertTrue(r.steps() < 400, "steps: " + r.steps());
        // at rest, steps grow until a whole tick takes a handful of them
        c.advance(0.05, deadline());
        AdvanceResult rest = c.advance(0.05, deadline());
        assertTrue(rest.steps() <= 3, "steps at rest: " + rest.steps());
    }

    @Test
    void clockEdgesAreNeverSteppedOver() {
        // a 1 kHz clock with 1 us edges into a slow RC: the average must come through,
        // which only happens if every pulse is seen
        Circuit c = new Circuit();
        int clk = c.addNode();
        int out = c.addNode();
        c.add(new ClockSource(G, clk, 0, 5, 1000, 1e-6, 0.25e-3));
        c.add(new Resistor(clk, out, 1000));
        c.add(new Capacitor(out, G, 1e-3)); // tau = 1 s
        c.advance(0.05, deadline());

        Circuit ref = new Circuit();
        int rclk = ref.addNode();
        int rout = ref.addNode();
        ref.add(new ClockSource(G, rclk, 0, 5, 1000, 1e-6, 0.25e-3));
        ref.add(new Resistor(rclk, rout, 1000));
        ref.add(new Capacitor(rout, G, 1e-3));
        for (int i = 0; i < 50_000; i++) {
            ref.step(1e-6);
        }
        assertEquals(ref.nodeVoltage(rout), c.nodeVoltage(out), ref.nodeVoltage(rout) * 0.02);
        assertEquals(0.05, c.time(), 1e-12);
    }

    @Test
    void clockWaveform() {
        Circuit c = new Circuit();
        int clk = c.addNode();
        ClockSource s = c.add(new ClockSource(G, clk, 0, 5, 100, 1e-4, 1e-3));
        assertEquals(0, s.voltageAt(0.5e-3), 1e-12);
        assertEquals(2.5, s.voltageAt(1.05e-3), 1e-9);
        assertEquals(5, s.voltageAt(3e-3), 1e-12);
        assertEquals(0, s.voltageAt(8e-3), 1e-12);
        assertEquals(5, s.voltageAt(13e-3), 1e-12);
        c.add(new Resistor(clk, G, 1000));
        c.advance(3e-3, deadline());
        assertEquals(5, c.nodeVoltage(clk), 1e-9);
        c.advance(5e-3, deadline());
        assertEquals(0, c.nodeVoltage(clk), 1e-9);
    }

    @Test
    void nChannelSaturationAndTriode() {
        Circuit c = new Circuit();
        int g = c.addNode();
        int d = c.addNode();
        c.add(new VoltageSource(G, g, 3));
        VoltageSource vd = c.add(new VoltageSource(G, d, 5));
        Mosfet m = c.add(new Mosfet(g, d, G, false, 1, 2e-3, 0.01));
        assertTrue(c.step(1e-3).ok());
        // saturation: beta/2 (Vgs - Vth)^2 (1 + lambda Vds)
        assertEquals(1e-3 * 4 * 1.05, m.current(), 1e-6);
        vd.setVoltage(0.5);
        assertTrue(c.step(1e-3).ok());
        // triode: beta (v Vds - Vds^2/2)(1 + lambda Vds)
        assertEquals(2e-3 * (2 * 0.5 - 0.125) * 1.005, m.current(), 1e-6);
    }

    @Test
    void drainAndSourceAreInterchangeable() {
        Circuit c = new Circuit();
        int g = c.addNode();
        int top = c.addNode();
        int mid = c.addNode();
        c.add(new VoltageSource(G, g, 5));
        c.add(new VoltageSource(G, top, 5));
        c.add(new Resistor(top, mid, 1000));
        // wired backwards: "source" toward the load, "drain" to ground
        Mosfet m = c.add(Mosfet.nChannel(g, G, mid, 1, 1e-2));
        assertTrue(c.step(1e-3).ok());
        assertTrue(c.nodeVoltage(mid) < 0.6, "pulled low: " + c.nodeVoltage(mid));
        assertTrue(m.current() < 0, "current flows source to drain");
    }

    @Test
    void cmosInverter() {
        Circuit c = new Circuit();
        int vdd = c.addNode();
        int in = c.addNode();
        int out = c.addNode();
        c.add(new VoltageSource(G, vdd, 5));
        VoltageSource vin = c.add(new VoltageSource(G, in, 0));
        c.add(Mosfet.pChannel(in, out, vdd, 1, 1e-3));
        c.add(Mosfet.nChannel(in, out, G, 1, 1e-3));
        c.add(new Capacitor(out, G, 1e-9));
        c.advance(1e-3, deadline());
        assertEquals(5, c.nodeVoltage(out), 0.01);
        vin.setVoltage(5);
        c.advance(1e-3, deadline());
        assertEquals(0, c.nodeVoltage(out), 0.01);
        vin.setVoltage(2.5);
        c.advance(1e-3, deadline());
        assertEquals(2.5, c.nodeVoltage(out), 0.05); // symmetric devices switch at mid-rail
    }

    @Test
    void ringOscillatorKeepsRunning() {
        Circuit c = new Circuit();
        int vdd = c.addNode();
        c.add(new VoltageSource(G, vdd, 5));
        int stages = 5;
        int[] n = new int[stages];
        for (int i = 0; i < stages; i++) {
            n[i] = c.addNode();
        }
        for (int i = 0; i < stages; i++) {
            int in = n[i];
            int out = n[(i + 1) % stages];
            c.add(Mosfet.pChannel(in, out, vdd, 1, 1e-3));
            c.add(Mosfet.nChannel(in, out, G, 1, 1e-3));
            c.add(new Capacitor(out, G, 1e-7, i == 0 ? 5 : 0, false));
        }
        int transitions = 0;
        boolean high = c.nodeVoltage(n[0]) > 2.5;
        for (int k = 0; k < 500; k++) {
            assertTrue(c.advance(1e-4, deadline()).ok());
            boolean h = c.nodeVoltage(n[0]) > 2.5;
            if (h != high) {
                transitions++;
                high = h;
            }
        }
        // 50 ms of a ring whose stages take tens of microseconds: many periods
        assertTrue(transitions > 20, "transitions: " + transitions);
    }

    @Test
    void deadlineStopsEarly() {
        Circuit c = new Circuit();
        int clk = c.addNode();
        int out = c.addNode();
        c.add(new ClockSource(G, clk, 0, 5, 10_000, 1e-6, 0));
        c.add(new Resistor(clk, out, 1000));
        c.add(new Capacitor(out, G, 1e-6));
        AdvanceResult r = c.advance(10, System.nanoTime() - 1);
        assertTrue(r.steps() >= 1);
        assertTrue(r.covered() < 10);
        assertEquals(r.covered(), c.time(), 1e-12);
    }
}
