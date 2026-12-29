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
package io.github.bernasdzn.voltaic.solver.surge;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;
import io.github.bernasdzn.voltaic.solver.StepResult;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;
import io.github.bernasdzn.voltaic.solver.element.Varistor;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a lightning stroke does to the networks it hits or passes near, solved as a circuit of
 * its own over the fraction of a millisecond it lasts.
 *
 * <p>The grid's circuits are made for what goes on in a line at work: in them a wire is a
 * resistance and a machine's casing something the current leaves alone. To a surge a wire is
 * above all an inductance, a winding a wall, and insulation the way through. So here the same
 * devices and wires are built from what they are to a current that climbs by thousands of amps
 * in a microsecond (see {@link SurgeBodies}): each wire has its inductance and its capacitance to
 * the ground below, each casing the insulation between it and the terminals, each stake soil that
 * sparks. Nothing decides beforehand what burns: the stroke's current finds its way to earth, and
 * whatever insulation it finds too weak on the way gives.
 *
 * <p>Two things can drive it. A stroke {@linkplain #strike into a terminal} puts its whole
 * current there. A stroke nearby {@linkplain #induce lifts} the open wires around it by its
 * field, tens of thousands of volts with little behind them: enough for a transistor, seldom
 * for a motor.
 *
 * <p>Make one, add the networks and what happens to them while the grid stands still,
 * {@link #run} it anywhere, then have {@link SurgeDamage} put the outcome on the grid, when that
 * stands still again.
 */
public final class Surge {
    /** What the air between two things in the open stands, volts per metre. */
    public static final double AIR = 500e3;
    /** Speed of light, m/s. */
    private static final double C = 299_792_458;
    /** Height above ground a wire inside a building counts as having, m. */
    private static final double INDOORS = 1;
    /** Length of the shortest lead there is, m. */
    private static final double SHORTEST = 0.1;
    /** Length up to which a wire counts as a lead between things mounted side by side, m. */
    private static final double NEXT_TO = 2;
    /** Capacitance to its surroundings that any terminal has, farads. */
    private static final double STRAY = 20e-12;

    final Circuit circuit = new Circuit();
    private final Stroke stroke;
    private final Map<Terminal, Integer> nodes = new HashMap<>();
    private final Map<Integer, Double> farads = new HashMap<>();
    /** Volts times farads that the stroke's field would lift each node's charge by. */
    private final Map<Integer, Double> lifted = new HashMap<>();
    private final Set<Terminal> wired = new HashSet<>();
    private final List<WireRun> wires = new ArrayList<>();
    private final Map<Connection, Double> heights = new HashMap<>();
    private final List<Network> networks = new ArrayList<>();
    private boolean direct;
    private int struck = -1;
    private Terminal watched;
    private final List<double[]> trace = new ArrayList<>();
    final SurgeBodies bodies = new SurgeBodies(this);

    public Surge(Stroke stroke) {
        this.stroke = stroke;
        circuit.setGmin(1e-9);
        circuit.setMaxIterations(200);
    }

    public Stroke stroke() {
        return stroke;
    }

    // ---- what there is ------------------------------------------------------------

    /**
     * Takes a network in, as its devices are now. {@code footings}: ohms to earth, for a surge,
     * through what a device without a frame of its own stands on or hangs on.
     */
    public void add(Network n, java.util.function.ToDoubleFunction<Device> footings) {
        networks.add(n);
        for (Connection c : n.connections()) {
            wired.add(c.a());
            wired.add(c.b());
        }
        for (Device d : n.devices()) {
            bodies.build(d, footings.applyAsDouble(d));
        }
    }

    public List<Network> networks() {
        return networks;
    }

    public boolean has(Network n) {
        return networks.contains(n);
    }

    boolean isWired(Terminal t) {
        return wired.contains(t);
    }

    int node(Terminal t) {
        Integer n = nodes.get(t);
        if (n == null) {
            n = circuit.addNode();
            nodes.put(t, n);
            capacitance(n, STRAY);
        }
        return n;
    }

    int inner() {
        int n = circuit.addNode();
        capacitance(n, STRAY);
        return n;
    }

    void capacitance(int node, double f) {
        farads.merge(node, f, Double::sum);
    }

    // ---- what the stroke does -----------------------------------------------------------

    /** The stroke hits terminal {@code t}: its current goes in there. */
    public void strike(Terminal t) {
        struck(node(t));
    }

    /** The stroke hits a wire, {@code along} (0 to 1) of the way from its end a: its current parts there. */
    public void strike(Connection c, double along) {
        if (along <= 0 || along >= 1) {
            strike(along <= 0 ? c.a() : c.b());
            return;
        }
        int n = inner();
        split.put(c, new double[] {n, along});
        struck(n);
    }

    private final Map<Connection, double[]> split = new HashMap<>();

    /**
     * The stroke hits the ground, a tree or a rod with no wire on it, whose way into the earth
     * measures {@code ohms} in soil of {@code resistivity}, once it has jumped the {@code metres}
     * of wall, wood or air that keep what is struck from the ground.
     */
    public void strikeEarth(double ohms, double resistivity, double metres) {
        int n = inner(), ground = n;
        if (metres > 0) {
            ground = inner();
            bodies.airGap(n, ground, metres);
        }
        circuit.add(new GroundPath(ground, ohms, resistivity));
        struck(n);
    }

    private void struck(int node) {
        if (struck >= 0) {
            throw new IllegalStateException("a stroke comes down in one place");
        }
        struck = node;
        direct = true;
        circuit.add(new Channel(node));
    }

    /**
     * {@code metres} of a wire run in the open, {@code height} metres over the ground, with the stroke
     * {@code distance} metres away: its field lifts that much of it.
     */
    public void induce(Connection c, double height, double metres, double distance) {
        heights.put(c, Math.max(INDOORS, height));
        double volts = stroke.inducedVolts(height, distance);
        double charge = volts * capacitancePerMetre(c, height) * Math.min(metres, c.length());
        lifted.merge(node(c.a()), charge / 2, Double::sum);
        lifted.merge(node(c.b()), charge / 2, Double::sum);
    }

    /** {@code metres} of air between two terminals, that a spark may jump. */
    public void air(Terminal a, Terminal b, double metres) {
        bodies.airGap(node(a), node(b), a, b, metres);
    }

    /** The same between what is struck and a terminal of something else. */
    public void airFromStroke(Terminal b, double metres) {
        bodies.airGap(struck, node(b), null, b, metres);
    }

    /** Has {@link Outcome#trace} tell the voltage of terminal {@code t} over time. */
    public void watch(Terminal t) {
        watched = t;
        node(t);
    }

    // ---- wires --------------------------------------------------------------------------

    private static double radius(Connection c) {
        return Math.sqrt(c.gauge().crossSectionMm2 * 1e-6 / Math.PI);
    }

    /** Of a wire over ground, ohms: about 400 to 500. */
    private static double surgeImpedance(Connection c, double height) {
        return 60 * Math.log(2 * Math.max(INDOORS, height) / radius(c));
    }

    private static double capacitancePerMetre(Connection c, double height) {
        return 1 / (C * surgeImpedance(c, height));
    }

    /** A wire: its inductance and resistance, and the heat a surge leaves in it. */
    static final class WireRun extends SeriesRl {
        final Connection wire;
        double i2t;
        double peakAmps;

        WireRun(int a, int b, Connection wire, double metres, double henriesPerMetre) {
            super(a, b, wire.gauge().resistancePerMetre() * metres, henriesPerMetre * metres);
            this.wire = wire;
        }

        @Override
        protected void stepFinished(double dt) {
            super.stepFinished(dt);
            double i = current();
            i2t += i * i * dt;
            peakAmps = Math.max(peakAmps, Math.abs(i));
        }
    }

    private void string(Connection c) {
        double h = heights.getOrDefault(c, INDOORS);
        double z = surgeImpedance(c, h), l = z / C, f = capacitancePerMetre(c, h);
        int a = node(c.a()), b = node(c.b());
        // a lead from block to block and one to the next are as short as they get, which on a real wall is a hand's breadth
        double metres = Math.max(SHORTEST, c.length() - NEXT_TO);
        double[] at = split.get(c);
        if (at == null) {
            wire(a, b, c, metres, l, f);
        } else {
            wire(a, (int) at[0], c, Math.max(SHORTEST, metres * at[1]), l, f);
            wire((int) at[0], b, c, Math.max(SHORTEST, metres * (1 - at[1])), l, f);
        }
    }

    private void wire(int a, int b, Connection c, double metres, double henries, double faradsPerMetre) {
        wires.add(circuit.add(new WireRun(a, b, c, metres, henries)));
        capacitance(a, faradsPerMetre * metres / 2);
        capacitance(b, faradsPerMetre * metres / 2);
    }

    // ---- sources ------------------------------------------------------------------------

    /** The lightning channel: a current that nothing on the ground can stem. */
    private final class Channel extends Element {
        private double now;

        Channel(int into) {
            super(0, into);
        }

        @Override
        protected void startIteration(double dt) {
            now = stroke.current(stepTime());
        }

        @Override
        protected void doStep(Stamper s, Iteration it) {
            s.stampCurrentSource(node(0), node(1), now);
        }

        @Override
        public double current() {
            return now;
        }
    }

    /** The charge that the stroke's field sets free on a node's wires: the current that flows as it does. */
    private final class Lift extends Element {
        private final double coulombs;
        private double now;

        Lift(int node, double coulombs) {
            super(0, node);
            this.coulombs = coulombs;
        }

        @Override
        protected void startIteration(double dt) {
            double t = stepTime();
            now = coulombs * (stroke.shape(t) - stroke.shape(t - dt)) / dt;
        }

        @Override
        protected void doStep(Stamper s, Iteration it) {
            s.stampCurrentSource(node(0), node(1), now);
        }

        @Override
        public double current() {
            return now;
        }
    }

    // ---- solving ------------------------------------------------------------------------

    /** Solves it. May run on any thread, once. */
    public Outcome run() {
        for (Network n : networks) {
            for (Connection c : n.connections()) {
                string(c);
            }
        }
        lifted.forEach((n, q) -> circuit.add(new Lift(n, q)));
        farads.forEach((n, f) -> circuit.add(new Capacitor(n, 0, f)));
        // fine steps over the front, where all is decided, then longer and longer ones
        double fine = stroke.front() / 60, steep = 3 * stroke.tau1();
        double end = direct ? 6 * stroke.tail() : steep + 2 * stroke.front();
        double coarsest = stroke.tail() / 8;
        double dt = fine;
        int steps = 0, failed = 0;
        for (double t = 0; t < end && steps < MAX_STEPS; steps++) {
            if (t >= steep && dt < coarsest && steps % 6 == 0) {
                dt = Math.min(coarsest, dt * 1.5);
            }
            StepResult r = circuit.step(dt);
            double took = dt;
            for (int k = 1; !r.ok() && k <= 8; k++) {
                failed++; // (something struck: take it in smaller bites)
                took = dt / (1 << k);
                r = circuit.step(took);
            }
            if (!r.ok()) {
                break;
            }
            t += took;
            if (watched != null) {
                trace.add(new double[] {t, circuit.nodeVoltage(nodes.get(watched))});
            }
        }
        return new Outcome(this, steps, failed, circuit.time() >= 0.999 * end);
    }

    private static final int MAX_STEPS = 4000;

    /** What came of it. */
    public static final class Outcome {
        private final Surge surge;
        private final int steps;
        private final int failed;
        private final boolean complete;

        private Outcome(Surge surge, int steps, int failed, boolean complete) {
            this.surge = surge;
            this.steps = steps;
            this.failed = failed;
            this.complete = complete;
        }

        public Stroke stroke() {
            return surge.stroke;
        }

        public List<Network> networks() {
            return surge.networks;
        }

        public int steps() {
            return steps;
        }

        /** Steps that had to be taken again, shorter. */
        public int retries() {
            return failed;
        }

        /** Whether it was solved to the end. */
        public boolean complete() {
            return complete;
        }

        /** The voltage of the {@linkplain Surge#watch watched} terminal over time: {seconds, volts} each. */
        public List<double[]> trace() {
            return surge.trace;
        }

        SurgeBodies bodies() {
            return surge.bodies;
        }

        /** Heat left in each ohm of each wire, joules per ohm, over the whole flash. */
        Map<Connection, Double> wireHeat() {
            Map<Connection, Double> out = new HashMap<>();
            for (WireRun w : surge.wires) {
                out.merge(w.wire, w.i2t * surge.stroke.repeats(), Math::max);
            }
            return out;
        }

        /** Crest of the current through a wire, amps. */
        public double peakAmps(Connection c) {
            double most = 0;
            for (WireRun w : surge.wires) {
                if (w.wire == c) {
                    most = Math.max(most, w.peakAmps);
                }
            }
            return most;
        }
    }

    // ---- elements that keep count ---------------------------------------------------------

    /** Discs that keep count of what goes through them. */
    static final class CountingVaristor extends Varistor {
        double joules;
        double peakAmps;

        CountingVaristor(int a, int b, double volts) {
            super(a, b, volts);
        }

        @Override
        protected void stepFinished(double dt) {
            double i = Math.abs(current());
            joules += i * Math.abs(voltageDiff()) * dt;
            peakAmps = Math.max(peakAmps, i);
        }
    }

    /** A resistance that keeps count of the heat in it. */
    static final class CountingResistor extends Resistor {
        double joules;
        double i2t;

        CountingResistor(int a, int b, double ohms) {
            super(a, b, ohms);
        }

        @Override
        protected void stepFinished(double dt) {
            double i = current();
            joules += i * voltageDiff() * dt;
            i2t += i * i * dt;
        }
    }
}
