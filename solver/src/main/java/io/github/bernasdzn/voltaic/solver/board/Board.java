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
package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.element.Barretter;
import io.github.bernasdzn.voltaic.solver.element.Bjt;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import io.github.bernasdzn.voltaic.solver.element.Coils;
import io.github.bernasdzn.voltaic.solver.element.CurrentSource;
import io.github.bernasdzn.voltaic.solver.element.Photocell;
import io.github.bernasdzn.voltaic.solver.element.Thermistor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Fuse;
import io.github.bernasdzn.voltaic.solver.element.GlowTube;
import io.github.bernasdzn.voltaic.solver.element.Buzzer;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Lamp;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Pentode;
import io.github.bernasdzn.voltaic.solver.element.PlaybackSource;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.Thyratron;
import io.github.bernasdzn.voltaic.solver.element.Triode;
import io.github.bernasdzn.voltaic.solver.element.Varistor;
import io.github.bernasdzn.voltaic.solver.element.Vfet;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.rf.Aerial;
import io.github.bernasdzn.voltaic.solver.rf.Band;
import io.github.bernasdzn.voltaic.solver.rf.Characteristic;
import io.github.bernasdzn.voltaic.solver.rf.CoupledCoils;
import io.github.bernasdzn.voltaic.solver.rf.DiodeLaw;
import io.github.bernasdzn.voltaic.solver.rf.EnvCapacitor;
import io.github.bernasdzn.voltaic.solver.rf.EnvCoupledCoils;
import io.github.bernasdzn.voltaic.solver.rf.EnvInductor;
import io.github.bernasdzn.voltaic.solver.rf.EnvResistor;
import io.github.bernasdzn.voltaic.solver.rf.SampledDevice;
import io.github.bernasdzn.voltaic.solver.rf.SparkGap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link BoardDesign} turned into a circuit, ready to run. Every part is a real
 * solver element (resistors, capacitors, inductors, diodes, MOSFETs), so a board
 * behaves exactly as its schematic does, with no truth tables anywhere.
 *
 * <p>Wires join grid points into nets. The board's ground is the net of its first
 * GND pin. The outside world meets the board at every pin (at the first pin on each
 * net; the others are joined to it by copper) as a Thevenin equivalent, a voltage
 * source behind a resistance ({@link #setPinDrive}); an OUT pin reaches its edge through {@link #OUTPUT_RESISTANCE}
 * of trace and connector, and an IN pin is held low by {@link #INPUT_PULLDOWN} when
 * nothing drives it. {@link #takePinEquivalents} gives the board's own
 * equivalent at each edge back, so the grid can be told what it is connected to
 * (see {@link BoardDevice}).
 *
 * <p>The board runs on its own (on a {@link io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator}
 * or in the drafting table's preview), so it can be stepped far faster than the game ticks.
 * Inputs may only be changed between advances.
 */
public final class Board {
    /** Gate threshold of the board's MOSFETs. */
    public static final double THRESHOLD = 1.0;
    /**
     * Resistance in series with each output: the trace and the edge connector. Low
     * enough that a card can drive a relay coil or an 8 ohm speaker, if its driver
     * transistor is big enough.
     */
    public static final double OUTPUT_RESISTANCE = 1;
    /** Unknowns above which a board's matrix is kept sparse (see {@link Circuit#setSparseThreshold}). */
    static final int SPARSE_THRESHOLD = 8;
    /**
     * Pull-down from each input pin to the board's ground, in the edge connector, so an
     * input left open (a switch opened, a wire cut) reads low instead of floating.
     */
    public static final double INPUT_PULLDOWN = 100_000;
    /** Whether the board has logic chips on it. */
    private boolean chips;
    private boolean plain;
    /** Discrete MOSFETs, which may be wired as latches (see {@link #setPinDrive}). */
    private boolean fets;

    // ---- sensors: the board's surroundings ------------------------------------------------

    private Surroundings surroundings = Surroundings.DEFAULT;
    private final List<Thermistor> thermistors = new ArrayList<>();
    private final List<PartModel.Ldr> photocells = new ArrayList<>();
    private final List<PartModel.Photo> photodiodes = new ArrayList<>();
    /** Other parts that are told the light on the board (lux), and its air's temperature (deg C). */
    final List<java.util.function.DoubleConsumer> lightSensors = new ArrayList<>();
    final List<java.util.function.DoubleConsumer> airSensors = new ArrayList<>();
    private final List<CarbonMicrophone> microphones = new ArrayList<>();
    /** Search coils: the inductor, and its inductance in free air. */
    private final List<Object[]> searchCoils = new ArrayList<>();
    /** Winding resistance of a search coil of 1 mH; it grows as the root of the inductance (more wire). */
    static final double COIL_OHMS_PER_ROOT_MILLIHENRY = 2;

    /** What the world around the board is doing to its sensors now. */
    public Surroundings surroundings() {
        return surroundings;
    }

    /**
     * Hands the board its surroundings: the air a thermistor lags, the light on a photocell
     * or photodiode, the iron near a search coil. Only between advances.
     */
    public void setSurroundings(Surroundings s) {
        each(b -> {
            b.surroundings = s == null ? Surroundings.DEFAULT : s;
            b.pushSurroundings();
        });
    }

    private void pushSurroundings() {
        Surroundings s = surroundings;
        for (Thermistor t : thermistors) {
            t.setAmbient(s.ambientCelsius());
        }
        for (PartModel.Ldr c : photocells) {
            c.setLux(s.lux());
        }
        for (PartModel.Photo d : photodiodes) {
            d.setLux(s.lux());
        }
        for (var sensor : lightSensors) {
            sensor.accept(s.lux());
        }
        for (var sensor : airSensors) {
            sensor.accept(s.ambientCelsius());
        }
        for (Object[] c : searchCoils) {
            double l = (double) c[1] * (1 + s.ferrous());
            Inductor coil = (Inductor) c[0];
            if (Math.abs(l - coil.inductance()) > 1e-9 * coil.inductance()) {
                coil.setInductance(l);
            }
        }
    }

    /**
     * A sound reaches every microphone on the board now: a burst of {@code pressurePa}
     * (peak, at the diaphragm) at {@code frequencyHz}, starting at the circuit's time. Only between advances.
     */
    public void hearSound(double pressurePa, double frequencyHz) {
        if (circuit == null) {
            return;
        }
        double now = circuit.time();
        each(b -> b.microphones.forEach(m -> m.hear(pressurePa, frequencyHz, now)));
    }

    /**
     * The next stretch of a sound that reaches every microphone as it is made (a voice): pressures in
     * pascals at {@link CarbonMicrophone#RATE}, on from the last stretch. Only between advances.
     */
    public void hearSound(float[] pascals) {
        if (circuit == null) {
            return;
        }
        each(b -> b.microphones.forEach(m -> m.hear(pascals, circuit.time())));
    }

    /** Whether the board has anything that senses its surroundings (works from the design alone). */
    public boolean hasSensors() {
        return any(b -> b.design.hasSensors());
    }

    /** Whether the board has a microphone. */
    public boolean hasMicrophone() {
        return any(b -> b.design.hasMicrophone());
    }

    /** Whether the board carries logic chips. */
    public boolean hasChips() {
        return chips;
    }

    /**
     * Whether nothing on the board keeps time or makes a sound: keys, lamps, displays and what
     * joins them, all of it as the pins and the hands on it have it.
     */
    public boolean isPlain() {
        return plain;
    }

    private static boolean isPlain(BoardDesign d) {
        for (BoardDesign.Part p : d.parts()) {
            BoardDesign.Kind k = p.kind();
            boolean plain = switch (k.category) {
                case "traces", "control", "output", "protection", "semiconductor", "other" -> k != BoardDesign.Kind.SPEAKER
                    && k != BoardDesign.Kind.BUZZER && k != BoardDesign.Kind.NEON;
                default -> k == BoardDesign.Kind.RESISTOR || k == BoardDesign.Kind.RESISTOR_NETWORK;
            };
            if (!plain) {
                return false;
            }
        }
        return true;
    }

    /** Amps of error a step may make in a coil that doesn't say itself what it can bear. */
    static final double COIL_TOLERANCE = 1e-3;

    private static boolean hasChip(BoardDesign d) {
        for (BoardDesign.Part p : d.parts()) {
            if (p.kind().isChip()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the design can ring: a coil and a capacitor. The default backward-Euler rule
     * takes energy out of a tank at every step, so at twenty steps a cycle it rings as if its
     * Q were 6 whatever the coil's wire allows; such boards use the trapezoidal rule, as the
     * grid and the radio boards do, which leaves the ringing to the parts.
     */
    private static boolean hasTank(BoardDesign d) {
        boolean coil = false, capacitor = false;
        for (BoardDesign.Part p : d.parts()) {
            switch (p.kind()) {
                case INDUCTOR, SEARCH_COIL, COIL, COUPLER -> coil = true;
                case CAPACITOR, ELECTROLYTIC, VARCAP -> capacitor = true;
                default -> {
                }
            }
        }
        return coil && capacitor;
    }

    /**
     * Whether the design is a microphone with nothing but transistors after it. Their filters ring as a tank does,
     * though there is no coil in them: by the backward-Euler rule the colour organ's heard a note a quarter weaker
     * than it was, and took more steps for it. Not with an amplifier chip, a loudspeaker or a buzzer there: see
     * where the rule is set.
     */
    private static boolean filtersSound(BoardDesign d) {
        return d.hasMicrophone() && d.parts().stream().map(BoardDesign.Part::kind)
            .noneMatch(k -> k.isIntegrated() || k == BoardDesign.Kind.SPEAKER || k == BoardDesign.Kind.BUZZER);
    }

    /** Volts of error a step may make on a board that {@linkplain #hasTank can ring}. */
    static final double TANK_TOLERANCE = 0.003;

    /** An input pin moving more than this between ticks is an edge the board follows closely. */
    static final double INPUT_STEP = 0.5;
    /** What an output with nothing on it sees. */
    public static final double OPEN = 1e8;
    /** Smallest outside resistance an output can see. */
    public static final double SHORT = 1e-3;

    /** Mistakes that keep a design from running. */
    public enum Problem {
        /** No GND pin: nothing to measure voltages from. */
        NO_GROUND,
        /** No longer raised: a board may run without a VCC pin (a passive board runs off its inputs). */
        NO_SUPPLY,
        /** A VCC pin is on the GND net. */
        SUPPLY_SHORTED,
        /** No longer raised: every pin meets the outside through its own equivalent, so tied inputs are just copper. */
        INPUT_SHORTED
    }

    private final BoardDesign design;
    private static final int PLANE = BoardDesign.WIDTH * BoardDesign.HEIGHT;
    /** Net of each point of each layer, layer by layer. */
    private final int[] netOfPoint;
    private final int layers;
    private final int netCount;
    private final List<Problem> problems = new ArrayList<>();
    private final Circuit circuit;
    private final int[] nodeOfNet;
    private final Element[] partElements;
    /** Parts with state of their own (lights, meters, relays, wear), by part index; null for the rest. */
    private final PartModel[] models;
    private boolean redstone;
    /** The wiper-to-far-end half of each potentiometer's track, by part index. */
    private final Resistor[] potFarHalf;
    /** The second throw of each slide switch, by part index. */
    final Switch[] farThrow;
    /** Where each hand control stands: 0 or 1 for a switch or button, 0..1 for a potentiometer. */
    private final double[] controls;
    /*
     * The pins. Each net with pins on it meets the outside world at one edge: a
     * Thevenin equivalent (a source behind a resistance) from an edge node to ground,
     * fed through its first pin, the net's lead. The other pins on that net are tied to
     * the lead by the board's copper; pins on the ground net are tied to the reference
     * pin (the first GND pin), which the board's ground is measured from.
     */
    private final int[] pinNet;
    private final int[] pinEdge;
    private final int[] pinTie;
    private int referencePin = -1;
    private final List<EdgeSource> edgeSources = new ArrayList<>();
    private final List<Resistor> edgeResistors = new ArrayList<>();
    private final List<Integer> edgeNodes = new ArrayList<>();
    /** The nodes between those edges' resistors and sources: what the outside is said to come to. */
    private final java.util.BitSet edgeFar;
    private final List<Integer> edgeNets = new ArrayList<>();
    private double[] meanEdgeCurrent = new double[0];
    private double[] meanEdgePower = new double[0];
    /** The carrier band, for a board with radio parts or radio-frequency tanks; else null. */
    private CarrierPlane plane;
    /** What each tuning part turns, by part index: {baseband, envelope} elements. */
    private Object[][] tuning;
    private int gndNet = -1;
    /** The aerial on each AERIAL pin, by pin index; null elsewhere. */
    private Aerial[] aerials = new Aerial[0];

    // ---- boards on a bus (see BoardBus) --------------------------------------------------------

    /** The boards plugged into this bus: all of them are one circuit. None on any other board. */
    private final Board[] cards;
    /** The bus this board is plugged into, or null. */
    private final Board bus;
    /** The nodes of a bus's wires by name (see {@link BoardBus#wireOf}). */
    private Map<String, Integer> wires;
    /** By pin of a board on a bus: whether it meets the other boards and not the world. */
    private boolean[] plugged = new boolean[0];

    /** The node of the wire {@code name} of this bus, made when first asked for. */
    private int wire(String name) {
        return wires.computeIfAbsent(name, k -> circuit.addNode());
    }

    /** Volts on the wire {@code name} of this bus; 0 if nothing is on it. */
    double wireVoltage(String name) {
        Integer node = wires.get(name);
        return node == null ? 0 : circuit.nodeVoltage(node);
    }

    /** What is plugged in at {@code place}. */
    Board card(int place) {
        return cards[place];
    }

    /** The board that has the circuit: the bus, for one that is plugged in. */
    private Board whole() {
        return bus == null ? this : bus;
    }

    /** Does {@code what} with this board, and with every board on it. */
    private void each(java.util.function.Consumer<Board> what) {
        what.accept(this);
        for (Board c : cards) {
            what.accept(c);
        }
    }

    private boolean any(java.util.function.Predicate<Board> what) {
        return what.test(this) || Arrays.stream(cards).anyMatch(what);
    }

    /** Whether pin {@code pin} is plugged into a bus, on a wire of it that other boards are on too: no wire of the world's can reach it. */
    public boolean pinPlugged(int pin) {
        return pin >= 0 && pin < plugged.length && plugged[pin];
    }

    public Board(BoardDesign design) {
        this(design, null, List.of(), List.of());
    }

    /** A bus with these boards and fittings on it; {@code design} has its ground and says its volts. */
    Board(BoardDesign design, List<BoardDesign> cards, List<BoardBus.Fitting> fittings) {
        this(design, null, cards, fittings);
    }

    private Board(BoardDesign design, Board bus, List<BoardDesign> plugIn, List<BoardBus.Fitting> fittings) {
        this.bus = bus;
        cards = new Board[plugIn.size()];
        edgeFar = bus == null ? new java.util.BitSet() : bus.edgeFar;
        this.design = design.copy();
        BoardDesign d = this.design;
        int w = BoardDesign.WIDTH;
        layers = d.layers();
        netOfPoint = new int[PLANE * layers];

        // nets: union-find over the points of every copper layer. Traces join points on
        // their own layer; anything through the board (leads, pins, vias) joins every
        // layer at its point, and a jumper joins its two ends.
        int[] parent = new int[netOfPoint.length];
        boolean[] used = new boolean[netOfPoint.length];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        // a plane (an inner layer poured solid) joins the holes tied to it, and passes every
        // other hole in a clearance ring: those points of the plane are not copper
        boolean[] tied = new boolean[netOfPoint.length];
        boolean[] hole = holes(d);
        for (BoardDesign.Part p : d.parts()) {
            int[][] t = p.terminals();
            if (p.kind().isTrace()) {
                int base = p.layer() * PLANE;
                for (int[] pt : t) {
                    used[base + pt[1] * w + pt[0]] = true;
                }
                union(parent, base + t[0][1] * w + t[0][0], base + t[1][1] * w + t[1][0]);
                continue;
            }
            for (int[] pt : t) {
                throughHole(parent, used, pt[1] * w + pt[0]);
            }
            if (p.kind() == BoardDesign.Kind.TIE && d.isPlane(p.layer())) {
                int at = p.y() * w + p.x();
                tied[p.layer() * PLANE + at] = true;
                used[p.layer() * PLANE + at] = true;
                union(parent, at, p.layer() * PLANE + at);
            }
            if (p.kind() == BoardDesign.Kind.JUMPER) {
                union(parent, t[0][1] * w + t[0][0], t[1][1] * w + t[1][0]);
            }
        }
        for (BoardDesign.Pin pin : d.pins()) {
            throughHole(parent, used, pin.y() * w + pin.x());
        }
        for (int l = 0; l < layers; l++) {
            if (!d.isPlane(l)) {
                continue;
            }
            int first = -1;
            for (int i = 0; i < PLANE; i++) {
                if (tied[l * PLANE + i]) {
                    first = l * PLANE + i;
                    break;
                }
            }
            if (first < 0) {
                continue; // a plane tied to nothing is copper on no net
            }
            for (int i = 0; i < PLANE; i++) {
                int k = l * PLANE + i;
                if (tied[k] || !hole[i]) {
                    used[k] = true;
                    union(parent, first, k);
                }
            }
        }
        int[] netOfRoot = new int[parent.length];
        Arrays.fill(netOfRoot, -1);
        Arrays.fill(netOfPoint, -1);
        int nets = 0;
        for (int i = 0; i < parent.length; i++) {
            if (used[i]) {
                int r = find(parent, i);
                if (netOfRoot[r] < 0) {
                    netOfRoot[r] = nets++;
                }
                netOfPoint[i] = netOfRoot[r];
            }
        }
        netCount = nets;

        List<BoardDesign.Pin> pins = d.pins();
        pinNet = new int[pins.size()];
        pinEdge = new int[pins.size()];
        pinTie = new int[pins.size()];
        Arrays.fill(pinEdge, -1);
        Arrays.fill(pinTie, -1);
        int gnd = -1;
        for (int i = 0; i < pins.size(); i++) {
            BoardDesign.Pin pin = pins.get(i);
            pinNet[i] = netAt(pin.x(), pin.y());
            if (pin.kind() == BoardDesign.PinKind.GND && referencePin < 0) {
                referencePin = i;
                gnd = pinNet[i];
            }
        }
        if (gnd < 0) {
            problems.add(Problem.NO_GROUND);
        }
        gndNet = gnd;
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).kind() == BoardDesign.PinKind.VCC && gnd >= 0 && pinNet[i] == gnd
                && !problems.contains(Problem.SUPPLY_SHORTED)) {
                problems.add(Problem.SUPPLY_SHORTED);
            }
        }

        partElements = new Element[d.parts().size()];
        models = new PartModel[d.parts().size()];
        potFarHalf = new Resistor[d.parts().size()];
        farThrow = new Switch[d.parts().size()];
        controls = new double[d.parts().size()];
        for (int i = 0; i < controls.length; i++) {
            controls[i] = d.parts().get(i).kind().isContinuousControl() ? 0.5 : 0;
        }
        nodeOfNet = new int[netCount];
        if (!problems.isEmpty()) {
            circuit = null;
            return;
        }
        if (bus != null) {
            circuit = bus.circuit;
            plugIn(gnd);
            return;
        }
        circuit = new Circuit();
        // no latency: a board's signals are small (a valve set's millivolts of audio, a
        // MOSFET's gate), well under the tolerances a node is held still to, and holding
        // the input of a high-gain stage still is wrong by its gain. Boards are small
        // enough to solve whole
        circuit.setLatencyEnabled(false);
        // and sparse from far smaller than a network: a board's diodes and transistors move
        // every Newton iteration, so it refactors every time, and a dense LU of its 16-24
        // unknowns was 70 % of a tone detector's time (sparse made it and the audio amplifier
        // 2.5 times cheaper with a whistle on, the same steps and the same answers)
        circuit.setSparseThreshold(Math.min(Circuit.DEFAULT_SPARSE_THRESHOLD, SPARSE_THRESHOLD));
        for (int n = 0; n < netCount; n++) {
            nodeOfNet[n] = n == gnd ? Circuit.GROUND : circuit.addNode();
        }
        tuning = new Object[d.parts().size()][];
        if (wantsCarrierBand(d)) {
            plane = new CarrierPlane(circuit, initialFrequency(gnd), d.encode().hashCode());
        }
        List<BoardDesign.Part> parts = d.parts();
        java.util.BitSet inside = new java.util.BitSet(); // the inner nodes of parts that aren't chips
        for (int i = 0; i < parts.size(); i++) {
            int first = circuit.nodeCount();
            partElements[i] = addPart(parts.get(i), i);
            if (!parts.get(i).kind().isChip()) {
                inside.set(first, circuit.nodeCount());
            }
        }
        List<BoardDesign> all = new ArrayList<>(List.of(d));
        List<String> fitted = new ArrayList<>();
        if (cards.length > 0) {
            wires = new HashMap<>(Map.of("GND", Circuit.GROUND));
            for (int k = 0; k < cards.length; k++) {
                cards[k] = new Board(plugIn.get(k), this, List.of(), List.of());
                all.add(cards[k].design);
            }
            for (BoardBus.Fitting f : fittings) {
                java.util.Set<String> on = new java.util.HashSet<>();
                f.build(circuit, asked -> {
                    String name = asked.equals("VCC") ? BoardBus.supplyWire(d.supplyVoltage()) : asked;
                    on.add(name);
                    return wire(name);
                }, d.supplyVoltage());
                fitted.addAll(on);
            }
        }
        pushSurroundings();
        chips = !fittings.isEmpty() || all.stream().anyMatch(Board::hasChip);
        plain = all.stream().allMatch(Board::isPlain);
        circuit.setHoldsLinear(true);
        if (plane == null && !chips && hasTank(d)) {
            circuit.setIntegration(Circuit.Integration.TRAPEZOIDAL);
            circuit.setStepTolerance(TANK_TOLERANCE, 0.0002);
        } else if (plane == null && filtersSound(d)) {
            circuit.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        } else if (plane == null && all.stream().flatMap(b -> b.parts().stream()).anyMatch(
            p -> p.kind() == BoardDesign.Kind.SPEAKER || p.kind() == BoardDesign.Kind.BUZZER || p.kind() == BoardDesign.Kind.MICROPHONE)) {
            // (not the trapezoidal rule for these: a VT386 on a supply still coming up then sings to itself at
            // tens of kilohertz, which backward Euler damps, and a tick took twelve thousand steps)
            circuit.setCoilTolerance(COIL_TOLERANCE);
            // (an amplifier's inner nodes follow the sound at once and store next to nothing: how they bend
            // is no error, and going by it took twice the steps)
            circuit.setErrorThroughMatrix(true);
        }
        fets = plane == null && all.stream().flatMap(b -> b.parts().stream()).anyMatch(p -> p.kind() == BoardDesign.Kind.NMOS || p.kind() == BoardDesign.Kind.PMOS);
        if (chips) {
            // a chip's nodes switch in nanoseconds: steps after an edge start that short
            circuit.setStepBounds(1e-10, Double.POSITIVE_INFINITY, LogicIc.RESTART_STEP);
            // the steps that run into an edge mostly fail (each latch's flip is shorter than the
            // step that reaches it), and a failed try at 30 iterations was most of an edge's cost
            circuit.setAdvanceIterations(LogicIc.ADVANCE_ITERATIONS);
            if (plane == null) {
                // most of a logic board sits still between edges, so quiet nodes may be held
                // (latency), as on the grid. A looser step tolerance would let latency hold a
                // node that a gate is slowly pulling across (an adder's sum stuck at 4.3 V)
                circuit.setStepTolerance(LogicIc.STEP_TOLERANCE, 0.02);
                latencyAllowed = !any(b -> !b.chipsWired(b.gndNet));
                // see updateLatency, once the pins' edges are in
            }
        }
        for (Object[] g : pendingGaps) {
            linkTank((SparkGap) g[0], (int) g[1], (int) g[2]);
        }
        pendingGaps.clear();
        PartModel[] modelled = java.util.stream.Stream.concat(Arrays.stream(models),
            Arrays.stream(cards).flatMap(c -> Arrays.stream(c.models)))
            .filter(m -> m != null).toArray(PartModel[]::new);
        circuit.addStepListener((time, dt) -> {
            for (PartModel m : modelled) {
                m.stepped(dt);
            }
            sinceSample += dt;
            if (sinceSample >= Copper.SAMPLE_INTERVAL) {
                each(Board::sampleCopper);
                sinceSample = 0;
            }
        });
        // which of a bus's wires more than one of what is on it uses, and which supplies have their edge
        Map<String, Integer> users = new HashMap<>();
        for (Board c : cards) {
            c.design.pins().stream().map(p -> BoardBus.wireOf(c.design, p)).distinct()
                .forEach(name -> users.merge(name, 1, Integer::sum));
        }
        fitted.forEach(name -> users.merge(name, 1, Integer::sum));
        java.util.Set<String> fed = new java.util.HashSet<>();
        for (Board c : cards) {
            c.chips = chips;
            c.plain = plain;
            c.fets = fets;
            c.meetWorld(users, fed);
        }
        meetWorld(Map.of(), fed);
        if (latencyAllowed) {
            // what the chips' own gates do between edges may be held; the rest of the board
            // may be anything, an amplifier's input among it, or the film of an electrolytic
            // behind its series resistance: held, that kept a slow timer's capacitor from
            // ever running down
            inside.stream().forEach(circuit::keepAwake);
            each(Board::keepPartsAwake);
            updateLatency();
        } else {
            circuit.setLatencyEnabled(false);
        }
        each(Board::buildCopper);
        aerials = new Aerial[pins.size()];
        if (plane != null) {
            int earthNode = Circuit.GROUND;
            for (int i = 0; i < pins.size(); i++) {
                if (pins.get(i).kind() == BoardDesign.PinKind.EARTH) {
                    earthNode = nodeOfNet[pinNet[i]];
                    break;
                }
            }
            for (int i = 0; i < pins.size(); i++) {
                if (pins.get(i).kind() == BoardDesign.PinKind.AERIAL) {
                    int node = nodeOfNet[pinNet[i]];
                    plane.tank(plane.of(node));
                    aerials[i] = new Aerial(circuit, plane.band, plane.of(node), plane.of(earthNode));
                }
            }
        }
    }

    /**
     * Gives every net with pins on it its edge to the world, but for the ones that only meet other boards.
     *
     * @param users on a bus: how many of what is on it use each wire
     * @param fed the supply wires that have their edge already
     */
    private void meetWorld(Map<String, Integer> users, java.util.Set<String> fed) {
        List<BoardDesign.Pin> pins = design.pins();
        plugged = new boolean[bus == null ? 0 : pins.size()];
        for (int i = 0; i < pins.size(); i++) {
            if (i == referencePin || isRadioPin(pins.get(i).kind())) {
                continue;
            }
            int net = pinNet[i];
            if (net == gndNet) {
                pinTie[i] = referencePin;
                continue;
            }
            BoardDesign.PinKind kind = pins.get(i).kind();
            if (bus != null) {
                String wire = BoardBus.wireOf(design, pins.get(i));
                plugged[i] = kind != BoardDesign.PinKind.VCC && !wire.isEmpty() && users.get(wire) > 1;
                if (plugged[i] || kind == BoardDesign.PinKind.VCC && !fed.add(wire)) {
                    continue; // (one edge a supply: the world side of a bus has all its supply pins on one copper)
                }
            }
            int lead = -1;
            for (int j = 0; j < i; j++) {
                if (pinNet[j] == net && !isRadioPin(pins.get(j).kind()) && (pinEdge[j] >= 0 || pinTie[j] >= 0)) {
                    lead = j;
                    break;
                }
            }
            if (lead >= 0) {
                pinTie[i] = lead;
                continue;
            }
            // the net's lead pin: its edge
            boolean input = false;
            for (int j = i; j < pins.size(); j++) {
                input |= pinNet[j] == net && pins.get(j).kind() == BoardDesign.PinKind.IN;
            }
            if (input) {
                circuit.add(new Resistor(nodeOfNet[net], Circuit.GROUND, INPUT_PULLDOWN));
            }
            int node = nodeOfNet[net];
            if (kind == BoardDesign.PinKind.OUT) {
                node = circuit.addNode();
                circuit.add(new Resistor(nodeOfNet[net], node, OUTPUT_RESISTANCE));
            }
            pinEdge[i] = edgeSources.size();
            boolean driven = kind == BoardDesign.PinKind.VCC || kind == BoardDesign.PinKind.IN;
            addEdge(node, net, design.supplyOf(pins.get(i)), driven ? SHORT : OPEN);
        }
        meanEdgeCurrent = new double[edgeSources.size()];
        meanEdgePower = new double[edgeSources.size()];
    }

    /** Makes this board's circuit part of its bus's. */
    private void plugIn(int gnd) {
        Arrays.fill(nodeOfNet, -1);
        nodeOfNet[gnd] = Circuit.GROUND;
        List<BoardDesign.Pin> pins = design.pins();
        for (int i = 0; i < pins.size(); i++) {
            String wire = BoardBus.wireOf(design, pins.get(i));
            if (wire.isEmpty()) {
                continue;
            }
            int net = pinNet[i], node = bus.wire(wire);
            if (nodeOfNet[net] < 0) {
                nodeOfNet[net] = node;
            } else if (nodeOfNet[net] != node) {
                circuit.add(new Resistor(nodeOfNet[net], node, SHORT)); // two wires of the bus, joined by the board
            }
        }
        for (int n = 0; n < netCount; n++) {
            if (nodeOfNet[n] < 0) {
                nodeOfNet[n] = circuit.addNode();
            }
        }
        List<BoardDesign.Part> parts = design.parts();
        tuning = new Object[parts.size()][];
        for (int i = 0; i < parts.size(); i++) {
            partElements[i] = addPart(parts.get(i), i);
        }
        pendingGaps.clear();
        pushSurroundings();
        aerials = new Aerial[pins.size()];
    }

    /** Leaves nothing at rest that a part other than a chip is on. */
    private void keepPartsAwake() {
        for (BoardDesign.Part p : design.parts()) {
            if (!p.kind().isChip()) {
                for (int[] t : p.terminals()) {
                    if (netAt(t[0], t[1]) >= 0) {
                        circuit.keepAwake(nodeOfNet[netAt(t[0], t[1])]);
                    }
                }
            }
        }
    }

    // ---- copper ----------------------------------------------------------------------

    /** The board's copper as metal (see {@link Copper}), or null if the board can't run. */
    public Copper copper() {
        return copper;
    }

    private Copper copper;
    private double sinceSample;
    /** Grid point of each copper port, and the port of each grid point (-1 where none). */
    private int[] portPoint = new int[0];
    private int[] portOfPoint;
    /** Who reports the current at each port: element, port, how to read it, sign. */
    private final List<Object> contribSource = new ArrayList<>();
    private int[] contribPort = new int[0];
    private byte[] contribMode = new byte[0];
    private double[] contribSign = new double[0];
    private double[] portValues = new double[0];
    /** Currents through the board between pins tied on the grid side, A, set each tick: into each pin's port. */
    private double[] tieCurrent = new double[0];
    private static final byte ELEMENT = 0, BASE = 1, EMITTER = 2, EDGE = 3;

    private int port(int x, int y) {
        int at = y * BoardDesign.WIDTH + x;
        if (portOfPoint[at] < 0) {
            portOfPoint[at] = portPoint.length;
            portPoint = Arrays.copyOf(portPoint, portPoint.length + 1);
            portPoint[portPoint.length - 1] = at;
        }
        return portOfPoint[at];
    }

    private final List<int[]> contribs = new ArrayList<>();

    private void contribute(Object source, int[] at, byte mode, double sign) {
        if (source == null || at == null) {
            return;
        }
        contribSource.add(source);
        contribs.add(new int[] {port(at[0], at[1]), mode});
        contribSign = Arrays.copyOf(contribSign, contribSign.length + 1);
        contribSign[contribSign.length - 1] = sign;
    }

    /**
     * Registers where each part's and pin's current enters the copper, then builds the
     * copper. Parts whose lead currents the solver doesn't report one by one (valves, the
     * stepper, radio couplers) are left out: their currents are small.
     */
    private void sampleCopper() {
        if (copper != null) {
            copper.accumulate(portCurrents(), whole().sinceSample);
        }
    }

    private void buildCopper() {
        portOfPoint = new int[PLANE];
        Arrays.fill(portOfPoint, -1);
        List<BoardDesign.Part> parts = design.parts();
        for (int i = 0; i < parts.size(); i++) {
            BoardDesign.Part p = parts.get(i);
            int[][] t = p.terminals();
            Element e = partElements[i];
            BoardDesign.Kind k = p.kind();
            if (k.isTrace() || k.isHole() || k == BoardDesign.Kind.JUMPER || k == BoardDesign.Kind.LABEL || e == null) {
                continue;
            }
            Object[][] flows = models[i] == null ? null : models[i].flows();
            if (flows != null) {
                for (Object[] f : flows) {
                    contribute(f[0], t[(int) f[1]], ELEMENT, -1);
                    contribute(f[0], t[(int) f[2]], ELEMENT, 1);
                }
            } else if (models[i] instanceof PartModel.Relay r) {
                contribute(r.main, t[0], ELEMENT, -1);
                contribute(r.main, t[1], ELEMENT, 1);
                for (int pole = 0; pole < r.normallyOpen.length; pole++) {
                    int com = 2 + 3 * pole;
                    contribute(r.normallyOpen[pole], t[com], ELEMENT, -1);
                    contribute(r.normallyOpen[pole], t[com + 1], ELEMENT, 1);
                    contribute(r.normallyClosed[pole], t[com], ELEMENT, -1);
                    contribute(r.normallyClosed[pole], t[com + 2], ELEMENT, 1);
                }
            } else if (e instanceof Bjt) {
                // base, collector, emitter: the collector and base currents go in, both come out of the emitter
                contribute(e, t[1], ELEMENT, -1);
                contribute(e, t[0], BASE, -1);
                contribute(e, t[2], EMITTER, 1);
            } else if (k.isTransistor()) {
                // gate, drain, source: current from drain to source
                contribute(e, t[1], ELEMENT, -1);
                contribute(e, t[2], ELEMENT, 1);
            } else if (k == BoardDesign.Kind.SLIDE_SWITCH) {
                contribute(e, t[1], ELEMENT, -1);
                contribute(e, t[0], ELEMENT, 1);
                contribute(farThrow[i], t[1], ELEMENT, -1);
                contribute(farThrow[i], t[2], ELEMENT, 1);
            } else if (k == BoardDesign.Kind.POT) {
                contribute(e, t[0], ELEMENT, -1);
                contribute(e, t[1], ELEMENT, 1);
                contribute(potFarHalf[i], t[1], ELEMENT, -1);
                contribute(potFarHalf[i], t[2], ELEMENT, 1);
            } else if (t.length == 2) {
                // current from the first lead to the second
                contribute(e, t[0], ELEMENT, -1);
                contribute(e, t[1], ELEMENT, 1);
            }
        }
        List<BoardDesign.Pin> pins = design.pins();
        for (int i = 0; i < pins.size(); i++) {
            BoardDesign.Pin pin = pins.get(i);
            port(pin.x(), pin.y());
            if (pinEdge[i] >= 0) {
                EdgeSource src = edgeSources.get(pinEdge[i]);
                // into the board at the pin; back out through the reference pin, where the
                // board's ground meets the outside
                contribute(src, new int[] {pin.x(), pin.y()}, EDGE, 1);
                if (referencePin >= 0) {
                    BoardDesign.Pin ref = pins.get(referencePin);
                    contribute(src, new int[] {ref.x(), ref.y()}, EDGE, -1);
                }
            }
        }
        contribPort = new int[contribs.size()];
        contribMode = new byte[contribs.size()];
        for (int c = 0; c < contribs.size(); c++) {
            contribPort[c] = contribs.get(c)[0];
            contribMode[c] = (byte) contribs.get(c)[1];
        }
        contribs.clear();
        portValues = new double[portPoint.length];
        tieCurrent = new double[pins.size()];
        copper = Copper.build(this, portPoint);
    }

    /** The current into the copper at each port now. */
    double[] portCurrents() {
        double[] v = portValues;
        Arrays.fill(v, 0);
        for (int c = 0; c < contribPort.length; c++) {
            Object src = contribSource.get(c);
            double i = switch (contribMode[c]) {
                case BASE -> ((Bjt) src).baseCurrent();
                case EMITTER -> ((Bjt) src).current() + ((Bjt) src).baseCurrent();
                default -> ((Element) src).current();
            };
            v[contribPort[c]] += contribSign[c] * i;
        }
        List<BoardDesign.Pin> pins = design.pins();
        for (int p = 0; p < tieCurrent.length; p++) {
            if (tieCurrent[p] != 0 && pinTie[p] >= 0) {
                BoardDesign.Pin a = pins.get(p), b = pins.get(pinTie[p]);
                v[portOfPoint[a.y() * BoardDesign.WIDTH + a.x()]] += tieCurrent[p];
                v[portOfPoint[b.y() * BoardDesign.WIDTH + b.x()]] -= tieCurrent[p];
            }
        }
        return v;
    }

    /**
     * The current passing through the board from pin {@code pin} to the pin it is tied to
     * (see {@link #pinTie}), which flows in the outside world's model of the board's
     * copper rather than the board's own circuit. Held until set again.
     */
    public void setTieCurrent(int pin, double amps) {
        if (pin >= 0 && pin < tieCurrent.length) {
            tieCurrent[pin] = amps;
        }
    }

    /**
     * The least resistance the board's own resistors put between pin {@code pin} and the first
     * lead of anything else (a chip, a gate, a capacitor), in ohms: what limits the current an
     * over-voltage on the pin can push into it. 0 with such a lead right on the pin's net,
     * infinite if resistors lead nowhere but to the supply and ground. A potentiometer counts
     * from end to end only, for its wiper can be turned to either end.
     */
    double guardResistance(int pin) {
        double[] ohms = new double[netCount];
        Arrays.fill(ohms, Double.POSITIVE_INFINITY);
        boolean[] target = new boolean[netCount];
        boolean[] rail = new boolean[netCount];
        for (int i = 0; i < pinNet.length; i++) {
            BoardDesign.PinKind k = design.pins().get(i).kind();
            if (pinNet[i] >= 0 && (k == BoardDesign.PinKind.VCC || k == BoardDesign.PinKind.GND)) {
                rail[pinNet[i]] = true;
            }
        }
        List<double[]> links = new ArrayList<>(); // {net, net, ohms}
        for (BoardDesign.Part p : design.parts()) {
            if (p.kind().isTrace() || p.kind() == BoardDesign.Kind.LABEL) {
                continue;
            }
            int[][] t = p.terminals();
            int[] n = new int[t.length];
            for (int k = 0; k < t.length; k++) {
                n[k] = netAt(t[k][0], t[k][1]);
            }
            if (p.kind() == BoardDesign.Kind.RESISTOR) {
                links.add(new double[] {n[0], n[1], p.value()});
            } else if (p.kind() == BoardDesign.Kind.POT) {
                links.add(new double[] {n[0], n[2], p.value()});
                links.add(new double[] {n[0], n[1], 0});
                links.add(new double[] {n[1], n[2], 0});
            } else {
                for (int net : n) {
                    if (net >= 0) {
                        target[net] = true;
                    }
                }
            }
        }
        if (pinNet[pin] < 0) {
            return Double.POSITIVE_INFINITY;
        }
        ohms[pinNet[pin]] = 0;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (double[] l : links) {
                for (int way = 0; way < 2; way++) {
                    int from = (int) l[way], to = (int) l[1 - way];
                    if (from >= 0 && to >= 0 && !rail[from] && ohms[from] + l[2] < ohms[to]) {
                        ohms[to] = ohms[from] + l[2];
                        changed = true;
                    }
                }
            }
        }
        double least = Double.POSITIVE_INFINITY;
        for (int net = 0; net < netCount; net++) {
            if (target[net] && !rail[net]) {
                least = Math.min(least, ohms[net]);
            }
        }
        return least;
    }

    static boolean isRadioPin(BoardDesign.PinKind k) {
        return k == BoardDesign.PinKind.AERIAL || k == BoardDesign.PinKind.EARTH;
    }

    /**
     * Whether a design runs a carrier band: it has a radio part or an aerial post, or a
     * coil and a capacitor small enough to resonate above {@value Band#MIN_FREQUENCY} Hz
     * between them.
     */
    public static boolean wantsCarrierBand(BoardDesign d) {
        for (BoardDesign.Pin pin : d.pins()) {
            if (pin.kind() == BoardDesign.PinKind.AERIAL) {
                return true;
            }
        }
        double minL = Double.POSITIVE_INFINITY, minC = Double.POSITIVE_INFINITY;
        for (BoardDesign.Part p : d.parts()) {
            if (p.kind().isRadio()) {
                return true;
            }
            double v = p.kind().clampValue(p.value());
            if (p.kind() == BoardDesign.Kind.INDUCTOR) {
                minL = Math.min(minL, v);
            } else if (p.kind() == BoardDesign.Kind.CAPACITOR) {
                minC = Math.min(minC, v);
            }
        }
        return minL <= CarrierPlane.RF_INDUCTANCE && minC <= CarrierPlane.RF_CAPACITANCE
            && 1 / (2 * Math.PI * Math.sqrt(minL * minC)) >= Band.MIN_FREQUENCY;
    }

    /**
     * Where the band starts: the resonance of the first coil and capacitor sharing a net
     * other than ground (else 1 MHz). The tracker moves it onto the real carrier.
     */
    private double initialFrequency(int gnd) {
        double f = resonance(gnd, false);
        return Double.isNaN(f) ? 1e6 : f;
    }

    /**
     * The resonance of the first coil and capacitor sharing a net other than ground, Hz,
     * at the tuning parts' hand positions ({@code atControls}) or half way; NaN if none.
     */
    private double resonance(int gnd, boolean atControls) {
        List<BoardDesign.Part> parts = design.parts();
        for (BoardDesign.Part a : parts) {
            if (a.kind() == BoardDesign.Kind.QUARTZ) {
                return a.kind().clampValue(a.value()); // a crystal decides the frequency, whatever is round it
            }
        }
        for (int i = 0; i < parts.size(); i++) {
            BoardDesign.Part a = parts.get(i);
            double l = inductanceOf(a, atControls ? controls[i] : 0.5);
            if (!(l > 0)) {
                continue;
            }
            // an aerial on the coil's net adds its own capacitance to the tank's
            double aerialC = aerialLoad(a, gnd);
            for (int j = 0; j < parts.size(); j++) {
                BoardDesign.Part b = parts.get(j);
                double c = capacitanceOf(b, atControls ? controls[j] : 0.5);
                if (!(c > 0) || !sharesNet(a, b, gnd)) {
                    continue;
                }
                double f = 1 / (2 * Math.PI * Math.sqrt(l * (c + aerialC)));
                if (f >= Band.MIN_FREQUENCY && f <= Band.MAX_FREQUENCY) {
                    return f;
                }
            }
            if (aerialC > 0) {
                double f = 1 / (2 * Math.PI * Math.sqrt(l * aerialC));
                if (f >= Band.MIN_FREQUENCY && f <= Band.MAX_FREQUENCY) {
                    return f;
                }
            }
        }
        // a loop aerial is the coil: tuned by a capacitor across its posts
        for (int i = 0; i < aerials.length; i++) {
            if (aerials[i] == null || !aerials[i].isLoop() || pinNet[i] < 0) {
                continue;
            }
            for (int j = 0; j < parts.size(); j++) {
                BoardDesign.Part b = parts.get(j);
                double c = capacitanceOf(b, atControls ? controls[j] : 0.5);
                if (!(c > 0) || !touches(b, pinNet[i])) {
                    continue;
                }
                double f = 1 / (2 * Math.PI * Math.sqrt(aerials[i].inductance() * c));
                if (f >= Band.MIN_FREQUENCY && f <= Band.MAX_FREQUENCY) {
                    return f;
                }
            }
        }
        return Double.NaN;
    }

    private boolean touches(BoardDesign.Part p, int net) {
        for (int[] x : p.terminals()) {
            if (netAt(x[0], x[1]) == net) {
                return true;
            }
        }
        return false;
    }

    /** Whether a relay that has nothing on its coil connects {@code net} to one of part {@code a}'s nets. */
    private boolean joinedAtRest(BoardDesign.Part a, int net) {
        for (BoardDesign.Part r : design.parts()) {
            if (r.kind() != BoardDesign.Kind.RELAY && r.kind() != BoardDesign.Kind.RELAY_DPDT) {
                continue;
            }
            // the coil's two leads, then of each pole the arm, the contact it is pulled to and the one it rests on
            var leads = r.terminals();
            for (int k = 2; k + 2 < leads.length; k += 3) {
                int arm = netAt(leads[k][0], leads[k][1]), rest = netAt(leads[k + 2][0], leads[k + 2][1]);
                if (arm == net && rest >= 0 && touches(a, rest) || rest == net && arm >= 0 && touches(a, arm)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The capacitance of the aerials on part {@code a}'s nets (not ground), or on those a relay at rest joins to them, farads. */
    private double aerialLoad(BoardDesign.Part a, int gnd) {
        double c = 0;
        for (int i = 0; i < aerials.length; i++) {
            if (aerials[i] == null || pinNet[i] < 0 || pinNet[i] == gnd) {
                continue;
            }
            if (touches(a, pinNet[i]) || joinedAtRest(a, pinNet[i])) {
                c += aerials[i].capacitance();
            }
        }
        return c;
    }

    /** The frequency the board's tuned circuit sits at now, Hz, or NaN without one. */
    public double naturalFrequency() {
        return circuit == null ? Double.NaN : resonance(gndNet, true);
    }

    /** The start-up watch's state, for diagnostics: looks, watching, last growth ratio, band. */
    public String startupReport() {
        return plane == null ? "no band" : String.format(java.util.Locale.ROOT, "looks=%d watching=%b ratio=%.3g band=%.6g",
            plane.watch.looks(), plane.watch.watching(), plane.watch.lastRatio(), plane.band.frequency());
    }

    /** The largest carrier on the board's tanks, peak volts (0 without a band). */
    public double largestCarrier() {
        return plane == null ? 0 : plane.largestAmplitude();
    }

    private boolean sharesNet(BoardDesign.Part a, BoardDesign.Part b, int gnd) {
        for (int[] x : a.terminals()) {
            int nx = netAt(x[0], x[1]);
            if (nx < 0 || nx == gnd) {
                continue;
            }
            for (int[] y : b.terminals()) {
                if (netAt(y[0], y[1]) == nx) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double inductanceOf(BoardDesign.Part p, double control) {
        double v = p.kind().clampValue(p.value());
        return switch (p.kind()) {
            case INDUCTOR, COUPLER -> v;
            case COIL -> v * tuned(control);
            default -> 0;
        };
    }

    private static double capacitanceOf(BoardDesign.Part p, double control) {
        double v = p.kind().clampValue(p.value());
        return switch (p.kind()) {
            case CAPACITOR -> v;
            case VARCAP -> v * tuned(control);
            default -> 0;
        };
    }

    /** Fraction of a tuning part's full value at hand position {@code control}: a twentieth to all of it. */
    public static double tuned(double control) {
        return 0.05 + 0.95 * Math.max(0, Math.min(1, control));
    }

    /** Coupling of a coupler at hand position {@code control}. */
    public static double coupling(double control) {
        return 0.02 + 0.88 * Math.max(0, Math.min(1, control));
    }

    private void addEdge(int node, int net, double voltage, double resistance) {
        int far = circuit.addNode();
        edgeNodes.add(node);
        edgeFar.set(far);
        edgeNets.add(net);
        Resistor r = circuit.add(new Resistor(node, far, resistance));
        EdgeSource src = circuit.add(new EdgeSource(Circuit.GROUND, far, voltage));
        src.setSeries(r);
        edgeResistors.add(r);
        edgeSources.add(src);
    }

    private Element addPart(BoardDesign.Part p, int index) {
        if (p.kind().isLayered() || p.kind().isHole() || p.kind() == BoardDesign.Kind.JUMPER
            || p.kind() == BoardDesign.Kind.LABEL) {
            return null; // copper: a trace on another layer has no top-layer net at its ends
        }
        int[][] t = p.terminals();
        int[] n = new int[t.length];
        for (int i = 0; i < t.length; i++) {
            n[i] = nodeOfNet[netAt(t[i][0], t[i][1])];
        }
        double v = p.kind().clampValue(p.value());
        double ctl = controls[index];
        return switch (p.kind()) {
            case WIRE, JUMPER, VIA, TIE, LABEL -> null;
            case RESISTOR -> n[0] == n[1] ? null : res(n[0], n[1], v);
            case CAPACITOR -> n[0] == n[1] ? null : cap(n[0], n[1], v, index);
            case INDUCTOR -> n[0] == n[1] ? null : ind(n[0], n[1], v, index);
            case DIODE -> n[0] == n[1] ? null : plane != null
                ? sampled(diodeLaw(1.0 / (Math.exp(0.7 / Diode.VT) - 1), 1.0, v), 0, n[0], n[1])
                : circuit.add(Diode.withForwardDrop(n[0], n[1], 0.7, 1.0, v));
            case NMOS, PMOS -> {
                Mosfet m = p.kind() == BoardDesign.Kind.NMOS ? Mosfet.nChannel(n[0], n[1], n[2], THRESHOLD, v)
                    : Mosfet.pChannel(n[0], n[1], n[2], THRESHOLD, v);
                yield plane != null ? sampled(m.law(), 1, n[0], n[1], n[2]) : circuit.add(m);
            }
            case SWITCH, BUTTON, KEY -> n[0] == n[1] ? null : sw(n[0], n[1], false,
                p.kind() == BoardDesign.Kind.KEY ? KEY_CONTACT : Switch.DEFAULT_ON_RESISTANCE,
                p.kind() == BoardDesign.Kind.KEY ? KEY_OPEN : Switch.DEFAULT_OFF_RESISTANCE);
            case POT -> {
                potFarHalf[index] = res(n[1], n[2], potHalf(v, 1 - ctl));
                yield res(n[0], n[1], potHalf(v, ctl));
            }
            case NPN, PNP -> {
                Bjt q = Bjt.smallSignal(n[0], n[1], n[2], p.kind() == BoardDesign.Kind.PNP, v);
                yield plane != null ? sampled(q.law(), 1, n[0], n[1], n[2]) : circuit.add(q);
            }
            case VFET -> {
                Vfet f = new Vfet(n[0], n[1], n[2], v);
                yield plane != null ? sampled(f.law(), 1, n[0], n[1], n[2]) : circuit.add(f);
            }
            case LED -> {
                // a junction with a slow knee (n = 2, as LEDs have) behind its bulk resistance
                double drop = PartModel.ledDrop((int) v);
                double is = PartModel.LED_RATED / (Math.exp(drop / (2 * Diode.VT)) - 1);
                int mid = circuit.addNode();
                Diode junction = circuit.add(new Diode(n[0], mid, is, 2, 5));
                Resistor bulk = circuit.add(new Resistor(mid, n[1], 10));
                yield model(index, new PartModel.Led(junction, bulk, drop));
            }
            case TRIODE -> {
                Triode tube = circuit.add(Triode.smallSignal(n[0], n[1], n[2], n[3], n[4], v));
                if (plane != null) {
                    tube.sampleElectrodesWith(sampled(tube.electrodeLaw(), 0, n[0], n[1], n[2]));
                }
                yield model(index, new PartModel.Tube(tube, 2.75));
            }
            case PENTODE -> {
                Pentode tube = circuit.add(Pentode.power(n[0], n[1], n[2], n[3], n[4], n[5], v));
                if (plane != null) {
                    tube.sampleElectrodesWith(sampled(tube.electrodeLaw(), 0, n[0], n[1], n[2], n[3]));
                }
                yield model(index, new PartModel.Tube(tube, 12));
            }
            case THYRATRON -> model(index, new PartModel.Tube(
                circuit.add(new Thyratron(n[0], n[1], n[2], n[3], n[4], v)), 1.5));
            case NEON -> model(index, new PartModel.Glow(circuit.add(GlowTube.neon(n[0], n[1], v)), 1e-3, 0.04, 4));
            case REGULATOR -> model(index, new PartModel.Glow(circuit.add(GlowTube.regulator(n[0], n[1], v)), 0.03,
                0.03 * v, 1.5));
            case BARRETTER -> {
                Barretter b = circuit.add(new Barretter(n[0], n[1], v));
                if (plane != null) {
                    EnvResistor env = plane.follow(n[0], n[1], b::resistance);
                    plane.syncs.add(() -> b.setCarrierPower(env.carrierPower()));
                }
                yield model(index, new PartModel.Iron(b));
            }
            case BULB -> {
                Lamp l = circuit.add(new Lamp(n[0], n[1], v, 0.05 * v, 0.05));
                if (plane != null) {
                    EnvResistor env = plane.follow(n[0], n[1], l::resistance);
                    plane.syncs.add(() -> l.setCarrierPower(env.carrierPower()));
                }
                yield model(index, new PartModel.Bulb(l));
            }
            case VARISTOR -> model(index, new PartModel.Mov(circuit.add(new Varistor(n[0], n[1], v))));
            case FUSE -> {
                Fuse f = circuit.add(new Fuse(n[0], n[1], v, Math.max(2e-3, Math.min(2, 0.1 / v)), v * v));
                if (plane != null) {
                    EnvResistor env = plane.follow(n[0], n[1], f::resistance);
                    plane.syncs.add(() -> {
                        double a = env.currentAmplitude();
                        f.setCarrierCurrentSquared(0.5 * a * a);
                    });
                }
                yield model(index, new PartModel.FuseLink(f));
            }
            case RELAY, RELAY_DPDT -> {
                PartModel.Coil coil = new PartModel.Coil(circuit, n[0], n[1], v, RELAY_COIL_WATTS, 0.005, plane != null);
                int poles = p.kind() == BoardDesign.Kind.RELAY ? 1 : 2;
                Switch[] no = new Switch[poles], nc = new Switch[poles];
                for (int k = 0; k < poles; k++) {
                    int com = n[2 + 3 * k];
                    no[k] = sw(com, n[3 + 3 * k], false, CONTACT_RESISTANCE, Switch.DEFAULT_OFF_RESISTANCE);
                    nc[k] = sw(com, n[4 + 3 * k], true, CONTACT_RESISTANCE, Switch.DEFAULT_OFF_RESISTANCE);
                }
                yield model(index, new PartModel.Relay(coil, no, nc, RELAY_COIL_WATTS));
            }
            case REDSTONE_RELAY -> model(index, new PartModel.Reed(
                sw(n[0], n[1], redstone, 0.1, Switch.DEFAULT_OFF_RESISTANCE)));
            case VOLTMETER -> model(index, new PartModel.Meter(res(n[0], n[1], v * 1000), 1e-3));
            case AMMETER -> model(index, new PartModel.Meter(res(n[0], n[1], 0.075 / v), v));
            case BUZZER -> {
                // contact, then the coil's resistance and inductance (time constant 0.3 ms)
                double r = v * v / BUZZER_COIL_WATTS;
                int a = circuit.addNode(), b = circuit.addNode();
                Resistor winding = circuit.add(new Resistor(a, b, r));
                Inductor coil = circuit.add(new Inductor(b, n[1], r * 3e-4));
                coil.setStepTolerance(SPEAKER_TOLERANCE * v / r);
                Buzzer contact = circuit.add(new Buzzer(n[0], a, coil, v / r, 10 * r));
                yield model(index, new PartModel.Sounder(contact, winding, BUZZER_COIL_WATTS));
            }
            case DISPLAY -> model(index, new PartModel.Stepper(
                new PartModel.Coil(circuit, n[0], n[1], v, 1, 0.01, plane != null),
                new PartModel.Coil(circuit, n[0], n[2], v, 1, 0.01, plane != null)));
            case VARCAP -> n[0] == n[1] ? null : cap(n[0], n[1], v * tuned(ctl), index);
            case COIL -> n[0] == n[1] ? null : ind(n[0], n[1], v * tuned(ctl), index);
            case COUPLER -> {
                double k = coupling(ctl);
                CoupledCoils base = circuit.add(new CoupledCoils(n[0], n[1], n[2], n[3], v, v, k,
                    plane != null && v <= CarrierPlane.RF_INDUCTANCE ? Boolean.FALSE : null));
                EnvCoupledCoils env = null;
                if (plane != null) {
                    env = circuit.add(new EnvCoupledCoils(plane.inPhase(n[0], n[1], n[2], n[3]),
                        plane.quadrature(n[0], n[1], n[2], n[3]), v, v, k, plane.band));
                    for (int node : n) {
                        plane.tank(plane.of(node));
                        plane.noise(plane.of(node));
                    }
                }
                tuning[index] = new Object[] {base, env};
                yield base;
            }
            case CRYSTAL -> n[0] == n[1] ? null : plane != null
                ? sampled(new DiodeLaw(CRYSTAL_IS, CRYSTAL_N, 1), 0, n[0], n[1])
                : circuit.add(new Diode(n[0], n[1], CRYSTAL_IS, CRYSTAL_N, 0));
            case HEADPHONES, SPEAKER -> {
                boolean phones = p.kind() == BoardDesign.Kind.HEADPHONES;
                int mid = circuit.addNode();
                Resistor winding = res(n[0], mid, v);
                Inductor coil = ind(mid, n[1], v * (phones ? PHONES_TIME_CONSTANT : SPEAKER_TIME_CONSTANT), -1);
                if (!phones) {
                    coil.setStepTolerance(SPEAKER_TOLERANCE * Math.sqrt(SPEAKER_LOUD_WATTS / v));
                }
                PartModel.Transducer sound = phones
                    ? new PartModel.Transducer(winding, PHONES_WATTS, PHONES_LOUD_WATTS, PHONES_FINE_WATTS)
                    : new PartModel.Transducer(winding, SPEAKER_WATTS, SPEAKER_LOUD_WATTS);
                sound.clock = circuit.add(new PartModel.AudioClock(plane == null && !phones));
                yield model(index, sound);
            }
            case RF_AMMETER -> {
                Resistor heater = res(n[0], n[1], 0.1 / v);
                EnvResistor env = plane != null ? plane.lastMirror : null;
                yield model(index, new PartModel.ThermoMeter(heater, env, v));
            }
            case SPARK_GAP -> {
                if (n[0] == n[1]) {
                    yield null;
                }
                Resistor base = circuit.add(new Resistor(n[0], n[1], SparkGap.OPEN_OHMS));
                EnvResistor env = null;
                if (plane != null) {
                    int[] pa = plane.of(n[0]), pb = plane.of(n[1]);
                    env = circuit.add(new EnvResistor(pa[1], pb[1], pa[2], pb[2], SparkGap.OPEN_OHMS));
                }
                SparkGap gap = circuit.add(new SparkGap(circuit, base, env, plane != null ? plane.band : null, v, n[0], n[1]));
                if (plane != null) {
                    gap.setOnStrike(plane.watch::disturbed);
                    // a spark rings down in tens of microseconds, hundreds of times a second:
                    // following each ring to half a percent costs several times the steps of
                    // two percent, and nothing a receiver or a meter shows can tell the two apart
                    circuit.setStepTolerance(CarrierPlane.ABS_TOLERANCE, SparkGap.STEP_TOLERANCE);
                }
                pendingGaps.add(new Object[] {gap, n[0], n[1]});
                yield model(index, new PartModel.Spark(base, gap));
            }
            case SHIFT_REGISTER -> chip(index, LogicIc.shiftRegister(circuit, n, design.supplyVoltage()), n[LogicIc.SR_VCC], n[LogicIc.SR_GND]);
            case DUAL_FLIP_FLOP -> chip(index, LogicIc.dualFlipFlop(circuit, n, design.supplyVoltage()), n[LogicIc.FF_VCC], n[LogicIc.FF_GND]);
            case REGISTER -> chip(index, LogicIc.register(circuit, n, design.supplyVoltage()), n[LogicIc.RG_VCC],
                n[LogicIc.RG_GND]);
            case ADDER -> chip(index, LogicIc.adder(circuit, n, design.supplyVoltage()), n[LogicIc.AD_VCC], n[LogicIc.AD_GND]);
            case MUX -> chip(index, LogicIc.mux(circuit, n, design.supplyVoltage()), n[LogicIc.MX_VCC], n[LogicIc.MX_GND]);
            case PROM -> chip(index, LogicIc.prom(circuit, n, design.supplyVoltage(), LogicIc.program(p.text())),
                n[LogicIc.PR_VCC], n[LogicIc.PR_GND]);
            case THERMISTOR -> {
                Thermistor th = circuit.add(new Thermistor(n[0], n[1], v));
                thermistors.add(th);
                yield model(index, new PartModel.Ntc(th));
            }
            case PHOTOCELL -> {
                PartModel.Ldr cell = new PartModel.Ldr(circuit.add(new Photocell(n[0], n[1], v)));
                photocells.add(cell);
                yield model(index, cell);
            }
            case PHOTODIODE -> {
                // a junction (Is scales with area), the photocurrent flowing inside it from cathode to
                // anode, a shunt and the junction capacitance, which sets how fast it answers
                double scale = v / 7.5;
                Diode junction = circuit.add(new Diode(n[0], n[1], 2.8e-12 * scale, 1, 0));
                CurrentSource light = circuit.add(new CurrentSource(n[1], n[0], 0));
                Resistor shunt = circuit.add(new Resistor(n[0], n[1], 100e6 / scale));
                circuit.add(new Capacitor(n[0], n[1], 70e-12 * scale));
                PartModel.Photo diode = new PartModel.Photo(junction, light, shunt, v);
                photodiodes.add(diode);
                yield model(index, diode);
            }
            case MICROPHONE -> {
                CarbonMicrophone mic = circuit.add(new CarbonMicrophone(n[0], n[1], v));
                microphones.add(mic);
                yield model(index, new PartModel.Mic(mic));
            }
            case SEARCH_COIL -> {
                int mid = circuit.addNode();
                Inductor coil = circuit.add(new Inductor(n[0], mid, v));
                searchCoils.add(new Object[] {coil, v});
                Resistor wire = circuit.add(new Resistor(mid, n[1],
                    COIL_OHMS_PER_ROOT_MILLIHENRY * Math.sqrt(v / 1e-3)));
                yield model(index, new PartModel.SearchWinding(wire));
            }
            case OPAMP -> {
                LinearIc ic = LinearIc.dualOpamp(circuit, n);
                Resistor leak = circuit.add(new Resistor(n[LinearIc.VCC], n[LinearIc.GND], PartModel.Opamp.HEALTHY));
                yield model(index, new PartModel.Opamp(leak, ic, circuit, n[LinearIc.OUT1], n[LinearIc.OUT2]));
            }
            case COHERER -> {
                Resistor filings = res(n[0], n[1], PartModel.Coherer.LOOSE_OHMS);
                EnvResistor env = plane != null ? plane.lastMirror : null;
                PartModel.Coil tapper = new PartModel.Coil(circuit, n[2], n[3], v, TAPPER_WATTS, 0.004, plane != null);
                yield model(index, new PartModel.Coherer(filings, env, tapper, TAPPER_WATTS));
            }
            default -> {
                if (LogicDies.builds(p.kind())) {
                    LogicIc ic = LogicDies.build(circuit, p.kind(), n, design.supplyVoltage());
                    yield chip(index, ic, ic.vcc, ic.gnd);
                }
                if (BigChips.builds(p.kind())) {
                    LogicIc ic = BigChips.build(p.kind(), circuit, n, design.supplyVoltage());
                    if (p.kind() == BoardDesign.Kind.EPROM) {
                        byte[] cells = ic.inside.memory(0), burnt = Programs.of(p.text());
                        System.arraycopy(burnt, 0, cells, 0, Math.min(cells.length, burnt.length));
                    } else if (p.kind() == BoardDesign.Kind.MICROCONTROLLER) {
                        byte[] burnt = ChipProgram.ofText(p.text()).image();
                        System.arraycopy(burnt, 0, ic.inside.memory(BigDies.PROGRAM), 0, burnt.length);
                    }
                    yield chip(index, ic, ic.vcc, ic.gnd);
                }
                yield AnalogDies.builds(p.kind()) ? AnalogDies.build(this, p.kind(), index, n)
                    : PowerDies.builds(p.kind()) ? PowerDies.build(this, p.kind(), index, n)
                    : Components.build(this, p.kind(), index, n, v, ctl);
            }
        };
    }

    /** Power the coherer's tapper coil is wound for, at its rated voltage. */
    static final double TAPPER_WATTS = 0.3;

    /** Spark gaps made by the last build, with their two nodes, waiting for their tanks. */
    private final List<Object[]> pendingGaps = new ArrayList<>();

    /**
     * Finds the tank a spark gap discharges: every radio-sized capacitor joined to the gap's
     * two nodes through radio-sized capacitors and coils alone (bypass capacitors, chokes,
     * resistors and the supply are not part of the ringing).
     */
    private void linkTank(SparkGap gap, int a, int b) {
        List<BoardDesign.Part> parts = design.parts();
        java.util.Map<Integer, List<int[]>> edges = new java.util.HashMap<>();
        List<Integer> caps = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            BoardDesign.Part p = parts.get(i);
            Object[] tu = tuning[i];
            if (tu == null) {
                continue;
            }
            int[][] t = p.terminals();
            boolean rf = switch (p.kind()) {
                case CAPACITOR, VARCAP -> tu[0] instanceof Capacitor c && c.capacitance() <= CarrierPlane.RF_CAPACITANCE;
                case INDUCTOR, COIL -> tu[0] instanceof Inductor l && l.inductance() <= CarrierPlane.RF_INDUCTANCE;
                case COUPLER -> p.kind().clampValue(p.value()) <= CarrierPlane.RF_INDUCTANCE;
                default -> false;
            };
            if (!rf) {
                continue;
            }
            for (int w = 0; w + 1 < t.length; w += 2) {
                int x = nodeAt(t[w][0], t[w][1]), y = nodeAt(t[w + 1][0], t[w + 1][1]);
                edges.computeIfAbsent(x, k -> new ArrayList<>()).add(new int[] {y, i, w / 2});
                edges.computeIfAbsent(y, k -> new ArrayList<>()).add(new int[] {x, i, w / 2});
            }
        }
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        java.util.Set<Integer> found = new java.util.LinkedHashSet<>();
        java.util.Set<Long> windings = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<Integer> todo = new java.util.ArrayDeque<>();
        todo.add(a);
        seen.add(a);
        while (!todo.isEmpty()) {
            int x = todo.poll();
            for (int[] e : edges.getOrDefault(x, List.of())) {
                BoardDesign.Kind k = parts.get(e[1]).kind();
                if (k == BoardDesign.Kind.CAPACITOR || k == BoardDesign.Kind.VARCAP) {
                    found.add(e[1]);
                } else {
                    windings.add((long) e[1] * 2 + e[2]);
                }
                if (seen.add(e[0])) {
                    todo.add(e[0]);
                }
            }
        }
        if (!seen.contains(b)) {
            return; // no ringing loop through the gap: it just arcs
        }
        for (int i : found) {
            int[][] t = parts.get(i).terminals();
            gap.addTankCapacitor((Capacitor) tuning[i][0], (EnvCapacitor) tuning[i][1], nodeAt(t[0][0], t[0][1]),
                nodeAt(t[1][0], t[1][1]));
        }
        for (long wk : windings) {
            int i = (int) (wk / 2), w = (int) (wk % 2);
            int[][] t = parts.get(i).terminals();
            int x = nodeAt(t[2 * w][0], t[2 * w][1]), y = nodeAt(t[2 * w + 1][0], t[2 * w + 1][1]);
            Object env = tuning[i][1];
            if (env instanceof EnvInductor l) {
                gap.addTankCoil(x, y, l::inductance, l::addCurrent);
            } else if (env instanceof EnvCoupledCoils cc) {
                gap.addTankCoil(x, y, () -> cc.inductance(w), (r, q) -> cc.addCurrent(w, r, q));
            }
        }
    }

    /** Saturation current and emission coefficient of a galena crystal: a 0.15 V knee at 1 mA. */
    static final double CRYSTAL_N = 1.3;
    static final double CRYSTAL_IS = 1e-3 / (Math.exp(0.15 / (CRYSTAL_N * DiodeLaw.VT)) - 1);
    /** Contact resistance of a telegraph key. */
    public static final double KEY_CONTACT = 0.02;
    /**
     * A telegraph key's open contacts: an air gap, as near an open circuit as anything. (At
     * the gigohm of an ordinary switch, a spark transmitter's jar crept up to its gap through
     * the open key and fired twice a second with the key up.)
     */
    public static final double KEY_OPEN = 1e14;
    /** Coil time constants (L/R): telephone receivers, and a loudspeaker's voice coil. */
    static final double PHONES_TIME_CONSTANT = 1.25e-4;
    static final double SPEAKER_TIME_CONSTANT = 5e-5;
    /** Power at which headphones and a board speaker are rated (they burn open past a few times it). */
    public static final double PHONES_WATTS = 0.1;
    public static final double SPEAKER_WATTS = 2;
    /**
     * Power at which they play at full volume: a nanowatt in the ear (about 50 dB in a pair
     * of phones: the game can't play the ear's whole range, which reaches down to picowatts,
     * so faint stations have to stay audible; louder ones are softly limited as they go out),
     * a fifth of a watt in a room.
     */
    static final double PHONES_LOUD_WATTS = 1e-9;
    /** Phones hold their board to fine steps from about a hundredth of a microwatt. */
    static final double PHONES_FINE_WATTS = 1e-7;
    static final double SPEAKER_LOUD_WATTS = 0.2;
    /** The error a step may make in a loudspeaker's current, as a part of the current that makes it play its loudest. */
    static final double SPEAKER_TOLERANCE = 0.05;

    Resistor res(int a, int b, double r) {
        return plane != null ? plane.resistor(a, b, r) : circuit.add(new Resistor(a, b, r));
    }

    Capacitor cap(int a, int b, double c, int index) {
        if (plane == null) {
            Capacitor base = circuit.add(new Capacitor(a, b, c));
            if (index >= 0) {
                tuning[index] = new Object[] {base, null};
            }
            return base;
        }
        EnvCapacitor[] env = new EnvCapacitor[1];
        Capacitor base = plane.capacitor(a, b, c, env);
        if (index >= 0) {
            tuning[index] = new Object[] {base, env[0]};
        }
        return base;
    }

    Inductor ind(int a, int b, double l, int index) {
        if (plane == null) {
            Inductor base = circuit.add(new Inductor(a, b, l));
            if (index >= 0) {
                tuning[index] = new Object[] {base, null};
            }
            return base;
        }
        EnvInductor[] env = new EnvInductor[1];
        Inductor base = plane.inductor(a, b, l, env);
        if (index >= 0) {
            tuning[index] = new Object[] {base, env[0]};
        }
        return base;
    }

    Switch sw(int a, int b, boolean closed, double on, double off) {
        Switch s = circuit.add(new Switch(a, b, closed, on, off));
        if (plane != null) {
            plane.follow(a, b, s::resistance);
        }
        return s;
    }

    /** A nonlinear part on the carrier band: its own law, sampled across the carrier cycle. */
    SampledDevice sampled(Characteristic law, int report, int... nodes) {
        return circuit.add(new SampledDevice(law, nodes, plane.inPhase(nodes), plane.quadrature(nodes)))
            .reporting(report);
    }

    /** A diode law with the board diode's knee and, for {@code zener} above 0, its breakdown. */
    private static DiodeLaw diodeLaw(double is, double n, double zener) {
        return new DiodeLaw(is, n, 50, zener);
    }

    // ---- radio ----------------------------------------------------------------------

    /** Whether this board runs a carrier band (it has radio parts or radio-frequency tanks). */
    public boolean hasCarrierBand() {
        return plane != null;
    }

    /** The carrier band, or null. */
    public Band carrierBand() {
        return plane == null ? null : plane.band;
    }

    /** The aerial on pin {@code pin} (an AERIAL pin of a board with a carrier band), or null. */
    public Aerial aerial(int pin) {
        return pin >= 0 && pin < aerials.length ? aerials[pin] : null;
    }

    /**
     * Between ticks, on a board with a carrier band: moves the band's reference onto the
     * board's strongest carrier.
     */
    public void tickRadio() {
        if (plane != null && circuit != null) {
            plane.retune();
        }
    }

    /**
     * Whether anyone can hear the board's headphones and speakers. When nobody can, they
     * stop holding the circuit to sound-sized steps (see {@link PartModel.AudioClock}).
     */
    public void setListening(boolean listening) {
        each(b -> {
            for (PartModel m : b.models) {
                if (m instanceof PartModel.Transducer t && t.clock != null) {
                    t.clock.listening = listening;
                }
            }
        });
    }

    /**
     * Whether the board hands the world something tick by tick that must keep pace with the
     * game: a carrier on the radio field, or sound from headphones or a speaker. Such a board
     * never runs more than a tick's time in one tick to make up time it lost.
     */
    public boolean streamsPerTick() {
        if (plane != null) {
            return true;
        }
        return whole().any(b -> Arrays.stream(b.models).anyMatch(m -> m instanceof PartModel.Transducer));
    }

    /** Whether the board has a carrier on it. */
    public boolean isRadio() {
        return plane != null;
    }

    /** What part {@code index} (headphones, a speaker) played since the last call, at {@link Audio#RATE}; else null. */
    public float[] takeAudio(int index) {
        return index >= 0 && index < models.length && models[index] instanceof PartModel.Transducer t
            ? t.audio.take() : null;
    }

    /** Envelope amplitude of the carrier on the net at (x, y), peak volts (0 without a band). */
    public double carrierAt(int x, int y) {
        int net = netAt(x, y);
        return plane == null || net < 0 ? 0 : plane.amplitude(nodeOfNet[net]);
    }

    /** Power of a buzzer's coil at its rated voltage. */
    public static final double BUZZER_COIL_WATTS = 0.3;
    /** Power of a board relay's coil. */
    public static final double RELAY_COIL_WATTS = 0.36;
    /** Resistance of a closed relay contact. */
    public static final double CONTACT_RESISTANCE = 0.05;

    /** A logic chip: its die is built; the part reports (and fails as) a short across its supply leads. */
    private Element chip(int index, LogicIc ic, int vcc, int gnd) {
        Resistor leak = circuit.add(new Resistor(vcc, gnd, PartModel.Chip.HEALTHY));
        return model(index, new PartModel.Chip(leak, ic));
    }

    Element model(int index, PartModel m) {
        models[index] = m;
        return m.main;
    }

    /** One side of a potentiometer's track: never quite zero, as a real wiper has contact resistance. */
    private static double potHalf(double track, double fraction) {
        return Math.max(POT_CONTACT, track * fraction);
    }

    /** Contact resistance of a potentiometer's wiper. */
    public static final double POT_CONTACT = 0.5;

    /**
     * Sets hand control {@code index} (a part of the design): a switch or button closes at
     * 0.5 and above; a potentiometer's wiper goes to that fraction of its track, from the
     * first end. Ignored for other parts. Only between advances.
     */
    public void setControl(int index, double value) {
        if (index < 0 || index >= controls.length) {
            return;
        }
        BoardDesign.Kind kind = design.parts().get(index).kind();
        if (!kind.isControl()) {
            return;
        }
        double v = Math.max(0, Math.min(1, value));
        if (!kind.isContinuousControl()) {
            v = v >= 0.5 ? 1 : 0;
        }
        if (v == controls[index]) {
            return;
        }
        controls[index] = v;
        if (plane != null) {
            plane.changed();
        }
        if (kind == BoardDesign.Kind.SLIDE_SWITCH && partElements[index] instanceof Switch near) {
            near.setClosed(v < 0.5);
            farThrow[index].setClosed(v >= 0.5);
        } else if (partElements[index] instanceof Switch sw) {
            sw.setClosed(v >= 0.5 || kind == BoardDesign.Kind.KEY && redstone);
        } else if (kind == BoardDesign.Kind.POT && partElements[index] instanceof Resistor near) {
            double r = kind.clampValue(design.parts().get(index).value());
            near.setResistance(potHalf(r, v));
            potFarHalf[index].setResistance(potHalf(r, 1 - v));
        } else if (tuning[index] != null) {
            double full = kind.clampValue(design.parts().get(index).value());
            Object[] t = tuning[index];
            switch (kind) {
                case VARCAP -> {
                    ((Capacitor) t[0]).setCapacitance(full * tuned(v));
                    if (t[1] != null) {
                        ((EnvCapacitor) t[1]).setCapacitance(full * tuned(v));
                    }
                }
                case COIL -> {
                    ((Inductor) t[0]).setInductance(full * tuned(v));
                    if (t[1] != null) {
                        ((EnvInductor) t[1]).setInductance(full * tuned(v));
                    }
                }
                case COUPLER -> {
                    ((CoupledCoils) t[0]).setInductances(full, full, coupling(v));
                    if (t[1] != null) {
                        ((EnvCoupledCoils) t[1]).setInductances(full, full, coupling(v));
                    }
                }
                default -> { }
            }
        }
    }

    /** Where hand control {@code index} stands (see {@link #setControl}). */
    public double control(int index) {
        return index < 0 || index >= controls.length ? 0 : controls[index];
    }

    // ---- what parts show, wear and remember ----------------------------------------

    /**
     * What each part has shown since the last call, two numbers a part ({@code [2i]} and
     * {@code [2i + 1]} for part i): an LED's or bulb's brightness (1 at rating), a meter's
     * needle (1 at full scale), a relay's armature (1 pulled in), a display's digit and step
     * armature, a neon's glow on each electrode, a tube's heater glow and its discharge or
     * overloaded plate, a fuse blown (1). Zeros for parts that show nothing. Between advances only.
     */
    public float[] takeIndicators() {
        float[] out = new float[models.length * 2];
        lastShown = out;
        for (int i = 0; i < models.length; i++) {
            if (models[i] != null) {
                float[] ab = models[i].take();
                out[2 * i] = ab[0];
                out[2 * i + 1] = ab[1];
            }
        }
        return out;
    }

    /** What {@link #takeIndicators} last gave for part {@code index}'s {@code channel} (0 or 1), without taking. */
    public float lastIndicator(int index, int channel) {
        int k = 2 * index + channel;
        return k >= 0 && k < lastShown.length ? lastShown[k] : 0;
    }

    private float[] lastShown = new float[0];

    /** Whether part {@code index} has failed (burnt, blown, melted). */
    public boolean partFailed(int index) {
        return index >= 0 && index < models.length && models[index] != null && models[index].failed();
    }

    /** What part {@code index} remembers besides failing (a display's digit), else 0. */
    public double partMemory(int index) {
        return index >= 0 && index < models.length && models[index] != null ? models[index].memory : 0;
    }

    /** Whether part {@code index} can fail or remember anything, so its state is worth saving. */
    public boolean partHasState(int index) {
        return index >= 0 && index < models.length && models[index] != null;
    }

    /** Puts back a part's saved state (see {@link #partFailed}, {@link #partMemory}). Before the board first runs. */
    public void restorePart(int index, boolean failed, double memory) {
        if (index >= 0 && index < models.length && models[index] != null) {
            models[index].restore(failed, memory);
        }
    }

    /** Fails part {@code index} now, as it fails in life. Between advances only. */
    public void failPart(int index) {
        if (index >= 0 && index < models.length && models[index] != null) {
            models[index].fail();
        }
    }

    /** Whether the placed board gets a redstone signal: closes its redstone relays. Between advances only. */
    public void setRedstone(boolean powered) {
        if (powered == redstone) {
            return;
        }
        redstone = powered;
        for (PartModel m : models) {
            if (m instanceof PartModel.Reed r) {
                r.contact.setClosed(powered);
            }
        }
        // a telegraph key has a keying relay across its contacts: a redstone signal to the
        // board keys it as a hand on the lever does, so a station can be worked from afar
        List<BoardDesign.Part> parts = design.parts();
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).kind() == BoardDesign.Kind.KEY && partElements[i] instanceof Switch sw) {
                sw.setClosed(powered || controls[i] >= 0.5);
                if (plane != null) {
                    plane.changed();
                }
            }
        }
    }

    public boolean redstone() {
        return redstone;
    }

    /** Index of the part of {@code kind} placed at (x, y) in the design, or -1. */
    public int partIndexAt(BoardDesign.Kind kind, int x, int y) {
        List<BoardDesign.Part> parts = design.parts();
        for (int i = 0; i < parts.size(); i++) {
            BoardDesign.Part p = parts.get(i);
            if (p.kind() == kind && p.x() == x && p.y() == y) {
                return i;
            }
        }
        return -1;
    }

    /** Points with a hole through the board: a part's lead, a pin, a via or a plane tie. */
    public static boolean[] holes(BoardDesign d) {
        int w = BoardDesign.WIDTH;
        boolean[] hole = new boolean[PLANE];
        for (BoardDesign.Part p : d.parts()) {
            if (p.kind().isTrace() || p.kind() == BoardDesign.Kind.LABEL) {
                continue;
            }
            for (int[] pt : p.terminals()) {
                if (BoardDesign.inBounds(pt[0], pt[1])) {
                    hole[pt[1] * w + pt[0]] = true;
                }
            }
        }
        for (BoardDesign.Pin pin : d.pins()) {
            hole[pin.y() * w + pin.x()] = true;
        }
        return hole;
    }

    /** A hole at {@code point}: it joins every signal layer there (a plane only where it is tied, see the constructor). */
    private void throughHole(int[] parent, boolean[] used, int point) {
        for (int l = 0; l < layers; l++) {
            if (design.isPlane(l)) {
                continue;
            }
            used[l * PLANE + point] = true;
            if (l > 0) {
                union(parent, point, l * PLANE + point);
            }
        }
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        parent[find(parent, a)] = find(parent, b);
    }

    public BoardDesign design() {
        return design;
    }

    /** Mistakes in the design. A board with any does not run. */
    public List<Problem> problems() {
        return Collections.unmodifiableList(problems);
    }

    /** Whether the design is sound enough to run. */
    public boolean runnable() {
        return circuit != null;
    }

    /** The board's circuit, or null if it has {@linkplain #problems problems}. */
    public Circuit circuit() {
        return circuit;
    }

    public int netCount() {
        return netCount;
    }

    /** The net at a grid point of the top layer, or -1 if nothing touches it. */
    public int netAt(int x, int y) {
        return netAt(0, x, y);
    }

    /** The net at a grid point of {@code layer}, or -1 if nothing touches it there. */
    public int netAt(int layer, int x, int y) {
        return BoardDesign.inBounds(x, y) && layer >= 0 && layer < layers
            ? netOfPoint[layer * PLANE + y * BoardDesign.WIDTH + x] : -1;
    }

    /** Voltage of a net above the board's ground, or 0 if the board can't run. */
    public double netVoltage(int net) {
        return circuit == null || net < 0 ? 0 : circuit.nodeVoltage(nodeOfNet[net]);
    }

    /** Voltage at a grid point, or NaN if nothing touches it. */
    public double probe(int x, int y) {
        int net = netAt(x, y);
        return net < 0 ? Double.NaN : netVoltage(net);
    }

    /**
     * Current through part {@code index} of the design (from its first terminal to
     * its second; drain to source for a transistor), or 0 for a wire.
     */
    /** The carrier plane (for tests), or null. */
    CarrierPlane plane() {
        return plane;
    }

    /** The circuit node of the net at (x, y) (for tests). */
    int nodeAt(int x, int y) {
        return nodeOfNet[netAt(x, y)];
    }

    /** The solver element behind part {@code index} (for tests), or null. */
    Element element(int index) {
        return partElements[index];
    }

    /**
     * Where a microcontroller stands in its program, and what its memory holds.
     *
     * @param at the word of the program that comes next, or -1 while it has no power
     */
    public record ChipState(int at, short[] memory) {}

    /** What microcontroller {@code index} is about, between advances; null if that part is none. */
    public ChipState chipState(int index) {
        if (index < 0 || index >= models.length || !(models[index] instanceof PartModel.Chip chip)
            || design.parts().get(index).kind() != BoardDesign.Kind.MICROCONTROLLER) {
            return null;
        }
        byte[] held = chip.ic.inside.memory(BigDies.VARIABLES);
        short[] memory = new short[BigDies.VARIABLE_WORDS];
        for (int i = 0; i < memory.length; i++) {
            memory[i] = (short) (held[2 * i] & 255 | held[2 * i + 1] << 8);
        }
        int at = 0;
        for (int b = 0; b < BigDies.microcontrollerAt.length; b++) {
            at |= chip.ic.inside.high(BigDies.microcontrollerAt[b]) ? 1 << b : 0;
        }
        return new ChipState(chip.ic.inside.runs() ? at : -1, memory);
    }

    public double partCurrent(int index) {
        Element e = partElements[index];
        return e == null ? 0 : e.current();
    }

    // ---- pins and edges --------------------------------------------------------

    public int pinCount() {
        return pinNet.length;
    }

    /** The pin the board's ground is measured from (the first GND pin), or -1. */
    public int referencePin() {
        return referencePin;
    }

    /** Whether pin {@code pin} meets the outside world through an edge of its own. */
    public boolean pinCoupled(int pin) {
        return pinEdge[pin] >= 0;
    }

    /**
     * The pin that pin {@code pin} is joined to by the board's copper (the first pin on
     * its net, or the reference pin for the ground net), or -1 for a pin with an edge of
     * its own and for the reference pin.
     */
    public int pinTie(int pin) {
        return pinTie[pin];
    }

    /** Voltage of pin {@code pin}'s net, from the board's ground. */
    public double pinVoltage(int pin) {
        return circuit == null || pinNet[pin] < 0 ? 0 : netVoltage(pinNet[pin]);
    }

    /** A change of a pin's drive (volts) between ticks that wakes the carrier band's {@link StartupWatch}. */
    private static final double PIN_WAKE = 0.5;
    /**
     * How many times larger or smaller what drives a pin gets between ticks that wakes it too:
     * a key that takes a pin to ground closes at the nothing volts it stood open at.
     */
    private static final double PIN_WAKE_RATIO = 10;

    /**
     * Sets the outside world at pin {@code pin}: a source of {@code voltage} volts behind
     * {@code resistance} ohms, clamped to [{@link #SHORT}, {@link #OPEN}]. Ignored for a
     * pin without an edge of its own.
     */
    public void setPinDrive(int pin, double voltage, double resistance) {
        if (circuit == null || pinEdge[pin] < 0) {
            return;
        }
        int e = pinEdge[pin];
        double jump = Math.abs(voltage - edgeSources.get(e).voltage());
        // a logic edge: the next sub-step starts short, so the switching inside (a flip-flop's
        // clock, a latch's enable) is followed rather than jumped over to a balanced latch.
        // Discrete MOSFETs count only a swing of half the supply as an edge: an amplifier's
        // input moves every tick, and restarting its steps each time blurs what it passes
        if (chips && jump > INPUT_STEP || fets && jump > 0.5 * supplyVoltage()) {
            circuit.discontinuity();
        }
        Resistor r = edgeResistors.get(e);
        double ohms = Math.max(SHORT, Math.min(OPEN, resistance));
        double old = r.resistance();
        // a pin keyed or switched (a transmitter keyed through IN, a supply coming on): look for
        // an oscillator starting. Not an OUT pin: what it meets moves with the board's own
        // output (a crystal receiver's OUT into a Data Receiver's input, flipping with every
        // bit), and each look held the receiver to an eighth of a carrier cycle per step for
        // hundreds of steps just as the carrier came or went, so it fell behind and chopped
        if (plane != null && design.pins().get(pin).kind() != BoardDesign.PinKind.OUT
            && (jump > PIN_WAKE || ohms > PIN_WAKE_RATIO * old || old > PIN_WAKE_RATIO * ohms)) {
            plane.watch.wake();
        }
        edgeSources.get(e).setVoltage(voltage);
        if (Math.abs(ohms - old) > 1e-3 * old) { // a new resistance means refactoring the board
            r.setResistance(ohms);
        }
        if (whole().latencyAllowed && design.pins().get(pin).kind() == BoardDesign.PinKind.VCC) {
            whole().updateLatency();
        }
    }

    /** Most a supply may have behind it for a logic board's rail to count as held. */
    static final double SUPPLIED_OHMS = 1e3;
    /** Most a supply may have behind it for the gates of the chips on it to be solved apart (see {@link Circuit#setGatesApart}). */
    static final double STIFF_OHMS = 10;
    /** Whether the board's solve may hold quiet nodes still (a logic board without a radio). */
    private boolean latencyAllowed;

    /**
     * Whether every logic chip's two supply leads go anywhere: to a supply pin or ground, or to
     * some other part (a regulator, a fuse). A chip left unwired on the board floats too.
     */
    private boolean chipsWired(int gnd) {
        java.util.BitSet fed = new java.util.BitSet();
        if (gnd >= 0) {
            fed.set(gnd);
        }
        for (int p = 0; p < pinNet.length; p++) {
            if (pinNet[p] >= 0) {
                fed.set(pinNet[p]);
            }
        }
        for (BoardDesign.Part part : design.parts()) {
            if (!part.kind().isChip()) {
                for (int[] t : part.terminals()) {
                    int net = netAt(t[0], t[1]);
                    if (net >= 0) {
                        fed.set(net);
                    }
                }
            }
        }
        for (BoardDesign.Part part : design.parts()) {
            if (part.kind().isChip()) {
                List<String> names = List.of(part.kind().leadNames());
                for (String lead : List.of("VCC", "GND")) {
                    int[] t = part.terminals()[names.indexOf(lead)];
                    int net = netAt(t[0], t[1]);
                    if (net < 0 || !fed.get(net)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Quiet nodes are held still only while every supply pin is held by a supply. A rail
     * with nothing on it floats on the chips' own charge, and every node it feeds moves with
     * it: held still, they put the rail 20 V out within a tick (a schematic's boards printed
     * before their supply) and the chips failed short.
     */
    private void updateLatency() {
        Map<Integer, Double> stiff = new HashMap<>();
        boolean held = !any(b -> !b.suppliesHeld(stiff));
        if (held && !stiff.isEmpty()) {
            stiff.put(Circuit.GROUND, 0.0);
        } else {
            stiff.clear();
        }
        circuit.setLatencyEnabled(held);
        circuit.setGatesApart(stiff);
    }

    /** Whether every supply pin is held by a supply; those that something stiff holds go into {@code stiff}, node and volts. */
    private boolean suppliesHeld(Map<Integer, Double> stiff) {
        boolean held = true;
        for (int p = 0; p < pinNet.length; p++) {
            if (design.pins().get(p).kind() == BoardDesign.PinKind.VCC && pinEdge[p] >= 0) {
                double ohms = edgeResistors.get(pinEdge[p]).resistance();
                if (ohms > STIFF_OHMS && whole().makes(nodeOfNet[pinNet[p]])) {
                    stiff.put(nodeOfNet[pinNet[p]], design.supplyOf(design.pins().get(p)));
                    continue;
                }
                held &= ohms <= SUPPLIED_OHMS;
                if (ohms <= STIFF_OHMS) {
                    stiff.put(nodeOfNet[pinNet[p]], edgeSources.get(pinEdge[p]).voltage());
                }
            }
        }
        return held;
    }

    /**
     * Whether a voltage regulator on this board, or on one of its cards, has its output on {@code node}, or behind no more than
     * the small resistor there that regulators side by side need to share a load.
     */
    private boolean makes(int node) {
        return any(b -> {
            for (BoardDesign.Part part : b.design.parts()) {
                if (part.kind().isRegulator()) {
                    int out = b.nodeOfLead(part, List.of(part.kind().leadNames()).indexOf("OUT"));
                    if (out >= 0 && (out == node || b.joinedBySmall(out, node))) {
                        return true;
                    }
                }
            }
            return false;
        });
    }

    /** Whether a resistor of next to nothing on this board goes from node {@code a} to node {@code b}. */
    private boolean joinedBySmall(int a, int b) {
        for (BoardDesign.Part r : design.parts()) {
            if (r.kind() == BoardDesign.Kind.RESISTOR && r.value() <= STIFF_OHMS) {
                int one = nodeOfLead(r, 0), other = nodeOfLead(r, 1);
                if (one == a && other == b || one == b && other == a) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The circuit's node at lead {@code lead} of a part, or -1. */
    private int nodeOfLead(BoardDesign.Part part, int lead) {
        int[] at = part.terminals()[lead];
        int net = netAt(at[0], at[1]);
        return net < 0 ? -1 : nodeOfNet[net];
    }

    /** Whether something holds this board's supply pin up, as far as it has heard. */
    boolean supplied() {
        for (int p = 0; p < pinNet.length; p++) {
            if (design.pins().get(p).kind() == BoardDesign.PinKind.VCC && pinEdge[p] >= 0
                && edgeResistors.get(pinEdge[p]).resistance() <= STIFF_OHMS
                && edgeSources.get(pinEdge[p]).voltage() > BoardBus.ALIVE * design.supplyOf(design.pins().get(p))) {
                return true;
            }
        }
        return false;
    }

    public double pinDriveVoltage(int pin) {
        return pinEdge[pin] < 0 || circuit == null ? 0 : edgeSources.get(pinEdge[pin]).voltage();
    }

    public double pinDriveResistance(int pin) {
        return pinEdge[pin] < 0 || circuit == null ? OPEN : edgeResistors.get(pinEdge[pin]).resistance();
    }

    /** Current out of the board at pin {@code pin}'s edge right now. */
    public double pinCurrent(int pin) {
        return pinEdge[pin] < 0 || circuit == null ? 0 : -edgeSources.get(pinEdge[pin]).current();
    }

    /** Mean current out of the board at pin {@code pin}'s edge over the last {@link #takePinEquivalents} period. */
    public double meanPinCurrent(int pin) {
        return pinEdge[pin] < 0 ? 0 : meanEdgeCurrent[pinEdge[pin]];
    }

    /**
     * Mean power into the board at pin {@code pin}'s edge over the last {@link #takePinEquivalents}
     * period: of each moment's volts and amps, not the product of their means, which gives a
     * transistor that spends half the tick shut and half of it open tens of watts it never had.
     */
    public double meanPinPower(int pin) {
        return pinEdge[pin] < 0 ? 0 : meanEdgePower[pinEdge[pin]];
    }

    /** The supply voltage the design was drawn for. */
    public double supplyVoltage() {
        return design.supplyVoltage();
    }

    /**
     * Feeds the VCC pins from ideal supplies: those on the board's supply at {@code v}
     * volts, those with a supply of their own (a heater pin) at theirs.
     */
    public void setSupplyVoltage(double v) {
        for (int i = 0; i < pinNet.length; i++) {
            BoardDesign.Pin p = design.pins().get(i);
            if (p.kind() == BoardDesign.PinKind.VCC) {
                setPinDrive(i, p.volts() > 0 ? p.volts() : v, SHORT);
            }
        }
    }

    /** Leaves every pin unconnected: how a board stands before the world tells it what its pins meet. */
    public void openAllPins() {
        for (int i = 0; i < pinNet.length; i++) {
            setPinDrive(i, 0, OPEN);
        }
    }

    /** Current the VCC pins deliver into the board right now. */
    public double supplyCurrent() {
        double i = 0;
        for (int p = 0; p < pinNet.length; p++) {
            if (design.pins().get(p).kind() == BoardDesign.PinKind.VCC) {
                i -= pinCurrent(p);
            }
        }
        return i;
    }

    /** Drives input pin {@code pin} from an ideal source. */
    public void setInput(int pin, double v) {
        setPinDrive(pin, v, SHORT);
    }

    /**
     * The board as the outside world sees it at each pin with an edge of its own, over
     * the sub-steps since the last call: {@code {volts, ohms}} of a Thevenin equivalent
     * (the board with that pin's outside branch taken away), or null for a pin without
     * an edge or whose resistance can't be told. Resistances count capacitors and
     * inductors as they behave over {@code timeScale} seconds and are clamped to
     * [{@link #SHORT}, {@link #OPEN}]. Resets the means.
     */
    public double[][] takePinEquivalents(double timeScale) {
        double[][] out = new double[pinNet.length][];
        if (circuit == null || edgeSources.isEmpty()) {
            return out;
        }
        int edges = edgeSources.size();
        if (told && timeCovered(0) == 0) {
            // it hasn't run since: what it said then still stands, pins without an answer keep theirs
            lastPeriod = 0;
            return out;
        }
        told = true;
        double[] parallel = edgeResistances(timeCovered(timeScale));
        double lo = 0, hi = 0;
        for (int n = 1; n < circuit.nodeCount(); n++) {
            // a carrier's envelope is no voltage a pin can be held at (its tank can ring at
            // tens of volts on 5 V): counting it let a crystal receiver tell a Data Receiver
            // its output stood at 13.6 V, and the receiver burnt
            // nor is a node outside a pin's edge: it stands at what the board was told of the
            // other side. Counting those, two boards on one wire each said what the other had
            // said of them and a bit more: a lamp board's output, switched on on a busy server,
            // told a display 30 V on a 5 V supply
            if (!circuit.isEnvelopeNode(n) && !edgeFar.get(n)) {
                lo = Math.min(lo, circuit.nodeVoltage(n));
                hi = Math.max(hi, circuit.nodeVoltage(n));
            }
        }
        // a board of resistors, capacitors and transistors holds no pin past the span of its
        // own nodes (what its pins are driven at and its parts are charged to); only a coil or
        // a transformer can kick or step past it. Without that bound, unpowered logic boards
        // wired to each other (a schematic printed before its supply) talked each other up
        // through their input diodes a tick at a time, 3 V, 6, 12, until their chips failed
        double margin = inductive() ? hi - lo : 0;
        swingLimit = Math.max(Math.max(hi, -lo), design.highestSupply());
        double[][] byEdge = new double[edges][];
        boolean[] supplies = new boolean[edges];
        for (int p = 0; p < pinNet.length; p++) {
            if (pinEdge[p] >= 0 && design.pins().get(p).kind() == BoardDesign.PinKind.VCC) {
                supplies[pinEdge[p]] = true;
            }
        }
        double period = 0;
        for (int e = 0; e < edges; e++) {
            EdgeSource src = edgeSources.get(e);
            // mean current from the board into the outside branch
            double meanI = -(src.time > 0 ? src.charge / src.time : src.current());
            period = Math.max(period, src.time);
            // and the mean of what the outside applied over the same span, swing and all: a
            // swing averages out only over a whole tick, and a board that fell behind covers a
            // part of one. Taking the held level instead put the swing's part-tick mean, times
            // (Rg + Rb) over Rg, into the equivalent: a lagging amplifier on 12 V told the grid 18 V
            double meanVg = src.takeMeanApplied();
            // but a pin traded as a level (no swing played either way: a logic output, or an
            // output nothing listens to the audio of) is next held at one value for the whole
            // tick, so the board as it stands at the tick's end is what the outside should
            // meet: Rb is its resistance there, and pairing that with the tick's mean current
            // made garbage of a transistor that switched within the tick. A crystal receiver's
            // output, saturated for half a tick, told the grid -18 V through 12k, and the
            // trade swung further each tick until it burnt. Chip boards keep the mean: their
            // pins snap rail to rail within a few steps, and with the end state a Data
            // Receiver missed a whole word on sparse solves
            boolean level = !src.isRecording() && !src.isPlaying() && !hasChips();
            double i = level ? -src.current() : meanI;
            double vg = level ? src.lastApplied() : meanVg;
            double rg = edgeResistors.get(e).resistance();
            meanEdgeCurrent[e] = meanI;
            meanEdgePower[e] = src.time > 0 ? (src.energy - src.square * rg) / src.time : 0;
            src.charge = src.time = src.energy = src.square = 0;
            double rb = without(parallel[e], rg);
            if (Double.isNaN(rb)) {
                // (nor is it told so: a detector's output, whose lines at the very end of the tick said nothing that makes
                // sense, was silent for a tick or three every time that happened)
                continue;
            }
            src.setOwnResistance(rb);
            // the edge sits at Vg + i Rg; the board alone would hold it at that plus i Rb.
            // A board makes no voltage of its own beyond what its sources and charged parts
            // hold: anything far past them is rounding, magnified by a large Rb
            double at = vg + i * rg;
            double v = Math.max(lo - margin, Math.min(hi + margin, at + i * rb));
            // but a part that takes the same current whatever its volts (a regulator that has enough
            // of them) has a large resistance and that current all the same. Bounded volts behind
            // that resistance told the network of next to none: three regulators giving 6 A took
            // nothing of the dynamo that fed them, and the end of its current was taken for a coil
            // let go. What stands for such a part is what takes its current at the volts it has
            // (not for a chip board's signals, whose mean current says nothing of where they stand)
            double taking = (v - at) / i;
            if ((level || supplies[e]) && taking > SHORT && taking < rb) {
                rb = taking;
            }
            byEdge[e] = new double[] {v, rb};
        }
        lastPeriod = period;
        for (int p = 0; p < pinNet.length; p++) {
            if (pinEdge[p] >= 0) {
                out[p] = byEdge[pinEdge[p]];
            }
        }
        return out;
    }

    /** The driving-point resistance at each edge, its outside branch included. */
    private double[] edgeResistances(double timeScale) {
        int[] a = new int[edgeSources.size()];
        for (int e = 0; e < a.length; e++) {
            a[e] = edgeNodes.get(e);
        }
        return circuit.drivingPointResistances(a, new int[a.length], timeScale);
    }

    /**
     * Works out ahead the dearest part of what the next {@link #takePinEquivalents} will ask, on the
     * thread that has just run the board: the circuit keeps it as long as nothing on it changes,
     * so the game's thread finds it done.
     */
    public void prepareEquivalents(double timeScale) {
        if (circuit != null && !edgeSources.isEmpty()) {
            edgeResistances(timeCovered(timeScale));
        }
    }

    /** Whether the grid has been told what the board is: until the board runs again there is no news then. */
    private boolean told;

    /** What the grid was told of a board like this one, before the game was off, holds until this one has run. */
    void hasTold() {
        told = true;
    }

    /**
     * How long the board ran since the last {@link #takePinEquivalents}, and so will about next time:
     * {@code tick}, unless it is behind. A pin gives way under a current for as long as that flows. On a
     * busy server a power supply that covered 5 ms of a tick, 2 A into its load, said of its smoothing
     * capacitors what 50 ms of that would have taken from them: that they stood 20 V higher than
     * they did. The network took it at its word, and the load's boards burnt.
     */
    private double timeCovered(double tick) {
        double t = 0;
        for (EdgeSource s : edgeSources) {
            t = Math.max(t, s.time);
        }
        return t > 0 && Math.abs(t - tick) > 0.01 * tick ? t : tick;
    }

    private double lastPeriod;
    private Circuit inductiveOf;
    private boolean inductive;

    /** Whether the board's circuit has a coil, transformer or machine in it. */
    private boolean inductive() {
        if (inductiveOf != circuit) {
            inductiveOf = circuit;
            inductive = Coils.in(circuit);
        }
        return inductive;
    }

    /**
     * Board time the last {@link #takePinEquivalents} period covered, seconds: a tick's
     * worth, or less while the board runs behind.
     */
    public double lastPeriod() {
        return lastPeriod;
    }

    /**
     * What's left of a driving-point resistance {@code parallel} once a branch of
     * {@code branch} ohms across the same nodes is taken away, clamped to
     * [{@link #SHORT}, {@link #OPEN}]; NaN if {@code parallel} is.
     */
    public static double without(double parallel, double branch) {
        if (!(parallel > 0) || Double.isInfinite(parallel)) {
            return Double.NaN;
        }
        double g = 1 / parallel - 1 / branch;
        return g <= 1 / OPEN ? OPEN : Math.max(SHORT, 1 / g);
    }

    /**
     * What pin {@code pin}'s edge recorded of the board over the last tick: the swing of
     * the board's own voltage there about its mean, at {@link PlaybackSource#RATE}, or
     * null if it swung less than {@code least} volts (or the pin has no edge). Call once a
     * tick, with the equivalents.
     */
    public double[] takePinSwing(int pin, double tickLength, double least) {
        return circuit == null || pinEdge[pin] < 0 ? null : edgeSources.get(pinEdge[pin]).take(tickLength, least);
    }

    /** Pin {@code pin}'s swing goes nowhere this tick: its edge stops recording (see {@link PlaybackSource#ignore}). */
    public void ignorePinSwing(int pin) {
        if (circuit != null && pinEdge[pin] >= 0) {
            edgeSources.get(pinEdge[pin]).ignore();
        }
    }

    /**
     * The furthest from ground a pin's open-circuit voltage can be, swing and all: the
     * board's highest supply, or the furthest any of its nodes stood at the last
     * {@link #takePinEquivalents} if that is further (not their span from lowest to highest: two
     * boards swinging about ground would double what they send each other every tick). Past that a recorded swing is a surge's current magnified by the board's
     * resistance over a tick (an amplifier's 1000 uF output capacitor counts as 50 ohms there,
     * and its power-up surge read as -30 V into the speaker and burnt the board).
     */
    public double swingLimit() {
        return swingLimit;
    }

    private double swingLimit;

    /** Plays {@code swing} (the outside's, from {@link PlaybackSource#take}) at pin {@code pin} over the next tick. */
    public void playPinSwing(int pin, double[] swing) {
        if (circuit != null && pinEdge[pin] >= 0) {
            edgeSources.get(pinEdge[pin]).play(swing);
        }
    }

    /**
     * Has the board's steps end where the samples do of a sound it gives, from the next advance on: a straight line
     * between two steps that don't takes off the treble. Call once a tick, after its pins' swings are taken.
     */
    public void stepBySamples() {
        if (circuit == null || hasChips()) {
            return;
        }
        boolean sound = false;
        for (PlaybackSource e : edgeSources) {
            sound |= e.recordsSound();
        }
        circuit.setStepLadder(sound ? 1.0 / PlaybackSource.RATE : 0);
    }

    /** The outside at a port: a voltage source that also counts the charge it delivers. */
    private static final class EdgeSource extends PlaybackSource {
        double charge;
        double time;
        /** What the source gave, joules, and the current's square over time, for what its resistor kept. */
        double energy, square;

        EdgeSource(int negative, int positive, double voltage) {
            super(negative, positive, voltage);
        }

        @Override
        protected void stepFinished(double dt) {
            double i = current();
            charge += i * dt;
            energy -= voltageDiff() * i * dt;
            square += i * i * dt;
            time += dt;
            super.stepFinished(dt);
        }
    }
}
