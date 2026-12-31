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

import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The gates inside a circuit's chips, each solved by itself and on its own clock.
 *
 * <p>A MOSFET's gate draws no current, so what is wired together through channels (an inverter's
 * output, a latch's pass gates with the node they meet at) forms a small group of nodes that the
 * rest of the circuit acts on only through its supply and the voltages on its gates, and that acts
 * on the rest only through the gates it drives and the current it draws. So each group of one to a
 * dozen nodes is a circuit of its own: the same transistors and capacitors, the same equations and
 * the same backward-Euler steps as in {@link Circuit}, but it takes steps of the length <em>it</em>
 * needs, and none while nothing it sees moves. At a clock edge of a logic board a tenth of the nodes
 * move at any one time; solved as one matrix all of them step as finely as the busiest.
 *
 * <p>Groups are solved in order of the time their next step ends, each seeing the others along the
 * line they last moved on. When a node moves further than {@link #WAKE} from where a group last saw
 * it, that group breaks off its step there and goes on in short ones.
 *
 * <p>A node with anything on it but channels, gates and capacitance to a supply rail (a pin, a lamp, a
 * resistor), and every node joined to it through a channel, stays in the circuit's own matrix. The
 * two sides meet once a step of the circuit: the gates run ahead of it ({@link #run}) until its
 * step's end, or until a gate they drive over there has moved enough to matter; the circuit then
 * solves its step with them at that time, and shows them where its nodes went.
 * Times in here count from the start of the circuit's advance.
 *
 * <p>Where a circuit has big chips on it ({@link Circuit#addDie}), a group that only ever sees nodes at one rail or
 * the other is not stepped: {@link SwitchedGates} solves it, with the chips' insides, from edge to edge. What is left
 * here are the groups that see something in between: a slow ramp, a pin with a resistor on it.
 */
final class GateGroups {
    /** Error a step may make at a node, volts. */
    private static final double TOLERANCE = 0.05;
    /** How far a gate's input may move from where the gate last saw it, volts, before it steps again. */
    private static final double WAKE = 0.05;
    /** How far a node that the circuit's own transistors listen to may move within a step of the circuit, volts. */
    private static final double OUTPUT_STEP = 1;
    /** How far it may, volts, and count as not having moved yet. */
    private static final double QUIET = 0.1;
    /** How far the circuit's nodes are taken to move on along their line, volts, if they move faster than {@link #EDGE}. */
    private static final double FORETOLD = 0.5;
    /** Volts a second that no slow signal has: the end of an edge, or of a jump, not what comes next. */
    private static final double EDGE = 1e7;
    /**
     * How finely the gates see a slow input (a capacitor charging) move between the circuit's steps, volts. What
     * they do about it happens when it gets there, not at the end of a step a tenth of the ramp long.
     */
    private static final double RAMP = 0.02;
    /** How far a slow input may move in one step of the circuit, volts: a capacitor's curve parts from its line with the square of that. */
    private static final double RAMP_STEP = 0.25;
    /** An input is foretold to move this many times as far as it was seen to: a slope found over nanoseconds says nothing of the next millisecond. */
    private static final double TRUST = 4;
    /** What the circuit's solution is good to, volts, with something to spare. */
    private static final double NOISE = 5e-3;
    /** How far the supply may move before what stands at it is moved along, volts. */
    private static final double LEVEL = 0.02;
    private static final double NEWTON_VOLTS = 5e-3;
    private static final int NEWTON_ROUNDS = 8;
    private static final double SHORTEST = 1e-10;
    /** The first step after something moved, seconds: a fraction of the time a node on a die takes to switch. */
    private static final double RESTART = 2e-9;
    private static final double LONGEST_RESTART = 2e-8;
    /** A group rests when its last step moved it by less than {@link #STILL} and what is left to go is under {@link #SETTLED}. */
    private static final double STILL = 1e-3;
    private static final double SETTLED = 5e-3;
    /** A step so long that no capacitor holds anything up. */
    private static final double FOREVER = 1;
    /** How long the charge of a die's nodes takes to come through the transistors from the rail, seconds. */
    private static final double THROUGH = 1e-8;
    /** What a lead with nothing but gates on it has against ground: their capacitance and the copper's. */
    private static final double LEAD_FARADS = 100e-12;

    private final Circuit circuit;
    private final double gmin;
    /** The elements solved here, not by the circuit. */
    private final List<Element> elements = new ArrayList<>();
    private final List<Capacitor> capacitors = new ArrayList<>();
    private final List<Mosfet> transistors = new ArrayList<>();

    // by node of the circuit
    private final boolean[] own;
    /** Volts at {@link #at}, and volts per second from there on. */
    private final double[] v;
    private final double[] slope;
    private final double[] at;
    private final double[] farads;
    /** The rail a node's capacitance goes to. */
    private final int[] farPlate;
    private final int[] group;
    private final int[] local;
    /** The groups with a gate or a supply on the node. */
    private final int[][] fan;
    private final int[] owned;
    /** The circuit's nodes that groups see: rails, and pins with gates on them. */
    private final int[] inputs;
    /** Where each input stood when its groups were last asked whether they see it moved, and when to ask next. */
    private final double[] shown;
    private final double[] due;
    /** The last point each input's slope was taken to: when, and how many volts. */
    private final double[] since;
    private final double[] before;
    /** By node: how far an input is taken to go on along its slope, volts. */
    private final double[] reach;
    /** Where the quickest slow input will have moved by {@link #RAMP_STEP}. */
    private double rampEnd = Double.POSITIVE_INFINITY;
    /** The input that is due first. */
    private int first;

    // the nodes the circuit's own transistors have their gates on, and how they moved since the circuit's last step
    private final int[] outputs;
    private final int[] outputOf;
    private final double[] outputStart;
    private double[][] trailTime;
    private double[][] trailVolts;
    private final int[] trailLength;

    // by transistor
    private final int[] gate;
    private final int[] drain;
    private final int[] source;
    private final double[] sense;
    private final double[] threshold;
    private final double[] beta;
    private final double[] lambda;

    // by group
    private final int[][] nodes;
    private final int[][] fets;
    /** What it sees of others: gates and rails; and where they stood at its last step. */
    private final int[][] sees;
    private final double[][] saw;
    private final int[][] rails;
    private final double[][] railAmps;
    private final int[][] chipsOf;
    private final double[][] chipWatts;
    private final double[] from;
    private final double[] next;
    private final double[] length;
    private final boolean[] awake;
    /** For each transistor of the group: which of its {@link #rails} its drain and source are on (-1: none), and its chip. */
    private final int[][] fetDrainRail;
    private final int[][] fetSourceRail;
    private final int[][] fetChip;

    private final int[] active;
    private int activeCount;
    /** The time everything here has come to. */
    private double now;
    private double circuitTime;
    private double low;
    private double high;

    // by node: amps drawn from it, and the charge drawn since the circuit last took it
    private final double[] amps;
    private final double[] charge;
    private final double[] load;
    /** How far {@link #charge} and {@link #joules} have been summed. */
    private double summed;
    private final int[] loaded;
    // for each of them: the capacitance of the nodes its groups can tie to it, where it stood at the
    // circuit's last step, and the siemens it is charged in advance for moving from there
    private final double[] railFarads;
    private final double[] stood;
    private final double[] follows;
    /** What was drawn from it and not yet taken from the circuit, coulombs. */
    private final double[] debt;
    /** The part of {@link #charge} that belongs to the circuit's step under way. */
    private double share;
    private final Map<Object, Integer> chips = new IdentityHashMap<>();
    private final double[] watts;
    private final double[] joules;
    private final double[] meanWatts;

    private final double[][] a;
    private final double[] rhs;
    private final double[] x;
    private final double[] siemens;
    /** The gates that are solved from edge to edge, or null; and the rail they are on. */
    private final SwitchedGates switched;
    private final int switchedRail;
    /** The nodes they set, by node. */
    private final boolean[] edged;
    /** By node: how long its last swing takes, where it goes, for the nodes of {@link #edged}. {@link #v} is where it comes from, {@link #at} when it starts. */
    private final double[] span;
    private final double[] goal;
    /** The nodes solved here that they see, and those of the circuit's own; and how they last saw them. */
    private final boolean[] shownTo;
    private final boolean[] up;
    private final int[] circuitShown;
    private final int[] held;
    /** The nodes of {@link #edged} that something sees which is not solved from edge to edge, and the supply they stand by. */
    private final int[] lookedAt;
    private double levelled;
    /** The time {@link #switched} gives to the start of the circuit's advance, picoseconds. */
    private long epoch;

    private double[] railNow = new double[4];
    private double[] chipNow = new double[4];
    long steps;
    long rounds;

    /**
     * Sorts out which of {@code gates} (transistors of chips, each with the chip it belongs to) can be
     * solved apart, with {@code rails} the nodes that supply them.
     */
    GateGroups(Circuit circuit, Map<Mosfet, Object> gates, java.util.Set<Integer> rails) {
        this.circuit = circuit;
        gmin = circuit.gmin();
        int n = circuit.nodeCount();
        own = new boolean[n];
        v = new double[n];
        slope = new double[n];
        at = new double[n];
        farads = new double[n];
        farPlate = new int[n];
        group = new int[n];
        local = new int[n];
        int[] joined = new int[n];
        boolean[] outside = new boolean[n];
        for (int i = 0; i < n; i++) {
            joined[i] = i;
            farPlate[i] = -1;
            outside[i] = i == Circuit.GROUND || rails.contains(i);
        }
        boolean[] rail = outside.clone();
        boolean[] channel = new boolean[n];
        java.util.BitSet byDie = circuit.dieNodes();
        for (Element e : circuit.elements()) {
            if (e instanceof DieLead) {
                continue;
            }
            if (e instanceof Mosfet m && gates.containsKey(m)) {
                int d = e.node(1), s = e.node(2);
                channel[d] = true;
                channel[s] = true;
                if (!rail[d] && !rail[s]) {
                    joined[find(joined, d)] = find(joined, s);
                }
            } else if (e instanceof Capacitor && rail[e.node(1)] && !rail[e.node(0)]
                && (farPlate[e.node(0)] < 0 || farPlate[e.node(0)] == e.node(1))) {
                farPlate[e.node(0)] = e.node(1);
                farads[e.node(0)] += ((Capacitor) e).capacitance();
            } else {
                for (int k = 0; k < e.allNodeCount(); k++) {
                    outside[e.node(k)] = true;
                }
            }
        }
        // one node that must stay in the circuit keeps all it is joined to there
        boolean[] kept = new boolean[n];
        for (int i = 0; i < n; i++) {
            if (!rail[i] && (outside[i] || !channel[i])) {
                kept[find(joined, i)] = true;
            }
        }
        List<List<Integer>> members = new ArrayList<>();
        Map<Integer, Integer> groupOfRoot = new HashMap<>();
        int count = 0;
        for (int i = 0; i < n; i++) {
            group[i] = -1;
            if (byDie.get(i)) {
                own[i] = true;
                count++;
                continue;
            }
            if (rail[i] || kept[find(joined, i)]) {
                continue;
            }
            own[i] = true;
            int g = groupOfRoot.computeIfAbsent(find(joined, i), (r) -> {
                members.add(new ArrayList<>());
                return members.size() - 1;
            });
            group[i] = g;
            local[i] = members.get(g).size();
            members.get(g).add(i);
            if (farPlate[i] < 0) {
                farPlate[i] = Circuit.GROUND;
                farads[i] = LEAD_FARADS;
            }
            count++;
        }
        owned = new int[count];
        for (int i = 0, k = 0; i < n; i++) {
            if (own[i]) {
                owned[k++] = i;
            }
        }
        edged = new boolean[n];
        switchedRail = circuit.dieRail();
        if (switchedRail > 0) {
            findEdged(gates, members, byDie);
            // the groups that are left close up
            List<List<Integer>> left = new ArrayList<>();
            for (List<Integer> m : members) {
                if (!edged[m.get(0)]) {
                    left.add(m);
                }
                for (int i : m) {
                    group[i] = edged[i] ? -1 : left.size() - 1;
                }
            }
            members.clear();
            members.addAll(left);
        }
        int groups = members.size();
        nodes = new int[groups][];
        int biggest = 0;
        for (int g = 0; g < groups; g++) {
            nodes[g] = members.get(g).stream().mapToInt(i -> i).toArray();
            biggest = Math.max(biggest, nodes[g].length);
        }

        List<List<Integer>> fetsOf = new ArrayList<>();
        List<TreeSet<Integer>> seenBy = new ArrayList<>();
        List<TreeSet<Integer>> fanOf = new ArrayList<>();
        for (int g = 0; g < groups; g++) {
            fetsOf.add(new ArrayList<>());
            seenBy.add(new TreeSet<>());
        }
        for (int i = 0; i < n; i++) {
            fanOf.add(new TreeSet<>());
        }
        TreeSet<Integer> listened = new TreeSet<>();
        List<Integer> chipOfFet = new ArrayList<>();
        for (Element e : circuit.elements()) {
            if (e instanceof DieLead) {
                elements.add(e);
                continue;
            }
            if (e instanceof Mosfet m && gates.containsKey(m)) {
                if (edged[e.node(1)] || edged[e.node(2)]) {
                    elements.add(e);
                    switchedTransistors.add(m);
                    continue;
                }
                int g = Math.max(group[e.node(1)], group[e.node(2)]);
                if (g >= 0) {
                    fetsOf.get(g).add(transistors.size());
                    chipOfFet.add(chips.computeIfAbsent(gates.get(m), (c) -> chips.size()));
                    transistors.add(m);
                    elements.add(e);
                    for (int k = 0; k < 3; k++) {
                        int node = e.node(k);
                        if (node != Circuit.GROUND && group[node] != g) {
                            seenBy.get(g).add(node);
                            fanOf.get(node).add(g);
                        }
                    }
                    continue;
                }
            } else if (e instanceof Capacitor c && own[e.node(0)]) {
                elements.add(e);
                capacitors.add(c);
                continue;
            }
            for (int k = 0; k < e.allNodeCount(); k++) {
                if (own[e.node(k)]) {
                    listened.add(e.node(k));
                }
            }
        }
        fan = new int[n][];
        List<Integer> in = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            fan[i] = ints(fanOf.get(i));
            if (!own[i] && fan[i].length > 0) {
                in.add(i);
            }
        }
        inputs = ints(in);
        shown = new double[inputs.length];
        due = new double[inputs.length];
        since = new double[inputs.length];
        before = new double[inputs.length];
        reach = new double[n];
        Arrays.fill(due, Double.POSITIVE_INFINITY);
        outputs = ints(listened);
        outputOf = new int[n];
        Arrays.fill(outputOf, -1);
        for (int k = 0; k < outputs.length; k++) {
            outputOf[outputs[k]] = k;
        }
        outputStart = new double[outputs.length];
        trailTime = new double[outputs.length][8];
        trailVolts = new double[outputs.length][8];
        trailLength = new int[outputs.length];

        int f = transistors.size();
        gate = new int[f];
        drain = new int[f];
        source = new int[f];
        sense = new double[f];
        threshold = new double[f];
        beta = new double[f];
        lambda = new double[f];
        for (int i = 0; i < f; i++) {
            Mosfet m = transistors.get(i);
            Element e = m;
            gate[i] = e.node(0);
            drain[i] = e.node(1);
            source[i] = e.node(2);
            sense[i] = m.isPChannel() ? -1 : 1;
            threshold[i] = m.threshold();
            beta[i] = m.beta();
            lambda[i] = m.lambda();
        }
        fets = new int[groups][];
        sees = new int[groups][];
        saw = new double[groups][];
        this.rails = new int[groups][];
        railAmps = new double[groups][];
        chipsOf = new int[groups][];
        chipWatts = new double[groups][];
        fetDrainRail = new int[groups][];
        fetSourceRail = new int[groups][];
        fetChip = new int[groups][];
        TreeSet<Integer> allRails = new TreeSet<>();
        for (int g = 0; g < groups; g++) {
            fets[g] = ints(fetsOf.get(g));
            sees[g] = ints(seenBy.get(g));
            saw[g] = new double[sees[g].length];
            TreeSet<Integer> r = new TreeSet<>(), c = new TreeSet<>();
            for (int i : fets[g]) {
                if (group[drain[i]] < 0) {
                    r.add(drain[i]);
                }
                if (group[source[i]] < 0) {
                    r.add(source[i]);
                }
                c.add(chipOfFet.get(i));
            }
            for (int i : nodes[g]) {
                r.add(farPlate[i]);
            }
            r.remove(Circuit.GROUND);
            allRails.addAll(r);
            this.rails[g] = ints(r);
            railAmps[g] = new double[r.size()];
            chipsOf[g] = ints(c);
            chipWatts[g] = new double[c.size()];
            int size = fets[g].length;
            fetDrainRail[g] = new int[size];
            fetSourceRail[g] = new int[size];
            fetChip[g] = new int[size];
            for (int k = 0; k < size; k++) {
                int i = fets[g][k];
                fetDrainRail[g][k] = Math.max(-1, Arrays.binarySearch(this.rails[g], drain[i]));
                fetSourceRail[g][k] = Math.max(-1, Arrays.binarySearch(this.rails[g], source[i]));
                fetChip[g][k] = Arrays.binarySearch(chipsOf[g], chipOfFet.get(i));
            }
            railNow = railNow.length < r.size() ? new double[r.size()] : railNow;
            chipNow = chipNow.length < c.size() ? new double[c.size()] : chipNow;
        }
        loaded = ints(allRails);
        railFarads = new double[loaded.length];
        stood = new double[loaded.length];
        follows = new double[loaded.length];
        debt = new double[loaded.length];
        for (int g = 0; g < groups; g++) {
            for (int r : this.rails[g]) {
                for (int i : nodes[g]) {
                    railFarads[Arrays.binarySearch(loaded, r)] += farads[i];
                }
            }
        }
        amps = new double[n];
        charge = new double[n];
        load = new double[n];
        watts = new double[chips.size()];
        joules = new double[chips.size()];
        meanWatts = new double[chips.size()];
        from = new double[groups];
        next = new double[groups];
        length = new double[groups];
        awake = new boolean[groups];
        active = new int[groups];
        a = new double[biggest][biggest];
        rhs = new double[biggest];
        x = new double[biggest];
        siemens = new double[biggest];

        // as the circuit has them: a node at the voltage of its capacitor, which alone knows it before the first step
        for (int i = 0; i < n; i++) {
            v[i] = circuit.nodeVoltage(i);
        }
        for (Capacitor c : capacitors) {
            Element e = c;
            v[e.node(0)] = v[farPlate[e.node(0)]] + c.voltageDiff();
        }
        span = new double[switchedRail > 0 ? n : 0];
        goal = new double[span.length];
        shownTo = new boolean[n];
        up = new boolean[n];
        if (switchedRail > 0) {
            java.util.BitSet seen = new java.util.BitSet();
            for (int i = 0; i < n; i++) {
                if (edged[i] && (fan[i].length > 0 || outputOf[i] >= 0)) {
                    seen.set(i);
                }
            }
            switched = circuit.switched(v, edged, farads, switchedTransistors, gates, seen);
            java.util.BitSet sees = circuit.seenBySwitched(edged, switchedTransistors);
            List<Integer> loose = new ArrayList<>();
            for (int i = sees.nextSetBit(0); i >= 0; i = sees.nextSetBit(i + 1)) {
                if (edged[i] || i == Circuit.GROUND || i == switchedRail) {
                    continue;
                }
                up[i] = v[i] > v[switchedRail] / 2;
                if (own[i]) {
                    shownTo[i] = true;
                } else {
                    loose.add(i);
                }
            }
            circuitShown = ints(loose);
            held = circuit.heldByDies();
            for (int i : held) {
                switched.hold(i, v[switchedRail] - v[i]);
            }
            epoch = switched.now();
            lookedAt = seen.stream().toArray();
            levelled = v[switchedRail];
            for (int i = 0; i < n; i++) {
                if (edged[i]) {
                    v[i] = goal[i] = switched.high(i) ? v[switchedRail] : 0;
                }
            }
        } else {
            switched = null;
            circuitShown = new int[0];
            held = new int[0];
            lookedAt = new int[0];
        }
        for (int k = 0; k < loaded.length; k++) {
            stood[k] = v[loaded[k]];
        }
        for (int k = 0; k < inputs.length; k++) {
            shown[k] = v[inputs[k]];
            before[k] = v[inputs[k]];
        }
        bounds();
        for (int g = 0; g < groups; g++) {
            wake(g, 0, RESTART);
        }
        settleTrails(0);
    }

    private final List<Mosfet> switchedTransistors = new ArrayList<>();

    /** Finds the groups that see nothing but rails, chips' insides and each other's nodes: their nodes are {@link #edged}. */
    private void findEdged(Map<Mosfet, Object> gates, List<List<Integer>> members, java.util.BitSet byDie) {
        int groups = members.size();
        List<TreeSet<Integer>> seen = new ArrayList<>();
        boolean[] no = new boolean[groups];
        for (int g = 0; g < groups; g++) {
            seen.add(new TreeSet<>());
            for (int i : members.get(g)) {
                no[g] |= farPlate[i] != Circuit.GROUND && farPlate[i] != switchedRail || circuit.isBetween(i);
            }
        }
        for (Mosfet m : gates.keySet()) {
            Element e = m;
            int g = Math.max(group[e.node(1)], group[e.node(2)]);
            if (g < 0) {
                continue;
            }
            for (int k = 0; k < 3; k++) {
                int node = e.node(k);
                if (group[node] != g && node != Circuit.GROUND && node != switchedRail) {
                    if (k > 0) {
                        no[g] = true; // on another supply
                    }
                    seen.get(g).add(node);
                }
            }
        }
        for (int g = 0; g < groups; g++) {
            no[g] |= !GateKind.fits(members.get(g).size(), seen.get(g).size());
            for (int i : seen.get(g)) {
                no[g] |= !own[i] || circuit.isBetween(i); // something of the circuit's own, which may stand anywhere
            }
            for (int i : members.get(g)) {
                edged[i] = !no[g];
            }
        }
        for (int i = byDie.nextSetBit(0); i >= 0; i = byDie.nextSetBit(i + 1)) {
            edged[i] = true;
        }
    }

    private static int[] ints(java.util.Collection<Integer> list) {
        return list.stream().mapToInt(i -> i).toArray();
    }

    private static int find(int[] joined, int i) {
        while (joined[i] != i) {
            joined[i] = joined[joined[i]];
            i = joined[i];
        }
        return i;
    }

    // ---- what the circuit asks ---------------------------------------------------

    /** The elements solved here. */
    List<Element> elements() {
        return elements;
    }

    /** The circuit's nodes that gates here are on, or are supplied from. */
    int[] inputs() {
        return java.util.stream.IntStream.concat(Arrays.stream(inputs), Arrays.stream(circuitShown)).toArray();
    }

    /** The nodes solved here. */
    int[] nodes() {
        return owned;
    }

    boolean has(int node) {
        return node < own.length && own[node];
    }

    /** Starts counting time from here (an advance of the circuit begins), so that its nanoseconds aren't lost in days. */
    void startAdvance() {
        double t = circuitTime;
        if (t == 0) {
            return;
        }
        epoch += Math.round(t * 1e12);
        for (int k = 0; k < activeCount; k++) {
            from[active[k]] -= t;
            next[active[k]] -= t;
        }
        for (int i = 0; i < at.length; i++) {
            at[i] -= t;
        }
        for (int k = 0; k < due.length; k++) {
            due[k] -= t;
            since[k] -= t;
        }
        rampEnd -= t;
        now -= t;
        summed -= t;
        circuitTime = 0;
        // (what the circuit has yet to see of its outputs stays: an advance may end anywhere, on a busy server in the middle of one's swing,
        // and one forgotten there was seen only when the circuit next took a step for something else)
        for (int k = 0; k < outputs.length; k++) {
            for (int j = 0; j < trailLength[k]; j++) {
                trailTime[k][j] -= t;
            }
        }
        settleTrails(0);
    }

    /**
     * Runs the gates up to {@code end}, or until one the circuit listens to has moved far enough for
     * the circuit to take a step for it. Returns how far the circuit's step may go: short of where such a gate
     * began to move, if it stood still for most of the time to there (a step takes what it finds at its end for
     * all of its length, and a transistor that opened at the end of it did not conduct all along).
     */
    double run(double end) {
        double until = Math.min(end, Math.max(rampEnd, now));
        double stop = nextMove();
        while (stop > until) {
            int slot = -1;
            double t = inputs.length == 0 ? Double.POSITIVE_INFINITY : due[first];
            for (int k = 0; k < activeCount; k++) {
                double other = next[active[k]];
                if (other < t) {
                    t = other;
                    slot = k;
                }
            }
            if (switched != null) {
                long edge = epoch + (long) (Math.min(t, until) * 1e12);
                if (switched.next() <= edge) {
                    int i = switched.run(edge);
                    if (i >= 0) {
                        now = Math.max(now, (switched.now() - epoch) * 1e-12);
                        swing(i);
                        if (outputOf[i] >= 0) {
                            stop = Math.min(stop, nextMove());
                        }
                    }
                    continue;
                }
            }
            if (!(t <= until)) {
                now = Math.max(now, until);
                if (switched != null) {
                    switched.run(epoch + (long) (until * 1e12));
                }
                return until;
            }
            now = Math.max(now, t);
            if (slot < 0) {
                int i = inputs[first];
                shown[first] = foretell(i, t);
                tell(i, shown[first], 0.9 * RAMP, now, Math.abs(slope[i]) > EDGE ? RESTART : LONGEST_RESTART);
                expect(first, now);
                findFirst();
                continue;
            }
            int g = active[slot];
            if (step(g, t, slot)) {
                for (int i : nodes[g]) {
                    if (outputOf[i] >= 0 && Math.abs(v[i] - outputStart[outputOf[i]]) > OUTPUT_STEP) {
                        stop = Math.min(stop, nextMove());
                        break;
                    }
                }
            }
        }
        return Math.min(stop, until);
    }

    /** Node {@code i}, solved from edge to edge and seen here or by the circuit, has just crossed over. */
    private void swing(int i) {
        double was = foretell(i, now);
        v[i] = was;
        at[i] = now;
        goal[i] = switched.high(i) ? v[switchedRail] : 0;
        // (its middle is now: what little it moved before that comes as late at the end)
        span[i] = GateKind.swing(switched.lastSlew);
        slope[i] = (goal[i] - was) / span[i];
        if (outputOf[i] >= 0) {
            addToTrail(outputOf[i], now, was);
            addToTrail(outputOf[i], now + span[i], goal[i]);
        }
        for (int g : fan[i]) {
            wake(g, now, RESTART);
        }
    }

    /** Shows the gates solved from edge to edge that node {@code i} went from {@code before} to {@code after} by {@code t}. */
    private void showSwitched(int i, double before, double after, double from, double t) {
        double middle = v[switchedRail] / 2;
        // (a node that hangs about the middle is not to switch them to and fro with every millivolt)
        if (up[i] ? after < middle - NOISE : after > middle + NOISE) {
            up[i] = !up[i];
            double speed = Math.abs(after - before) / (t - from);
            double when = Math.max(from, Math.min(t, from + (t - from) * (middle - before) / (after - before)));
            switched.drive(i, up[i], GateKind.slew(v[switchedRail] / Math.max(speed, 1)), epoch + Math.round(when * 1e12));
        }
    }

    /** Where the circuit's next step is to end for what its outputs do, as far as that is known. */
    private double nextMove() {
        double least = Double.POSITIVE_INFINITY;
        for (int k = 0; k < outputs.length; k++) {
            double[] ts = trailTime[k], vs = trailVolts[k];
            double still = circuitTime;
            for (int j = 1; j < trailLength[k]; j++) {
                double by = Math.abs(vs[j] - outputStart[k]);
                if (by <= QUIET && still == ts[j - 1]) {
                    still = ts[j];
                } else if (by > OUTPUT_STEP) {
                    double was = Math.abs(vs[j - 1] - outputStart[k]);
                    double there = ts[j - 1] + (ts[j] - ts[j - 1]) * Math.max(0, Math.min(1, (OUTPUT_STEP - was) / (by - was)));
                    least = Math.min(least, still - circuitTime > there - still ? still : there);
                    break;
                }
            }
        }
        return least;
    }

    /** Works out when input {@code k} will have moved on enough for its groups to look again. */
    private void expect(int k, double t) {
        int i = inputs[k];
        double speed = Math.abs(slope[i]);
        if (speed > 1e-3 && speed < EDGE) {
            rampEnd = Math.min(rampEnd, circuitTime + RAMP_STEP / speed);
        }
        due[k] = speed < 1e-3 ? Double.POSITIVE_INFINITY : t + RAMP / speed + 2 * RESTART;
        double there = foretell(i, due[k]);
        if (Math.abs(there - foretell(i, t)) < 0.5 * RAMP) {
            due[k] = Double.POSITIVE_INFINITY; // it goes no further than this
        }
    }

    private void findFirst() {
        first = 0;
        for (int k = 1; k < due.length; k++) {
            if (due[k] < due[first]) {
                first = k;
            }
        }
    }

    /** Puts the gates the circuit listens to as they are at {@code t} into its node voltages, and works out what a step to there draws. */
    void show(double[] volts, double t) {
        for (int k = 0; k < outputs.length; k++) {
            volts[outputs[k]] = trail(k, t);
        }
        sum(now);
        double part = share = now > circuitTime ? Math.min(1, (t - circuitTime) / (now - circuitTime)) : 1;
        double dt = t - circuitTime;
        for (int k = 0; k < loaded.length; k++) {
            int r = loaded[k];
            load[r] = dt > 0 ? charge[r] * part / dt + debt[k] / Math.max(dt, THROUGH) : 0;
            follows[k] = dt > 0 ? railFarads[k] / (dt + THROUGH) : 0;
        }
    }

    /**
     * Draws the gates' supply current from the circuit's rails. What they drew was worked out for a rail
     * that stands where it stood; one that nothing stiff holds (behind a diode, on the charge of its chips)
     * moves with what it gives, and its gates with it. So it is also charged for that in advance, as for
     * the capacitors it would be: what they then draw for real is set against it.
     */
    void stampLoad(double[] rightSide, SparseSystem matrix) {
        for (int k = 0; k < loaded.length; k++) {
            int r = loaded[k];
            rightSide[r - 1] += follows[k] * stood[k] - load[r];
            matrix.add(r - 1, r - 1, follows[k]);
        }
    }

    /** The circuit finished its step, to {@code t}: shows the gates where its nodes went. */
    void accepted(double[] volts, double t) {
        double dt = t - circuitTime;
        for (int k = 0; k < loaded.length; k++) {
            int r = loaded[k];
            double drawn = charge[r] * share;
            charge[r] -= drawn;
            debt[k] += drawn - (load[r] + follows[k] * (volts[r] - stood[k])) * dt;
            stood[k] = volts[r];
        }
        for (int c = 0; c < joules.length; c++) {
            meanWatts[c] = joules[c] / dt;
            joules[c] = 0;
        }
        if (switched != null) {
            for (int i : circuitShown) {
                showSwitched(i, v[i], volts[i], circuitTime, t);
            }
            v[switchedRail] = volts[switchedRail];
            switched.supply(v[switchedRail]);
            for (int i : held) {
                switched.hold(i, volts[switchedRail] - volts[i]);
            }
            if (Math.abs(v[switchedRail] - levelled) > LEVEL) {
                level();
            }
        }
        for (int i : circuitShown) {
            v[i] = volts[i];
        }
        for (int k = 0; k < inputs.length; k++) {
            int i = inputs[k];
            if (Math.abs(slope[i] * (now - at[i])) > WAKE / 5) {
                shown[k] = Double.NaN; // they may have seen it past where it has now come to
            }
            // (over a step of nanoseconds a slow input moves less than the solution is good to: that is no slope)
            double run = t - since[k], rise = volts[i] - before[k];
            if (Math.abs(rise) > NOISE || Math.abs(rise - slope[i] * run) > NOISE) {
                double was = slope[i];
                slope[i] = rise / run;
                boolean straight = Math.abs(slope[i] - was) < 0.2 * Math.abs(was);
                reach[i] = Math.min((straight ? reach[i] : 0) + TRUST * Math.abs(rise),
                    Math.abs(slope[i]) > EDGE ? FORETOLD : Double.POSITIVE_INFINITY);
                since[k] = t;
                before[k] = volts[i];
            }
            v[i] = volts[i];
            at[i] = t;
        }
        circuitTime = t;
        now = Math.max(now, t);
        bounds();
        settleTrails(t);
        rampEnd = Double.POSITIVE_INFINITY;
        for (int k = 0; k < inputs.length; k++) {
            int i = inputs[k];
            if (!(Math.abs(v[i] - shown[k]) <= WAKE / 5)) {
                shown[k] = v[i];
                tell(i, v[i], WAKE, now, RESTART);
            }
            expect(k, now);
        }
        findFirst();
    }

    /**
     * Has the nodes that stand at the supply go with it as it comes up or sags. They cross over nothing on the way, so
     * nobody told of them: gates that rested while the supply came up stood where it had been when they were first solved
     * apart, a volt below it, and held transistors of the circuit half open that they were to keep shut.
     */
    private void level() {
        levelled = v[switchedRail];
        for (int i : lookedAt) {
            if (goal[i] == 0 || !switched.high(i)) {
                continue;
            }
            goal[i] = levelled;
            if (slope[i] == 0 || now >= at[i] + span[i]) {
                v[i] = levelled;
                slope[i] = 0;
                tell(i, levelled, WAKE, now, LONGEST_RESTART);
            }
        }
    }

    /** What the circuit's nodes did up to now is no guide to what they do next. */
    void forget() {
        for (int k = 0; k < inputs.length; k++) {
            slope[inputs[k]] = 0;
            shown[k] = Double.NaN; // whoever followed it ahead is to look again
            since[k] = circuitTime;
            before[k] = v[inputs[k]];
        }
        Arrays.fill(due, Double.POSITIVE_INFINITY);
        rampEnd = Double.POSITIVE_INFINITY;
    }

    /** Puts every node as it is now into the circuit's node voltages. */
    void showAll(double[] volts) {
        for (int i : owned) {
            volts[i] = volts(i, circuitTime);
        }
    }

    /** Where node {@code i} is now, as far as it has come within the circuit's step. */
    double volts(int i) {
        return volts(i, now);
    }

    private double volts(int i, double t) {
        return edged[i] && fan[i].length == 0 && outputOf[i] < 0 ? switched.high(i) ? v[switchedRail] : 0 : foretell(i, t);
    }

    /** Hands everything back: from here on the circuit solves it all. */
    void handBack(double[] volts) {
        if (switched != null) {
            switched.standStill();
            for (int i = 0; i < edged.length; i++) {
                if (edged[i]) {
                    v[i] = goal[i] = switched.high(i) ? v[switchedRail] : 0;
                    slope[i] = 0;
                }
            }
        }
        showAll(volts);
        for (Capacitor c : capacitors) {
            Element e = c;
            c.setVoltage(volts[e.node(0)] - volts[e.node(1)]);
        }
        for (Mosfet m : transistors) {
            m.takeAsIs();
        }
        for (Mosfet m : switchedTransistors) {
            m.takeAsIs();
        }
    }

    /** The mean heat, watts, of what is solved here of {@code chip} over the circuit's last step. */
    double watts(Object chip) {
        Integer c = chips.get(chip);
        return c == null ? 0 : meanWatts[c];
    }

    /** What is solved from edge to edge, or null. */
    SwitchedGates switched() {
        return switched;
    }

    /** Groups that are in the middle of something. */
    int awake() {
        return activeCount;
    }

    // ---- the outputs' trails -------------------------------------------------------

    private void settleTrails(double t) {
        for (int k = 0; k < outputs.length; k++) {
            double volts = trailLength[k] == 0 ? foretell(outputs[k], t) : trail(k, t);
            // (what lies beyond t the circuit has yet to see)
            int kept = 1;
            double[] ts = trailTime[k], vs = trailVolts[k];
            for (int j = 0; j < trailLength[k]; j++) {
                if (ts[j] > t) {
                    ts[kept] = ts[j];
                    vs[kept++] = vs[j];
                }
            }
            ts[0] = t;
            vs[0] = volts;
            trailLength[k] = kept;
            outputStart[k] = volts;
        }
    }

    private void addToTrail(int k, double t, double volts) {
        int n = trailLength[k];
        if (n == trailTime[k].length) {
            trailTime[k] = Arrays.copyOf(trailTime[k], 2 * n);
            trailVolts[k] = Arrays.copyOf(trailVolts[k], 2 * n);
        }
        trailTime[k][n] = t;
        trailVolts[k][n] = volts;
        trailLength[k] = n + 1;
    }

    /** Where output {@code k} was at {@code t}. */
    private double trail(int k, double t) {
        int n = trailLength[k];
        double[] ts = trailTime[k], vs = trailVolts[k];
        if (n == 0 || t >= ts[n - 1]) {
            return foretell(outputs[k], t);
        }
        for (int j = n - 1; j > 0; j--) {
            if (t >= ts[j - 1]) {
                return ts[j] > ts[j - 1] ? vs[j - 1] + (vs[j] - vs[j - 1]) * (t - ts[j - 1]) / (ts[j] - ts[j - 1]) : vs[j];
            }
        }
        return vs[0];
    }

    // ---- stepping --------------------------------------------------------------------

    /** The span the supplies and inputs reach over: no line is followed past it. */
    private void bounds() {
        low = 0;
        high = 0;
        for (int i : inputs) {
            low = Math.min(low, v[i]);
            high = Math.max(high, v[i]);
        }
    }

    /** Where a node will be at {@code t} if it goes on as it did. */
    private double foretell(int i, double t) {
        if (slope[i] == 0) {
            return v[i];
        }
        if (edged[i]) {
            double part = (t - at[i]) / span[i];
            return part >= 1 ? goal[i] : v[i] + (goal[i] - v[i]) * Math.max(0, part);
        }
        double move = slope[i] * (t - at[i]);
        if (!own[i]) {
            move = Math.max(-reach[i], Math.min(reach[i], move));
        }
        // (a node may itself be past them, on a charge of its own: that isn't undone)
        return Math.max(Math.min(low, v[i]), Math.min(Math.max(high, v[i]), v[i] + move));
    }

    /** Sums the charge drawn and the heat made up to {@code t}. */
    private void sum(double t) {
        double dt = t - summed;
        if (dt > 0) {
            for (int r : loaded) {
                charge[r] += amps[r] * dt;
            }
            for (int c = 0; c < watts.length; c++) {
                joules[c] += watts[c] * dt;
            }
            summed = t;
        }
    }

    /** Something group {@code g} sees moved at {@code t}: from there on it goes in steps of {@code h} again. */
    private void wake(int g, double t, double h) {
        if (!awake[g]) {
            awake[g] = true;
            active[activeCount++] = g;
            for (int i : nodes[g]) {
                slope[i] = 0;
                at[i] = t;
            }
            from[g] = t;
        } else if (next[g] - t <= 2 * h) {
            return; // it is about to look anyway
        } else if (t > from[g]) {
            for (int i : nodes[g]) {
                v[i] = foretell(i, t); // on along its line as far as now
                at[i] = t;
            }
            from[g] = t;
        }
        length[g] = h;
        next[g] = from[g] + h;
    }

    /** Wakes the groups that last saw node {@code i} more than {@code apart} from {@code volts}. */
    private void tell(int i, double volts, double apart, double t, double h) {
        for (int g : fan[i]) {
            int[] seen = sees[g];
            for (int j = 0; j < seen.length; j++) {
                if (seen[j] == i) {
                    if (Math.abs(volts - saw[g][j]) > apart) {
                        wake(g, t, h);
                    }
                    break;
                }
            }
        }
    }

    /**
     * Solves group {@code g}'s step to {@code t}, and lets those it drives know. Returns whether the step
     * stood; if not, it is to be taken again, shorter.
     */
    private boolean step(int g, double t, int slot) {
        steps++;
        int[] ns = nodes[g];
        int n = ns.length;
        double h = t - from[g];
        for (int i = 0; i < n; i++) {
            x[i] = foretell(ns[i], t);
        }
        boolean converged = false;
        for (int round = 0; round < NEWTON_ROUNDS && !converged; round++) {
            converged = newton(g, t, h);
        }
        double error = 0, move = 0;
        for (int i = 0; i < n; i++) {
            int node = ns[i];
            double by = x[i] - v[node];
            error = Math.max(error, 0.5 * Math.abs(by - slope[node] * h));
            move = Math.max(move, Math.abs(by));
        }
        if (!converged && Double.isFinite(error)) {
            error = 100 * TOLERANCE;
        }
        if (!(error <= 4 * TOLERANCE) && h > SHORTEST * 1.001) {
            length[g] = Math.max(SHORTEST, h * (error > TOLERANCE ? Math.max(0.2, 0.9 * Math.sqrt(TOLERANCE / error)) : 0.2)); // (or it is no number)
            next[g] = from[g] + length[g];
            return false;
        }
        if (!Double.isFinite(error)) {
            for (int i = 0; i < n; i++) {
                x[i] = v[ns[i]]; // no way on at all: it stays where it was
            }
            newton(g, t, h);
            for (int i = 0; i < n; i++) {
                x[i] = v[ns[i]];
            }
        }
        double left = 0;
        for (int i = 0; i < n; i++) {
            int node = ns[i];
            left = Math.max(left, Math.abs(x[i] - v[node]) * farads[node] / (h * siemens[i]));
        }
        account(g, h);
        if (switched != null) {
            for (int i = 0; i < n; i++) {
                if (shownTo[ns[i]]) {
                    showSwitched(ns[i], v[ns[i]], x[i], from[g], t);
                }
            }
        }
        for (int i = 0; i < n; i++) {
            int node = ns[i];
            slope[node] = (x[i] - v[node]) / h;
            v[node] = x[i];
            at[node] = t;
            if (outputOf[node] >= 0) {
                addToTrail(outputOf[node], t, x[i]);
            }
        }
        from[g] = t;
        length[g] = Math.max(SHORTEST, Double.isFinite(error) ? h * Math.min(4, 0.9 * Math.sqrt(TOLERANCE / Math.max(error, 1e-9))) : h);
        boolean still = move < STILL && left < SETTLED;
        int[] seen = sees[g];
        for (int j = 0; j < seen.length; j++) {
            int i = seen[j];
            saw[g][j] = foretell(i, t);
            if (edged[i] && t < at[i] + span[i]) {
                // (it was told of this swing as it began, and won't be again: no long step goes on past the end of it)
                length[g] = Math.min(length[g], Math.max(RESTART, at[i] + span[i] - t));
                still = false;
            } else {
                still &= !own[i] || edged[i] || Math.abs(slope[i]) * h < STILL;
            }
        }
        if (still) {
            rest(g, t);
            awake[g] = false;
            active[slot] = active[--activeCount];
            for (int i : ns) {
                slope[i] = 0;
            }
        } else {
            next[g] = t + length[g];
        }
        double restart = Math.max(RESTART, Math.min(h, LONGEST_RESTART));
        for (int i : ns) {
            if (fan[i].length > 0) {
                tell(i, v[i], WAKE, t, restart);
            }
        }
        return true;
    }

    /**
     * Takes the group to where it stands for good, the few millivolts it has left to go: a transistor that is open
     * would pass microamps for those as long as the group rests.
     */
    private void rest(int g, double t) {
        int[] ns = nodes[g];
        for (int round = 0; round < 3; round++) {
            newton(g, t, FOREVER);
        }
        for (int i = 0; i < ns.length; i++) {
            if (!(Math.abs(x[i] - v[ns[i]]) <= 2 * SETTLED)) {
                return; // it has no such place: a node that nothing holds
            }
        }
        account(g, 0);
        for (int i = 0; i < ns.length; i++) {
            v[ns[i]] = x[i];
        }
    }

    /** The group's step came out with other currents than it was taken to go on with: sets both sums right. */
    private void account(int g, double h) {
        sum(from[g] + h);
        int[] rs = rails[g];
        double[] was = railAmps[g];
        for (int k = 0; k < rs.length; k++) {
            double more = railNow[k] - was[k];
            charge[rs[k]] += more * h;
            amps[rs[k]] += more;
            was[k] = railNow[k];
        }
        int[] cs = chipsOf[g];
        double[] warm = chipWatts[g];
        for (int k = 0; k < cs.length; k++) {
            double more = chipNow[k] - warm[k];
            joules[cs[k]] += more * h;
            watts[cs[k]] += more;
            warm[k] = chipNow[k];
        }
    }

    /** One round of Newton's method on {@link #x}; whether it has settled. */
    private boolean newton(int g, double t, double h) {
        rounds++;
        int[] ns = nodes[g];
        int n = ns.length;
        Arrays.fill(railNow, 0);
        Arrays.fill(chipNow, 0);
        int[] rs = rails[g];
        for (int i = 0; i < n; i++) {
            double[] row = a[i];
            Arrays.fill(row, 0, n, 0);
            int node = ns[i];
            double c = farads[node] / h;
            row[i] = gmin;
            double plate = c * (x[i] - v[node]);
            rhs[i] = -plate - gmin * x[i];
            if (farPlate[node] != Circuit.GROUND) {
                railNow[Arrays.binarySearch(rs, farPlate[node])] -= plate;
            }
        }
        int[] fs = fets[g];
        for (int k = 0; k < fs.length; k++) {
            int f = fs[k];
            int gi = group[gate[f]] == g ? local[gate[f]] : -1;
            int di = group[drain[f]] == g ? local[drain[f]] : -1;
            int si = group[source[f]] == g ? local[source[f]] : -1;
            double vg = gi >= 0 ? x[gi] : foretell(gate[f], t);
            double vd = di >= 0 ? x[di] : foretell(drain[f], t);
            double vs = si >= 0 ? x[si] : foretell(source[f], t);
            double p = sense[f];
            double vds = p * (vd - vs);
            boolean swapped = vds < 0;
            double over = p * (vg - (swapped ? vd : vs)) - threshold[f];
            if (swapped) {
                vds = -vds;
            }
            // the square law of Mosfet, from the higher terminal (hi) to the lower (lo)
            double ids = Mosfet.OFF_CONDUCTANCE * vds, gm = 0, gds = Mosfet.OFF_CONDUCTANCE;
            if (over > 0) {
                double b = beta[f], l = lambda[f], clm = 1 + l * vds;
                if (vds < over) {
                    double core = over * vds - vds * vds / 2;
                    ids += b * core * clm;
                    gm = b * vds * clm;
                    gds += b * ((over - vds) * clm + core * l);
                } else {
                    ids += b / 2 * over * over * clm;
                    gm = b * over * clm;
                    gds += b / 2 * over * over * l;
                }
            }
            chipNow[fetChip[g][k]] += ids * vds;
            double i = p * ids;
            int hi = swapped ? si : di, lo = swapped ? di : si;
            if (hi >= 0) {
                rhs[hi] -= i;
                a[hi][hi] += gds;
                if (lo >= 0) {
                    a[hi][lo] -= gds + gm;
                }
                if (gi >= 0) {
                    a[hi][gi] += gm;
                }
            }
            if (lo >= 0) {
                rhs[lo] += i;
                a[lo][lo] += gds + gm;
                if (hi >= 0) {
                    a[lo][hi] -= gds;
                }
                if (gi >= 0) {
                    a[lo][gi] -= gm;
                }
            }
            double down = swapped ? -i : i; // from drain to source
            if (fetDrainRail[g][k] >= 0) {
                railNow[fetDrainRail[g][k]] += down;
            }
            if (fetSourceRail[g][k] >= 0) {
                railNow[fetSourceRail[g][k]] -= down;
            }
        }
        for (int i = 0; i < n; i++) {
            siemens[i] = a[i][i];
            a[i][i] += farads[ns[i]] / h;
        }
        // each row's diagonal is its largest (a capacitor and every channel on it), so no pivoting
        for (int c = 0; c < n - 1; c++) {
            double[] pivot = a[c];
            double inverse = 1 / pivot[c];
            for (int r = c + 1; r < n; r++) {
                double[] row = a[r];
                double m = row[c] * inverse;
                if (m != 0) {
                    for (int j = c + 1; j < n; j++) {
                        row[j] -= m * pivot[j];
                    }
                    rhs[r] -= m * rhs[c];
                }
            }
        }
        double worst = 0;
        for (int c = n - 1; c >= 0; c--) {
            double q = rhs[c];
            double[] row = a[c];
            for (int j = c + 1; j < n; j++) {
                q -= row[j] * rhs[j];
            }
            rhs[c] = q / row[c];
        }
        for (int i = 0; i < n; i++) {
            double by = rhs[i];
            worst = Math.max(worst, Math.abs(by));
            x[i] += Math.max(-1, Math.min(1, by));
        }
        return worst < NEWTON_VOLTS;
    }
}
