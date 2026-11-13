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
 *   <li>{@link #step} takes a fixed timestep supplied by the caller: failures keep
 *       the last good solution instead of stopping the simulation. {@link #advance}
 *       covers a span of time in adaptive sub-steps instead: small while voltages
 *       move, large while they rest, landing exactly on every source's
 *       {@linkplain Element#nextBreakpoint breakpoint}.</li>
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
    public static final int DEFAULT_SPARSE_THRESHOLD = Integer.getInteger("voltaic.solver.sparseThreshold", 24);

    private double gmin = 1e-12;
    private int maxIterations = 200;
    private int sparseThreshold = DEFAULT_SPARSE_THRESHOLD;
    private boolean sparse;
    private final SparseSystem sparseSystem = new SparseSystem();

    // adaptive stepping (see advance)
    private double minStep = 1e-9;
    private double maxStep = Double.POSITIVE_INFINITY;
    private double restartStep = 1e-6;
    private double absTolerance = 0.05;
    private double relTolerance = 0.01;
    private int advanceIterations = 30;
    private double nextStep = Double.NaN;
    private double stepEndTime;

    // matrix state
    private boolean dirty = true;
    /** Nodes or elements were added since the last build, so the sparsity pattern may differ. */
    private boolean structureDirty = true;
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
        structureDirty = true;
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
        structureDirty = true;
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
        structureDirty = true;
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
        return step(dt, null);
    }

    /** Decides, once a step has converged, whether to keep it. */
    private interface Acceptor {
        /** Sets the starting guess for Newton iteration (default: the last solution). */
        default void predict(double[] nodeVoltages) {}

        boolean accept(double[] nodeVoltages);
    }

    private StepResult step(double dt, Acceptor acceptor) {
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
        if (acceptor != null && nonLinear) {
            acceptor.predict(nodeVoltages);
        }
        stepEndTime = time + dt;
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
        if (acceptor != null && !acceptor.accept(nodeVoltages)) {
            restoreLastGood();
            return new StepResult(StepResult.Status.REJECTED, iter + 1);
        }
        for (Element e : elements) {
            e.stepFinished(dt);
        }
        time += dt;
        return new StepResult(StepResult.Status.OK, iter + 1);
    }

    /** Simulated time at the end of the step being solved (see {@link Element#stepTime}). */
    double stepEndTime() {
        return stepEndTime;
    }

    // ---- adaptive stepping ---------------------------------------------------

    /**
     * Sets the bounds of {@link #advance}'s sub-steps: never shorter than {@code min},
     * never longer than {@code max}, and {@code restart} right after a breakpoint.
     */
    public void setStepBounds(double min, double max, double restart) {
        if (!(min > 0) || !(max >= min) || !(restart >= min)) {
            throw new IllegalArgumentException("bad step bounds");
        }
        this.minStep = min;
        this.maxStep = max;
        this.restartStep = restart;
    }

    /**
     * How much error one sub-step may make at a node: {@code abs} volts plus {@code rel}
     * of the node's voltage. Defaults: 0.05&nbsp;V + 1&nbsp;%.
     */
    public void setStepTolerance(double abs, double rel) {
        this.absTolerance = abs;
        this.relTolerance = rel;
    }

    /** The sub-step {@link #advance} will try next, or NaN before the first. */
    public double nextStep() {
        return nextStep;
    }

    /**
     * Advances the circuit by exactly {@code duration} seconds in as many sub-steps as
     * it needs. Each step's local error is estimated from how far the new solution
     * strays from a straight line through the last two (backward Euler's error grows
     * with the curvature): a step whose error is well over the
     * {@linkplain #setStepTolerance tolerance} is redone shorter, and the next step is
     * sized so its error lands just under it. So steps stay short while nodes swing and
     * grow (up to fourfold a step) while the circuit is quiet. Steps that fail to converge are
     * redone shorter too. Steps end exactly on every element's
     * {@linkplain Element#nextBreakpoint breakpoint} and restart short after it.
     *
     * <p>If {@code deadlineNanos} (a {@link System#nanoTime} value) passes first, it
     * stops early; the result says how much time was actually covered.
     */
    public AdvanceResult advance(double duration, long deadlineNanos) {
        if (!(duration >= 0)) {
            throw new IllegalArgumentException("duration must not be negative: " + duration);
        }
        double start = time;
        double end = time + duration;
        double h = Double.isNaN(nextStep) ? restartStep : nextStep;
        int steps = 0;
        int iterations = 0;
        int failures = 0;
        boolean ok = true;
        ErrorControl control = errorControl;
        control.resize(nodeCount);
        while (end - time > minStep * 1e-3) {
            if (steps > 0 && System.nanoTime() - deadlineNanos > 0) {
                break;
            }
            h = Math.max(minStep, Math.min(h, maxStep));
            double breakpoint = nextBreakpoint(time);
            double target = Math.min(end, breakpoint);
            double dt = h;
            boolean landing = false;
            if (time + dt >= target - minStep * 1e-3 || target - (time + dt) < minStep) {
                // reach the target exactly rather than leave a sliver behind it
                dt = target - time;
                landing = true;
            } else if (target - (time + dt) < 0.5 * dt) {
                dt = 0.5 * (target - time);
            }
            if (nodeVoltages.length != nodeCount) {
                nodeVoltages = Arrays.copyOf(nodeVoltages, nodeCount);
                lastGoodNodeVoltages = new double[nodeCount];
                control.resize(nodeCount);
            }
            boolean shortest = dt <= minStep * 1.0001;
            control.begin(nodeVoltages, dt, shortest);
            int saved = maxIterations;
            if (!shortest) {
                maxIterations = Math.min(maxIterations, advanceIterations);
            }
            StepResult r;
            try {
                r = step(dt, control);
            } finally {
                maxIterations = saved;
            }
            iterations += r.iterations();
            if (r.status() == StepResult.Status.REJECTED) {
                failures++;
                h = dt * control.factor();
                continue;
            }
            if (!r.ok()) {
                failures++;
                if (shortest) {
                    // even the shortest step fails: give up on this span, keep the last good state
                    ok = false;
                    control.forget();
                    h = restartStep;
                    break;
                }
                h = dt / 8;
                continue;
            }
            steps++;
            if (landing) {
                time = target; // no drift from summing sub-steps
            }
            double next = dt * control.factor();
            if (r.iterations() > advanceIterations / 2) {
                next = Math.min(next, dt / 2);
            }
            if (landing && dt < h) {
                // a step cut short to land on a target says nothing about the step size
                next = Math.max(next, h);
            }
            control.accept(dt);
            if (landing && target == breakpoint && breakpoint < end + minStep) {
                // the waveform kinks here: history is no guide to what comes next
                next = Math.min(next, restartStep);
                control.forget();
            }
            h = next;
        }
        nextStep = Math.max(minStep, Math.min(h, maxStep));
        return new AdvanceResult(time - start, steps, iterations, failures, ok);
    }

    private final ErrorControl errorControl = new ErrorControl();

    /**
     * Local error estimate for {@link #advance}. With the last two solutions known, the
     * error of a backward-Euler step is about dt/(dt + dtPrev) times the distance between
     * the new solution and the straight line through the last two. Without that history
     * (at the start, or after a breakpoint) the step is judged by how far nodes moved,
     * which is cruder but never rejects.
     */
    private final class ErrorControl implements Acceptor {
        private static final double MAX_GROWTH = 4;
        private double[] before = new double[0];  // solution at the start of the step
        private double[] earlier = new double[0]; // solution one step before that
        private double prevDt;
        private boolean history;
        private double dt;
        private boolean mustAccept;
        private double ratio;

        private int[] watched = new int[0];
        private int watchedFor = -1;

        void resize(int n) {
            if (before.length != n) {
                before = new double[n];
                earlier = new double[n];
                history = false;
            }
            if (watchedFor != elements.size()) {
                // the nodes of energy-storing elements
                boolean[] mark = new boolean[n];
                int count = 0;
                for (Element e : elements) {
                    if (e.storesEnergy()) {
                        for (int t = 0; t < e.terminalCount(); t++) {
                            int node = e.node(t);
                            if (node > 0 && node < n && !mark[node]) {
                                mark[node] = true;
                                count++;
                            }
                        }
                    }
                }
                watched = new int[count];
                int k = 0;
                for (int i = 1; i < n; i++) {
                    if (mark[i]) {
                        watched[k++] = i;
                    }
                }
                watchedFor = elements.size();
            }
        }

        void begin(double[] v, double dt, boolean mustAccept) {
            System.arraycopy(v, 0, before, 0, before.length);
            this.dt = dt;
            this.mustAccept = mustAccept;
        }

        @Override
        public void predict(double[] v) {
            if (history) {
                // start Newton from the straight line through the last two solutions
                double k = dt / prevDt;
                for (int i = 1; i < before.length; i++) {
                    v[i] = before[i] + (before[i] - earlier[i]) * k;
                }
            }
        }

        @Override
        public boolean accept(double[] v) {
            double worst = 0;
            if (history) {
                double k = dt / prevDt;
                double w = dt / (dt + prevDt);
                for (int i : watched) {
                    double predicted = before[i] + (before[i] - earlier[i]) * k;
                    double err = w * Math.abs(v[i] - predicted);
                    double tol = absTolerance + relTolerance * Math.max(Math.abs(v[i]), Math.abs(before[i]));
                    worst = Math.max(worst, err / tol);
                }
                ratio = worst;
                return worst <= 4 || mustAccept;
            }
            // no history: allow ten tolerances of movement per step
            for (int i : watched) {
                double tol = 10 * (absTolerance + relTolerance * Math.max(Math.abs(v[i]), Math.abs(before[i])));
                worst = Math.max(worst, Math.abs(v[i] - before[i]) / tol);
            }
            ratio = worst * worst; // the same footing as an error, which grows with dt squared
            return true;
        }

        /** How much to scale the step just tried for the next one. */
        double factor() {
            if (ratio <= 0) {
                return MAX_GROWTH;
            }
            return Math.min(MAX_GROWTH, Math.max(0.25, 0.9 / Math.sqrt(ratio)));
        }

        void accept(double dt) {
            double[] t = earlier;
            earlier = before;
            before = t;
            prevDt = dt;
            history = true;
        }

        void forget() {
            history = false;
        }
    }

    private double nextBreakpoint(double t) {
        double after = t + minStep * 1e-3;
        double next = Double.POSITIVE_INFINITY;
        for (Element e : elements) {
            next = Math.min(next, e.nextBreakpoint(after));
        }
        return next;
    }

    private boolean factor() {
        return sparse ? sparseSystem.factor() : LuDecomposition.factor(matrix, matrixSize, permute);
    }

    private void build(double dt) {
        matrixSize = nodeCount - 1 + voltageSourceCount;
        sparse = matrixSize > sparseThreshold;
        if (sparse && !structureDirty && sparseSystem.size() == matrixSize) {
            // same elements, new values (a switch flipped, or a new dt): keep the
            // sparsity pattern and its fill-reducing order
            sparseSystem.clearValues();
            matrix = null;
            origMatrix = null;
        } else if (sparse) {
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
        structureDirty = false;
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
        for (Element e : elements) {
            e.rollback();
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
