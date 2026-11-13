/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * One electrical network solved with Modified Nodal Analysis, following the
 * structure of CircuitJS1's {@code CirSim.stampCircuit()} and {@code runCircuit()}.
 *
 * <p>Node 0 is ground. Create nodes with {@link #addNode()}, add elements with
 * {@link #add}, then call {@link #step(double)} once per game tick (or substep).
 *
 * <p>Differences from CircuitJS1:
 * <ul>
 *   <li>Fixed timestep supplied by the caller (no adaptive timestep): failures keep
 *       the last good solution instead of stopping the simulation.</li>
 *   <li>A tiny conductance (GMIN) ties every node to ground, as SPICE does, so
 *       floating parts of a network (common in a Minecraft world) don't make the
 *       matrix singular.</li>
 *   <li>No matrix simplification pass yet.</li>
 *   <li>Matrices larger than {@link #sparseThreshold()} are kept sparse and factored
 *       with {@link SparseLu}, so circuits of hundreds of nodes (logic boards) stay
 *       cheap; small ones use the dense {@link LuDecomposition}, which is faster there.</li>
 * </ul>
 *
 * <p>Not thread-safe: a circuit must be stepped by one thread at a time.
 */
public final class Circuit {
    public static final int GROUND = 0;

    private final List<Element> elements = new ArrayList<>();
    private int nodeCount = 1; // ground
    private int voltageSourceCount;

    /**
     * Matrix size above which a circuit is solved sparse. The system property
     * {@code voltaic.solver.sparseThreshold} overrides it (0 makes every circuit sparse,
     * which the test suite uses to check both paths).
     */
    public static final int DEFAULT_SPARSE_THRESHOLD = Integer.getInteger("voltaic.solver.sparseThreshold", 40);

    private double gmin = 1e-12;
    private int maxIterations = 200;
    private int sparseThreshold = DEFAULT_SPARSE_THRESHOLD;
    private boolean sparse;
    private final SparseSystem sparseSystem = new SparseSystem();

    // matrix state
    private boolean dirty = true;
    private double stampedDt = Double.NaN;
    private boolean nonLinear;
    private boolean singular;
    private int matrixSize;
    private double[][] matrix;
    private double[][] origMatrix;
    private double[] rightSide;
    private double[] origRightSide;
    private int[] permute;

    // solution state
    private double[] nodeVoltages = new double[1];
    private double[] lastGoodNodeVoltages = new double[1];
    private double time;

    private final Iteration iteration = new Iteration();
    private final StamperImpl stamper = new StamperImpl();

    // ---- building -----------------------------------------------------------

    /** Creates a new node and returns its index. */
    public int addNode() {
        dirty = true;
        return nodeCount++;
    }

    /** Adds an element whose terminals are existing node indices. Returns the element. */
    public <T extends Element> T add(T element) {
        for (int t : element.terminals()) {
            if (t < 0 || t >= nodeCount) {
                throw new IllegalArgumentException("terminal node " + t + " does not exist");
            }
        }
        int[] internal = new int[element.internalNodeCount()];
        for (int i = 0; i < internal.length; i++) {
            internal[i] = addNode();
        }
        int[] vs = new int[element.voltageSourceCount()];
        for (int i = 0; i < vs.length; i++) {
            vs[i] = voltageSourceCount++;
        }
        element.attach(this, internal, vs);
        elements.add(element);
        dirty = true;
        return element;
    }

    public List<Element> elements() {
        return Collections.unmodifiableList(elements);
    }

    public int nodeCount() {
        return nodeCount;
    }

    /** Conductance from every node to ground that keeps floating nodes solvable. Default 1e-12 S. */
    public void setGmin(double gmin) {
        this.gmin = gmin;
        dirty = true;
    }

    public void setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
    }

    public int sparseThreshold() {
        return sparseThreshold;
    }

    /** Solve sparse when the matrix is larger than this; see {@link #DEFAULT_SPARSE_THRESHOLD}. */
    public void setSparseThreshold(int sparseThreshold) {
        this.sparseThreshold = sparseThreshold;
        dirty = true;
    }

    /** Whether the last build chose the sparse solver. */
    public boolean isSparse() {
        return sparse;
    }

    void markDirty() {
        dirty = true;
    }

    // ---- solving -------------------------------------------------------------

    /** Simulated time in seconds. */
    public double time() {
        return time;
    }

    /** Solved voltage of {@code node} relative to ground. */
    public double nodeVoltage(int node) {
        return node < nodeVoltages.length ? nodeVoltages[node] : 0;
    }

    /** Advances the circuit by {@code dt} seconds. */
    public StepResult step(double dt) {
        if (!(dt > 0)) {
            throw new IllegalArgumentException("dt must be positive: " + dt);
        }
        if (dirty || dt != stampedDt) {
            build(dt);
        }
        if (singular) {
            return new StepResult(StepResult.Status.SINGULAR, 0);
        }

        System.arraycopy(nodeVoltages, 0, lastGoodNodeVoltages, 0, nodeCount);
        for (Element e : elements) {
            e.startIteration(dt);
        }

        boolean converged = false;
        int iter;
        for (iter = 0; iter < maxIterations; iter++) {
            iteration.index = iter;
            iteration.converged = true;
            System.arraycopy(origRightSide, 0, rightSide, 0, matrixSize);
            if (nonLinear) {
                if (sparse) {
                    sparseSystem.restoreBase();
                } else {
                    for (int i = 0; i < matrixSize; i++) {
                        System.arraycopy(origMatrix[i], 0, matrix[i], 0, matrixSize);
                    }
                }
            }

            stamper.matrixLocked = !nonLinear;
            for (Element e : elements) {
                e.doStep(stamper, iteration);
            }
            stamper.matrixLocked = false;

            if (nonLinear) {
                // elements check for convergence in doStep(), against the previous solution
                if (iteration.converged && iter > 0) {
                    converged = true;
                    break;
                }
                if (!factor()) {
                    restoreLastGood();
                    return new StepResult(StepResult.Status.SINGULAR, iter + 1);
                }
            }
            if (sparse) {
                sparseSystem.solve(rightSide);
            } else {
                LuDecomposition.solve(matrix, matrixSize, permute, rightSide);
            }
            boolean finite = applySolution(rightSide);
            if (!finite) {
                break;
            }
            if (!nonLinear) {
                converged = true;
                break;
            }
        }

        if (!converged) {
            restoreLastGood();
            return new StepResult(StepResult.Status.NOT_CONVERGED, iter);
        }
        for (Element e : elements) {
            e.stepFinished(dt);
        }
        time += dt;
        return new StepResult(StepResult.Status.OK, iter + 1);
    }

    private boolean factor() {
        return sparse ? sparseSystem.factor() : LuDecomposition.factor(matrix, matrixSize, permute);
    }

    private void build(double dt) {
        matrixSize = nodeCount - 1 + voltageSourceCount;
        sparse = matrixSize > sparseThreshold;
        if (sparse) {
            sparseSystem.reset(matrixSize);
            matrix = null;
            origMatrix = null;
        } else {
            matrix = new double[matrixSize][matrixSize];
            origMatrix = new double[matrixSize][matrixSize];
        }
        rightSide = new double[matrixSize];
        origRightSide = new double[matrixSize];
        permute = new int[matrixSize];
        if (nodeVoltages.length != nodeCount) {
            nodeVoltages = Arrays.copyOf(nodeVoltages, nodeCount);
            lastGoodNodeVoltages = new double[nodeCount];
        }

        nonLinear = false;
        for (Element e : elements) {
            nonLinear |= e.isNonLinear();
        }

        for (int n = 1; n < nodeCount; n++) {
            stamper.stampMatrix(n, n, gmin);
        }
        for (Element e : elements) {
            e.stamp(stamper, dt);
        }
        if (sparse) {
            sparseSystem.saveBase();
        } else {
            for (int i = 0; i < matrixSize; i++) {
                System.arraycopy(matrix[i], 0, origMatrix[i], 0, matrixSize);
            }
        }
        System.arraycopy(rightSide, 0, origRightSide, 0, matrixSize);

        singular = false;
        if (!nonLinear && matrixSize > 0) {
            // linear circuit: factor once, then each step is just a back-substitution
            singular = !factor();
        }
        stampedDt = dt;
        dirty = false;
    }

    /** Copies the solved vector into node voltages and element currents. Returns false on NaN. */
    private boolean applySolution(double[] x) {
        for (int i = 0; i < matrixSize; i++) {
            if (!Double.isFinite(x[i])) {
                return false;
            }
        }
        nodeVoltages[0] = 0;
        System.arraycopy(x, 0, nodeVoltages, 1, nodeCount - 1);
        int vsBase = nodeCount - 1;
        for (Element e : elements) {
            int[] vs = e.voltageSourceNumbers();
            for (int k = 0; k < vs.length; k++) {
                e.setVoltageSourceCurrent(k, x[vsBase + vs[k]]);
            }
        }
        for (Element e : elements) {
            e.calculateCurrent();
        }
        return true;
    }

    private void restoreLastGood() {
        System.arraycopy(lastGoodNodeVoltages, 0, nodeVoltages, 0, nodeCount);
        for (Element e : elements) {
            e.calculateCurrent();
        }
    }

    private final class StamperImpl implements Stamper {
        boolean matrixLocked;

        @Override
        public void stampMatrix(int row, int col, double x) {
            if (row > 0 && col > 0) {
                if (matrixLocked) {
                    throw new IllegalStateException(
                        "linear element stamped the matrix in doStep(); override isNonLinear()");
                }
                if (!Double.isFinite(x)) {
                    throw new IllegalArgumentException("non-finite matrix stamp " + x);
                }
                if (sparse) {
                    sparseSystem.add(row - 1, col - 1, x);
                } else {
                    matrix[row - 1][col - 1] += x;
                }
            }
        }

        @Override
        public void stampRightSide(int row, double x) {
            if (row > 0) {
                rightSide[row - 1] += x;
            }
        }

        @Override
        public int voltageSourceIndex(int vs) {
            return nodeCount + vs;
        }
    }
}
