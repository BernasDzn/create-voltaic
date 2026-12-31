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

import io.github.bernasdzn.voltaic.solver.element.Bjt;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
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
    /** Those of them that the circuit's own matrix solves: all but what {@link #gates} has. */
    private List<Element> solvedHere = elements;
    private int nodeCount = 1; // ground
    private int voltageSourceCount;

    /**
     * Matrix size above which a circuit is solved sparse. The system property
     * {@code voltaic.solver.sparseThreshold} overrides it (0 makes every circuit sparse,
     * which the test suite uses to check both paths).
     */
    public static final int DEFAULT_SPARSE_THRESHOLD = Integer.getInteger("voltaic.solver.sparseThreshold", 24);

    private double gmin = 1e-12;
    /**
     * The capacitance to its surroundings that any real node has, even inside a chip, farads. It is
     * far too little to matter, so it is left out until even the shortest step fails: then the next
     * {@link #STRAY_STEPS} have it. Some circuits snap from one state into another (an amplifier whose
     * output a speaker's coil pushes past its supply), and at that moment their equations may have no
     * solution near the state they are in, however short the step. What takes a real one across is that
     * its nodes can't jump, and this is all that holds them. A circuit that needed it once gets it
     * again as soon as a step below {@link #STRAY_BELOW} fails. (No other does: it is enough to
     * tip a latch the other way as it is switched on, or to set a regulator singing.)
     */
    private static final double STRAY_FARADS = 1e-12;
    private static final double STRAY_BELOW = 1e-7;
    private static final int STRAY_STEPS = 20;
    /** Whether it ever took {@link #STRAY_FARADS} to find a way on. */
    private boolean snaps;
    /** How many more steps have {@link #STRAY_FARADS}; and what the matrix has of it, siemens. */
    private int strayFor;
    private double strayStamped;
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
    /** Amps, or 0 to judge a coil by the voltages at its ends. */
    private double coilTolerance;
    private int advanceIterations = 30;
    private double nextStep = Double.NaN;
    private double stepEndTime;
    /** When the advance under way began. */
    private double advanceStart;

    // latency (see advance): a node is frozen after QUIET_STEPS steps moving less than
    // STILL tolerances, and wakes when holding it would be off by more than WAKE
    private static final int QUIET_STEPS = 3;
    private static final double STILL = 0.05;
    private static final double WAKE = 0.2;
    private boolean latencyEnabled = true;
    private static final double BYPASS_VOLTS = 1e-6;
    /** A stamp, siemens, that can't be taken back out of a sum without trace. */
    private static final double LOUD = 1e4;
    private boolean bypass;
    private long bypassed;
    private Element[] elementArray = new Element[0];
    private Element[] sourceElements = new Element[0];
    private boolean[] bypassFlags = new boolean[0];
    /** The elements that can't be bypassed, in order. */
    private int[] fixedElements = new int[0];
    /** Those of them that are nonlinear, and so are evaluated at every iteration. */
    private int[] bentElements = new int[0];
    /** The bypassable elements to evaluate again, a bit for each element; and all the bypassable ones. */
    private long[] stale = new long[0];
    private long[] bypassables = new long[0];
    private double[] markedVolts = new double[0];
    private double[] heldRhs = new double[0];
    private int[] nodeElementStart = new int[1];
    /** The nodes that have any. */
    private int[] seenNodes = {};
    private int[] nodeElements = new int[0];
    private int heldGeneration = -1;
    /** A plain step ran since the held stamps were made, so they no longer describe the elements. */
    private boolean heldStale = true;
    private double[] held = new double[0];
    private double[] rhsCopy = new double[0];
    private int[] quiet = new int[0];
    private final java.util.BitSet keptAwake = new java.util.BitSet();
    // what each frozen node's equation asked it to move by in the last solve, and the sum of
    // that over the steps it has been held: a node on a capacitor drifting slowly moves a
    // little each step, and holding it must not lose the sum
    private double[] latentAsk = new double[0];
    private double[] latentOwed = new double[0];
    private boolean[] sourceRows = new boolean[0];
    private int sourceRowsFor = -1;

    // matrix state
    private boolean dirty = true;
    /** An element's step coefficients changed, and nothing else (see {@link Element#requestStepRestamp}). */
    private boolean coefficientsChanged;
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

    // integration method (see setIntegration)
    private Integration integration = Integration.BACKWARD_EULER;
    /** The next step integrates with backward Euler whatever the method: something just jumped. */
    private boolean dampNext = true;
    private boolean stepTrap;
    private boolean stampedTrap;

    // step-size ladder (see setStepLadder)
    private double ladder;

    // Jacobian reuse (see setJacobianReuse)
    private boolean reuseJacobian;
    /** A factorization exists that may still serve as the chord iteration's matrix. */
    private boolean factorValid;
    private boolean restamped;
    private long builds;
    private double[][] luMatrix;
    private int[] luPermute;
    private double[] residual = new double[0];
    private double[] previousSolution = new double[0];
    /** The whole solution vector of the last solve (node voltages, then source currents). */
    private double[] solved = new double[0];
    private double[] lastGoodSolved = new double[0];
    private long factorizations;

    private StepListener[] listeners = new StepListener[0];

    // ---- building -----------------------------------------------------------

    /** Creates a new node and returns its index. */
    public int addNode() {
        dirty = true;
        structureDirty = true;
        layout++;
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
        takeBackGates(); // it may sit on their nodes
        elements.add(element);
        dirty = true;
        structureDirty = true;
        layout++;
        return element;
    }

    /** An element is about to move to these nodes (see {@link Element#rewire}). */
    void rewiring(int[] nodes) {
        for (int t : nodes) {
            if (t < 0 || t >= nodeCount) {
                throw new IllegalArgumentException("terminal node " + t + " does not exist");
            }
        }
        takeBackGates(); // it may come to sit on their nodes
        dirty = true;
        structureDirty = true;
        layout++;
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

    /** The conductance from every node to ground, siemens. */
    double gmin() {
        return gmin;
    }

    public void setMaxIterations(int maxIterations) {
        this.maxIterations = maxIterations;
    }

    /**
     * Newton iterations {@link #advance} lets a sub-step take before it gives up and redoes
     * the step an eighth as long (default 30; the shortest step always gets the full
     * {@link #setMaxIterations maximum}). A step that converges does so in a handful; one
     * that hasn't after ten rarely does, so a circuit that often outruns its steps (a latch
     * or a Schmitt trigger about to flip, which no step longer than its flip can cross)
     * wastes less on each failed try with a lower limit, as SPICE's transient limit of 10.
     */
    public void setAdvanceIterations(int iterations) {
        this.advanceIterations = Math.max(2, iterations);
    }

    public int sparseThreshold() {
        return sparseThreshold;
    }

    /** Solve sparse when the matrix is larger than this; see {@link #DEFAULT_SPARSE_THRESHOLD}. */
    public void setSparseThreshold(int sparseThreshold) {
        this.sparseThreshold = sparseThreshold;
        dirty = true;
        structureDirty = true;
        layout++;
    }

    /** Whether the last build chose the sparse solver. */
    public boolean isSparse() {
        return sparse;
    }

    void markDirty() {
        dirty = true;
    }

    void markCoefficientsChanged() {
        coefficientsChanged = true;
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

    /** The same from inside an advance ({@link Element#stepFinished}), where the nodes of chips that are solved apart run ahead. */
    public double voltageNow(int node) {
        return gates != null && gates.has(node) ? gates.volts(node) : nodeVoltage(node);
    }

    /** Copies the solved voltage of every node into {@code into}, by node index. */
    public void copyVoltages(double[] into) {
        System.arraycopy(nodeVoltages, 0, into, 0, Math.min(into.length, nodeVoltages.length));
    }

    // ---- gates on their own clocks (see GateGroups) ----------------------------

    /** A logic transistor of a chip, and the nodes that supply it. */
    private record ChipGate(Mosfet transistor, Object chip, int vcc, int gnd) {}

    private final List<ChipGate> chipGates = new ArrayList<>();
    /** The nodes that supply their chips. */
    private final java.util.BitSet chipRails = new java.util.BitSet();
    /** The supply nodes whose chips are to be solved apart, and the volts each is held at. */
    private java.util.Map<Integer, Double> railsApart = java.util.Map.of();
    /** How near a rail has to be to its supply's volts for its chips' gates to be taken out of the matrix, and to stay out. */
    private static final double RAIL_THERE = 0.25;
    private static final double RAIL_OFF = 0.5;
    /** What of them is solved apart now, or null. */
    private GateGroups gates;

    /**
     * Says that {@code transistor}, already in the circuit, is a logic transistor of {@code chip}, whose
     * supply is between the nodes {@code vcc} and {@code gnd}: one that {@link #setGatesApart} may solve by itself.
     */
    public void chipGate(Mosfet transistor, Object chip, int vcc, int gnd) {
        takeBackGates();
        chipGates.add(new ChipGate(transistor, chip, vcc, gnd));
        chipRails.set(vcc);
        chipRails.set(gnd);
    }

    /**
     * Has {@link #advance} solve the insides of the chips supplied from {@code rails} (nodes, each with the
     * volts its supply has) gate by gate, each on its own clock, rather than in one matrix with everything
     * else (see {@link GateGroups}). Default none. Only for rails that something stiff holds, with ground
     * among them: the current of all of a chip's gates moves a weak one within the nanoseconds they switch
     * in, and those are to be solved with it. So are all of them while a rail is on its way up or down.
     */
    public void setGatesApart(java.util.Map<Integer, Double> rails) {
        if (!rails.keySet().equals(railsApart.keySet())) {
            takeBackGates();
        }
        railsApart = java.util.Map.copyOf(rails);
    }

    // ---- big chips (see Die, SwitchedGates) --------------------------------------

    /** A big chip's inside in this circuit. */
    public final class PlacedDie {
        private final Die die;
        private final Object chip;
        /** The circuit's nodes its ports are on. */
        private final int[] ports;
        private final DieLead[] leads;
        /** Where its nodes start in {@link #switched}, and its first memory there. */
        private int base, firstMemory;
        /** Which node here or in {@link #switched} each of its nodes is, once there is one. */
        private int[] at;
        /** What its memories hold: what {@link #switched} reads and writes, once there is one. */
        private final byte[][] memories;
        /** Which of its nodes are high as it starts, for one that goes on from where another stood; else null. */
        private java.util.BitSet stood;

        private PlacedDie(Die die, Object chip, int[] ports, DieLead[] leads) {
            this.die = die;
            this.chip = chip;
            this.ports = ports;
            this.leads = leads;
            memories = new byte[die.net.stores.size()][];
            for (int k = 0; k < memories.length; k++) {
                memories[k] = new byte[die.memoryBytes(k)];
                if (die.net.stores.get(k).mirror != null) {
                    new java.util.Random(k).nextBytes(memories[k]); // as its cells happen to fall when it is first switched on
                }
            }
        }

        /** What memory {@code k} holds: the array itself, to be read and changed between advances. */
        public byte[] memory(int k) {
            return memories[k];
        }

        /**
         * Whether word {@code w} of memory {@code k} is being read or written just now, so that its cells have it and not
         * the array: what is put into that would be lost.
         */
        public boolean open(int k, int w) {
            return switched != null && at != null && switched.open(firstMemory + k, w);
        }

        /** Whether it has power now, between advances. */
        public boolean runs() {
            return switched != null && at != null && gates != null;
        }

        /** Whether node {@code n} of the die is high now, between advances; false while it has no power. */
        public boolean high(int n) {
            return switched != null && at != null && gates != null && switched.high(at[n]);
        }

        /**
         * Has {@code told} hear of every word of memory {@code k} that is written, as it is written, of -1 when all of them may
         * have changed, and of -2 when the power came back and all of them hold whatever they fell to.
         */
        public void whenWritten(int k, java.util.function.IntConsumer told) {
            listeners[k] = told;
            if (switched != null) {
                switched.whenWritten(firstMemory + k, told);
            }
        }

        private final java.util.function.IntConsumer[] listeners = new java.util.function.IntConsumer[8];
    }

    private final List<PlacedDie> dies = new ArrayList<>();
    /** The rail the dies are on, or 0 for none. */
    private int dieRail;
    /** Everything solved from edge to edge; kept while the gates are taken back, for what its latches and memories hold. */
    private SwitchedGates switched;
    private int switchedFor = -1;
    /** Counts the times nodes or elements came or went. */
    private int layout;
    /** What the dies draw, as a resistor: its value follows what they drew lately. */
    private Resistor dieLoad;
    /** Below this nothing on a die conducts, volts, and what stands in it is lost. */
    private static final double DIE_DEAD = 1;
    /** How far the dies' rail may be from its supply's volts, as a part of them, for them to run, and to go on. */
    private static final double DIES_THERE = 0.25, DIES_OFF = 0.4;

    /**
     * Adds the inside of a big chip, supplied from {@code vcc} against ground, with its ports on the nodes {@code ports}.
     * It runs while {@link #setGatesApart} has {@code vcc} among its rails; all dies of a circuit are on one.
     */
    public PlacedDie addDie(Die die, Object chip, int vcc, int[] ports) {
        if (dieRail != 0 && dieRail != vcc) {
            throw new IllegalArgumentException("big chips on two supplies");
        }
        if (ports.length != die.ports()) {
            throw new IllegalArgumentException(ports.length + " nodes for " + die.ports() + " ports");
        }
        takeBackGates();
        if (dieRail == 0) {
            dieRail = vcc;
            dieLoad = add(new Resistor(vcc, GROUND, 1e9));
        }
        double farads = 0;
        for (double c : die.net.farads) {
            farads += c / 2;
        }
        add(new Capacitor(vcc, GROUND, farads, 0));
        DieLead[] leads = new DieLead[ports.length];
        for (int k = 0; k < ports.length; k++) {
            if (die.isDriven(k)) {
                leads[k] = add(new DieLead(ports[k], vcc));
            }
        }
        PlacedDie d = new PlacedDie(die, chip, ports.clone(), leads);
        dies.add(d);
        return d;
    }

    /** Whether {@link #addDie} takes a die that is supplied from {@code vcc}. */
    public boolean takesDies(int vcc) {
        return dieRail == 0 || dieRail == vcc;
    }

    /** See {@link #standsBetween}. */
    private final java.util.BitSet between = new java.util.BitSet();

    /**
     * Says of a node inside a chip that it stands somewhere between the rails (a comparator's), where the gates about it would
     * otherwise be taken for ones that are at one rail or the other whenever nothing moves.
     */
    public void standsBetween(int node) {
        between.set(node);
    }

    boolean isBetween(int node) {
        return between.get(node);
    }

    /** The nodes that dies set. */
    java.util.BitSet dieNodes() {
        java.util.BitSet b = new java.util.BitSet();
        for (PlacedDie d : dies) {
            for (int k = 0; k < d.ports.length; k++) {
                if (d.leads[k] != null) {
                    b.set(d.ports[k]);
                }
            }
        }
        return b;
    }

    int dieRail() {
        return dieRail;
    }

    /** The nodes at dies' ports that stand somewhere in between and hardly move. */
    int[] heldByDies() {
        return dies.stream().flatMapToInt(d -> java.util.stream.IntStream.range(0, d.ports.length)
            .filter(k -> d.die.net.held.get(d.die.ports[k])).map(k -> d.ports[k])).distinct().toArray();
    }

    /** The nodes that dies and the given transistors see. */
    java.util.BitSet seenBySwitched(boolean[] edged, List<Mosfet> transistors) {
        java.util.BitSet b = new java.util.BitSet();
        for (Mosfet m : transistors) {
            Element e = m;
            b.set(e.node(0));
        }
        for (PlacedDie d : dies) {
            for (int k = 0; k < d.ports.length; k++) {
                if (d.leads[k] == null && !d.die.net.held.get(d.die.ports[k])) {
                    b.set(d.ports[k]);
                }
            }
        }
        return b;
    }

    /**
     * What solves the dies and the transistors {@code of} (on the nodes {@code edged}) from edge to edge, set going from
     * {@code volts}; {@code seen}: the nodes of theirs that something else follows.
     */
    SwitchedGates switched(double[] volts, boolean[] edged, double[] farads, List<Mosfet> of, java.util.Map<Mosfet, Object> chips,
        java.util.BitSet seen) {
        int n = nodeCount;
        double rail = volts[dieRail];
        if (switched == null || switchedFor != layout) {
            SwitchedGates.Net net = new SwitchedGates.Net();
            net.vcc = dieRail;
            for (int i = 1; i < n; i++) {
                net.node(edged[i] ? farads[i] : 0, volts[i] > rail / 2);
            }
            chipNumber.clear();
            for (PlacedDie d : dies) {
                chipNumber.computeIfAbsent(d.chip, c -> chipNumber.size());
                d.base = net.nodes;
                SwitchedGates.Net on = d.die.net;
                int[] to = new int[on.nodes];
                Arrays.fill(to, -1);
                to[Die.GROUND] = GROUND;
                to[Die.SUPPLY] = dieRail;
                for (int k = 0; k < d.ports.length; k++) {
                    to[d.die.ports[k]] = d.ports[k];
                }
                for (int i = 2; i < on.nodes; i++) {
                    if (to[i] < 0) {
                        to[i] = net.node(on.farads[i], (d.stood == null ? on.high : d.stood).get(i));
                    }
                    if (on.apart.get(i)) {
                        net.apart.set(to[i]);
                    }
                    if (on.held.get(i)) {
                        net.held.set(to[i]);
                    }
                    if (d.stood == null && on.high.get(i) && to[i] < n && edged[to[i]]) {
                        net.high.set(to[i]);
                    }
                }
                d.at = to;
                int chip = chipNumber.get(d.chip);
                for (int f = 0; f < on.gate.size; f++) {
                    net.transistor(on.pChannel.get(f), to[on.gate.at[f]], to[on.drain.at[f]], to[on.source.at[f]],
                        on.beta[f], on.threshold[f], on.lambda[f], chip);
                }
                d.firstMemory = net.stores.size();
                for (int k = 0; k < d.memories.length; k++) {
                    SwitchedGates.Store s = on.stores.get(k).moved(i -> to[i], d.memories[k]);
                    s.changed = d.listeners[k];
                    net.stores.add(s);
                }
                net.atWork = d.stood != null;
                d.stood = null;
            }
            for (Mosfet m : of) {
                Element e = m;
                int chip = chipNumber.computeIfAbsent(chips.get(m), c -> chipNumber.size());
                net.transistor(m.isPChannel(), e.node(0), e.node(1), e.node(2), m.beta(), m.threshold(), m.lambda(), chip);
            }
            net.seen.or(seen);
            SwitchedGates made = new SwitchedGates(net, chipNumber.size(), Math.max(rail, SwitchedGates.VOLTS));
            switched = made;
            switchedFor = layout;
        } else if (switched.takeOut()) {
            switched.supply(rail);
            switched.forget();
            switched.powerUp();
        }
        java.util.BitSet outside = new java.util.BitSet(), up = new java.util.BitSet(), mine = dieNodes();
        for (int i = 1; i < n; i++) {
            if (i != dieRail && !mine.get(i)) {
                outside.set(i);
                up.set(i, volts[i] > rail / 2);
            }
        }
        switched.goOn(outside, up);
        switched.takeCharge();
        return switched;
    }

    // ---- standing still while the game is off -------------------------------------------

    /** Whether its big chips are at work, so that there is more to it than the volts of its nodes. */
    public boolean diesRun() {
        return !dies.isEmpty() && gates != null && gates.switched() != null;
    }

    /**
     * Writes down where everything on it stands, for {@link #takeState}. Between advances; it goes on for up to a tenth of a
     * millisecond first, until no signal is on its way between the gates.
     */
    public void giveState(java.io.DataOutput out) throws java.io.IOException {
        for (int i = 0; i < 1000 && diesRun() && !switched.isQuiet(); i++) {
            advance(1e-7, Long.MAX_VALUE);
        }
        double[] volts = Arrays.copyOf(nodeVoltages, nodeCount);
        if (gates != null) {
            gates.showAll(volts);
        }
        out.writeInt(nodeCount);
        for (double v : volts) {
            out.writeFloat((float) v);
        }
        out.writeInt(diesRun() ? dies.size() : 0);
        for (int k = 0; diesRun() && k < dies.size(); k++) {
            PlacedDie d = dies.get(k);
            java.util.BitSet high = new java.util.BitSet();
            for (int i = 2; i < d.at.length; i++) {
                high.set(i, switched.high(d.at[i]));
            }
            byte[] bits = Arrays.copyOf(high.toByteArray(), (d.at.length + 7) / 8);
            out.writeInt(bits.length);
            out.write(bits);
            for (int m = 0; m < d.memories.length; m++) {
                if (d.die.net.stores.get(m).mirror != null) { // (what can be written)
                    out.writeInt(d.memories[m].length);
                    out.write(d.memories[m]);
                }
            }
        }
    }

    /**
     * Has everything stand where {@link #giveState} of a circuit like this one found it, before this one's first step. Its
     * supplies must be there when it goes on: chips that find none forget. Leaves it as it is and throws if that was
     * another circuit.
     */
    public void takeState(java.io.DataInput in) throws java.io.IOException {
        if (in.readInt() != nodeCount) {
            throw new java.io.IOException("the state of another circuit");
        }
        double[] volts = new double[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            volts[i] = in.readFloat();
        }
        int count = in.readInt();
        if (count != 0 && count != dies.size() || switched != null) {
            throw new java.io.IOException("the state of other chips");
        }
        java.util.BitSet[] high = new java.util.BitSet[count];
        List<byte[]> written = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            PlacedDie d = dies.get(k);
            byte[] bits = new byte[(d.die.net.nodes + 7) / 8];
            if (in.readInt() != bits.length) {
                throw new java.io.IOException("the state of another chip");
            }
            in.readFully(bits);
            high[k] = java.util.BitSet.valueOf(bits);
            for (int m = 0; m < d.memories.length; m++) {
                if (d.die.net.stores.get(m).mirror != null) {
                    byte[] data = new byte[d.memories[m].length];
                    if (in.readInt() != data.length) {
                        throw new java.io.IOException("the state of another memory");
                    }
                    in.readFully(data);
                    written.add(data);
                }
            }
        }
        nodeVoltages = volts;
        lastGoodNodeVoltages = volts.clone();
        for (Element e : elements) {
            if (e instanceof Capacitor c) {
                c.setVoltage(volts[e.node(0)] - volts[e.node(1)]);
            }
        }
        for (int k = 0, w = 0; k < count; k++) {
            PlacedDie d = dies.get(k);
            d.stood = high[k];
            for (int m = 0; m < d.memories.length; m++) {
                if (d.die.net.stores.get(m).mirror != null) {
                    System.arraycopy(written.get(w++), 0, d.memories[m], 0, d.memories[m].length);
                    if (d.listeners[m] != null) {
                        d.listeners[m].accept(-1);
                    }
                }
            }
        }
        discontinuity();
    }

    /** The chips by their numbers in {@link #switched}. */
    private final java.util.Map<Object, Integer> chipNumber = new java.util.IdentityHashMap<>();
    private double[] dieWatts = new double[0];

    /**
     * What the dies draw is told over no less than this, s: tens of a processor's cycles. On a busy server an advance may be over
     * after microseconds, with the charge of a clock's edge in it; taken for the current from there on, that was a short
     * circuit across the supply, and a computer started over in the middle of its work.
     */
    private static final double DIES_TOLD = 5e-3;
    /** How long they ran since that was last told, s. */
    private double diesRan;

    /** The dies ran for {@code ran} more: what they drew lately is what they are taken to draw next. */
    private void loadDies(double ran) {
        if (gates == null || gates.switched() == null) {
            return;
        }
        diesRan += ran;
        if (diesRan < DIES_TOLD) {
            return;
        }
        double dt = diesRan;
        diesRan = 0;
        double volts = nodeVoltage(dieRail);
        double amps = switched.takeCharge() / dt;
        double ohms = Math.max(1e-2, Math.min(1e9, volts / Math.max(amps, 1e-12)));
        double was = dieLoad.resistance();
        if (Math.abs(ohms - was) > 0.02 * was) {
            // (half way there each time: a burst of work spreads over the charge the board has at hand)
            dieLoad.setResistance(was > 1e8 ? ohms : 2 / (1 / ohms + 1 / was));
        }
        if (dieWatts.length != chipNumber.size()) {
            dieWatts = new double[chipNumber.size()];
        }
        for (int c = 0; c < dieWatts.length; c++) {
            dieWatts[c] = switched.takeCharge(c) * volts / dt;
        }
    }

    /** Edges the dies and the gates about them have been through (for benchmarks). */
    public long edges() {
        return switched == null ? 0 : switched.edges;
    }

    /**
     * Whether every rail in {@link #railsApart} is within {@code off} volts of its supply. One that no chip is on (what a
     * voltage regulator is fed from, whose load may well pull it down) can stand where it likes.
     */
    private boolean railsWithin(double off) {
        if (dieRail != 0) {
            Double volts = railsApart.get(dieRail);
            if (volts == null || !(nodeVoltage(dieRail) > DIE_DEAD)
                || !(Math.abs(nodeVoltage(dieRail) - volts) <= Math.max(off, (off == RAIL_THERE ? DIES_THERE : DIES_OFF) * volts))) {
                return false;
            }
        }
        for (var rail : railsApart.entrySet()) {
            if (rail.getKey() == dieRail || !chipRails.get(rail.getKey())) {
                continue;
            }
            if (!(Math.abs(nodeVoltage(rail.getKey()) - rail.getValue()) <= off)) {
                return false;
            }
        }
        return !railsApart.isEmpty();
    }

    /** Groups of transistors now solved apart from the circuit's matrix that are on the move (for tests and benchmarks). */
    public int gatesAwake() {
        return gates == null ? 0 : gates.awake();
    }

    /** Whether node {@code node} is now solved apart from the circuit's matrix. */
    public boolean isApart(int node) {
        return gates != null && gates.has(node);
    }

    /** Whether {@code transistor} is now solved apart from the circuit's matrix: then it has no current of its own to tell. */
    public boolean isApart(Mosfet transistor) {
        Element e = transistor;
        return gates != null && (gates.has(e.node(1)) || gates.has(e.node(2)));
    }

    /** What is solved apart now, as a thing to compare: another one means that other nodes are. Null for none. */
    public Object apart() {
        return gates;
    }

    /** The mean heat over the last step, watts, of the part of {@code chip} that is solved apart. */
    public double wattsApart(Object chip) {
        if (gates == null) {
            return 0;
        }
        Integer c = chipNumber.get(chip);
        return gates.watts(chip) + (c == null || c >= dieWatts.length ? 0 : dieWatts[c]);
    }

    private void takeBackGates() {
        if (gates != null) {
            gates.handBack(nodeVoltages);
            for (PlacedDie d : dies) {
                for (int k = 0; k < d.leads.length; k++) {
                    if (d.leads[k] != null) {
                        d.leads[k].set(switched.high(d.ports[k]));
                    }
                }
            }
            if (dieLoad != null) {
                dieLoad.setResistance(1e9);
            }
            gates = null;
            solvedHere = elements;
            errorControl.forget();
            dampNext = true;
            dirty = true;
            structureDirty = true;
        }
    }

    private void separateGates() {
        if (nodeVoltages.length != nodeCount) {
            nodeVoltages = Arrays.copyOf(nodeVoltages, nodeCount);
            lastGoodNodeVoltages = new double[nodeCount];
        }
        java.util.Map<Mosfet, Object> of = new java.util.IdentityHashMap<>();
        for (ChipGate g : chipGates) {
            if (railsApart.containsKey(g.vcc) && railsApart.containsKey(g.gnd)) {
                of.put(g.transistor, g.chip);
            }
        }
        if (of.isEmpty() && dies.isEmpty()) {
            railsApart = java.util.Map.of();
            return;
        }
        gates = new GateGroups(this, of, railsApart.keySet());
        java.util.Set<Element> apart = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        apart.addAll(gates.elements());
        solvedHere = new ArrayList<>();
        for (Element e : elements) {
            if (!apart.contains(e)) {
                solvedHere.add(e);
            }
        }
        errorControl.forget();
        dirty = true;
        structureDirty = true;
    }

    /** Advances the circuit by {@code dt} seconds. */
    public StepResult step(double dt) {
        takeBackGates();
        if (sparse && sparseSystem.frozenCount() > 0) {
            sparseSystem.thawAll(); // only advance() leaves parts of the circuit at rest
        }
        return step(dt, null);
    }

    /** Decides, once a step has converged, whether to keep it. */
    private interface Acceptor {
        /** Sets the starting guess for Newton iteration (default: the last solution). */
        default void predict(double[] nodeVoltages) {}

        /** The same for a whole solution vector, node voltages and then source currents. */
        default void predictAll(double[] solution) {}

        boolean accept(double[] nodeVoltages);
    }

    private StepResult step(double dt, Acceptor acceptor) {
        tries++;
        if (!(dt > 0)) {
            throw new IllegalArgumentException("dt must be positive: " + dt);
        }
        boolean trap = integration == Integration.TRAPEZOIDAL && !dampNext;
        if (!dirty && !coefficientsChanged && trap == stampedTrap && Math.abs(dt - stampedDt) <= 1e-9 * stampedDt) {
            dt = stampedDt; // a sub-step that lands on a target differs from the ladder by rounding only
        }
        if (dirty) {
            // a switch flipped or a value changed: the waveform kinks here
            trap = false;
            restamped = true;
            // an element that asked for this may have changed its own state (a part failing,
            // a glow tube striking): stamps held for bypass are no guide to its next ones
            heldStale = true;
        }
        stepTrap = trap;
        if (dirty || coefficientsChanged || dt != stampedDt || trap != stampedTrap || strayFor > 0 != strayStamped > 0) {
            build(dt);
        }
        if (singular) {
            return new StepResult(StepResult.Status.SINGULAR, 0);
        }
        if (reuseJacobian && nonLinear) {
            if (restamped) {
                factorValid = false; // a switch or a value changed: the old matrix is no guide
                restamped = false;
            }
            return stepReusing(dt, acceptor);
        }

        rememberLastGood();
        if (acceptor != null && nonLinear) {
            acceptor.predict(nodeVoltages);
        }
        if (gates != null) {
            gates.show(nodeVoltages, time + dt - advanceStart);
        }
        stepEndTime = time + dt;
        startIteration(dt);

        boolean converged = false;
        boolean latent = sparse && nonLinear && sparseSystem.frozenCount() > 0;
        boolean latentAtStart = latent;
        if (latent) {
            if (frozenAtStart.length != matrixSize) {
                frozenAtStart = new boolean[matrixSize];
            }
            sparseSystem.saveFrozen(frozenAtStart);
        }
        boolean woke = false;
        int iter;
        for (iter = 0; iter < maxIterations; iter++) {
            iteration.index = iter;
            iteration.converged = true;
            if (iter == 0) {
                System.arraycopy(origRightSide, 0, rightSide, 0, matrixSize);
                holdStrays();
                stamper.matrixLocked = true;
                for (Element e : onceElements) {
                    e.doStep(stamper, iteration);
                }
                stamper.matrixLocked = false;
                System.arraycopy(rightSide, 0, stepRight, 0, matrixSize);
            } else {
                System.arraycopy(stepRight, 0, rightSide, 0, matrixSize);
            }
            if (nonLinear) {
                if (sparse) {
                    sparseSystem.restoreBase();
                } else {
                    for (int i = 0; i < matrixSize; i++) {
                        System.arraycopy(origMatrix[i], 0, matrix[i], 0, matrixSize);
                    }
                }
            }

            if (gates != null) {
                gates.stampLoad(rightSide, sparseSystem);
            }

            if (bypass && sparse && nonLinear) {
                stepElementsWithBypass(true);
            } else {
                if (sparse && !heldStale) {
                    sparseSystem.clearHeld();
                    heldStale = true;
                }
                for (Element e : eachElements) {
                    evaluate(e);
                }
            }

            if (nonLinear) {
                // elements check for convergence in doStep(), against the previous solution
                if (iteration.converged && iter > 0 && !woke) {
                    converged = true;
                    break;
                }
                boolean factored = factor();
                if (!factored && latent) {
                    // leaving parts out made the rest singular: solve everything
                    sparseSystem.thawAll();
                    latent = sparseSystem.frozenCount() > 0;
                    factored = factor();
                }
                if (!factored) {
                    heldStale = true; // what is held may be what is wrong
                    restoreLastGood();
                    return new StepResult(StepResult.Status.SINGULAR, iter + 1);
                }
            }
            woke = false;
            if (latent) {
                woke = solveLatent();
                latent = sparseSystem.frozenCount() > 0;
            } else if (sparse) {
                sparseSystem.solve(rightSide);
            } else {
                LuDecomposition.solve(matrix, matrixSize, permute, rightSide);
            }
            boolean finite = applySolution(rightSide);
            if (!finite) {
                heldStale = true;
                break;
            }
            if (!nonLinear) {
                converged = true;
                break;
            }
        }

        if (!converged) {
            restoreLastGood();
            unwake(latentAtStart);
            return new StepResult(StepResult.Status.NOT_CONVERGED, iter);
        }
        calculateCurrents();
        if (acceptor != null && !acceptor.accept(nodeVoltages)) {
            restoreLastGood();
            unwake(latentAtStart);
            return new StepResult(StepResult.Status.REJECTED, iter + 1);
        }
        finishStep(dt);
        return new StepResult(StepResult.Status.OK, iter + 1);
    }

    private void finishStep(double dt) {
        for (Element e : ends.capacitors) {
            e.stepFinished(dt);
        }
        for (Element e : ends.transistors) {
            e.stepFinished(dt);
        }
        for (Element e : ends.fets) {
            e.stepFinished(dt);
        }
        for (Element e : ends.others) {
            e.stepFinished(dt);
        }
        time += dt;
        if (gates != null) {
            gates.accepted(nodeVoltages, time - advanceStart);
        }
        dampNext = false;
        for (StepListener l : listeners) {
            l.stepped(time, dt);
        }
    }

    /**
     * A step of a nonlinear circuit by chord (modified Newton) iteration: each iteration
     * stamps the elements as usual, but solves for the correction with the last
     * factorization, x += F<sup>-1</sup>(b - A x), and factors again only when that
     * stops converging quickly. Elements whose matrix part drifts slowly from step to
     * step (a lamp filament warming, a motor speeding up, a transformer core moving
     * along its curve) then cost a back-substitution per iteration instead of a
     * factorization, and a circuit whose step size holds still reuses one
     * factorization for many steps.
     */
    private StepResult stepReusing(double dt, Acceptor acceptor) {
        rememberLastGood();
        stepEndTime = time + dt;
        if (residual.length != matrixSize) {
            residual = new double[matrixSize];
            previousSolution = new double[matrixSize];
        }
        double[] x = previousSolution;
        int nodes = nodeCount - 1;
        System.arraycopy(nodeVoltages, 1, x, 0, nodes);
        if (solved.length == matrixSize) {
            System.arraycopy(solved, nodes, x, nodes, matrixSize - nodes); // source currents
        } else {
            Arrays.fill(x, nodes, matrixSize, 0);
        }
        if (acceptor != null) {
            acceptor.predictAll(x);
            System.arraycopy(x, 0, nodeVoltages, 1, nodes);
        }
        startIteration(dt);
        boolean converged = false;
        boolean fresh = false; // the factorization was made this iteration
        double lastCorrection = Double.POSITIVE_INFINITY;
        boolean small = false;
        int sinceFactor = 0;
        int freshSolves = 0;
        // a small correction from an old factorization proves nothing on its own (an old
        // matrix stiffer than the present one makes every correction small): it counts
        // once a fresh factorization was used, or the corrections shrink fast
        boolean trusted = false;
        // what was factored for a step of another length won't do: a coil's conductance goes with the step, and
        // how badly a small current in it fits doesn't show among the volts by which convergence is judged
        if (factoredBuild != builds) {
            factorValid = false;
        }
        // it has drifted since it was last measured, by no more than this
        chordRate = Math.min(1, 4 * chordRate + 1e-4);
        int iter;
        for (iter = 0; iter < maxIterations; iter++) {
            iteration.index = iter;
            iteration.converged = true;
            iteration.jacobianMoved = false;
            if (iter == 0 || followsSolution) {
                stampStep();
            }
            if (followsSolution && iteration.converged && iter > 0
                && (small && trusted || freshSolves >= 3 && lastCorrection < 1e3)) {
                // (after a few fresh factorizations the corrections left are rounding noise)
                converged = true;
                break;
            }
            if (sparse && sparseSystem.patternChanged()) {
                factorValid = false; // the residual needs the new pattern's layout
            }
            fresh = false;
            // an element whose linearization moved far (a diode switching, an arc striking)
            // leaves the old factorization no guide: then take true Newton steps
            if (!factorValid || sinceFactor >= 8 || iteration.jacobianMoved) {
                if (!factorReusable()) {
                    heldStale = true; // what is held may be what is wrong
                    restoreLastGood();
                    return new StepResult(StepResult.Status.SINGULAR, iter + 1);
                }
                factoredBuild = builds;
                fresh = true;
                freshSolves++;
                sinceFactor = 0;
                chordRate = FRESH_RATE;
            }
            // r = b - A x, then the correction F^-1 r
            if (sparse) {
                sparseSystem.residual(x, rightSide, residual);
                sparseSystem.solve(residual);
            } else {
                residualDense(x, nodes);
                LuDecomposition.solve(luMatrix, matrixSize, luPermute, residual);
            }
            double worst = 0;
            boolean finite = true;
            for (int i = 0; i < matrixSize; i++) {
                double d = residual[i];
                if (!Double.isFinite(d)) {
                    finite = false;
                    break;
                }
                double scale = Math.abs(x[i] + d);
                worst = Math.max(worst, Math.abs(d) / (1e-4 + 1e-5 * scale));
            }
            if (!finite) {
                heldStale = true;
                if (fresh) {
                    break;
                }
                factorValid = false; // the old factorization led astray: try again with a new one
                continue;
            }
            sinceFactor++;
            if (!fresh && sinceFactor > 1) {
                chordRate = Math.max(FRESH_RATE, worst / lastCorrection);
            }
            boolean contracting = worst <= 0.3 * lastCorrection || worst < 1e-3;
            if (!fresh && sinceFactor > 1 && (!contracting || !followsSolution && chordRate > 0.1)) {
                // converging too slowly: the matrix has moved on from the factorization
                factorValid = false;
            }
            trusted = fresh || sinceFactor > 1 && contracting;
            lastCorrection = worst;
            small = worst <= 1;
            for (int i = 0; i < matrixSize; i++) {
                x[i] += residual[i];
            }
            System.arraycopy(x, 0, rightSide, 0, matrixSize);
            applySolution(rightSide);
            // while the matrix holds still, the next correction can be told from this one
            if (worst * chordRate <= 0.3 && (!followsSolution || stampsStillHold())) {
                converged = true;
                iter++;
                break;
            }
            if (!followsSolution) {
                System.arraycopy(stepRightSide, 0, rightSide, 0, matrixSize);
            }
        }
        if (!converged) {
            factorValid = false;
            restoreLastGood();
            return new StepResult(StepResult.Status.NOT_CONVERGED, iter);
        }
        calculateCurrents();
        if (acceptor != null && !acceptor.accept(nodeVoltages)) {
            restoreLastGood();
            return new StepResult(StepResult.Status.REJECTED, iter + 1);
        }
        finishStep(dt);
        return new StepResult(StepResult.Status.OK, iter + 1);
    }

    /**
     * Whether what this iteration stamped still serves at the voltages it led to: every element
     * whose stamps follow them says so ({@link Element#stillLinear}). Stamping it all again only to
     * see that nothing changed was two thirds of the work on a network of wires, boards and a
     * pilot lamp, whose one diode hardly moves from step to step.
     */
    private boolean stampsStillHold() {
        for (Element e : eachElements) {
            if (!e.fixedInStep() && !e.stillLinear()) {
                return false;
            }
        }
        return true;
    }

    /** Whether any element's matrix part depends on what the step being solved comes to (see {@link Element#fixedInStep}). */
    private boolean followsSolution;
    /** The right-hand side as stamped, for a circuit that is stamped once a step. */
    private double[] stepRightSide = new double[0];
    /** How much a fresh factorization shrinks what is left to correct, at worst: rounding, in a circuit that all but floats. */
    private static final double FRESH_RATE = 1e-5;
    /** The same for the factorization in use, as last measured: how far the matrix has moved on from it. */
    private double chordRate = 1;
    /** {@link #builds} when that was made. */
    private long factoredBuild = -1;

    /** Stamps every element for the step being solved. */
    private void stampStep() {
        System.arraycopy(origRightSide, 0, rightSide, 0, matrixSize);
        holdStrays();
        if (sparse) {
            sparseSystem.restoreBase();
        } else {
            for (int i = 0; i < matrixSize; i++) {
                System.arraycopy(origMatrix[i], 0, matrix[i], 0, matrixSize);
            }
        }
        if (bypass && sparse) {
            stepElementsWithBypass(false);
        } else {
            if (sparse && !heldStale) {
                sparseSystem.clearHeld();
                heldStale = true;
            }
            for (Element e : elementArray) {
                evaluate(e);
            }
        }
        if (!followsSolution) {
            if (stepRightSide.length != matrixSize) {
                stepRightSide = new double[matrixSize];
            }
            System.arraycopy(rightSide, 0, stepRightSide, 0, matrixSize);
        }
    }

    /**
     * {@code residual = rightSide - matrix x}. The currents between nodes are taken from the
     * voltages between them, not as differences of two huge products: nothing holds a circuit
     * that floats but a gigohm of leakage, and there the rounding of 18 siemens times 170 volts
     * was worth millivolts, so an AC lamp on its own went round eight times a step looking for
     * a solution it had after two.
     */
    private void residualDense(double[] x, int nodes) {
        int n = matrixSize;
        for (int i = 0; i < n; i++) {
            double[] row = matrix[i];
            double r = rightSide[i];
            if (i < nodes) {
                double xi = x[i];
                double sum = 0;
                for (int j = 0; j < nodes; j++) {
                    double g = row[j];
                    sum += g;
                    r -= g * (x[j] - xi);
                }
                r -= sum * xi;
                for (int j = nodes; j < n; j++) {
                    r -= row[j] * x[j];
                }
            } else {
                for (int j = 0; j < n; j++) {
                    r -= row[j] * x[j];
                }
            }
            residual[i] = r;
        }
    }

    /** Factors the matrix as stamped into a copy kept for later steps. */
    private boolean factorReusable() {
        factorizations++;
        if (sparse) {
            factorValid = sparseSystem.factor();
        } else {
            if (luMatrix == null || luMatrix.length != matrixSize) {
                luMatrix = new double[matrixSize][matrixSize];
                luPermute = new int[matrixSize];
            }
            for (int i = 0; i < matrixSize; i++) {
                System.arraycopy(matrix[i], 0, luMatrix[i], 0, matrixSize);
            }
            factorValid = LuDecomposition.factor(luMatrix, matrixSize, luPermute);
        }
        return factorValid;
    }

    /** Times the matrix was stamped afresh (for a new step size, method or value) since this circuit was made. */
    public long matrixBuilds() {
        return builds;
    }

    /** Matrix factorizations done by Jacobian-reusing steps since this circuit was made. */
    public long reusingFactorizations() {
        return factorizations;
    }

    // ---- integration method, ladder and listeners ---------------------------

    /** How energy-storing elements that follow their circuit integrate. */
    public enum Integration {
        /**
         * First order and heavily damped: robust at long steps and through switching,
         * but it eats into oscillations (an LC tank rings down, a 50&nbsp;Hz wave loses
         * amplitude and lags a little every step).
         */
        BACKWARD_EULER,
        /**
         * Second order and lossless: waves keep their amplitude and phase, which AC
         * needs. Right after anything jumps (a switch, a breakpoint, a failed step) one
         * backward-Euler step is taken instead, which damps the ringing the trapezoidal
         * rule would otherwise make there.
         */
        TRAPEZOIDAL
    }

    public void setIntegration(Integration integration) {
        this.integration = integration;
        dampNext = true;
    }

    public Integration integration() {
        return integration;
    }

    boolean trapezoidalStep() {
        return stepTrap;
    }

    /**
     * Restricts {@link #advance}'s sub-steps to {@code base}&middot;2<sup>k</sup>, kept
     * aligned to multiples of themselves from where each advance starts, so a circuit
     * whose steps settle keeps exactly the same step (and its factorization) and every
     * advance of a multiple of {@code base} ends without a sliver. 0 turns it off.
     */
    public void setStepLadder(double base) {
        if (!(base >= 0)) {
            throw new IllegalArgumentException("bad ladder " + base);
        }
        ladder = base;
    }

    /**
     * Whether nonlinear steps reuse the last factorization while it still converges
     * (see {@link #stepReusing}); it also turns latency off, which it replaces.
     */
    public void setJacobianReuse(boolean reuse) {
        reuseJacobian = reuse;
        factorValid = false;
        if (reuse) {
            setLatencyEnabled(false);
        }
    }

    private boolean jumped;
    /** For each node of an envelope pair, the other node of the pair; 0 for plain nodes. */
    private int[] partner = new int[0];

    /**
     * Marks nodes {@code i} and {@code q} as the in-phase and quadrature parts of one
     * envelope phasor. The step error is then judged against the phasor's size, not each
     * part's: as the phasor turns, each part crosses zero, and a tolerance relative to the
     * part alone would shrink to the absolute floor there and hold the steps far shorter
     * than the phasor needs.
     */
    /** Whether node {@code n} is half of an envelope pair (see {@link #pairEnvelope}), not a baseband voltage. */
    public boolean isEnvelopeNode(int n) {
        return n < partner.length && partner[n] != 0;
    }

    public void pairEnvelope(int i, int q) {
        int n = Math.max(i, q) + 1;
        if (partner.length < n) {
            partner = Arrays.copyOf(partner, Math.max(n, partner.length * 2));
        }
        partner[i] = q;
        partner[q] = i;
    }

    /**
     * Tells {@link #advance} that an element's state just jumped (charge moved by an event,
     * from a step listener): the next sub-step restarts short and damped, as after a breakpoint.
     */
    public void discontinuity() {
        jumped = true;
    }

    /** Called after every accepted step or sub-step, with the new time and the step's length. */
    @FunctionalInterface
    public interface StepListener {
        void stepped(double time, double dt);
    }

    public void addStepListener(StepListener l) {
        listeners = Arrays.copyOf(listeners, listeners.length + 1);
        listeners[listeners.length - 1] = l;
    }

    public void removeStepListener(StepListener l) {
        listeners = Arrays.stream(listeners).filter((x) -> x != l).toArray(StepListener[]::new);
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

    /**
     * Has {@link #advance} judge its steps by the current in each {@link Inductor}, to {@code amps}, rather
     * than by the voltages at its ends. The current is what a coil holds and what runs on from step to
     * step; its voltage jumps as soon as something beside it switches, and following each jump of a
     * loudspeaker's to millivolts buys nothing. For circuits whose coils carry far more than {@code amps}.
     * 0 (the default) goes by the voltages.
     */
    public void setCoilTolerance(double amps) {
        if (!(amps >= 0)) {
            throw new IllegalArgumentException("the tolerance must not be negative: " + amps);
        }
        coilTolerance = amps;
        errorControl.watchedFor = -1;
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
        AdvanceResult r = advanceOnce(duration, deadlineNanos);
        // a big chip goes to work as soon as its supply is there, and stops as it goes: a computer's reset is over
        // milliseconds after it is switched on, long before the next call
        while (r.ok() && powerTurned && duration - r.covered() > minStep) {
            AdvanceResult s = advanceOnce(duration - r.covered(), deadlineNanos);
            r = new AdvanceResult(r.covered() + s.covered(), r.steps() + s.steps(), r.iterations() + s.iterations(),
                r.failures() + s.failures(), s.ok());
        }
        return r;
    }

    /** Whether {@link #advanceOnce} stopped because the dies' supply had come, or gone. */
    private boolean powerTurned;

    private AdvanceResult advanceOnce(double duration, long deadlineNanos) {
        powerTurned = false;
        if (gates == null && railsWithin(RAIL_THERE)) {
            separateGates();
        } else if (gates != null && !railsWithin(RAIL_OFF)) {
            takeBackGates();
        }
        double start = time;
        double end = time + duration;
        advanceStart = start;
        if (gates != null) {
            gates.startAdvance();
        }
        heldStale |= holdsLinear; // sums kept up by adding and taking away are made afresh now and then
        double h = Double.isNaN(nextStep) ? restartStep : nextStep;
        int steps = 0;
        int iterations = 0;
        int failures = 0;
        boolean ok = true;
        ErrorControl control = errorControl;
        control.resize(nodeCount);
        if (structureDirty || stagesFor != solvedHere.size()) {
            listStages();
        }
        double longest = maxStep;
        double horizon = Double.POSITIVE_INFINITY;
        for (Element e : limiting) {
            longest = Math.min(longest, e.maxStep());
            horizon = Math.min(horizon, e.maxStepUntil(time));
        }
        longest = Math.max(minStep, longest);
        if (horizon <= time + minStep) {
            horizon = Double.POSITIVE_INFINITY; // a limit that has already run out holds no further
        }
        while (end - time > minStep * 1e-3) {
            if (steps > 0 && System.nanoTime() - deadlineNanos > 0) {
                break;
            }
            if (time >= horizon - minStep * 1e-3) {
                // an element's step limit has run out: read them all again
                longest = maxStep;
                horizon = Double.POSITIVE_INFINITY;
                for (Element e : limiting) {
                    longest = Math.min(longest, e.maxStep());
                    horizon = Math.min(horizon, e.maxStepUntil(time));
                }
                longest = Math.max(minStep, longest);
                if (horizon <= time + minStep) {
                    horizon = Double.POSITIVE_INFINITY;
                }
            }
            h = Math.max(minStep, Math.min(h, longest));
            if (partner.length > 0 && control.history) {
                h = Math.min(h, Math.max(minStep, CARRIER_GROWTH * control.prevDt));
            }
            if (ladder > 0) {
                h = onLadder(h, time - start);
            }
            if (jumped) {
                // an element moved its state by an event (a spark gap firing): history is
                // no guide to what comes next, as after a breakpoint
                jumped = false;
                control.forget();
                dampNext = true;
                h = Math.min(h, restartStep);
                if (gates != null) {
                    gates.forget();
                }
            }
            double breakpoint = nextBreakpoint(time);
            double target = Math.min(Math.min(end, breakpoint), horizon);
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
            boolean met = false;
            if (gates != null) {
                // the gates go first, as far as nothing the circuit listens to moves much
                double reached = start + gates.run(time + dt - start);
                if (reached < time + dt - minStep) {
                    dt = Math.max(minStep, reached - time);
                    landing = false;
                    met = true;
                }
            }
            boolean shortest = dt <= minStep * 1.0001;
            control.begin(nodeVoltages, dt, shortest);
            int saved = maxIterations;
            if (!shortest) {
                maxIterations = Math.min(maxIterations, advanceIterations);
            }
            StepResult r;
            bypass = latencyEnabled || holdsLinear;
            try {
                r = step(dt, control);
            } finally {
                maxIterations = saved;
                bypass = false;
            }
            iterations += r.iterations();
            if (r.status() == StepResult.Status.REJECTED) {
                failures++;
                // retry damped: a too-large error is often the trapezoidal rule ringing on
                // a node something just switched, which a backward-Euler step settles
                dampNext = true;
                h = dt * control.factor();
                continue;
            }
            if (!r.ok()) {
                failures++;
                dampNext = true;
                boolean strays = strayFor > 0;
                if (shortest || snaps && dt <= STRAY_BELOW) {
                    snaps = true;
                    strayFor = STRAY_STEPS;
                }
                if (shortest && !strays) {
                    h = STRAY_BELOW / 8;
                    continue;
                }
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
            if (strayFor > 0) {
                strayFor--;
            }
            if (landing) {
                time = target; // no drift from summing sub-steps
            }
            double next = dt * control.factor();
            if (r.iterations() > advanceIterations / 2) {
                next = Math.min(next, dt / 2);
            }
            if ((landing || met) && dt < h) {
                // a step cut short to land on a target says nothing about the step size
                next = Math.max(next, landing || control.ratio < 0.1 ? h : dt);
            }
            freezeQuietNodes(control.before);
            control.accept(dt);
            if (landing && target == breakpoint && breakpoint < end + minStep) {
                // the waveform kinks here: history is no guide to what comes next
                next = Math.min(next, restartStep);
                control.forget();
                dampNext = true;
            }
            h = next;
            if (dieRail != 0 && (gates == null ? railsWithin(RAIL_THERE) : !railsWithin(RAIL_OFF))) {
                powerTurned = true;
                break;
            }
        }
        nextStep = Math.max(minStep, Math.min(h, longest));
        if (gates != null) {
            loadDies(time - start);
            gates.showAll(nodeVoltages);
        } else if (switched != null && Math.abs(nodeVoltage(dieRail)) < DIE_DEAD) {
            switched.powerDown();
        }
        return new AdvanceResult(time - start, steps, iterations, failures, ok);
    }

    /**
     * How much longer than the last a step may be where there are carriers: their second-order rule
     * (backward differences) grows unstable beyond 2.4 times, and the first-order one that has to
     * stand in for it errs far more than the error control reckons with.
     */
    private static final double CARRIER_GROWTH = 2;

    private final ErrorControl errorControl = new ErrorControl();

    /** An envelope's size. (Math.hypot, which can't overflow, took a thirtieth of a transmitter's time.) */
    private static double size(double a, double b) {
        return Math.sqrt(a * a + b * b);
    }

    /**
     * The longest ladder step no longer than {@code h} that keeps sub-steps aligned to
     * their own multiples, counted from {@code sinceStart} into the advance.
     */
    private double onLadder(double h, double sinceStart) {
        double rung = ladder;
        while (rung > h * 1.0000001) {
            rung *= 0.5;
        }
        while (rung * 2 <= h * 1.0000001) {
            rung *= 2;
        }
        double fine = rung / 64; // past this, alignment is lost (after a breakpoint): give it up
        double r = rung;
        while (r >= fine && r >= minStep) {
            double k = sinceStart / r;
            if (Math.abs(k - Math.rint(k)) < 1e-6) {
                return r;
            }
            r *= 0.5;
        }
        return Math.max(rung, minStep);
    }

    /**
     * Local error estimate for {@link #advance}. With the last two solutions known, the
     * error of a backward-Euler step is about dt/(dt + dtPrev) times the distance between
     * the new solution and the straight line through the last two. Without that history
     * (at the start, or after a breakpoint) the step is judged by how far nodes moved,
     * which is cruder but never rejects.
     */
    private final class ErrorControl implements Acceptor {
        private static final double MAX_GROWTH = 4;
        /** Absolute tolerance on branch currents, in amps per volt of the voltage tolerance. */
        private static final double AMPS_PER_VOLT = 1;
        private double[] before = new double[0];  // node voltages at the start of the step
        private double[] earlier = new double[0]; // one step before that
        // the watched state (energy-storing nodes' voltages, then inductive branch currents)
        // at the start of the step, one and two steps before, and now
        private double[] sBefore = new double[0];
        private double[] sEarlier = new double[0];
        private double[] sEarliest = new double[0];
        private double[] sNow = new double[0];
        private double prevDt;
        private double prevDt2;
        private boolean history;
        private boolean history2;
        /** The order of the last estimate: 2 for backward Euler, 3 for trapezoidal. */
        private int order = 2;
        private double dt;
        private boolean mustAccept;
        private double ratio;

        private int[] watched = new int[0];  // nodes
        private int[] branches = new int[0]; // solution rows of branch currents
        private int watchedFor = -1;
        /** Coils judged by their current, after the branches (see {@link #setCoilTolerance}). */
        private final List<Element> coils = new ArrayList<>();
        private int watchedSize = -1;

        void resize(int n) {
            if (before.length != n) {
                before = new double[n];
                earlier = new double[n];
                history = false;
                history2 = false;
            }
            if (watchedFor != solvedHere.size() || watchedSize != matrixSize) {
                boolean[] mark = new boolean[n];
                int count = 0;
                int rows = 0;
                coils.clear();
                for (Element e : solvedHere) {
                    if (e.storesInBranchCurrent()) {
                        rows += e.voltageSourceCount();
                    } else if (coilTolerance > 0 && e instanceof Inductor) {
                        coils.add(e);
                    } else if (e.storesEnergy()) {
                        for (int t = 0; t < e.terminalCount(); t++) {
                            int node = e.node(t);
                            if (node > 0 && node < n && !mark[node]) {
                                mark[node] = true;
                                count++;
                            }
                        }
                    }
                }
                if (gates != null) {
                    // what gates see: they learn of an edge at the end of the step it is in, so it is to be a short one
                    for (int node : gates.inputs()) {
                        if (!mark[node]) {
                            mark[node] = true;
                            count++;
                        }
                    }
                }
                errorThroughMatrix = judgeThroughMatrix && coilTolerance > 0
                    && solvedHere.stream().allMatch(e -> !e.storesEnergy() || e instanceof Capacitor || e instanceof Inductor);
                stores = errorThroughMatrix ? solvedHere.stream().filter(Element::storesEnergy).toArray(Element[]::new) : new Element[0];
                watched = new int[count];
                int k = 0;
                for (int i = 1; i < n; i++) {
                    if (mark[i]) {
                        watched[k++] = i;
                    }
                }
                branches = new int[rows];
                k = 0;
                for (Element e : solvedHere) {
                    if (e.storesInBranchCurrent()) {
                        for (int v = 0; v < e.voltageSourceCount(); v++) {
                            branches[k++] = nodeCount - 1 + e.vs(v);
                        }
                    }
                }
                int size = count + rows + coils.size();
                sBefore = new double[size];
                sEarlier = new double[size];
                sEarliest = new double[size];
                sNow = new double[size];
                history = false;
                history2 = false;
                watchedFor = solvedHere.size();
                watchedSize = matrixSize;
            }
        }

        private void gather(double[] v, double[] out) {
            int nw = watched.length;
            for (int k = 0; k < nw; k++) {
                out[k] = v[watched[k]];
            }
            for (int k = 0; k < branches.length; k++) {
                int row = branches[k];
                out[nw + k] = row < solved.length ? solved[row] : 0;
            }
            for (int k = 0; k < coils.size(); k++) {
                out[nw + branches.length + k] = coils.get(k).current();
            }
        }

        private double tolerance(int k, double a, double b) {
            if (k >= watched.length + branches.length) {
                return tolerance((Inductor) coils.get(k - watched.length - branches.length));
            }
            double abs = k < watched.length ? absTolerance : AMPS_PER_VOLT * absTolerance;
            if (k < watched.length) {
                int node = watched[k];
                int p = node < partner.length ? partner[node] : 0;
                if (p > 0 && p < now.length) {
                    // an envelope part: relative to the whole phasor, and never finer than a
                    // tenth of the band's strongest (a phasor passing near zero in a beat
                    // swings round fast, and following it to millivolts in a circuit ringing
                    // at hundreds of volts buys nothing)
                    a = Math.max(size(now[node], now[p]), ENVELOPE_FLOOR * strongest);
                    b = size(before[node], before[p]);
                }
            }
            return abs + relTolerance * Math.max(Math.abs(a), Math.abs(b));
        }

        private double tolerance(Inductor coil) {
            double amps = coil.stepTolerance();
            return (amps > 0 ? amps : coilTolerance) + relTolerance * Math.abs(coil.current());
        }

        /** The largest envelope phasor among the watched nodes. */
        private double strongest(double[] v) {
            double most = 0;
            for (int node : watched) {
                int p = node < partner.length ? partner[node] : 0;
                if (p > node && p < v.length) {
                    most = Math.max(most, size(v[node], v[p]));
                }
            }
            return most;
        }

        /** The node voltages being judged (set in {@link #accept}). */
        private double[] now = new double[0];
        /** The largest envelope phasor among the watched nodes now. */
        private double strongest;
        private static final double ENVELOPE_FLOOR = 0.1;
        /** What must be left of the band's strongest carrier after a step, for it to be believed. */
        private static final double VANISHES = 0.1;
        /** An error, in tolerances, that makes the next try a quarter as long. */
        private static final double REJECTED = 100;

        // the whole solution at the start of the step, and one and two steps before that, to
        // foretell the next from (see predictAll), and how many of the earlier two there are
        private double[] xBefore = new double[0];
        private double[] xEarlier = new double[0];
        private double[] xEarliest = new double[0];
        private int known;
        /** Whether the last step came out where the parabola through those before it said, within the tolerance. */
        private boolean smooth;

        void begin(double[] v, double dt, boolean mustAccept) {
            System.arraycopy(v, 0, before, 0, before.length);
            if (reuseJacobian) {
                if (xBefore.length != matrixSize) {
                    xBefore = new double[matrixSize];
                    xEarlier = new double[matrixSize];
                    xEarliest = new double[matrixSize];
                    known = 0;
                }
                if (solved.length == matrixSize) {
                    System.arraycopy(solved, 0, xBefore, 0, matrixSize);
                } else {
                    known = 0;
                }
            }
            gather(v, sBefore);
            this.dt = dt;
            this.mustAccept = mustAccept;
        }

        @Override
        public void predict(double[] v) {
            if (history) {
                // start Newton from the straight line through the last two solutions
                double k = dt / prevDt;
                for (int i = 1; i < before.length; i++) {
                    if (gates == null || !gates.has(i)) {
                        v[i] = before[i] + (before[i] - earlier[i]) * k;
                    }
                }
            }
        }

        @Override
        public void predictAll(double[] x) {
            if (known == 0 || xBefore.length != x.length) {
                return;
            }
            double h = dt, h1 = prevDt, h2 = prevDt2;
            if (known > 1 && smooth && stepTrap && !followsSolution) {
                // the parabola through the last three: on a sine at 50 Hz a tenth of what the line leaves
                double l0 = (h + h1) * (h + h1 + h2) / (h1 * (h1 + h2));
                double l1 = -h * (h + h1 + h2) / (h1 * h2);
                double l2 = h * (h + h1) / ((h1 + h2) * h2);
                for (int i = 0; i < x.length; i++) {
                    x[i] = l0 * xBefore[i] + l1 * xEarlier[i] + l2 * xEarliest[i];
                }
            } else {
                double k = h / h1;
                int nodes = nodeCount - 1;
                int to = followsSolution ? nodes : x.length;
                for (int i = 0; i < to; i++) {
                    x[i] = xBefore[i] + (xBefore[i] - xEarlier[i]) * k;
                }
            }
        }

        /**
         * An oscillator's equations hold with nothing swinging as well, and a step far longer than its carrier takes to
         * grow may land there: a transmitter fell silent in the middle of a tick, and the parabola through a short step
         * and a long one before it saw nothing wrong. So a carrier that vanishes in one step is gone over in shorter
         * ones. One that really stops takes a few of them, each down to no less than a tenth.
         */
        @Override
        public boolean accept(double[] v) {
            strongest = strongest(v);
            boolean fits = fits(v);
            double was = strongest(before);
            if (!mustAccept && was > absTolerance && strongest < VANISHES * was) {
                ratio = Math.max(ratio, REJECTED);
                return false;
            }
            return fits;
        }

        private boolean fits(double[] v) {
            now = v;
            gather(v, sNow);
            double worst = 0;
            order = 2;
            int size = sNow.length;
            if (stepTrap && history2) {
                // trapezoidal: error ~ h^3 x'''/12, from how far the new solution strays
                // from the parabola through the last three
                double h = dt, h1 = prevDt, h2 = prevDt2;
                double t0 = 0, t1 = -h1, t2 = -h1 - h2;
                double l0 = (h - t1) * (h - t2) / ((t0 - t1) * (t0 - t2));
                double l1 = (h - t0) * (h - t2) / ((t1 - t0) * (t1 - t2));
                double l2 = (h - t0) * (h - t1) / ((t2 - t0) * (t2 - t1));
                double w = h * h / (2 * (h + h1) * (h + h1 + h2));
                for (int k = 0; k < size; k++) {
                    double predicted = l0 * sBefore[k] + l1 * sEarlier[k] + l2 * sEarliest[k];
                    double err = w * Math.abs(sNow[k] - predicted);
                    worst = Math.max(worst, err / tolerance(k, sNow[k], sBefore[k]));
                }
                ratio = worst;
                order = 3;
                smooth = worst <= 1;
                return worst <= 4 || mustAccept;
            }
            if (history) {
                double k0 = dt / prevDt;
                double w = dt / (dt + prevDt);
                for (int k = 0; k < size; k++) {
                    double predicted = sBefore[k] + (sBefore[k] - sEarlier[k]) * k0;
                    double err = w * Math.abs(sNow[k] - predicted);
                    worst = Math.max(worst, err / tolerance(k, sNow[k], sBefore[k]));
                }
                if (errorThroughMatrix && worst > 0.2) {
                    worst = Math.min(worst, errorOfStep(w));
                }
                ratio = worst;
                return worst <= 4 || mustAccept;
            }
            // no history: allow ten tolerances of movement per step
            for (int k = 0; k < size; k++) {
                double tol = 10 * tolerance(k, sNow[k], sBefore[k]);
                worst = Math.max(worst, Math.abs(sNow[k] - sBefore[k]) / tol);
            }
            ratio = worst * worst; // the same footing as an error, which grows with dt squared
            return true;
        }

        /**
         * The error of the step just solved, in tolerances: what each capacitor and coil missed over it
         * (see {@link Element#stepErrorCurrent}), as currents through the circuit as it was solved, gives how far
         * its voltages came out from where they should be. A node that merely follows the rest of the
         * circuit (an amplifier's output, whatever hangs on it) may bend as it likes: it is no less exact for that.
         * Infinite if it can't be told.
         */
        private double errorOfStep(double part) {
            int n = nodeCount - 1;
            if (errors.length != matrixSize) {
                errors = new double[matrixSize];
                still = new double[matrixSize];
            }
            if (missed.length != stores.length) {
                missed = new double[stores.length];
            }
            double[] e = errors;
            Arrays.fill(e, 0);
            for (int k = 0; k < stores.length; k++) {
                Element s = stores[k];
                double i = s.stepErrorCurrent(part);
                if (!Double.isFinite(i)) {
                    return Double.POSITIVE_INFINITY;
                }
                missed[k] = i;
                int a = s.node(0), b = s.node(1);
                if (a > 0) {
                    e[a - 1] -= i;
                }
                if (b > 0) {
                    e[b - 1] += i;
                }
            }
            if (sparse) {
                sparseSystem.solve(e, still);
            } else {
                if (nonLinear && !LuDecomposition.factor(matrix, matrixSize, permute)) {
                    return Double.POSITIVE_INFINITY;
                }
                LuDecomposition.solve(matrix, matrixSize, permute, e);
            }
            double worst = 0;
            int nw = watched.length;
            for (int k = 0; k < nw; k++) {
                worst = Math.max(worst, Math.abs(e[watched[k] - 1]) / tolerance(k, sNow[k], sBefore[k]));
            }
            for (int k = 0; k < stores.length; k++) {
                Element s = stores[k];
                int a = s.node(0), b = s.node(1);
                double v = (a > 0 ? e[a - 1] : 0) - (b > 0 ? e[b - 1] : 0);
                double i = missed[k];
                if (s instanceof Inductor coil) {
                    double off = v * i > 0 ? i : i + v * dt / coil.inductance();
                    worst = Math.max(worst, Math.abs(off) / tolerance(coil));
                } else if (v * i > 0) {
                    // the circuit drives it on the way it errs (two transistors about to change
                    // places): what the matrix says of a step longer than that takes is no guide
                    double off = i * dt / ((Capacitor) s).capacitance();
                    worst = Math.max(worst, Math.abs(off) / (absTolerance + relTolerance * Math.abs(s.voltageDiff())));
                }
            }
            return Double.isNaN(worst) ? Double.POSITIVE_INFINITY : worst;
        }

        private double[] errors = new double[0];
        private double[] still = new double[0];
        private double[] missed = new double[0];
        /** The elements that store energy, if {@link #errorOfStep} can tell the error of all of them. */
        private Element[] stores = new Element[0];

        /** How much to scale the step just tried for the next one. */
        double factor() {
            if (ratio <= 0) {
                return MAX_GROWTH;
            }
            double f = order == 3 ? 0.9 / Math.cbrt(ratio) : 0.9 / Math.sqrt(ratio);
            return Math.min(MAX_GROWTH, Math.max(0.25, f));
        }

        void accept(double dt) {
            double[] t = earlier;
            earlier = before;
            before = t;
            t = sEarliest;
            sEarliest = sEarlier;
            sEarlier = sBefore;
            sBefore = t;
            if (reuseJacobian) {
                t = xEarliest;
                xEarliest = xEarlier;
                xEarlier = xBefore;
                xBefore = t;
                known = Math.min(2, known + 1);
            }
            prevDt2 = prevDt;
            prevDt = dt;
            history2 = history;
            history = true;
        }

        void forget() {
            history = false;
            history2 = false;
            known = 0;
            smooth = false;
        }
    }

    private double nextBreakpoint(double t) {
        double after = t + minStep * 1e-3;
        double next = Double.POSITIVE_INFINITY;
        for (Element e : breaking) {
            next = Math.min(next, e.nextBreakpoint(after));
        }
        return next;
    }

    /**
     * Solves with the frozen unknowns held where they are, then wakes any of them whose
     * equation the new solution no longer satisfies. Returns true if any woke, so
     * Newton iteration goes round again with them included.
     */
    private boolean solveLatent() {
        if (held.length != matrixSize) {
            held = new double[matrixSize];
            rhsCopy = new double[matrixSize];
        }
        int nodes = nodeCount - 1;
        System.arraycopy(nodeVoltages, 1, held, 0, nodes); // (what comes after the nodes is never frozen)
        System.arraycopy(rightSide, 0, rhsCopy, 0, matrixSize);
        sparseSystem.solve(rightSide, held);
        boolean woke = false;
        double wake = WAKE * absTolerance;
        for (int i : sparseSystem.resting()) {
            double ask = sparseSystem.correction(i, rightSide, rhsCopy);
            latentAsk[i + 1] = ask;
            if (!(Math.abs(latentOwed[i + 1] + ask) <= wake)) {
                sparseSystem.thaw(i);
                quiet[i + 1] = 0;
                woke = true;
            }
        }
        return woke;
    }

    /** After an accepted sub-step: nodes that have barely moved for a few steps are frozen. */
    private void freezeQuietNodes(double[] before) {
        if (!latencyEnabled || !sparse || !nonLinear) {
            return;
        }
        if (quiet.length != nodeCount || sourceRowsFor != sparseSystem.nonzeros()) {
            quiet = new int[nodeCount];
            goingToRest = new int[nodeCount];
            latentAsk = new double[nodeCount];
            latentOwed = new double[nodeCount];
            sourceRows = sparseSystem.rowsTouchingColumnsFrom(nodeCount - 1);
            sourceRowsFor = sparseSystem.nonzeros();
        }
        double still = STILL * absTolerance;
        int ready = 0;
        boolean woken = false;
        for (int row : sparseSystem.unpinned()) {
            int i = row + 1;
            if (i >= nodeCount) {
                break;
            }
            if (sparseSystem.isFrozen(row)) {
                // held through this step: it owes what its equation asked of it
                latentOwed[i] += latentAsk[i];
                latentAsk[i] = 0;
                if (!(Math.abs(latentOwed[i]) <= WAKE * absTolerance) || sparseSystem.tiedHard(row)) {
                    // (a tie can come up later: a capacitor outweighs it until the steps grow)
                    sparseSystem.thaw(row);
                    quiet[i] = 0;
                    woken = true;
                }
                continue;
            }
            if (sourceRows[row] || keptAwake.get(i)) {
                continue;
            }
            if (Math.abs(nodeVoltages[i] - before[i]) < still) {
                if (++quiet[i] >= QUIET_STEPS && !sparseSystem.tiedHard(row)) {
                    goingToRest[ready++] = i;
                }
            } else {
                quiet[i] = 0;
            }
        }
        // each change of what is solved costs a search for pivots, a few plain solves' worth:
        // they go to rest together, once there are enough of them to be worth it
        int awake = nodeCount - 1 - sparseSystem.frozenCount();
        waitingToRest = ready == 0 ? 0 : waitingToRest + 1;
        if (ready * REST_PART >= awake || woken || waitingToRest > REST_WAIT) {
            for (int k = 0; k < ready; k++) {
                int i = goingToRest[k];
                sparseSystem.freeze(i - 1);
                latentAsk[i] = 0;
                latentOwed[i] = 0;
            }
            waitingToRest = 0;
        }
    }

    /** Nodes go to rest once they are this part of those awake, or have waited this many steps. */
    private static final int REST_PART = 4;
    private static final int REST_WAIT = 32;
    private int[] goingToRest = new int[0];
    /** Steps since the first of the nodes going to rest was ready to. */
    private int waitingToRest;

    /**
     * Whether {@link #advance} keeps the stamps of transistors and diodes that have moved so little
     * that they still hold (default false; see {@link Element#stillLinear}). In an amplifier every
     * node moves at every step, but few junctions move enough to bend: the rest needn't be
     * evaluated, and when none was, the factors of the matrix serve again.
     */
    public void setHoldsLinear(boolean holds) {
        holdsLinear = holds;
    }

    private boolean holdsLinear;

    /**
     * Whether {@link #advance} judges a backward-Euler step by what its error comes to in the circuit as solved,
     * rather than by how far the energy-storing nodes bend (default false). Needs
     * {@link #setCoilTolerance a tolerance for coils}, and a circuit of plain capacitors and coils; others are
     * judged as before.
     */
    public void setErrorThroughMatrix(boolean through) {
        judgeThroughMatrix = through;
        errorControl.watchedFor = -1;
    }

    private boolean judgeThroughMatrix;
    private boolean errorThroughMatrix;

    /** Whether {@link #advance} may leave nodes at rest out of the solve (default true). */
    public void setLatencyEnabled(boolean enabled) {
        heldStale |= latencyEnabled != enabled; // (what is stale is told another way)
        latencyEnabled = enabled;
        if (!enabled && sparse) {
            sparseSystem.thawAll();
        }
    }

    /**
     * Never leaves {@code node} out of the solve, however still it is: for a node whose
     * millivolts matter (the base of a transistor with gain), or whose small currents add up.
     */
    public void keepAwake(int node) {
        keptAwake.set(node);
    }

    /** Whether {@link #advance} currently leaves that node out of the solve, at rest. */
    public boolean resting(int node) {
        return sparse && node > 0 && sparseSystem.isFrozen(node - 1);
    }

    /** Nodes {@link #advance} currently leaves out of the solve because they are at rest. */
    public int restingNodes() {
        return sparse ? sparseSystem.frozenCount() - sparseSystem.pinnedCount() : 0;
    }

    /**
     * Bypass, for {@link #advance}: an element that {@linkplain Element#bypassable can be
     * bypassed} keeps the stamps of its last clean evaluation in the matrix (in the
     * sparse system's held part) and is evaluated again only once one of its nodes has
     * moved. Stale elements are found from the nodes that moved, so a board at rest
     * costs next to nothing per iteration whatever its size. {@code bent}: leave out the linear
     * elements, whose part of the step is on the right-hand side already.
     */
    private void stepElementsWithBypass(boolean bent) {
        int generation = sparseSystem.generation();
        if (heldGeneration != generation || heldStale) {
            // the held stamps don't match this pattern (or a plain step wrote over them)
            sparseSystem.clearHeld();
            Arrays.fill(heldRhs, 0);
            for (Element e : elementArray) {
                // nothing of it is held now, but the slots it stamped stay its guesses for
                // the next evaluation (each is checked before use): forgetting them sent every
                // stamp of every transistor through the hash table after each new step size
                if (heldGeneration != generation) {
                    e.bypassStamps = 0; // (or not even that)
                    e.bypassRhsCount = 0;
                }
                Arrays.fill(e.bypassValues, 0);
                Arrays.fill(e.bypassRhs, 0);
                e.held = false;
            }
            System.arraycopy(bypassables, 0, stale, 0, stale.length);
            Arrays.fill(markedVolts, Double.NaN);
            heldGeneration = generation;
            heldStale = false;
        }
        Element[] all = elementArray;
        for (int i : bent ? bentElements : fixedElements) {
            evaluate(all[i]);
        }
        int evaluated = 0;
        boolean loud = false;
        if (holdsLinear && !latencyEnabled) {
            // everything moves at every step: ask each whether its lines still hold
            int n = 0;
            Element[] due = this.due;
            for (Element e : bending.transistors) {
                if (!e.held || !e.stillLinear()) {
                    due[n++] = e;
                }
            }
            for (Element e : bending.fets) {
                if (!e.held || !e.stillLinear()) {
                    due[n++] = e;
                }
            }
            for (Element e : bending.others) {
                if (!e.held || !e.stillLinear()) {
                    due[n++] = e;
                }
            }
            for (int k = 0; k < n; k++) {
                loud |= reevaluate(due[k]);
            }
            evaluated = n;
        } else {
            long[] stale = this.stale;
            // elements on nodes that moved are stale
            for (int i : seenNodes) {
                double v = nodeVoltages[i];
                if (!(Math.abs(v - markedVolts[i]) <= BYPASS_VOLTS)) {
                    markedVolts[i] = v;
                    for (int p = nodeElementStart[i]; p < nodeElementStart[i + 1]; p++) {
                        int k = nodeElements[p];
                        stale[k >> 6] |= 1L << k;
                    }
                }
            }
            // only the stale ones, in the elements' own order (so the held sums add up as they
            // always did): on a board of a thousand transistors with a few dozen moving, walking
            // every element each Newton iteration was a sixth of its time
            for (int w = 0; w < stale.length; w++) {
                for (long left = stale[w]; left != 0; left &= left - 1) {
                    int i = (w << 6) + Long.numberOfTrailingZeros(left);
                    Element e = all[i];
                    if (holdsLinear && e.held && e.stillLinear()) {
                        stale[w] &= ~(1L << i);
                        continue;
                    }
                    evaluated++;
                    boolean was = iteration.converged;
                    iteration.converged = true;
                    loud |= reevaluate(e);
                    if (iteration.converged) {
                        stale[w] &= ~(1L << i);
                    }
                    iteration.converged &= was;
                }
            }
        }
        bypassed += all.length - fixedElements.length - evaluated;
        heldStale |= loud; // sum it all afresh next time
        for (int i = 0; i < matrixSize; i++) {
            rightSide[i] += heldRhs[i];
        }
    }

    /** Takes a bypassable element's old stamps out and evaluates it again, recording the new ones. Returns whether they leave a trace. */
    private boolean reevaluate(Element e) {
        StamperImpl s = stamper;
        s.recording = e;
        s.loud = false;
        s.stamps = 0;
        s.rights = 0;
        boolean done = false;
        try {
            e.doStep(s, iteration);
            done = true;
        } finally {
            s.recording = null;
            heldStale |= !done;
        }
        s.takeOut(e, s.stamps);
        s.takeOutRight(e, s.rights);
        e.held = true;
        return s.loud;
    }

    /** Elements replayed instead of evaluated, since this circuit was made (for tests and benchmarks). */
    public long bypassedEvaluations() {
        return bypassed;
    }

    /**
     * The matrix with every independent source at rest, for {@link #drivingPointResistances}. It
     * keeps its layout, its pivots and, while no value in it moves, its factors.
     */
    private final SparseSystem probe = new SparseSystem();
    /** Counts the times an element's linear part may have changed. */
    private long changes;
    /** Counts the steps tried: each may have left the nonlinear part of the matrix elsewhere. */
    private long tries;
    private long probeTries;
    /** Counts the times elements or nodes were added or taken away. */
    private int structures;
    private int probeStructures = -1;
    private long probeChanges = -1;
    private double probeScale;
    /** The last questions and their answers, good while {@link #probeVersion} stands. */
    private int[] askedA;
    private int[] askedB;
    private double[] answers;
    private long answersVersion;
    private boolean probeReady;
    private long probeVersion;
    /** One count for every circuit, so that answers kept from a circuit since replaced don't pass for the new one's. */
    private static final java.util.concurrent.atomic.AtomicLong PROBES = new java.util.concurrent.atomic.AtomicLong();

    /**
     * Driving-point resistance between each pair of nodes {@code a[k]}, {@code b[k]}:
     * the voltage across the pair per ampere pushed into {@code a[k]} and out of
     * {@code b[k]}, with every independent source at rest. Reactive elements count as
     * they do over a step of {@code timeScale} seconds, nonlinear ones as linearized at
     * the last step's solution. NaN where it can't be told (the circuit hasn't been
     * stamped, or the pair floats).
     *
     * <p>This is the resistance half of the circuit's Thevenin equivalent at those nodes,
     * for coupling it to another circuit solved separately. It leaves the circuit's own
     * matrix and factorization alone. Call it between steps.
     */
    public double[] drivingPointResistances(int[] a, int[] b, double timeScale) {
        long version = prepareDrivingPoints(timeScale);
        if (answers == null || version != answersVersion || !Arrays.equals(a, askedA) || !Arrays.equals(b, askedB)) {
            answers = preparedDrivingPoints(a, b);
            askedA = a.clone();
            askedB = b.clone();
            answersVersion = version;
        }
        return answers.clone();
    }

    /**
     * The first half of {@link #drivingPointResistances}, for many questions about a circuit that
     * stands still between them: looks at the circuit as it is now. Returns a number that stays the
     * same as long as the answers do.
     */
    public long prepareDrivingPoints(double timeScale) {
        if (probeTries == tries && probeStructures == structures && probeChanges == changes && probeScale == timeScale && !dirty) {
            return probeVersion; // it stands where it was looked at last
        }
        probeReady = false;
        if (matrixSize == 0 || Double.isNaN(stampedDt) || !(timeScale > 0) || (!sparse && origMatrix == null)) {
            return probeVersion = PROBES.incrementAndGet();
        }
        SparseSystem p = probe;
        if (probeStructures == structures && probeChanges == changes && probeScale == timeScale && !dirty) {
            p.restoreBase(); // no part has changed but the nonlinear ones
        } else {
            if (probeStructures != structures || p.size() != matrixSize) {
                p.reset(matrixSize, nodeCount - 1);
            } else {
                p.clearValues();
            }
            stampAtRest(p, timeScale);
            p.saveBase();
            probeStructures = structures;
            probeChanges = dirty ? -1 : changes;
            probeScale = timeScale;
        }
        if (nonLinear) {
            if (sparse) {
                sparseSystem.addNonlinearPartTo(p);
            } else {
                for (int i = 0; i < matrixSize; i++) {
                    for (int j = 0; j < matrixSize; j++) {
                        double x = matrix[i][j] - origMatrix[i][j];
                        if (x != 0) {
                            p.add(i, j, x);
                        }
                    }
                }
            }
        }
        if (p.moved(1e-9)) {
            probeVersion = PROBES.incrementAndGet();
            probeReady = p.factor();
        } else {
            probeReady = true;
        }
        probeTries = tries;
        return probeVersion;
    }

    /** Adds every element's linear part to {@code p}, as over a step of {@code timeScale} seconds. */
    private void stampAtRest(SparseSystem p, double timeScale) {
        int base = nodeCount;
        Stamper into = new Stamper() {
            @Override
            public void stampMatrix(int row, int col, double x) {
                if (row > 0 && col > 0) {
                    p.add(row - 1, col - 1, x);
                }
            }

            @Override
            public void stampRightSide(int row, double x) {
            }

            @Override
            public int voltageSourceIndex(int vs) {
                return base + vs;
            }
        };
        Stamper discard = new Stamper() {
            @Override
            public void stampMatrix(int row, int col, double x) {
            }

            @Override
            public void stampRightSide(int row, double x) {
            }

            @Override
            public int voltageSourceIndex(int vs) {
                return base + vs;
            }
        };
        for (int n = 1; n < nodeCount; n++) {
            p.add(n - 1, n - 1, gmin);
        }
        try {
            for (Element e : solvedHere) {
                e.stamp(into, timeScale);
            }
        } finally {
            // stamping leaves step-size state in some elements (a capacitor's companion
            // resistance): put it back as the next step expects
            for (Element e : solvedHere) {
                e.stamp(discard, stampedDt);
            }
        }
    }

    /** The second half of {@link #drivingPointResistances}: the answers for the circuit as last prepared. */
    public double[] preparedDrivingPoints(int[] a, int[] b) {
        double[] out = new double[a.length];
        Arrays.fill(out, Double.NaN);
        if (!probeReady) {
            return out;
        }
        for (int k = 0; k < a.length; k++) {
            if (a[k] == b[k]) {
                out[k] = 0;
                continue;
            }
            double r = probe.across(a[k] - 1, b[k] - 1);
            out[k] = Double.isFinite(r) ? r : Double.NaN;
        }
        return out;
    }

    /**
     * Volts between nodes {@code c} and {@code d} for each ampere pushed into {@code a} and out of {@code b}, in the
     * circuit as last prepared (see {@link #prepareDrivingPoints}); NaN where it can't be told.
     */
    public double preparedTransfer(int a, int b, int c, int d) {
        if (!probeReady) {
            return Double.NaN;
        }
        double r = probe.transfer(a - 1, b - 1, c - 1, d - 1);
        return Double.isFinite(r) ? r : Double.NaN;
    }

    private boolean factor() {
        return sparse ? sparseSystem.factor() : LuDecomposition.factor(matrix, matrixSize, permute);
    }

    /**
     * The elements with something to do at one stage of a step, by kind: a loop over elements of one class runs
     * several times as fast as one that has to look at each what it is.
     */
    private record Stage(Element[] capacitors, Element[] transistors, Element[] fets, Element[] others) {
        Stage(Element[] all) {
            this(of(all, Capacitor.class), of(all, Bjt.class), of(all, Mosfet.class), Arrays.stream(all)
                .filter(e -> e.getClass() != Capacitor.class && e.getClass() != Bjt.class && e.getClass() != Mosfet.class)
                .toArray(Element[]::new));
        }

        private static Element[] of(Element[] all, Class<? extends Element> kind) {
            return Arrays.stream(all).filter(e -> e.getClass() == kind).toArray(Element[]::new);
        }
    }

    private static final Stage NOTHING = new Stage(new Element[0]);
    /** Who has something to do as a step starts, for its currents once it is solved, and as it ends. */
    private Stage starts = NOTHING, currents = NOTHING, ends = NOTHING;
    /** The bypassable elements, and room for those of them to evaluate again. */
    private Stage bending = NOTHING;
    private Element[] due = new Element[0];
    /** Who goes back when a step is given up, who tells of breakpoints, and who limits the step. */
    private Element[] rollingBack = new Element[0], breaking = new Element[0], limiting = new Element[0];
    private int stagesFor = -1;

    private void listStages() {
        starts = new Stage(Overrides.START_ITERATION.among(solvedHere));
        currents = new Stage(Overrides.CALCULATE_CURRENT.among(solvedHere));
        ends = new Stage(Overrides.STEP_FINISHED.among(solvedHere));
        rollingBack = Overrides.ROLLBACK.among(solvedHere);
        breaking = Overrides.NEXT_BREAKPOINT.among(solvedHere);
        limiting = solvedHere.stream().filter(e -> Overrides.MAX_STEP.by(e) || Overrides.MAX_STEP_UNTIL.by(e))
            .toArray(Element[]::new);
        stagesFor = solvedHere.size();
    }

    private void startIteration(double dt) {
        for (Element e : starts.capacitors) {
            e.startIteration(dt);
        }
        for (Element e : starts.transistors) {
            e.startIteration(dt);
        }
        for (Element e : starts.fets) {
            e.startIteration(dt);
        }
        for (Element e : starts.others) {
            e.startIteration(dt);
        }
    }

    private void calculateCurrents() {
        for (Element e : currents.capacitors) {
            e.calculateCurrent();
        }
        for (Element e : currents.transistors) {
            e.calculateCurrent();
        }
        for (Element e : currents.fets) {
            e.calculateCurrent();
        }
        for (Element e : currents.others) {
            e.calculateCurrent();
        }
    }

    /** Arrays over the elements that stepping uses; rebuilt when elements or nodes are added. */
    private void indexElements() {
        listStages();
        elementArray = solvedHere.toArray(new Element[0]);
        sourceElements = solvedHere.stream().filter((e) -> e.voltageSourceNumbers().length > 0).toArray(Element[]::new);
        bypassFlags = new boolean[elementArray.length];
        int fixed = 0;
        for (int i = 0; i < elementArray.length; i++) {
            bypassFlags[i] = elementArray[i].bypassable();
            fixed += bypassFlags[i] ? 0 : 1;
        }
        bending = new Stage(Arrays.stream(elementArray).filter(Element::bypassable).toArray(Element[]::new));
        due = new Element[elementArray.length - fixed];
        fixedElements = new int[fixed];
        for (int i = 0, k = 0; i < elementArray.length; i++) {
            if (!bypassFlags[i]) {
                fixedElements[k++] = i;
            }
        }
        long[] could = new long[elementArray.length + 63 >> 6];
        for (int i = 0; i < elementArray.length; i++) {
            could[i >> 6] |= bypassFlags[i] ? 1L << i : 0;
        }
        if (!Arrays.equals(bypassables, could) || markedVolts.length != nodeCount
            || heldRhs.length != matrixSize) {
            bypassables = could;
            stale = could.clone();
            markedVolts = new double[nodeCount];
            heldRhs = new double[matrixSize];
            heldStale = true;
        }
        // which bypassable elements sit on each node
        nodeElementStart = new int[nodeCount + 1];
        for (int i = 0; i < elementArray.length; i++) {
            if (bypassFlags[i]) {
                for (int k = 0; k < elementArray[i].allNodeCount(); k++) {
                    nodeElementStart[elementArray[i].node(k) + 1]++;
                }
            }
        }
        for (int i = 0; i < nodeCount; i++) {
            nodeElementStart[i + 1] += nodeElementStart[i];
        }
        int[] start = nodeElementStart;
        seenNodes = java.util.stream.IntStream.range(1, nodeCount).filter(i -> start[i] < start[i + 1]).toArray();
        nodeElements = new int[nodeElementStart[nodeCount]];
        int[] fill = Arrays.copyOf(nodeElementStart, nodeCount);
        for (int i = 0; i < elementArray.length; i++) {
            if (bypassFlags[i]) {
                for (int k = 0; k < elementArray[i].allNodeCount(); k++) {
                    nodeElements[fill[elementArray[i].node(k)]++] = i;
                }
            }
        }
    }

    private void build(double dt) {
        builds++;
        if (dirty) {
            changes++;
        }
        if (dirty || structureDirty || steadyRight.length != matrixSize) {
            buildSteady();
        } else if (sparse) {
            sparseSystem.restoreSteady(); // only the step has changed
        } else {
            for (int i = 0; i < matrixSize; i++) {
                System.arraycopy(steadyMatrix[i], 0, matrix[i], 0, matrixSize);
            }
        }
        System.arraycopy(steadyRight, 0, rightSide, 0, matrixSize);
        strayStamped = strayFor > 0 ? STRAY_FARADS / dt : 0;
        if (strayStamped > 0) {
            stampDiagonal(strayStamped);
        }
        for (Element e : steppedElements) {
            stampLinear(e, dt);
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
        stampedTrap = stepTrap;
        dirty = false;
        coefficientsChanged = false;
        structureDirty = false;
    }

    /** What of the matrix and the right-hand side doesn't depend on the step, and the elements whose part of it does. */
    private double[][] steadyMatrix;
    private double[] steadyRight = new double[0];
    private Element[] steppedElements = new Element[0];
    /** Linear elements, which put the same on the right-hand side at every iteration of a step, and the others. */
    private Element[] onceElements = new Element[0];
    private Element[] eachElements = new Element[0];
    /** The right-hand side of the step being solved with all that stays the same over it. */
    private double[] stepRight = new double[0];

    /** The first half of {@link #build}, for when an element has changed: lays the matrix out and stamps what no step changes. */
    private void buildSteady() {
        matrixSize = nodeCount - 1 + voltageSourceCount;
        sparse = matrixSize > sparseThreshold || gates != null;
        if (sparse && !structureDirty && sparseSystem.size() == matrixSize) {
            // same elements, new values (a switch flipped): keep the sparsity pattern and
            // its fill-reducing order
            sparseSystem.clearValues();
            matrix = null;
            origMatrix = null;
        } else if (sparse) {
            sparseSystem.reset(matrixSize, nodeCount - 1);
            if (gates != null) {
                for (int n : gates.nodes()) {
                    sparseSystem.pin(n - 1);
                }
            }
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

        nonLinear = gates != null; // (their transistors, though not in the matrix)
        followsSolution = false;
        List<Element> stepped = new ArrayList<>(), once = new ArrayList<>(), each = new ArrayList<>();
        for (Element e : solvedHere) {
            boolean bends = e.isNonLinear();
            nonLinear |= bends;
            followsSolution |= bends && !e.fixedInStep();
            if (bends || Overrides.DO_STEP.by(e)) {
                (bends ? each : once).add(e);
            }
            if (e.stampsStep()) {
                stepped.add(e);
            }
        }
        steppedElements = stepped.toArray(new Element[0]);
        onceElements = once.toArray(new Element[0]);
        eachElements = each.toArray(new Element[0]);
        if (structureDirty || elementArray.length != solvedHere.size()) {
            structures++;
            indexElements();
        }
        int bent = 0;
        int[] at = new int[fixedElements.length];
        for (int i : fixedElements) {
            if (elementArray[i].isNonLinear()) {
                at[bent++] = i;
            }
        }
        bentElements = Arrays.copyOf(at, bent);
        stampDiagonal(gmin);
        for (Element e : solvedHere) {
            if (!e.stampsStep()) {
                stampLinear(e, 0);
            }
        }
        if (sparse) {
            sparseSystem.saveSteady();
        } else {
            steadyMatrix = new double[matrixSize][];
            for (int i = 0; i < matrixSize; i++) {
                steadyMatrix[i] = matrix[i].clone();
            }
        }
        steadyRight = rightSide.clone();
        stepRight = new double[matrixSize];
    }

    private void stampDiagonal(double siemens) {
        stamper.guess = diagonalSlots;
        stamper.guessAt = 0;
        for (int n = 1; n < nodeCount; n++) {
            stamper.stampMatrix(n, n, siemens);
        }
        diagonalSlots = stamper.guess;
    }

    /** One element's linear part, for a step of {@code dt}. */
    private void stampLinear(Element e, double dt) {
        stamper.guess = e.linearSlots;
        stamper.guessAt = 0;
        e.stamp(stamper, dt);
        e.linearSlots = stamper.guess;
    }

    /** Where the matrix has its diagonal (see {@link Element#linearSlots}). */
    private int[] diagonalSlots = Element.NO_SLOTS;

    /** One element's part of an iteration, straight into the matrix. */
    private void evaluate(Element e) {
        stamper.guess = e.stepSlots;
        stamper.guessAt = 0;
        e.doStep(stamper, iteration);
        e.stepSlots = stamper.guess;
    }

    /** The stray capacitance at each node holds it to where the step found it. */
    private void holdStrays() {
        if (strayStamped > 0) {
            for (int n = 1; n < nodeCount; n++) {
                rightSide[n - 1] += strayStamped * lastGoodNodeVoltages[n];
            }
        }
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
        if (solved.length != matrixSize) {
            solved = new double[matrixSize];
        }
        System.arraycopy(x, 0, solved, 0, matrixSize);
        dispatchSourceCurrents(x);
        // element currents (and the state capacitors and inductors derive from them) are
        // worked out once the step has converged, not every iteration
        return true;
    }

    /** Hands each voltage source its current from a solution vector. */
    private void dispatchSourceCurrents(double[] x) {
        int vsBase = nodeCount - 1;
        for (Element e : sourceElements) {
            int[] vs = e.voltageSourceNumbers();
            for (int k = 0; k < vs.length; k++) {
                e.setVoltageSourceCurrent(k, x[vsBase + vs[k]]);
            }
        }
    }

    /**
     * A step that failed may have woken frozen nodes on its way to nowhere (Newton flung
     * about before giving up): they were quiet before it, so they go back to sleep for the
     * retry, which wakes again whatever it really moves.
     */
    private void unwake(boolean wasLatent) {
        if (wasLatent) {
            sparseSystem.restoreFrozen(frozenAtStart);
        }
    }

    private boolean[] frozenAtStart = new boolean[0];

    /** Keeps the solution as it stands (node voltages and source currents) for {@link #restoreLastGood}. */
    private void rememberLastGood() {
        System.arraycopy(nodeVoltages, 0, lastGoodNodeVoltages, 0, nodeCount);
        if (lastGoodSolved.length != matrixSize) {
            lastGoodSolved = new double[matrixSize];
        }
        solvedBefore = solved.length == matrixSize;
        if (solvedBefore) {
            System.arraycopy(solved, 0, lastGoodSolved, 0, matrixSize);
        }
    }

    /** Whether {@link #lastGoodSolved} holds a solution (not before the first step after a rebuild). */
    private boolean solvedBefore;

    /**
     * Puts back the solution the abandoned step started from: node voltages, source currents
     * (step control watches the inductive ones among them) and what elements made of them.
     */
    private void restoreLastGood() {
        System.arraycopy(lastGoodNodeVoltages, 0, nodeVoltages, 0, nodeCount);
        if (solvedBefore && solved.length == matrixSize) {
            System.arraycopy(lastGoodSolved, 0, solved, 0, matrixSize);
            dispatchSourceCurrents(solved);
        } else {
            solved = new double[0]; // the very first step failed: there is nothing to go back to
        }
        calculateCurrents();
        for (Element e : rollingBack) {
            e.rollback();
        }
    }

    private final class StamperImpl implements Stamper {
        boolean matrixLocked;
        /** The element whose stamps are being kept (see {@link #reevaluate}), and how many it has made. */
        Element recording;
        int stamps;
        int rights;
        /** Whether it took out a stamp so large that it leaves a trace. */
        boolean loud;
        /** The slots that the element now stamping used the last time, in order, and how far along it is. */
        int[] guess = Element.NO_SLOTS;
        int guessAt;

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
                if (recording != null) {
                    record(recording, row - 1, col - 1, x);
                } else if (sparse) {
                    int k = guessAt++;
                    if (k >= guess.length) {
                        guess = Arrays.copyOf(guess, Math.max(4, 2 * k));
                    }
                    int slot = guess[k];
                    if (!sparseSystem.slotIs(slot, row - 1, col - 1)) {
                        guess[k] = slot = sparseSystem.slotAt(row - 1, col - 1);
                    }
                    sparseSystem.addAt(slot, x);
                } else {
                    matrix[row - 1][col - 1] += x;
                }
            }
        }

        private final double[] nine = new double[9];

        @Override
        public void stampThree(int a, int b, int c, double aa, double ab, double ac, double ba, double bb, double bc,
                               double ca, double cb, double cc) {
            Element e = recording;
            if (e == null || stamps > 0) {
                Stamper.super.stampThree(a, b, c, aa, ab, ac, ba, bb, bc, ca, cb, cc);
                return;
            }
            // (every stamp of a transistor is a sum of these, and none is larger than all of them)
            double size = Math.abs(aa) + Math.abs(bb) + Math.abs(cc);
            if (!Double.isFinite(size)) {
                throw new IllegalArgumentException("non-finite matrix stamp of " + e);
            }
            loud |= !(e.bypassSize < LOUD);
            e.bypassSize = size;
            if (e.bypassStamps == 0 || e.bypassWhich == null) {
                Stamper.super.stampThree(a, b, c, aa, ab, ac, ba, bb, bc, ca, cb, cc);
                e.bypassWhich = which(a > 0, b > 0, c > 0);
                return;
            }
            double[] g = nine;
            g[0] = aa;
            g[1] = ab;
            g[2] = ac;
            g[3] = ba;
            g[4] = bb;
            g[5] = bc;
            g[6] = ca;
            g[7] = cb;
            g[8] = cc;
            stamps = e.bypassStamps;
            sparseSystem.replaceHeld(e.bypassSlots, e.bypassValues, stamps, g, e.bypassWhich);
        }

        @Override
        public void stampBlock(int[] nodes, double[] block, int[] which) {
            Element e = recording;
            if (e == null || stamps > 0) {
                Stamper.super.stampBlock(nodes, block, which);
                return;
            }
            double size = 0;
            for (int k = 0; k < block.length; k += nodes.length + 1) {
                size += Math.abs(block[k]);
            }
            if (!Double.isFinite(size)) {
                throw new IllegalArgumentException("non-finite matrix stamp of " + e);
            }
            loud |= !(e.bypassSize < LOUD);
            e.bypassSize = size;
            if (e.bypassStamps != which.length || e.bypassWhich != which) {
                Stamper.super.stampBlock(nodes, block, which);
                e.bypassWhich = which;
                return;
            }
            stamps = which.length;
            sparseSystem.replaceHeld(e.bypassSlots, e.bypassValues, stamps, block, which);
        }

        private static int[] which(boolean a, boolean b, boolean c) {
            boolean[] there = {a, b, c};
            return java.util.stream.IntStream.range(0, 9).filter(k -> there[k / 3] && there[k % 3]).toArray();
        }

        /**
         * A stamp of an element whose stamps are kept, in the place of the one it made there last. An element
         * stamps the same positions in the same order every time: the slot it used last time at this point is
         * a check, not a hash lookup, away.
         */
        private void record(Element e, int row, int col, double x) {
            int k = stamps++;
            if (k < e.bypassStamps && sparseSystem.slotIs(e.bypassSlots[k], row, col)) {
                double was = e.bypassValues[k];
                // a junction guessed far past its knee stamps so much that taking it out again
                // leaves a rounding error to be reckoned with, or no number at all
                loud |= !(Math.abs(was) < LOUD);
                sparseSystem.addHeld(e.bypassSlots[k], x - was);
                e.bypassValues[k] = x;
                return;
            }
            takeOut(e, k);
            if (k == e.bypassSlots.length) {
                e.bypassSlots = Arrays.copyOf(e.bypassSlots, 2 * k);
                e.bypassValues = Arrays.copyOf(e.bypassValues, 2 * k);
            }
            int slot = sparseSystem.slotAt(row, col);
            sparseSystem.addHeld(slot, x);
            e.bypassSlots[k] = slot;
            e.bypassValues[k] = x;
            e.bypassStamps = k + 1;
        }

        /** Takes the stamps an element made the last time, from the {@code from}th on, out of the matrix. */
        void takeOut(Element e, int from) {
            for (int k = from; k < e.bypassStamps; k++) {
                loud |= !(Math.abs(e.bypassValues[k]) < LOUD);
                sparseSystem.addHeld(e.bypassSlots[k], -e.bypassValues[k]);
            }
            e.bypassStamps = Math.min(e.bypassStamps, from);
        }

        void takeOutRight(Element e, int from) {
            for (int k = from; k < e.bypassRhsCount; k++) {
                heldRhs[e.bypassRows[k]] -= e.bypassRhs[k];
            }
            e.bypassRhsCount = Math.min(e.bypassRhsCount, from);
        }

        @Override
        public void stampRightSide(int row, double x) {
            if (row > 0) {
                if (recording == null) {
                    rightSide[row - 1] += x;
                } else {
                    recordRight(recording, row - 1, x);
                }
            }
        }

        private void recordRight(Element e, int row, double x) {
            int k = rights++;
            if (k < e.bypassRhsCount && e.bypassRows[k] == row) {
                heldRhs[row] += x - e.bypassRhs[k];
                e.bypassRhs[k] = x;
                return;
            }
            takeOutRight(e, k);
            if (k == e.bypassRows.length) {
                e.bypassRows = Arrays.copyOf(e.bypassRows, 2 * k);
                e.bypassRhs = Arrays.copyOf(e.bypassRhs, 2 * k);
            }
            heldRhs[row] += x;
            e.bypassRows[k] = row;
            e.bypassRhs[k] = x;
            e.bypassRhsCount = k + 1;
        }

        @Override
        public int voltageSourceIndex(int vs) {
            return nodeCount + vs;
        }
    }
}
