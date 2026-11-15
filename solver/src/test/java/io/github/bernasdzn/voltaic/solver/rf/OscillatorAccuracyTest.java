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
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Triode;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

/**
 * A tuned-plate valve oscillator with tickler feedback and grid-leak bias (Armstrong's),
 * brute force against the carrier band: the oscillation must build up on its own, and
 * settle at the same amplitude, plate current and frequency.
 */
class OscillatorAccuracyTest {
    static final double F = 100e3;
    static final double L1 = 200e-6;
    static final double L2 = 50e-6;
    static final double K = 0.5;
    static final double C = 1 / (Math.pow(2 * Math.PI * F, 2) * L1);
    static final double B_PLUS = 100;
    static final double R_TANK = 20_000;
    static final double C_GRID = 100e-12;
    static final double R_GRID = 1e6;
    static final double SECONDS = 2.5e-3;

    @Test
    void armstrongOscillator() {
        // ---- brute force
        Circuit b = new Circuit();
        int bp = b.addNode(), p = b.addNode(), g = b.addNode(), gl = b.addNode(), h = b.addNode();
        b.add(new VoltageSource(Circuit.GROUND, bp, B_PLUS));
        b.add(new CoupledCoils(bp, p, gl, Circuit.GROUND, L1, L2, K));
        b.add(new Capacitor(p, bp, C));
        b.add(new Resistor(p, bp, R_TANK));
        b.add(new Capacitor(g, gl, C_GRID));
        b.add(new Resistor(g, Circuit.GROUND, R_GRID));
        b.add(new VoltageSource(Circuit.GROUND, h, 6.3));
        Triode tb = b.add(Triode.smallSignal(p, g, Circuit.GROUND, h, Circuit.GROUND, 20));
        tb.setHeat(1);
        double[] vp = EnvelopeAccuracyTest.brute(b, () -> b.nodeVoltage(p), SECONDS);

        double t = SECONDS - 1 / F;
        double ampBrute = EnvelopeAccuracyTest.amplitude(acComponent(vp), t);
        double freqBrute = zeroCrossingFrequency(vp, SECONDS - 0.5e-3, SECONDS - 1 / F);

        // ---- carrier band
        Circuit e = new Circuit();
        Band band = new Band(F);
        int pb = e.addNode(), gb = e.addNode(), glb = e.addNode(), bpb = e.addNode(), hb = e.addNode();
        int pi = e.addNode(), gi = e.addNode(), gli = e.addNode();
        int pq = e.addNode(), gq = e.addNode(), glq = e.addNode();
        int G = Circuit.GROUND;
        e.add(new VoltageSource(G, bpb, B_PLUS));
        e.add(new CoupledCoils(bpb, pb, glb, G, L1, L2, K, false));
        e.add(new Capacitor(pb, bpb, C, 0, false));
        e.add(new Resistor(pb, bpb, R_TANK));
        e.add(new Capacitor(gb, glb, C_GRID, 0, false));
        e.add(new Resistor(gb, G, R_GRID));
        e.add(new VoltageSource(G, hb, 6.3));
        e.add(new EnvCoupledCoils(new int[] {G, pi, gli, G}, new int[] {G, pq, glq, G}, L1, L2, K, band));
        e.add(new EnvCapacitor(pi, G, pq, G, C, band));
        e.add(new EnvResistor(pi, G, pq, G, R_TANK));
        e.add(new EnvCapacitor(gi, gli, gq, glq, C_GRID, band));
        e.add(new EnvResistor(gi, G, gq, G, R_GRID));
        Triode te = e.add(Triode.smallSignal(pb, gb, G, hb, G, 20));
        te.setHeat(1);
        te.sampleElectrodesWith(e.add(new SampledDevice(te.electrodeLaw(), new int[] {pb, gb, G},
            new int[] {pi, gi, G}, new int[] {pq, gq, G})));
        // the seed brute force gets from switching on: a short kick into the tank
        e.add(new EnvSource(pi, G, pq, G, 1e6)).setDrive((time, out) -> {
            out[0] = time < 5e-6 ? 1e4 : 0;
            out[1] = 0;
        });
        EnvelopeAccuracyTest.envelopeRun(e, SECONDS - 1e-4, 2e-6);
        double phase0 = Math.atan2(e.nodeVoltage(pq), e.nodeVoltage(pi));
        EnvelopeAccuracyTest.envelopeRun(e, SECONDS, 2e-6);
        double phase1 = Math.atan2(e.nodeVoltage(pq), e.nodeVoltage(pi));
        double ampEnv = Math.hypot(e.nodeVoltage(pi), e.nodeVoltage(pq));
        double dphi = Math.IEEEremainder(phase1 - phase0, 2 * Math.PI);
        double freqEnv = F + dphi / (2 * Math.PI * 1e-4);
        System.out.printf("oscillator: brute amp %.3f V f %.1f Hz; envelope amp %.3f V f %.1f Hz, grid bias %.3f V%n",
            ampBrute, freqBrute, ampEnv, freqEnv, e.nodeVoltage(gb));
        assertTrue(ampBrute > 10, "brute force oscillates");
        // 4 %: this oscillator runs in class C; the harmonics of its plate and grid current
        // pulses, which the band leaves out, shift where it settles by about 3 %
        assertEquals(ampBrute, ampEnv, 0.04 * ampBrute, "amplitude");
        assertEquals(freqBrute, freqEnv, 0.002 * F, "frequency");
    }

    static double[] acComponent(double[] v) {
        double[] out = v.clone();
        for (int k = 0; k < out.length; k++) {
            out[k] -= B_PLUS;
        }
        return out;
    }

    /** Frequency from upward crossings of the plate supply voltage between t0 and t1. */
    static double zeroCrossingFrequency(double[] v, double t0, double t1) {
        double h = 1 / (F * EnvelopeAccuracyTest.PER_CYCLE);
        int k0 = (int) (t0 / h), k1 = (int) (t1 / h);
        double first = -1, last = -1;
        int n = 0;
        for (int k = k0; k < k1; k++) {
            double a = v[k] - B_PLUS, c = v[k + 1] - B_PLUS;
            if (a < 0 && c >= 0) {
                double tc = (k + a / (a - c)) * h;
                if (first < 0) {
                    first = tc;
                } else {
                    n++;
                }
                last = tc;
            }
        }
        return n / (last - first);
    }
}
