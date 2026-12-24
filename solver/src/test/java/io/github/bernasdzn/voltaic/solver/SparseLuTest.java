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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SparseLuTest {
    /** Dense matrix to compressed columns. */
    static int[][] csc(double[][] a, List<Double> values) {
        int n = a.length;
        int[] ap = new int[n + 1];
        List<Integer> ai = new ArrayList<>();
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                if (a[i][j] != 0) {
                    ai.add(i);
                    values.add(a[i][j]);
                }
            }
            ap[j + 1] = ai.size();
        }
        return new int[][] {ap, ai.stream().mapToInt(Integer::intValue).toArray()};
    }

    static double[] solveSparse(double[][] a, double[] b) {
        List<Double> vals = new ArrayList<>();
        int[][] s = csc(a, vals);
        double[] ax = vals.stream().mapToDouble(Double::doubleValue).toArray();
        SparseLu lu = new SparseLu(a.length, SparseLu.minimumDegree(a.length, s[0], s[1]));
        assertTrue(lu.factor(s[0], s[1], ax));
        double[] x = b.clone();
        lu.solve(x);
        return x;
    }

    static double[] solveDense(double[][] a, double[] b) {
        int n = a.length;
        double[][] m = new double[n][];
        for (int i = 0; i < n; i++) {
            m[i] = a[i].clone();
        }
        int[] p = new int[n];
        assertTrue(LuDecomposition.factor(m, n, p));
        double[] x = b.clone();
        LuDecomposition.solve(m, n, p, x);
        return x;
    }

    @Test
    void solvesRandomSparseSystemsLikeDense() {
        Random r = new Random(42);
        for (int trial = 0; trial < 200; trial++) {
            int n = 1 + r.nextInt(60);
            double[][] a = new double[n][n];
            for (int i = 0; i < n; i++) {
                a[i][i] = 1 + r.nextDouble() * 4; // keep it well conditioned
                for (int k = 0; k < 3; k++) {
                    int j = r.nextInt(n);
                    if (j != i) {
                        a[i][j] += r.nextGaussian();
                    }
                }
            }
            double[] b = new double[n];
            for (int i = 0; i < n; i++) {
                b[i] = r.nextGaussian();
            }
            assertArrayEquals(solveDense(a, b), solveSparse(a, b), 1e-8, "trial " + trial);
        }
    }

    @Test
    void pivotsAroundZeroDiagonals() {
        // the shape of MNA with voltage sources: zero diagonal in the source's row
        double[][] a = {
            {1e-3, 0, 1},
            {0, 2e-3, -1},
            {1, -1, 0},
        };
        double[] b = {0, 0, 5};
        assertArrayEquals(solveDense(a, b), solveSparse(a, b), 1e-9);
    }

    @Test
    void reportsSingular() {
        double[][] a = {{1, 2}, {2, 4}};
        List<Double> vals = new ArrayList<>();
        int[][] s = csc(a, vals);
        SparseLu lu = new SparseLu(2, SparseLu.minimumDegree(2, s[0], s[1]));
        assertFalse(lu.factor(s[0], s[1], vals.stream().mapToDouble(Double::doubleValue).toArray()));
    }

    /** New values in the same places, factored along the old path: as good as from scratch, however often. */
    @Test
    void refactorsLikeAFreshFactorization() {
        Random r = new Random(7);
        int kept = 0;
        for (int trial = 0; trial < 100; trial++) {
            int n = 2 + r.nextInt(60);
            boolean[][] at = new boolean[n][n];
            for (int i = 0; i < n; i++) {
                at[i][i] = true;
                for (int k = 0; k < 3; k++) {
                    at[i][r.nextInt(n)] = true;
                }
            }
            SparseLu lu = null;
            for (int round = 0; round < 6; round++) {
                double[][] a = new double[n][n];
                double[] b = new double[n];
                for (int i = 0; i < n; i++) {
                    b[i] = r.nextGaussian();
                    for (int j = 0; j < n; j++) {
                        // (now and then a diagonal so small that its pivot won't do any more)
                        a[i][j] = !at[i][j] ? 0 : i != j ? r.nextGaussian() : r.nextInt(100) == 0 ? 1e-9 : 3 + r.nextDouble() * 4;
                    }
                }
                List<Double> vals = new ArrayList<>();
                int[][] s = csc(a, vals);
                double[] ax = vals.stream().mapToDouble(Double::doubleValue).toArray();
                if (lu == null) {
                    lu = new SparseLu(n, SparseLu.minimumDegree(n, s[0], s[1]));
                    assertTrue(lu.factor(s[0], s[1], ax));
                } else if (lu.refactor(s[0], s[1], ax)) {
                    kept++;
                } else {
                    assertTrue(lu.factor(s[0], s[1], ax));
                }
                double[] x = b.clone();
                lu.solve(x);
                double[] exact = solveDense(a, b);
                for (int i = 0; i < n; i++) {
                    assertEquals(exact[i], x[i], 1e-7 * (1 + Math.abs(exact[i])), "trial " + trial + " round " + round);
                }
            }
        }
        assertTrue(kept > 400, kept + " of 500 kept their pivots");
    }

    /** What a network looks like between two of its nodes, asked the short way: the same as solving for it, again and again, after new values too. */
    @Test
    void acrossTwoNodesIsWhatASolveSays() {
        Random r = new Random(11);
        for (int trial = 0; trial < 60; trial++) {
            int n = 2 + r.nextInt(200);
            double[][] a = new double[n][n];
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < 2; k++) {
                    int j = r.nextInt(n);
                    if (j != i) {
                        a[i][j] = -0.1;
                        a[j][i] = -0.1; // where a circuit has something, it has it both ways, though not always the same
                    }
                }
            }
            SparseLu lu = null;
            for (int round = 0; round < 3; round++) {
                for (int i = 0; i < n; i++) {
                    a[i][i] = 1 + 20 * r.nextDouble();
                    for (int j = 0; j < n; j++) {
                        a[i][j] = i == j || a[i][j] == 0 ? a[i][j] : -0.01 - 0.1 * r.nextDouble();
                    }
                }
                List<Double> vals = new ArrayList<>();
                int[][] s = csc(a, vals);
                double[] ax = vals.stream().mapToDouble(Double::doubleValue).toArray();
                if (lu == null) {
                    lu = new SparseLu(n, SparseLu.minimumDegree(n, s[0], s[1]));
                }
                assertTrue(round > 0 && lu.refactor(s[0], s[1], ax) || lu.factor(s[0], s[1], ax));
                for (int k = 0; k < 20; k++) {
                    int from = r.nextInt(n), to = r.nextInt(n + 1) - 1;
                    double[] x = new double[n];
                    x[from] += 1;
                    if (to >= 0) {
                        x[to] -= 1;
                    }
                    lu.solve(x);
                    assertEquals(x[from] - (to < 0 ? 0 : x[to]), lu.across(from, to), 1e-12, "trial " + trial + " round " + round);
                }
            }
        }
    }

    /** A random circuit of resistors, capacitors, inductors, diodes and sources. */
    static Circuit randomCircuit(long seed, int threshold) {
        Random r = new Random(seed);
        Circuit c = new Circuit();
        c.setSparseThreshold(threshold);
        int nodes = 5 + r.nextInt(80);
        for (int i = 0; i < nodes; i++) {
            c.addNode();
        }
        // a spanning chain so the circuit is connected
        for (int i = 1; i < nodes; i++) {
            c.add(new Resistor(i, i + 1 > nodes ? 0 : i + 1 == nodes + 1 ? 0 : Math.min(i + 1, nodes), 10 + r.nextDouble() * 1000));
        }
        c.add(new VoltageSource(0, 1, 5 + r.nextDouble() * 10));
        for (int k = 0; k < nodes * 2; k++) {
            int a = r.nextInt(nodes + 1);
            int b = r.nextInt(nodes + 1);
            if (a == b) {
                continue;
            }
            switch (r.nextInt(5)) {
                case 0, 1 -> c.add(new Resistor(a, b, 1 + r.nextDouble() * 10_000));
                case 2 -> c.add(new Capacitor(a, b, 1e-6 + r.nextDouble() * 1e-3));
                case 3 -> c.add(new Inductor(a, b, 1e-3 + r.nextDouble()));
                default -> c.add(Diode.rectifier(a, b));
            }
        }
        return c;
    }

    @Test
    void sparseCircuitsMatchDenseOnes() {
        for (long seed = 0; seed < 40; seed++) {
            Circuit dense = randomCircuit(seed, Integer.MAX_VALUE);
            Circuit sparse = randomCircuit(seed, 0);
            for (int step = 0; step < 20; step++) {
                StepResult rd = dense.step(1e-3);
                StepResult rs = sparse.step(1e-3);
                assertEquals(rd.status(), rs.status(), "seed " + seed + " step " + step);
                for (int i = 0; i < dense.nodeCount(); i++) {
                    double vd = dense.nodeVoltage(i);
                    assertEquals(vd, sparse.nodeVoltage(i), 1e-6 * Math.max(1, Math.abs(vd)),
                        "seed " + seed + " step " + step + " node " + i);
                }
            }
            assertTrue(sparse.isSparse());
            assertFalse(dense.isSparse());
        }
    }
}
