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

import io.github.bernasdzn.voltaic.solver.element.Bjt;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SineSource;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

/** Transistors and diodes that have hardly moved are not evaluated again: nothing that comes out may show it. */
class HeldLinesTest {
    private static final double STEP = 5e-5;

    /** A two-stage amplifier, bipolar and then MOSFET, on a small sine. */
    private static final class Amplifier {
        final Circuit c = new Circuit();
        final int out, base, collector;
        final Resistor load, bias;
        final Bjt first;

        Amplifier(boolean holds, double millivolts) {
            c.setSparseThreshold(0);
            c.setHoldsLinear(holds);
            int vcc = c.addNode(), in = c.addNode(), emitter = c.addNode(), gate = c.addNode();
            base = c.addNode();
            collector = c.addNode();
            out = c.addNode();
            c.add(new VoltageSource(0, vcc, 9));
            c.add(new SineSource(0, in, millivolts / 1000, 440, 0));
            c.add(new Capacitor(in, base, 1e-5));
            bias = c.add(new Resistor(vcc, base, 100_000));
            c.add(new Resistor(base, 0, 20_000));
            first = c.add(Bjt.smallSignal(base, collector, emitter, false, 200));
            load = c.add(new Resistor(vcc, collector, 4700));
            c.add(new Resistor(emitter, 0, 1000));
            c.add(new Capacitor(collector, gate, 1e-6));
            c.add(new Resistor(vcc, gate, 1e6));
            c.add(new Resistor(gate, 0, 4e5));
            c.add(Mosfet.nChannel(gate, out, 0, 1.5, 1e-3));
            c.add(new Resistor(vcc, out, 4700));
        }

        void run(double seconds) {
            for (int i = 0; i < Math.round(seconds / STEP); i++) {
                c.advance(STEP, Long.MAX_VALUE);
            }
        }
    }

    @Test
    void anAmplifierSoundsTheSame() {
        for (double millivolts : new double[] {0.1, 5, 200}) { // a whisper, a voice, and far too loud
            Amplifier held = new Amplifier(true, millivolts), plain = new Amplifier(false, millivolts);
            held.run(0.5);
            plain.run(0.5);
            double worst = 0, low = Double.POSITIVE_INFINITY, high = 0, leaks = 0;
            for (int i = 0; i < 400; i++) {
                held.run(STEP);
                plain.run(STEP);
                double v = plain.c.nodeVoltage(plain.out);
                low = Math.min(low, v);
                high = Math.max(high, v);
                worst = Math.max(worst, Math.abs(held.c.nodeVoltage(held.out) - v));
                // what the load brings, the collector takes: its current is that of the line it is on
                double brought = (held.c.nodeVoltage(1) - held.c.nodeVoltage(held.collector)) / 4700;
                leaks = Math.max(leaks, Math.abs(brought - held.first.current()) / brought);
            }
            assertTrue(high - low > 0.001, "it plays " + (high - low) + " V");
            assertTrue(worst < 0.01 * (high - low), millivolts + " mV in: off by " + worst + " V of " + (high - low));
            // (the coupling capacitor carries some of it on)
            assertTrue(leaks < 0.02, millivolts + " mV in: the collector's current is off by " + leaks);
            assertTrue(held.c.bypassedEvaluations() > plain.c.bypassedEvaluations());
        }
    }

    /** A supply with a ripple, a long wire and a pilot lamp: once the diode stands on its line, a step is solved in one go. */
    @Test
    void aPilotLampOnARippleTakesOneIteration() {
        Circuit c = ripple(true), plain = ripple(false);
        c.advance(0.5, Long.MAX_VALUE);
        plain.advance(0.5, Long.MAX_VALUE);
        for (int i = 0; i < 100; i++) { // until both have forgotten where their long steps before ended
            c.advance(STEP, Long.MAX_VALUE);
            plain.advance(STEP, Long.MAX_VALUE);
        }
        int steps = 0, iterations = 0;
        for (int i = 0; i < 400; i++) {
            AdvanceResult r = c.advance(STEP, Long.MAX_VALUE);
            steps += r.steps();
            iterations += r.iterations();
            plain.advance(STEP, Long.MAX_VALUE);
            for (int n = 1; n < c.nodeCount(); n++) {
                assertEquals(plain.nodeVoltage(n), c.nodeVoltage(n), 2e-5, "node " + n);
            }
        }
        // (each step counts one more than it took)
        assertTrue(iterations < 2.2 * steps, iterations + " for " + steps + " steps");
    }

    private static Circuit ripple(boolean reuse) {
        Circuit c = new Circuit();
        c.setJacobianReuse(reuse);
        c.setLatencyEnabled(false); // (which would take the lamp's node, moving a tenth of a millivolt, for at rest)
        c.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        int plus = c.addNode(), rippling = c.addNode(), far = c.addNode(), led = c.addNode();
        c.add(new VoltageSource(0, plus, 5));
        c.add(new SineSource(plus, rippling, 0.02, 440, 0));
        c.add(new Resistor(rippling, far, 0.5));
        c.add(new Capacitor(far, 0, 1e-5));
        c.add(new Resistor(far, led, 330));
        c.add(Diode.withForwardDrop(led, 0, 2, 0.02, 0));
        return c;
    }
}
