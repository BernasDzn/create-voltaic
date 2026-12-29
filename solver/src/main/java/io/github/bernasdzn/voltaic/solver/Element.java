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

/**
 * A circuit element: the equivalent of CircuitJS1's {@code CircuitElm},
 * without any drawing code.
 *
 * <p>Lifecycle per timestep, as in CircuitJS1's {@code runCircuit()}:
 * <ol>
 *   <li>{@link #stamp} (only when the circuit is (re)built): constant matrix part</li>
 *   <li>{@link #startIteration}: once per timestep, before Newton iteration</li>
 *   <li>{@link #doStep}: every Newton iteration (right-hand side, nonlinear part)</li>
 *   <li>{@link #calculateCurrent}: after every solve</li>
 *   <li>{@link #stepFinished}: once the timestep has converged</li>
 * </ol>
 *
 * <p>Sign convention: {@link #current()} is the conventional current flowing
 * through the element from terminal 0 to terminal 1, so {@link #power()} is
 * the power the element absorbs (negative for a source that delivers power).
 */
public abstract class Element {
    private final int[] terminals;
    /** Terminals followed by internal nodes, as circuit-global node indices. */
    private int[] nodes;
    /** Circuit-global voltage-source numbers. */
    private int[] voltageSources;
    private Circuit circuit;

    protected Element(int... terminals) {
        this.terminals = terminals.clone();
    }

    // ---- structure -------------------------------------------------------

    public final int terminalCount() {
        return terminals.length;
    }

    /** Number of internal nodes this element needs (e.g. between an EMF and its internal resistance). */
    protected int internalNodeCount() {
        return 0;
    }

    /** Number of extra MNA rows (ideal voltage sources) this element needs. */
    protected int voltageSourceCount() {
        return 0;
    }

    /**
     * Whether the matrix part of this element changes during a timestep. Nonlinear
     * circuits are refactored every Newton iteration.
     */
    public boolean isNonLinear() {
        return false;
    }

    /**
     * Whether a nonlinear element's stamps are settled as a step begins, by what the steps before
     * left (a filament's warmth, a rotor's speed), whatever the step itself comes to. A circuit
     * with no nonlinear elements but such is linear within each step.
     */
    protected boolean fixedInStep() {
        return false;
    }

    /**
     * Whether this element stores energy (a capacitor or an inductor). {@link Circuit#advance}
     * sizes its steps by the error at these elements' nodes only: a node with nothing
     * storing energy on it follows the others instantly, so a jump there is no error.
     */
    protected boolean storesEnergy() {
        return false;
    }

    /**
     * Whether the energy this element stores is the current in its own voltage-source
     * rows (an inductive branch solved for its current). {@link Circuit#advance} then
     * sizes steps by the error in those currents rather than at its nodes, whose
     * voltages may jump when something beside it switches.
     */
    protected boolean storesInBranchCurrent() {
        return false;
    }

    final void attach(Circuit circuit, int[] internalNodes, int[] voltageSources) {
        if (this.circuit != null) {
            throw new IllegalStateException("element already belongs to a circuit");
        }
        this.circuit = circuit;
        this.nodes = new int[terminals.length + internalNodes.length];
        System.arraycopy(terminals, 0, nodes, 0, terminals.length);
        System.arraycopy(internalNodes, 0, nodes, terminals.length, internalNodes.length);
        this.voltageSources = voltageSources;
    }

    final int[] terminals() {
        return terminals;
    }

    /**
     * Moves this element's terminals to other nodes of its circuit (a contact sliding on from one
     * wire to the next), with what it holds inside unchanged. Between steps only.
     */
    protected final void rewire(int... to) {
        if (to.length != terminals.length) {
            throw new IllegalArgumentException("need " + terminals.length + " nodes");
        }
        if (circuit != null) {
            circuit.rewiring(to);
            System.arraycopy(to, 0, nodes, 0, to.length);
        }
        System.arraycopy(to, 0, terminals, 0, to.length);
    }

    final int[] voltageSourceNumbers() {
        return voltageSources;
    }

    // ---- simulation hooks ------------------------------------------------

    /** Stamps the constant part of the matrix. Called when the circuit is built. */
    protected void stamp(Stamper s, double dt) {}

    /**
     * Whether {@link #stamp} depends on the step it is for, its length or its method (default true). An
     * element that says no is stamped again only once something {@linkplain #requestRestamp changed}.
     */
    protected boolean stampsStep() {
        return true;
    }

    /** Called once per timestep before Newton iteration starts. */
    protected void startIteration(double dt) {}

    /** Called every Newton iteration. Linear circuits may only stamp the right-hand side here. */
    protected void doStep(Stamper s, Iteration it) {}

    /** Called after each solve, once node voltages are updated. */
    protected void calculateCurrent() {}

    /** Called once per converged timestep: update state such as charge or temperature. */
    protected void stepFinished(double dt) {}

    /**
     * Called when a timestep is abandoned (it failed to converge, or was too long),
     * after node voltages went back to the last finished step: put back any state
     * that {@link #calculateCurrent} changed during it.
     */
    protected void rollback() {}

    /**
     * The first moment after {@code time} where this element changes abruptly (a
     * clock edge, the corner of a ramp), or +&infin; if none. {@link Circuit#advance}
     * ends a sub-step exactly there instead of stepping over it.
     */
    protected double nextBreakpoint(double time) {
        return Double.POSITIVE_INFINITY;
    }

    /**
     * The longest sub-step that still follows this element faithfully (a source sampling
     * its waveform often enough), or +&infin;. {@link Circuit#advance} reads it once at the
     * start of each call and keeps every sub-step at most this long, without the restart
     * a {@linkplain #nextBreakpoint breakpoint} costs.
     */
    protected double maxStep() {
        return Double.POSITIVE_INFINITY;
    }

    /**
     * Until when (circuit time) {@link #maxStep} holds, or +&infin; for the whole advance.
     * {@link Circuit#advance} lands a sub-step there and reads every element's limit
     * again, so an element can ask for short steps for a while (an oscillator starting
     * from noise) without a breakpoint's restart.
     */
    protected double maxStepUntil(double time) {
        return Double.POSITIVE_INFINITY;
    }

    /**
     * Whether {@link #doStep}'s stamps depend only on this element's node voltages (and
     * on state that {@code doStep} itself keeps, such as Newton limiting). Then
     * {@link Circuit#advance} may skip re-evaluating it while none of its nodes has
     * moved, and reuse the stamps it made last time. Only nonlinear elements need it.
     */
    protected boolean bypassable() {
        return false;
    }

    /**
     * For an element that {@linkplain #storesEnergy stores energy}: how much more current than it was
     * solved with it would have carried, from terminal 0 to terminal 1, had the step followed it
     * exactly, with its terminals where they are. A backward-Euler step takes its rate of change at
     * the end of the step for that of the whole of it; {@code part} (the step over it and the one
     * before) of how far that rate moved since the last step is what it missed. NaN if it can't say.
     */
    protected double stepErrorCurrent(double part) {
        return Double.NaN;
    }

    /**
     * For a {@linkplain #bypassable bypassable} element whose nodes have moved: whether the
     * straight lines it stamped at its last evaluation still tell its currents at the voltages
     * now, to well within what Newton iteration is asked for. {@link Circuit#advance} then keeps
     * the stamps rather than evaluate it again (see {@link Circuit#setHoldsLinear}). An element that
     * says so reports its currents along those lines from {@link #calculateCurrent} on.
     */
    protected boolean stillLinear() {
        return false;
    }

    // stamps of the last evaluation, for bypass (see bypassable); owned by Circuit
    int[] bypassSlots = new int[8];
    double[] bypassValues = new double[8];
    int bypassStamps;
    /** If they are all of one {@link Stamper#stampThree}: which of its nine each is (some are at ground, and none). */
    int[] bypassWhich;
    /** And the size of what it stamped, siemens. */
    double bypassSize;
    /** Whether those stamps are in the matrix; if not, they are zeros that tell where they went. */
    boolean held;
    /**
     * Where this element's stamps went in the sparse matrix the last time, in order: those it makes
     * once for a step size, and those of each iteration. It makes them in the same order every time, so
     * each is a good guess at the next (and is checked before use).
     */
    int[] linearSlots = NO_SLOTS;
    int[] stepSlots = NO_SLOTS;
    static final int[] NO_SLOTS = {};

    int[] bypassRows = new int[4];
    double[] bypassRhs = new double[4];
    int bypassRhsCount;

    final int allNodeCount() {
        return nodes.length;
    }

    /** Receives the solved current of one of this element's voltage sources. */
    protected void setVoltageSourceCurrent(int index, double current) {}

    // ---- helpers for subclasses -------------------------------------------

    /** Circuit-global node index of local node {@code i} (terminals first, then internal nodes). */
    protected final int node(int i) {
        return nodes[i];
    }

    /** Circuit-global number of this element's voltage source {@code i}. */
    protected final int vs(int i) {
        return voltageSources[i];
    }

    /**
     * Simulated time at the end of the step being solved, for sources that vary
     * with time. Valid from {@link #startIteration} on.
     */
    protected final double stepTime() {
        return circuit == null ? 0 : circuit.stepEndTime();
    }

    /**
     * Whether the step being solved integrates with the trapezoidal rule rather than
     * backward Euler (see {@link Circuit#setIntegration}). Energy-storing elements
     * that follow the circuit's method read it in {@link #stamp} and {@link #startIteration}.
     */
    protected final boolean trapezoidalStep() {
        return circuit != null && circuit.trapezoidalStep();
    }

    /**
     * The mean over the finished step of something that was {@code before} at its start and
     * is {@code now} at its end, as the circuit integrated it: the trapezoid rule, except on
     * the damped step after a discontinuity, where the value at the start says nothing.
     * Adaptive steps crowd where a wave bends, so one end alone would bias a mean over them.
     */
    protected final double stepMean(double before, double now) {
        return trapezoidalStep() ? 0.5 * (before + now) : now;
    }

    /** Solved voltage at local node {@code i}. */
    protected final double volts(int i) {
        return circuit == null ? 0 : circuit.nodeVoltage(nodes[i]);
    }

    /** Asks the circuit to rebuild its matrix before the next step (e.g. a switch changed). */
    protected final void requestRestamp() {
        if (circuit != null) {
            circuit.markDirty();
        }
    }

    /**
     * Asks for the same because the coefficients of this element's step rule changed, which happens after
     * every change of step size. Nothing in the circuit did: the waveforms run on smoothly, and the next
     * step isn't damped as it is after {@link #requestRestamp}.
     */
    protected final void requestStepRestamp() {
        if (circuit != null) {
            circuit.markCoefficientsChanged();
        }
    }

    // ---- readouts ----------------------------------------------------------

    /** Conventional current through the element from terminal 0 to terminal 1, in amps. */
    public abstract double current();

    /** Voltage of terminal 0 relative to terminal 1, in volts. */
    public double voltageDiff() {
        return volts(0) - volts(1);
    }

    /** Power absorbed by the element, in watts. Negative when the element delivers power. */
    public double power() {
        return voltageDiff() * current();
    }
}
