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
package io.github.bernasdzn.voltaic.solver.bench;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.StepResult;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * How big a logic board one solve can afford. Builds diode-resistor logic: layers of
 * AND gates (a pull-up resistor, two input diodes and a little output capacitance),
 * each fed by two gates of the layer before, the first layer by toggling clocks. That
 * has the sparsity and nonlinearity of transistor logic at about 2 nodes per gate.
 *
 * <p>Run with {@code ./gradlew -Pvoltaic.solverOnly=true :solver:test --tests '*SolverBenchmark*'
 * -Pvoltaic.bench=true}; results go to {@code solver/build/bench.txt}. {@code -Pvoltaic.bench.maxGates}
 * raises the largest board (default 256); dense and scrambled runs stop at their own caps.
 */
@EnabledIfSystemProperty(named = "voltaic.bench", matches = "true")
class SolverBenchmark {
    static final double DT = 1e-3;

    record Board(Circuit circuit, List<VoltageSource> clocks, int gates) {}

    /**
     * A board of {@code layers} layers of {@code width} gates. Local wiring feeds gate i from
     * gates i and i+1 of the layer before, like a board laid out on a grid; scrambled wiring
     * shifts the second input by one more each layer, which after a few layers connects
     * everything to everything (the worst case for fill-in).
     */
    static Board logic(int width, int layers, boolean scrambled) {
        Circuit c = new Circuit();
        int vcc = c.addNode();
        c.add(new VoltageSource(Circuit.GROUND, vcc, 5));
        List<VoltageSource> clocks = new ArrayList<>();
        int[] prev = new int[width];
        for (int i = 0; i < width; i++) {
            prev[i] = c.addNode();
            clocks.add(c.add(new VoltageSource(Circuit.GROUND, prev[i], (i % 2) * 5)));
        }
        for (int l = 0; l < layers; l++) {
            int[] out = new int[width];
            for (int i = 0; i < width; i++) {
                int o = c.addNode();
                c.add(new Resistor(vcc, o, 10_000));
                c.add(new Capacitor(o, Circuit.GROUND, 1e-8));
                c.add(Diode.withForwardDrop(o, prev[i], 0.6, 0.001, 0));
                c.add(Diode.withForwardDrop(o, prev[(i + 1 + (scrambled ? l : 0)) % width], 0.6, 0.001, 0));
                out[i] = o;
            }
            prev = out;
        }
        return new Board(c, clocks, width * layers);
    }

    record Result(int nodes, double msPerStep, double itersPerStep, String status) {}

    /** Runs 20 steps (clocks toggling every 5) after a warm-up pass of the same. */
    static Result measure(int width, int layers, boolean scrambled, boolean sparse) {
        Board b = logic(width, layers, scrambled);
        b.circuit().setSparseThreshold(sparse ? 0 : Integer.MAX_VALUE);
        Result result = null;
        for (int pass = 0; pass < 2; pass++) {
            long iters = 0;
            String status = "OK";
            long t0 = System.nanoTime();
            for (int k = 0; k < STEPS; k++) {
                if (k % 5 == 0) {
                    for (VoltageSource v : b.clocks()) {
                        v.setVoltage(5 - v.voltage());
                    }
                }
                StepResult r = b.circuit().step(DT);
                if (r.status() != StepResult.Status.OK) {
                    status = r.status().name();
                }
                iters += r.iterations();
            }
            result = new Result(b.circuit().nodeCount(), (System.nanoTime() - t0) / 1e6 / STEPS, (double) iters / STEPS, status);
        }
        return result;
    }

    static final int STEPS = 20;

    @Test
    void scaling() throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "%-8s %-8s %-10s %-10s %-14s %-10s %-10s%n", "gates", "nodes",
            "dense ms", "sparse ms", "scrambled ms", "iter/step", "status"));
        int maxGates = Integer.getInteger("voltaic.bench.maxGates", 256);
        int maxDense = Integer.getInteger("voltaic.bench.maxDenseGates", 256);
        int maxScrambled = Integer.getInteger("voltaic.bench.maxScrambledGates", 2048);
        int[][] sizes = {{8, 2}, {8, 4}, {16, 4}, {16, 8}, {32, 8}, {32, 16}, {64, 16}, {64, 32}, {128, 32},
            {128, 64}, {256, 64}, {256, 128}};
        for (int[] s : sizes) {
            int gates = s[0] * s[1];
            if (gates > maxGates) {
                break;
            }
            Result sparse = measure(s[0], s[1], false, true);
            String dense = "-";
            if (gates <= maxDense) {
                dense = String.format(Locale.ROOT, "%.3f", measure(s[0], s[1], false, false).msPerStep());
            }
            String scrambled = "-";
            if (gates <= maxScrambled) {
                scrambled = String.format(Locale.ROOT, "%.3f", measure(s[0], s[1], true, true).msPerStep());
            }
            sb.append(String.format(Locale.ROOT, "%-8d %-8d %-10s %-10.3f %-14s %-10.1f %-10s%n", gates,
                sparse.nodes(), dense, sparse.msPerStep(), scrambled, sparse.itersPerStep(), sparse.status()));
            Files.writeString(Path.of("build/bench.txt"), sb.toString());
        }
        System.out.println(sb);
    }
}
