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
package io.github.bernasdzn.voltaic.solver.lockstep;

import io.github.bernasdzn.voltaic.solver.AdvanceResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * What one game tick of a transistor-level board costs: ripple counters of 6-NAND
 * flip-flops clocked at 100 Hz, each covering exactly 50 ms per tick. Results go to
 * {@code solver/build/lockstep-bench.txt}. {@code -Pvoltaic.bench.tol=abs,rel} overrides the
 * step tolerance.
 */
@EnabledIfSystemProperty(named = "voltaic.bench", matches = "true")
class LockstepBenchmark {
    /** {@code -Pvoltaic.bench.latency=false} solves every node every step, to compare. */
    static final boolean LATENCY = !"false".equals(System.getProperty("voltaic.bench.latency"));

    @Test
    void counters() throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "%-6s %-12s %-8s %-10s %-12s %-12s %-10s%n", "bits", "transistors",
            "nodes", "ms/tick", "steps/tick", "iters/tick", "failures"));
        for (int bits : new int[] {1, 2, 4, 8, 16}) {
            Cmos cmos = LockstepTest.counter(bits, 100);
            cmos.circuit.setLatencyEnabled(LATENCY);
            String tol = System.getProperty("voltaic.bench.tol");
            if (tol != null) {
                String[] parts = tol.split(",");
                cmos.circuit.setStepTolerance(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]));
            }
            LockstepSimulator sim = new LockstepSimulator();
            sim.setBudgetNanos(Long.MAX_VALUE / 4);
            LockstepSimulator.Board board = sim.add(cmos.circuit);
            for (int t = 0; t < 10; t++) {
                sim.tick(LockstepTest.TICK);
            }
            int ticks = 20;
            long nanos = 0;
            long steps = 0, iters = 0, failures = 0;
            for (int t = 0; t < ticks; t++) {
                sim.tick(LockstepTest.TICK);
                AdvanceResult r = board.lastAdvance();
                nanos += board.lastNanos();
                steps += r.steps();
                iters += r.iterations();
                failures += r.failures();
            }
            sb.append(String.format(Locale.ROOT, "%-6d %-12d %-8d %-10.2f %-12.1f %-12.1f %-10.1f%n", bits,
                cmos.transistors, cmos.circuit.nodeCount(), nanos / 1e6 / ticks, (double) steps / ticks,
                (double) iters / ticks, (double) failures / ticks));
            Files.writeString(Path.of("build/lockstep-bench.txt"), sb.toString());
        }
        System.out.println(sb);
    }

    /** Rising clock edges in (t0, t1] for {@link LockstepTest#counter}'s clock. */
    static long risingEdges(double hz, double t0, double t1) {
        double delay = 0.25 / hz;
        return (long) Math.floor((t1 - delay) * hz) - (long) Math.floor((t0 - delay) * hz);
    }

    /**
     * Cost per tick as the clock frequency rises, and whether the counter still counts
     * every edge. Results go to {@code solver/build/frequency-sweep.csv}.
     */
    @Test
    void frequencySweep() throws IOException {
        StringBuilder csv = new StringBuilder("bits,transistors,hz,ms_per_tick,steps_per_tick,iters_per_tick,correct\n");
        double[] freqs = {10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000};
        for (int bits : new int[] {1, 4, 16}) {
            for (double hz : freqs) {
                Cmos cmos = LockstepTest.counter(bits, hz);
                cmos.circuit.setLatencyEnabled(LATENCY);
                LockstepSimulator sim = new LockstepSimulator();
                sim.setBudgetNanos(Long.MAX_VALUE / 4);
                LockstepSimulator.Board board = sim.add(cmos.circuit);
                sim.tick(LockstepTest.TICK);
                sim.tick(LockstepTest.TICK);
                int mask = (1 << bits) - 1;
                int start = cmos.read(cmos.counterBits);
                double t0 = cmos.circuit.time();
                int ticks = 6;
                long nanos = 0, steps = 0, iters = 0;
                for (int t = 0; t < ticks; t++) {
                    sim.tick(LockstepTest.TICK);
                    nanos += board.lastNanos();
                    steps += board.lastAdvance().steps();
                    iters += board.lastAdvance().iterations();
                }
                long edges = risingEdges(hz, t0, cmos.circuit.time());
                boolean correct = ((start + edges) & mask) == cmos.read(cmos.counterBits);
                double ms = nanos / 1e6 / ticks;
                csv.append(String.format(Locale.ROOT, "%d,%d,%.0f,%.3f,%.1f,%.1f,%b%n", bits, cmos.transistors, hz, ms,
                    (double) steps / ticks, (double) iters / ticks, correct));
                Files.writeString(Path.of(LATENCY ? "build/frequency-sweep.csv" : "build/frequency-sweep-nolatency.csv"),
                    csv.toString());
                if (ms > 2000) {
                    break; // the rest of this size would take minutes
                }
            }
        }
    }
}
