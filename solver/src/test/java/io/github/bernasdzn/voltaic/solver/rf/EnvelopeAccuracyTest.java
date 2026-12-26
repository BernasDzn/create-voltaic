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
package io.github.bernasdzn.voltaic.solver.rf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SineSource;
import java.util.function.DoubleSupplier;
import org.junit.jupiter.api.Test;

/**
 * The carrier band against brute force: the same circuits stepped through every carrier
 * cycle (200 steps a cycle, trapezoidal) and simulated by their envelope must agree.
 */
class EnvelopeAccuracyTest {
    static final double F = 100e3;
    static final double W = 2 * Math.PI * F;
    static final double L = 1e-3;
    static final double C = 1 / (W * W * L);
    static final int PER_CYCLE = 200;

    /** Brute-force run: records {@code probe} every step for {@code seconds}. */
    static double[] brute(Circuit c, DoubleSupplier probe, double seconds) {
        c.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        double h = 1 / (F * PER_CYCLE);
        int steps = (int) Math.round(seconds / h);
        double[] out = new double[steps + 1];
        out[0] = probe.getAsDouble();
        for (int k = 1; k <= steps; k++) {
            c.step(h);
            out[k] = probe.getAsDouble();
        }
        return out;
    }

    /** Envelope amplitude of a recorded carrier waveform over the cycle centred at {@code t}. */
    static double amplitude(double[] v, double t) {
        int mid = (int) Math.round(t * F * PER_CYCLE);
        double i = 0, q = 0;
        for (int k = mid - PER_CYCLE / 2; k < mid + PER_CYCLE / 2; k++) {
            double th = 2 * Math.PI * k / PER_CYCLE;
            i += 2 * v[k] * Math.cos(th);
            q -= 2 * v[k] * Math.sin(th);
        }
        return Math.hypot(i, q) / PER_CYCLE;
    }

    static double peak(double[] v, double t) {
        int mid = (int) Math.round(t * F * PER_CYCLE);
        double m = 0;
        for (int k = mid - PER_CYCLE / 2; k < mid + PER_CYCLE / 2; k++) {
            m = Math.max(m, v[k]);
        }
        return m;
    }

    /** Mean of a recorded waveform over the cycle centred at {@code t}. */
    static double mean(double[] v, double t) {
        int mid = (int) Math.round(t * F * PER_CYCLE);
        double s = 0;
        for (int k = mid - PER_CYCLE / 2; k < mid + PER_CYCLE / 2; k++) {
            s += v[k];
        }
        return s / PER_CYCLE;
    }

    static void envelopeRun(Circuit c, double until, double maxStep) {
        c.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        c.setStepBounds(1e-9, maxStep, 1e-7);
        c.setStepTolerance(1e-5, 1e-4);
        c.advance(until - c.time(), Long.MAX_VALUE);
    }

    /** The voltage of a tank 2 % off tune after 90 us of ringing up, in steps that take turns between the lengths given. */
    private static double[] ringUpInSteps(double... steps) {
        Circuit c = new Circuit();
        c.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        Band band = new Band(F);
        int ni = c.addNode(), nq = c.addNode();
        c.add(new EnvSource(ni, 0, nq, 0, 10_000)).setEmf(1, 0);
        c.add(new EnvInductor(ni, 0, nq, 0, L, band));
        c.add(new EnvCapacitor(ni, 0, nq, 0, 1.04 * C, band));
        for (int k = 0; c.time() < 90e-6 - 1e-12; k++) {
            c.step(steps[k % steps.length]);
        }
        return new double[] {c.nodeVoltage(ni), c.nodeVoltage(nq)};
    }

    /** A change of step size is no kink in the waveforms: it must not cost a first-order step each time. */
    @Test
    void changingTheStepKeepsSecondOrder() {
        double[] exact = ringUpInSteps(0.002e-6);
        double[] coarse = ringUpInSteps(0.05e-6, 0.05e-6, 0.1e-6, 0.1e-6);
        double[] fine = ringUpInSteps(0.025e-6, 0.025e-6, 0.05e-6, 0.05e-6);
        double off = Math.hypot(coarse[0] - exact[0], coarse[1] - exact[1]);
        double less = Math.hypot(fine[0] - exact[0], fine[1] - exact[1]);
        assertTrue(off > 3 * less, "steps half as long err " + off / less + " times less, not four times");
    }

    void tankRingUp(double tankFrequency) {
        double ct = 1 / (Math.pow(2 * Math.PI * tankFrequency, 2) * L);
        // brute force
        Circuit b = new Circuit();
        int a = b.addNode(), n = b.addNode();
        b.add(new SineSource(Circuit.GROUND, a, 1 / Math.sqrt(2), F, Math.PI / 2));
        b.add(new Resistor(a, n, 10_000));
        b.add(new Inductor(n, Circuit.GROUND, L));
        b.add(new Capacitor(n, Circuit.GROUND, ct));
        b.add(new Resistor(n, Circuit.GROUND, 100_000));
        double[] v = brute(b, () -> b.nodeVoltage(n), 0.5e-3);
        // envelope
        for (double t : new double[] {20e-6, 50e-6, 100e-6, 400e-6}) {
            Circuit e = new Circuit();
            Band band = new Band(F);
            int ni = e.addNode(), nq = e.addNode();
            e.add(new EnvSource(ni, 0, nq, 0, 10_000)).setEmf(1, 0);
            e.add(new EnvInductor(ni, 0, nq, 0, L, band));
            e.add(new EnvCapacitor(ni, 0, nq, 0, ct, band));
            e.add(new EnvResistor(ni, 0, nq, 0, 100_000));
            envelopeRun(e, t, 2e-6);
            double env = Math.hypot(e.nodeVoltage(ni), e.nodeVoltage(nq));
            double ref = amplitude(v, t);
            assertEquals(ref, env, 0.01 * ref + 1e-4, "tank at " + tankFrequency + " Hz, t = " + t);
        }
    }

    @Test
    void tankOnTune() {
        tankRingUp(F);
    }

    @Test
    void tankDetuned() {
        tankRingUp(1.01 * F);
    }

    @Test
    void crystalDetector() {
        double is = 1e-6, nEm = 1.2;
        // brute force
        Circuit b = new Circuit();
        int a = b.addNode(), n = b.addNode(), d = b.addNode();
        b.add(new SineSource(Circuit.GROUND, a, 1 / Math.sqrt(2), F, Math.PI / 2));
        b.add(new Resistor(a, n, 10_000));
        b.add(new Inductor(n, Circuit.GROUND, L));
        b.add(new Capacitor(n, Circuit.GROUND, C));
        b.add(new Resistor(n, Circuit.GROUND, 100_000));
        b.add(new Diode(n, d, is, nEm, 0));
        b.add(new Resistor(d, Circuit.GROUND, 100_000));
        b.add(new Capacitor(d, Circuit.GROUND, 1e-9));
        double[] vd = brute(b, () -> b.nodeVoltage(d), 1.2e-3);
        // envelope: baseband plane, in-phase plane, quadrature plane
        Circuit e = new Circuit();
        Band band = new Band(F);
        int nb = e.addNode(), db = e.addNode(), ni = e.addNode(), di = e.addNode(), nq = e.addNode(),
            dq = e.addNode();
        e.add(new EnvSource(ni, 0, nq, 0, 10_000)).setEmf(1, 0);
        e.add(new Resistor(nb, 0, 10_000)); // the source's resistance, seen on the baseband
        e.add(new Inductor(nb, 0, L, 0, false));
        e.add(new Capacitor(nb, 0, C, 0, false));
        e.add(new EnvInductor(ni, 0, nq, 0, L, band));
        e.add(new EnvCapacitor(ni, 0, nq, 0, C, band));
        e.add(new Resistor(nb, 0, 100_000));
        e.add(new EnvResistor(ni, 0, nq, 0, 100_000));
        e.add(new SampledDevice(new DiodeLaw(is, nEm, 10), new int[] {nb, db}, new int[] {ni, di},
            new int[] {nq, dq}));
        e.add(new Resistor(db, 0, 100_000));
        e.add(new Capacitor(db, 0, 1e-9));
        e.add(new EnvResistor(di, 0, dq, 0, 100_000));
        e.add(new EnvCapacitor(di, 0, dq, 0, 1e-9, band));
        for (double t : new double[] {0.1e-3, 0.3e-3, 1.0e-3}) {
            envelopeRun(e, t, 2e-6);
            double ref = mean(vd, t);
            // 2 %: the tank's own distortion (the diode's current pulses at 2f, 3f...) flattens the
            // real peak by about 0.8 % here, and the band leaves carrier harmonics out
            assertEquals(ref, e.nodeVoltage(db), 0.02 * Math.abs(ref), "detector output at " + t);
        }
    }
}
