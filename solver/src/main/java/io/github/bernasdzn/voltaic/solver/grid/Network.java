package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.AdvanceResult;
import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.StepResult;
import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.element.Coils;
import io.github.bernasdzn.voltaic.solver.element.CompliantCurrentSource;
import io.github.bernasdzn.voltaic.solver.element.PlaybackSource;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.lockstep.Share;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * One electrically connected group of devices and wires, solved as a single circuit
 * in the time domain. There is no separate AC solver: an alternator is a sine-wave EMF
 * behind its reactance, a transformer is coupled windings on an iron core, a rectifier
 * is diodes, and they all share one network with batteries, dynamos and DC loads.
 *
 * <p>Each game tick the circuit {@linkplain Circuit#advance advances} by the tick's
 * length in as many sub-steps as accuracy needs (tens per tick while a 50&nbsp;Hz wave
 * runs, one while a DC network rests), integrating with the trapezoidal rule, reusing
 * its matrix factorization while the step size holds, and stopping at the
 * {@linkplain ElectricalGrid#setBudgetNanos time budget}. If a network cannot keep up,
 * its simulated time falls behind the game's: it {@linkplain #isRunningSlow runs slow}
 * rather than switching to a cruder model.
 *
 * <p>Instruments read {@link Signal}s: mean, true RMS, peak and the fundamental's phasor
 * of every sub-step over the last tick.
 */
public final class Network {
    public enum Kind {
        /** No running alternator: direct current (which may still ripple or ring). */
        DC,
        /** At least one machine sets an alternating frequency. */
        AC
    }

    /** Sub-steps never shorter than this. */
    static final double MIN_STEP = 1e-7;
    /** Sub-step after a switch or a kink. */
    static final double RESTART_STEP = 2e-5;

    private final List<Device> devices;
    private final List<Connection> connections;
    private final Map<Terminal, Integer> nodes = new HashMap<>();
    private double timeOffset;
    private Kind kind = Kind.DC;
    private Circuit circuit;
    private double frequency;
    private double referencePhase;
    private final Metering metering = new Metering();
    private SignalBank signals;
    private final List<PowerMeter> powerMeters = new ArrayList<>();
    private final Map<Long, Signal[]> portSignals = new HashMap<>();
    private Signal[] nodeSignals = new Signal[0];
    private final List<Device> samplers = new ArrayList<>();
    private final List<Tap> taps = new ArrayList<>();
    private final List<Device> onlookers = new ArrayList<>();
    private boolean building;
    private boolean bounded;
    private final List<PlaybackSource> swings = new ArrayList<>();

    private StepResult lastResult;
    private AdvanceResult lastAdvance;
    private long lastSolveNanos;
    private double speed = 1;
    private boolean paused;

    Network(List<Device> devices, List<Connection> connections, double timeOffset) {
        this.devices = devices;
        this.connections = connections;
        this.timeOffset = timeOffset;
    }

    void build() {
        circuit = new Circuit();
        circuit.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        circuit.setJacobianReuse(true);
        // insulation leakage, a gigohm from every node to earth: real, and it gives
        // floating parts of a network (a transformer's secondary) a reference. The ground
        // node IS the earth: earth electrodes connect to it through their soil, and as
        // networks only ever meet there, each one is still solved on its own exactly
        circuit.setGmin(1e-9);
        circuit.setStepTolerance(0.05, 0.005);
        nodes.clear();
        signals = new SignalBank(circuit);
        powerMeters.clear();
        portSignals.clear();
        samplers.clear();
        onlookers.clear();
        for (Device d : devices) {
            d.network = this;
        }
        // every terminal gets its node first, so linked devices can reach each other's
        for (Device d : devices) {
            for (int i = 0; i < d.allTerminals(); i++) {
                nodes.put(new Terminal(d.id(), i), circuit.addNode());
            }
        }
        building = true;
        try {
            for (Device d : devices) {
                d.build(circuit, nodesOf(d));
                if (d.samplesSubSteps()) {
                    samplers.add(d);
                }
                if (d.looksAtNetwork()) {
                    onlookers.add(d);
                }
            }
            // the network's earth electrodes share one body of soil
            List<EarthElectrodeDevice> electrodes = new ArrayList<>();
            for (Device d : devices) {
                if (d instanceof EarthElectrodeDevice e) {
                    electrodes.add(e);
                }
            }
            EarthElectrodeDevice.joinSoil(circuit, electrodes);
            // machine frames, and the insulation between their windings and them
            for (Device d : devices) {
                if (d.frame() != null) {
                    d.frame().build(this, circuit, nodesOf(d), nodes.get(new Terminal(d.id(), d.frameTerminal())));
                }
            }
        } finally {
            building = false;
        }
        for (Connection c : connections) {
            Wire w = circuit.add(new Wire(nodes.get(c.a()), nodes.get(c.b()), c.gauge(), c.length()));
            if (c.flaw() > 0) {
                w.setFlaw(c.flaw());
            }
            w.setTemperatureC(c.temperatureC);
            c.element = w;
            c.network = this;
            c.signal = signals.through(w, nodes.get(c.a()), nodes.get(c.b()));
        }
        for (Device d : devices) {
            d.wiresBuilt(circuit);
        }
        keepFaintAwake();
        // every terminal's voltage, and every port's, for meters, goggles and phasors
        nodeSignals = new Signal[circuit.nodeCount()];
        for (int node : new java.util.TreeSet<>(nodes.values())) {
            nodeSignals[node] = signals.between(node, 0);
        }
        for (Device d : devices) {
            Signal[] ports = new Signal[d.portCount()];
            for (int p = 0; p < ports.length; p++) {
                int pos = nodes.get(new Terminal(d.id(), d.positiveTerminal(p)));
                int neg = nodes.get(new Terminal(d.id(), d.negativeTerminal(p)));
                ports[p] = signals.between(pos, neg);
            }
            portSignals.put(d.id(), ports);
        }
        signals.seal();
        circuit.addStepListener(this::subStep);
        coils = Coils.in(circuit);
        for (var e : circuit.elements()) {
            if (e instanceof PlaybackSource p) {
                told.set(p.farNode());
                swings.add(p);
            } else if (e instanceof CompliantCurrentSource s) {
                compliance += s.compliance();
            }
        }
        kind = Kind.DC;
        for (Device d : devices) {
            if (!Double.isNaN(d.sourceFrequency())) {
                kind = Kind.AC;
            }
        }
    }

    /** Follows the wires from every {@linkplain Device#isFaint faint} terminal, on through what only joins them. */
    private void keepFaintAwake() {
        java.util.ArrayDeque<Terminal> open = new java.util.ArrayDeque<>();
        java.util.Set<Terminal> seen = new java.util.HashSet<>();
        Map<Long, Device> byId = new HashMap<>();
        for (Device d : devices) {
            byId.put(d.id(), d);
            for (int i = 0; i < d.terminalCount(); i++) {
                Terminal t = new Terminal(d.id(), i);
                if (d.isFaint(i) && seen.add(t)) {
                    open.add(t);
                }
            }
        }
        while (!open.isEmpty()) {
            Terminal t = open.remove();
            circuit.keepAwake(nodes.get(t));
            List<Terminal> next = new ArrayList<>();
            if (byId.get(t.device()) instanceof io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice s) {
                for (int i = 0; i < s.terminalCount(); i++) {
                    next.add(new Terminal(s.id(), i));
                }
            }
            for (Connection c : connections) {
                if (c.a().equals(t)) {
                    next.add(c.b());
                } else if (c.b().equals(t)) {
                    next.add(c.a());
                }
            }
            for (Terminal n : next) {
                if (seen.add(n)) {
                    open.add(n);
                }
            }
        }
    }

    int[] nodesOf(Device d) {
        int[] tn = new int[d.terminalCount()];
        for (int i = 0; i < tn.length; i++) {
            Integer n = nodes.get(new Terminal(d.id(), i));
            if (n == null) {
                throw new IllegalArgumentException("device " + d.id() + " is not in this network");
            }
            tn[i] = n;
        }
        return tn;
    }

    /** A measured quantity; devices make theirs while they build. */
    Signal newSignal(DoubleSupplier source) {
        return signals.of(source);
    }

    /** The product of two of them, moment by moment. */
    Signal newProduct(Signal a, Signal b) {
        return signals.product(a, b);
    }

    PowerMeter newPowerMeter(DoubleSupplier v, DoubleSupplier i) {
        PowerMeter m = new PowerMeter(this, metering, v, i);
        powerMeters.add(m);
        return m;
    }

    boolean isBuilding() {
        return building;
    }

    void attach(Tap tap) {
        Integer a = nodes.get(tap.a());
        tap.network = this;
        tap.nodeA = a == null ? -1 : a;
        if (tap.kind() == Tap.Kind.VOLTAGE) {
            Integer b = nodes.get(tap.b());
            tap.nodeB = b == null ? -1 : b;
        } else {
            List<Connection> in = new ArrayList<>(), out = new ArrayList<>();
            for (Connection c : connections) {
                if (c.b().equals(tap.a())) {
                    in.add(c);
                }
                if (c.a().equals(tap.a())) {
                    out.add(c);
                }
            }
            tap.into = in.toArray(new Connection[0]);
            tap.outOf = out.toArray(new Connection[0]);
        }
        boolean ok = tap.nodeA >= 0 && (tap.kind() == Tap.Kind.CURRENT || tap.nodeB >= 0);
        if (ok) {
            taps.add(tap);
        }
    }

    void detach(Tap tap) {
        taps.remove(tap);
    }

    private void subStep(double time, double dt) {
        metering.sample(time, dt);
        signals.sample(metering);
        double t = timeOffset + time;
        for (Device d : samplers) {
            d.subStep(t, dt);
        }
        for (Tap tap : taps) {
            tap.sample(t, this);
        }
    }

    /** Whether this network stands still: the grid passes it over, its state kept as it is. */
    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    private final Share share = new Share();

    /** What it takes of each tick's time for solving. */
    Share share() {
        return share;
    }

    /** A tick whose time for solving was spent before this network's turn: it falls behind the game by that. */
    void sitOut(double dt) {
        speed -= speed * 0.2;
        lastAdvance = new AdvanceResult(0, 0, 0, 0, true);
        lastSolveNanos = 0;
        share.none();
    }

    /** Whether it had no time to run last tick, or not for a single step: with some, it would go on. */
    public boolean satOut() {
        return lastAdvance != null && lastAdvance.ok() && !(lastAdvance.covered() > 0);
    }

    /** A tick this network stood still. Its clock keeps up with the others', for the scopes. */
    void skip(double dt) {
        timeOffset += dt;
    }

    void step(double dt, long budgetNanos) {
        long t0 = System.nanoTime();
        if (!bounded) {
            circuit.setStepBounds(MIN_STEP, dt, RESTART_STEP);
            bounded = true;
        }
        double sum = 0, weight = 0;
        for (Device d : devices) {
            double f = d.sourceFrequency();
            if (!Double.isNaN(f)) {
                double w = Math.max(1e-9, d.frequencyWeight());
                sum += f * w;
                weight += w;
            }
        }
        frequency = weight > 0 ? Math.max(0, sum / weight) : 0;
        for (Device d : devices) {
            d.beforeStep(dt);
            if (d.frame() != null) {
                d.frame().beforeStep(dt);
            }
        }
        for (Connection c : connections) {
            c.element.followTemperature();
        }
        // steps of the tick over powers of two tile every tick exactly. But while boards pass sound through, a step is to
        // end where a sample does: a straight line between two steps that don't takes off the treble (half of it at
        // 1600 Hz, from one board to the next)
        boolean sound = false;
        for (PlaybackSource p : swings) {
            sound |= p.isSampled();
        }
        for (Device d : devices) {
            sound |= d.carriesSound();
        }
        circuit.setStepLadder(sound ? 1.0 / PlaybackSource.RATE : dt);
        metering.begin(frequency, referencePhase, circuit.time());
        signals.begin();
        AdvanceResult r = circuit.advance(dt, t0 + budgetNanos);
        lastAdvance = r;
        referencePhase = metering.finish(circuit.time());
        signals.finish(metering);
        for (PowerMeter m : powerMeters) {
            m.finish();
        }
        lastResult = new StepResult(r.ok() ? StepResult.Status.OK : StepResult.Status.NOT_CONVERGED, r.iterations());
        measureHeld();
        double covered = r.covered();
        lastCovered = covered > 0 ? covered : lastCovered;
        speed += (covered / dt - speed) * 0.2;
        for (Tap tap : taps) {
            tap.setLive(true);
        }
        if (covered > 0) {
            for (Device d : devices) {
                d.afterStep(covered);
                if (d.frame() != null) {
                    d.frame().afterStep(covered);
                }
            }
            for (Connection c : connections) {
                c.current = c.signal.reading();
                c.temperatureC = c.element.temperatureC();
            }
        }
        for (Device d : onlookers) {
            d.lookAtNetwork();
        }
        lastSolveNanos = System.nanoTime() - t0;
        share.took(lastSolveNanos, covered / dt);
    }

    /** DC, or AC when a machine sets a frequency. */
    public Kind kind() {
        return kind;
    }

    public boolean isAc() {
        return kind == Kind.AC;
    }

    /** Electrical frequency of the network's machines at the last solve, in hertz (0 on DC). */
    public double frequency() {
        return frequency;
    }

    /** Whether a scope or another tap reads it. */
    public boolean tapped() {
        return !taps.isEmpty();
    }

    public List<Device> devices() {
        return Collections.unmodifiableList(devices);
    }

    public List<Connection> connections() {
        return Collections.unmodifiableList(connections);
    }

    /** Result of the last tick's solve, or null if it hasn't stepped yet. */
    public StepResult lastResult() {
        return lastResult;
    }

    /** The last tick's sub-steps, Newton iterations and how much time they covered. */
    public AdvanceResult lastAdvance() {
        return lastAdvance;
    }

    public long lastSolveNanos() {
        return lastSolveNanos;
    }

    /**
     * Simulated time per game time, smoothed over a few ticks: 1 when the network keeps
     * up, less when its solve runs out of budget.
     */
    public double simulationSpeed() {
        return Math.min(1, speed);
    }

    /** Whether the network's simulated time is falling behind the game's. */
    public boolean isRunningSlow() {
        return speed < 0.98;
    }

    /** Sub-steps the last tick took. */
    public int subSteps() {
        return lastAdvance == null ? 0 : lastAdvance.steps();
    }

    /** Times the matrix was stamped afresh since the network was built. */
    public long matrixBuilds() {
        return circuit.matrixBuilds();
    }

    /** Matrix factorizations since the network was built (fewer is cheaper). */
    public long factorizations() {
        return circuit == null ? 0 : circuit.reusingFactorizations();
    }

    /** Number of circuit nodes, including internal ones. */
    public int nodeCount() {
        return circuit != null ? circuit.nodeCount() : 0;
    }

    /** Simulated time of this network, seconds, on the grid's clock. */
    public double time() {
        return timeOffset + (circuit == null ? 0 : circuit.time());
    }

    double nodeVoltage(int node) {
        return node < 0 ? 0 : circuit.nodeVoltage(node);
    }

    /** Voltage of a terminal at the end of the last sub-step, relative to the network's reference. */
    public double instantVoltage(Device device, int terminal) {
        return circuit.nodeVoltage(nodeOf(device, terminal));
    }

    /** Mean voltage of a terminal over the last tick, relative to the network's reference. */
    public double voltage(Device device, int terminal) {
        Signal s = nodeSignals[nodeOf(device, terminal)];
        return s == null ? 0 : s.mean();
    }

    /**
     * The furthest from the network's ground anything in it could hold a node, as it stood over
     * the last tick: the highest any terminal went, any inner node of a device now (a battery's
     * EMF behind its resistance), the compliance of a current source. What the boards on it
     * say they would hold is not counted: they say it from what they were told of this
     * network, and two boards wired together would talk each other up on it.
     */
    public double mostHeld() {
        return mostHeld;
    }

    /** Whether anything in the network can kick a node past what it holds (see {@link Coils}). */
    public boolean hasCoils() {
        return coils;
    }

    private double mostHeld;
    private boolean coils;
    /** Nodes that stand at what the other side of a board's pin says, not at a voltage of the network. */
    private final java.util.BitSet told = new java.util.BitSet();
    private double compliance;

    private void measureHeld() {
        double most = highestPeak();
        for (int n = 1; n < circuit.nodeCount(); n++) {
            if (!told.get(n)) {
                most = Math.max(most, Math.abs(circuit.nodeVoltage(n)));
            }
        }
        mostHeld = most + compliance;
    }

    /** Largest instantaneous magnitude of any node's voltage (from the network's ground) during the last tick. */
    public double highestPeak() {
        double most = 0;
        for (Signal s : nodeSignals) {
            if (s != null) {
                most = Math.max(most, s.peak());
            }
        }
        return most;
    }

    /** Largest instantaneous magnitude of a terminal's voltage (from the network's ground) during the last tick. */
    public double peakVoltage(Device device, int terminal) {
        Signal s = nodeSignals[nodeOf(device, terminal)];
        return s == null ? 0 : s.peak();
    }

    /**
     * Voltage of a terminal as a phasor: the fundamental (RMS, against the network's
     * reference phase) on AC, the mean as a real number on DC.
     */
    public Complex phasor(Device device, int terminal) {
        Signal s = nodeSignals[nodeOf(device, terminal)];
        if (s == null) {
            return Complex.ZERO;
        }
        return s.measuredAc() ? s.fundamental() : Complex.real(s.mean());
    }

    /** The measured voltage across one of a device's ports over the last tick. */
    public Signal portSignal(Device device, int port) {
        Signal[] ports = portSignals.get(device.id());
        return ports == null || port < 0 || port >= ports.length ? null : ports[port];
    }

    /**
     * What a multimeter across two terminals reads: the signed mean when the voltage is
     * steady, the true RMS when it alternates.
     */
    public double voltageBetween(Device device, int a, int b) {
        for (int p = 0; p < device.portCount(); p++) {
            if (device.positiveTerminal(p) == a && device.negativeTerminal(p) == b) {
                return portSignal(device, p).reading();
            }
        }
        return between(device, a, device, b).reading();
    }

    /** The voltage between two points over the last tick: its steady part and the RMS of its alternating part. */
    public record Between(double mean, double ac) {
        public boolean alternates() {
            return !(ac < 0.5 * Math.abs(mean));
        }

        /** What a multimeter shows: the signed mean when it is steady, the true RMS when it alternates. */
        public double reading() {
            return alternates() ? Math.sqrt(mean * mean + ac * ac) : mean;
        }
    }

    /** The voltage from terminal {@code b} of one device of this network to terminal {@code a} of another. */
    public Between between(Device da, int a, Device db, int b) {
        Signal sa = nodeSignals[nodeOf(da, a)], sb = nodeSignals[nodeOf(db, b)];
        return new Between(sa.mean() - sb.mean(), sa.fundamental().minus(sb.fundamental()).abs());
    }

    /**
     * Driving-point resistance between each pair of a device's terminals
     * ({@code a[k]}, {@code b[k]}), with the network's sources at rest and reactive
     * parts counted over {@code timeScale} seconds; NaN where it can't be told (see
     * {@link Circuit#drivingPointResistances}). Call between ticks.
     */
    public double[] drivingPointResistances(Device device, int[] a, int[] b, double timeScale) {
        int[] na = new int[a.length], nb = new int[b.length];
        for (int k = 0; k < a.length; k++) {
            na[k] = Math.max(0, nodeOf(device, a[k]));
            nb[k] = Math.max(0, nodeOf(device, b[k]));
        }
        if (circuit == null) {
            double[] out = new double[a.length];
            java.util.Arrays.fill(out, Double.NaN);
            return out;
        }
        return circuit.drivingPointResistances(na, nb, timeScale);
    }

    /**
     * Looks at the network once for all the devices that will ask {@link #preparedDrivingPoints}
     * before anything on it changes. A network with forty boards was factored forty times a tick,
     * most of a server's time.
     */
    public void prepareDrivingPoints(double timeScale) {
        if (circuit != null) {
            drivingPoints = circuit.prepareDrivingPoints(timeScale);
        }
    }

    private long drivingPoints;

    /**
     * How long it ran in the last tick that it ran in, and so will about next time: {@code tick}, unless it
     * is behind. That is the time scale to look at it with for whoever goes by what flowed then.
     */
    public double timeCovered(double tick) {
        return lastCovered > 0 && Math.abs(lastCovered - tick) > 0.01 * tick ? lastCovered : tick;
    }

    private double lastCovered;

    /** Stays the same from one {@link #prepareDrivingPoints} to the next while the answers would. */
    public long drivingPointsVersion() {
        return drivingPoints;
    }

    /** {@link #drivingPointResistances} of the network as it was last prepared. */
    public double[] preparedDrivingPoints(Device device, int[] a, int[] b) {
        double[] out = new double[a.length];
        java.util.Arrays.fill(out, Double.NaN);
        if (circuit == null) {
            return out;
        }
        int[] na = new int[a.length], nb = new int[b.length];
        for (int k = 0; k < a.length; k++) {
            na[k] = Math.max(0, nodeOf(device, a[k]));
            nb[k] = Math.max(0, nodeOf(device, b[k]));
        }
        return circuit.preparedDrivingPoints(na, nb);
    }

    /**
     * Volts across {@code port} of device {@code to} for each ampere pushed through {@code fromPort} of {@code from}, in
     * the network as it was last {@linkplain #prepareDrivingPoints prepared}: how a signal gets from one to the other
     * over whatever wires, switches and other sockets there are. NaN where it can't be told.
     */
    public double preparedTransfer(Device from, int fromPort, Device to, int toPort) {
        return circuit == null ? Double.NaN : circuit.preparedTransfer(
            Math.max(0, nodeOf(from, from.positiveTerminal(fromPort))), Math.max(0, nodeOf(from, from.negativeTerminal(fromPort))),
            Math.max(0, nodeOf(to, to.positiveTerminal(toPort))), Math.max(0, nodeOf(to, to.negativeTerminal(toPort))));
    }

    /** Mean voltage across a device's port over the last tick, or NaN if it wasn't measured. */
    public double meanPortVoltage(Device device, int port) {
        Signal s = portSignal(device, port);
        return s == null ? Double.NaN : s.mean();
    }

    private int nodeOf(Device device, int terminal) {
        Integer node = nodes.get(new Terminal(device.id(), terminal));
        if (node == null) {
            throw new IllegalArgumentException("terminal not in this network");
        }
        return node;
    }
}
