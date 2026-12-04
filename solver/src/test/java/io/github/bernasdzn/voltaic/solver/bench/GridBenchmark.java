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

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * What a town-sized AC network costs a server tick, solved as real waveforms: one
 * alternator, a 2400 V distribution bus and step-down transformers each feeding a street
 * of lamps on junctions, with an induction motor on every third junction.
 *
 * <p>Run with {@code ./gradlew -Pvoltaic.solverOnly=true :solver:test --tests '*GridBenchmark*'
 * -Pvoltaic.bench=true}; results go to {@code solver/build/grid-bench.txt}.
 */
@EnabledIfSystemProperty(named = "voltaic.bench", matches = "true")
class GridBenchmark {
    static final double DT = 0.05;

    private long nextId = 1;

    private <T extends Device> T add(ElectricalGrid g, T d) {
        g.addDevice(d);
        return d;
    }

    private void across(ElectricalGrid g, Device a, int ta, Device b, int tb, Wire.Gauge gauge, double len) {
        g.connect(a.terminal(ta), b.terminal(tb), gauge, len);
        g.connect(a.terminal(ta + 1), b.terminal(tb + 1), gauge, len);
    }

    ElectricalGrid town(int feeders, int streetLength) {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = add(g, new AlternatorDevice(nextId++, 2400, 1_000_000, 128, 50));
        alt.setRpm(128);
        alt.excite();
        JunctionDevice bus = add(g, new JunctionDevice(nextId++));
        across(g, alt, 0, bus, 0, Wire.Gauge.HEAVY, 5);
        for (int f = 0; f < feeders; f++) {
            TransformerDevice t = add(g, new TransformerDevice(nextId++, 2400, 240, 100_000, 50));
            across(g, bus, 0, t, 0, Wire.Gauge.HEAVY, 20);
            Device previous = t;
            int port = 2;
            for (int k = 0; k < streetLength; k++) {
                JunctionDevice j = add(g, new JunctionDevice(nextId++));
                across(g, previous, port, j, 0, Wire.Gauge.MEDIUM, 15);
                LampDevice lamp = add(g, new LampDevice(nextId++, 240, 200));
                across(g, j, 0, lamp, 0, Wire.Gauge.LIGHT, 3);
                if (k % 3 == 2) {
                    InductionMotorDevice m = add(g, new InductionMotorDevice(nextId++, 240, 5_000, 128, 50));
                    m.setLoadFraction(0.6);
                    across(g, j, 0, m, 0, Wire.Gauge.MEDIUM, 3);
                }
                previous = j;
                port = 0;
            }
        }
        return g;
    }

    @Test
    void town() throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int[] size : new int[][] {{4, 10}, {5, 11}}) {
            ElectricalGrid g = town(size[0], size[1]);
            for (int i = 0; i < 60; i++) {
                g.tick(DT); // start the motors and warm the JIT
            }
            int ticks = 100;
            long steps = 0;
            long solve = 0;
            double slowest = 0;
            Network n = g.networks().get(0);
            long f0 = n.factorizations();
            long b0 = n.matrixBuilds();
            for (int i = 0; i < ticks; i++) {
                long t0 = System.nanoTime();
                g.tick(DT);
                long t = System.nanoTime() - t0;
                solve += t;
                slowest = Math.max(slowest, t / 1e6);
                steps += n.subSteps();
            }
            String line = String.format(Locale.ROOT,
                "feeders=%d street=%d networks=%d nodes=%d  %.2f ms/tick (worst %.2f)  %.0f sub-steps/tick  %.1f factorizations/tick  %.1f builds/tick  speed %.2f%n",
                size[0], size[1], g.networks().size(), n.nodeCount(), solve / 1e6 / ticks, slowest,
                (double) steps / ticks, (double) (n.factorizations() - f0) / ticks, (double) (n.matrixBuilds() - b0) / ticks, n.simulationSpeed());
            System.out.print(line);
            sb.append(line);
        }
        Files.writeString(Path.of("build/grid-bench.txt"), sb.toString());
    }
}
