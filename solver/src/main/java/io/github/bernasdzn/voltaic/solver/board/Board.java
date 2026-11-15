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
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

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
     * enough that a card can drive a relay coil, if its driver transistor is big enough.
     */
    public static final double OUTPUT_RESISTANCE = 10;
    /**
     * Pull-down from each input pin to the board's ground, in the edge connector, so an
     * input left open (a switch opened, a wire cut) reads low instead of floating.
     */
    public static final double INPUT_PULLDOWN = 100_000;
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
    /** The wiper-to-far-end half of each potentiometer's track, by part index. */
    private final Resistor[] potFarHalf;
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
    private final List<Integer> edgeNets = new ArrayList<>();
    private double[] meanEdgeCurrent = new double[0];

    public Board(BoardDesign design) {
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
            if (p.kind() == BoardDesign.Kind.JUMPER) {
                union(parent, t[0][1] * w + t[0][0], t[1][1] * w + t[1][0]);
            }
        }
        for (BoardDesign.Pin pin : d.pins()) {
            throughHole(parent, used, pin.y() * w + pin.x());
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
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).kind() == BoardDesign.PinKind.VCC && gnd >= 0 && pinNet[i] == gnd
                && !problems.contains(Problem.SUPPLY_SHORTED)) {
                problems.add(Problem.SUPPLY_SHORTED);
            }
        }

        partElements = new Element[d.parts().size()];
        potFarHalf = new Resistor[d.parts().size()];
        controls = new double[d.parts().size()];
        for (int i = 0; i < controls.length; i++) {
            controls[i] = d.parts().get(i).kind() == BoardDesign.Kind.POT ? 0.5 : 0;
        }
        nodeOfNet = new int[netCount];
        if (!problems.isEmpty()) {
            circuit = null;
            return;
        }
        circuit = new Circuit();
        for (int n = 0; n < netCount; n++) {
            nodeOfNet[n] = n == gnd ? Circuit.GROUND : circuit.addNode();
        }
        List<BoardDesign.Part> parts = d.parts();
        for (int i = 0; i < parts.size(); i++) {
            partElements[i] = addPart(parts.get(i), i);
        }
        meanEdgeCurrent = new double[0];
        for (int i = 0; i < pins.size(); i++) {
            if (i == referencePin) {
                continue;
            }
            int net = pinNet[i];
            if (net == gnd) {
                pinTie[i] = referencePin;
                continue;
            }
            int lead = -1;
            for (int j = 0; j < i; j++) {
                if (pinNet[j] == net) {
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
            BoardDesign.PinKind kind = pins.get(i).kind();
            if (kind == BoardDesign.PinKind.OUT) {
                node = circuit.addNode();
                circuit.add(new Resistor(nodeOfNet[net], node, OUTPUT_RESISTANCE));
            }
            pinEdge[i] = edgeSources.size();
            boolean driven = kind == BoardDesign.PinKind.VCC || kind == BoardDesign.PinKind.IN;
            addEdge(node, net, kind == BoardDesign.PinKind.VCC ? d.supplyVoltage() : 0, driven ? SHORT : OPEN);
        }
        meanEdgeCurrent = new double[edgeSources.size()];
    }

    private void addEdge(int node, int net, double voltage, double resistance) {
        int far = circuit.addNode();
        edgeNodes.add(node);
        edgeNets.add(net);
        edgeResistors.add(circuit.add(new Resistor(node, far, resistance)));
        edgeSources.add(circuit.add(new EdgeSource(Circuit.GROUND, far, voltage)));
    }

    private Element addPart(BoardDesign.Part p, int index) {
        int[][] t = p.terminals();
        int[] n = new int[t.length];
        for (int i = 0; i < t.length; i++) {
            n[i] = nodeOfNet[netAt(t[i][0], t[i][1])];
        }
        double v = p.value();
        return switch (p.kind()) {
            case WIRE, JUMPER, VIA -> null;
            case RESISTOR -> n[0] == n[1] ? null : circuit.add(new Resistor(n[0], n[1], p.kind().clampValue(v)));
            case CAPACITOR -> n[0] == n[1] ? null : circuit.add(new Capacitor(n[0], n[1], p.kind().clampValue(v)));
            case INDUCTOR -> n[0] == n[1] ? null : circuit.add(new Inductor(n[0], n[1], p.kind().clampValue(v)));
            case DIODE -> n[0] == n[1] ? null
                : circuit.add(Diode.withForwardDrop(n[0], n[1], 0.7, 1.0, p.kind().clampValue(v)));
            case NMOS -> circuit.add(Mosfet.nChannel(n[0], n[1], n[2], THRESHOLD, p.kind().clampValue(v)));
            case PMOS -> circuit.add(Mosfet.pChannel(n[0], n[1], n[2], THRESHOLD, p.kind().clampValue(v)));
            case SWITCH, BUTTON -> n[0] == n[1] ? null : circuit.add(new Switch(n[0], n[1], false));
            case POT -> {
                double r = p.kind().clampValue(v);
                potFarHalf[index] = circuit.add(new Resistor(n[1], n[2], potHalf(r, 1 - controls[index])));
                yield circuit.add(new Resistor(n[0], n[1], potHalf(r, controls[index])));
            }
        };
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
        if (kind != BoardDesign.Kind.POT) {
            v = v >= 0.5 ? 1 : 0;
        }
        if (v == controls[index]) {
            return;
        }
        controls[index] = v;
        if (partElements[index] instanceof Switch sw) {
            sw.setClosed(v >= 0.5);
        } else if (kind == BoardDesign.Kind.POT && partElements[index] instanceof Resistor near) {
            double r = kind.clampValue(design.parts().get(index).value());
            near.setResistance(potHalf(r, v));
            potFarHalf[index].setResistance(potHalf(r, 1 - v));
        }
    }

    /** Where hand control {@code index} stands (see {@link #setControl}). */
    public double control(int index) {
        return index < 0 || index >= controls.length ? 0 : controls[index];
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

    /** A hole at {@code point}: it joins every layer there. */
    private void throughHole(int[] parent, boolean[] used, int point) {
        for (int l = 0; l < layers; l++) {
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
        edgeSources.get(e).setVoltage(voltage);
        Resistor r = edgeResistors.get(e);
        double ohms = Math.max(SHORT, Math.min(OPEN, resistance));
        double old = r.resistance();
        if (Math.abs(ohms - old) > 1e-3 * old) { // a new resistance means refactoring the board
            r.setResistance(ohms);
        }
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

    /** The supply voltage the design was drawn for. */
    public double supplyVoltage() {
        return design.supplyVoltage();
    }

    /** Feeds every VCC pin from an ideal supply of {@code v} volts. */
    public void setSupplyVoltage(double v) {
        for (int i = 0; i < pinNet.length; i++) {
            if (design.pins().get(i).kind() == BoardDesign.PinKind.VCC) {
                setPinDrive(i, v, SHORT);
            }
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
        int[] a = new int[edges], b = new int[edges];
        for (int e = 0; e < edges; e++) {
            a[e] = edgeNodes.get(e);
        }
        double[] parallel = circuit.drivingPointResistances(a, b, timeScale);
        double lo = 0, hi = 0;
        for (int n = 1; n < circuit.nodeCount(); n++) {
            lo = Math.min(lo, circuit.nodeVoltage(n));
            hi = Math.max(hi, circuit.nodeVoltage(n));
        }
        double margin = hi - lo;
        double[][] byEdge = new double[edges][];
        for (int e = 0; e < edges; e++) {
            EdgeSource src = edgeSources.get(e);
            // mean current from the board into the outside branch
            double i = -(src.time > 0 ? src.charge / src.time : src.current());
            src.charge = 0;
            src.time = 0;
            meanEdgeCurrent[e] = i;
            double rg = edgeResistors.get(e).resistance();
            double rb = without(parallel[e], rg);
            if (Double.isNaN(rb)) {
                continue;
            }
            // the edge sits at Vg + i Rg; the board alone would hold it at that plus i Rb.
            // A board makes no voltage of its own beyond what its sources and charged parts
            // hold: anything far past them is rounding, magnified by a large Rb
            double v = src.voltage() + i * (rg + rb);
            byEdge[e] = new double[] {Math.max(lo - margin, Math.min(hi + margin, v)), rb};
        }
        for (int p = 0; p < pinNet.length; p++) {
            if (pinEdge[p] >= 0) {
                out[p] = byEdge[pinEdge[p]];
            }
        }
        return out;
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

    /** The outside at a port: a voltage source that also counts the charge it delivers. */
    private static final class EdgeSource extends VoltageSource {
        double charge;
        double time;

        EdgeSource(int negative, int positive, double voltage) {
            super(negative, positive, voltage);
        }

        @Override
        protected void stepFinished(double dt) {
            charge += current() * dt;
            time += dt;
        }
    }
}
