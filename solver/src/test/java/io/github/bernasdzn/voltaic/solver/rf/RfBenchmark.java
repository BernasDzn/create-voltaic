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

import io.github.bernasdzn.voltaic.solver.AdvanceResult;
import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.Triode;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Cost per game tick of radio boards on the carrier band. Run with -Pvoltaic.bench=true. */
@EnabledIfSystemProperty(named = "voltaic.bench", matches = "true")
class RfBenchmark {
    static final double TICK = 0.05;

    static void board(Circuit c) {
        c.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        c.setLatencyEnabled(false); // as Board and CarrierPlane run them
        c.setStepBounds(1e-8, TICK, 1e-6);
        c.setStepTolerance(Double.parseDouble(System.getProperty("rf.abs", "0.01")), Double.parseDouble(System.getProperty("rf.rel", "0.005")));
    }

    static void report(String name, Circuit c, Runnable perTick, int ticks) {
        for (int t = 0; t < 4; t++) {
            perTick.run();
            c.advance(TICK, Long.MAX_VALUE);
        }
        long total = 0, worst = 0, steps = 0, iters = 0, fails = 0;
        for (int t = 0; t < ticks; t++) {
            perTick.run();
            long t0 = System.nanoTime();
            AdvanceResult r = c.advance(TICK, Long.MAX_VALUE);
            long ns = System.nanoTime() - t0;
            total += ns;
            worst = Math.max(worst, ns);
            steps += r.steps();
            iters += r.iterations();
            fails += r.failures();
        }
        System.out.printf(Locale.ROOT,
            "RFBENCH %-34s mean %.2f ms/tick, worst %.2f ms, %.0f steps/tick, %.0f iters, %.0f failures, %d factorizations%n",
            name, total / 1e6 / ticks, worst / 1e6, (double) steps / ticks, (double) iters / ticks,
            (double) fails / ticks, c.matrixBuilds());
    }

    @Test
    void keyedTransmitter() {
        double f = 1e6, l1 = 100e-6, l2 = 25e-6, k = 0.5, cTank = 1 / (Math.pow(2 * Math.PI * f, 2) * l1);
        Circuit e = new Circuit();
        board(e);
        Band band = new Band(f);
        int G = Circuit.GROUND;
        int keyb = e.addNode(), bpb = e.addNode(), pb = e.addNode(), gb = e.addNode(), glb = e.addNode(),
            hb = e.addNode();
        int pi = e.addNode(), gi = e.addNode(), gli = e.addNode(), pq = e.addNode(), gq = e.addNode(),
            glq = e.addNode();
        e.add(new VoltageSource(G, keyb, 150));
        Switch key = e.add(new Switch(keyb, bpb, false));
        e.add(new Capacitor(bpb, G, 1e-6)); // supply bypass; on the band the key's side is grounded through it
        e.add(new CoupledCoils(bpb, pb, glb, G, l1, l2, k, false));
        e.add(new Capacitor(pb, bpb, cTank, 0, false));
        e.add(new Resistor(pb, bpb, 10_000));
        e.add(new Capacitor(gb, glb, 100e-12, 0, false));
        e.add(new Resistor(gb, G, 100_000));
        e.add(new VoltageSource(G, hb, 6.3));
        e.add(new EnvCoupledCoils(new int[] {G, pi, gli, G}, new int[] {G, pq, glq, G}, l1, l2, k, band));
        e.add(new EnvCapacitor(pi, G, pq, G, cTank, band));
        e.add(new EnvResistor(pi, G, pq, G, 10_000));
        e.add(new EnvCapacitor(gi, gli, gq, glq, 100e-12, band));
        e.add(new EnvResistor(gi, G, gq, G, 100_000));
        // a whisper of noise starts it, as thermal noise starts a real one
        e.add(new EnvSource(pi, G, pq, G, 1e6)).setEmf(1e-3, 0);
        Triode t = e.add(Triode.smallSignal(pb, gb, G, hb, G, 20));
        t.setHeat(1);
        t.sampleElectrodesWith(e.add(new SampledDevice(t.electrodeLaw(), new int[] {pb, gb, G},
            new int[] {pi, gi, G}, new int[] {pq, gq, G})));
        CarrierTracker tracker = new CarrierTracker(e, band);
        tracker.setProbe(pi, pq);
        int[] n = {0};
        // Morse at ~15 wpm: elements of 80 ms; the key changes about every other tick
        report("valve transmitter, keyed", e, () -> {
            tracker.retune(5);
            key.setClosed((n[0]++ / 2) % 2 == 0);
        }, 400);
        report("valve transmitter, key held", e, () -> tracker.retune(5), 20);
        System.out.printf(Locale.ROOT, "RFBENCH transmitter settled on %.1f Hz%n", band.frequency());
    }

    static Circuit crystalSet(EnvSource[] aerial) {
        double f = 1e6, l = 200e-6, c = 1 / (Math.pow(2 * Math.PI * f, 2) * l);
        Circuit e = new Circuit();
        board(e);
        Band band = new Band(f);
        int G = Circuit.GROUND;
        int nb = e.addNode(), db = e.addNode(), ni = e.addNode(), di = e.addNode(), nq = e.addNode(),
            dq = e.addNode();
        aerial[0] = e.add(new EnvSource(ni, G, nq, G, 5_000));
        e.add(new Inductor(nb, G, l, 0, false));
        e.add(new Capacitor(nb, G, c, 0, false));
        e.add(new EnvInductor(ni, G, nq, G, l, band));
        e.add(new EnvCapacitor(ni, G, nq, G, c, band));
        e.add(new EnvResistor(ni, G, nq, G, 50_000));
        e.add(new Resistor(nb, G, 50_000));
        e.add(new SampledDevice(DiodeLaw.withDrop(0.15, 1e-3, 1.2), new int[] {nb, db}, new int[] {ni, di},
            new int[] {nq, dq}));
        // headphones: 2000 ohm, 0.2 H, with a bypass capacitor
        int hp = e.addNode();
        e.add(new Resistor(db, hp, 2000));
        e.add(new Inductor(hp, G, 0.2));
        e.add(new Capacitor(db, G, 2e-9));
        e.add(new EnvCapacitor(di, G, dq, G, 2e-9, band));
        return e;
    }

    @Test
    void stepTrace() {
        EnvSource[] a = new EnvSource[1];
        Circuit c = crystalSet(a);
        a[0].setEmf(0.3, 0);
        c.advance(0.2, Long.MAX_VALUE);
        StringBuilder sb = new StringBuilder();
        c.addStepListener((t, dt) -> sb.append(String.format(Locale.ROOT, "%.2e ", dt)));
        AdvanceResult r = c.advance(TICK, Long.MAX_VALUE);
        System.out.println("RFTRACE steps " + r.steps() + ": " + sb.substring(0, Math.min(2000, sb.length())));
    }

    @Test
    void crystalSetReceiving() {
        EnvSource[] a = new EnvSource[1];
        Circuit keyed = crystalSet(a);
        int[] n = {0};
        double[] on = {0};
        a[0].setDrive((t, out) -> {
            // keyed carrier with 5 ms edges, as the transmitter's tank makes them
            out[0] = 0.3 * on[0];
            out[1] = 0;
        });
        report("crystal set, keyed carrier", keyed, () -> on[0] = (n[0]++ / 2) % 2, 400);
        Circuit beat = crystalSet(a);
        a[0].setDrive((t, out) -> {
            // two stations 1 kHz apart: one on the reference, one turning
            double ph = 2 * Math.PI * 1000 * t;
            out[0] = 0.3 + 0.1 * Math.cos(ph);
            out[1] = 0.1 * Math.sin(ph);
        });
        report("crystal set, two stations beating", beat, () -> {}, 200);
    }
}
