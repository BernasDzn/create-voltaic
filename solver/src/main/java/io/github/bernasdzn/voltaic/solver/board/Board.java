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
 * <p>Wires join grid points into nets. The net of the GND pin is the board's
 * ground. The outside world meets the board at its VCC pin and at each IN or OUT
 * pin as a Thevenin equivalent, a voltage source behind a resistance
 * ({@link #setEdge}); an OUT pin reaches its edge through {@link #OUTPUT_RESISTANCE}
 * of trace and connector, and an IN pin is held low by {@link #INPUT_PULLDOWN} when
 * nothing drives it. {@link #takeEdgeEquivalents} gives the board's own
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
        /** No VCC pin: nothing powers the board. */
        NO_SUPPLY,
        /** VCC and GND are wired together. */
        SUPPLY_SHORTED,
        /** An input is wired straight to VCC, GND or another input. */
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
    private static final int PORTS = BoardDesign.SIGNAL_PORTS + 1;
    /** The supply: the outside source feeding port 0. */
    private EdgeSource supply;
    /*
     * The outside world at each port (0 power, 1..4 the signal pins), as a Thevenin
     * equivalent: a source behind a resistance, from the edge node to ground.
     */
    private final EdgeSource[] edgeSources = new EdgeSource[PORTS];
    private final Resistor[] edgeResistors = new Resistor[PORTS];
    private final int[] edgeNode = new int[PORTS];
    private final boolean[] isInput = new boolean[PORTS];
    private final Resistor[] outputResistors = new Resistor[PORTS];
    private final int[] outputNode = new int[PORTS];
    private final double[] meanEdgeCurrent = new double[PORTS];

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

        int gnd = -1, vcc = -1;
        int[] inNet = new int[BoardDesign.SIGNAL_PORTS + 1];
        int[] outNet = new int[BoardDesign.SIGNAL_PORTS + 1];
        Arrays.fill(inNet, -1);
        Arrays.fill(outNet, -1);
        for (BoardDesign.Pin pin : d.pins()) {
            int net = netAt(pin.x(), pin.y());
            switch (pin.kind()) {
                case GND -> gnd = net;
                case VCC -> vcc = net;
                case IN -> inNet[pin.index()] = net;
                case OUT -> outNet[pin.index()] = net;
            }
        }
        if (gnd < 0) {
            problems.add(Problem.NO_GROUND);
        }
        if (vcc < 0) {
            problems.add(Problem.NO_SUPPLY);
        }
        if (gnd >= 0 && vcc == gnd) {
            problems.add(Problem.SUPPLY_SHORTED);
        }
        for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
            if (inNet[k] < 0) {
                continue;
            }
            boolean shorted = inNet[k] == gnd || inNet[k] == vcc;
            for (int j = 1; j < k; j++) {
                shorted |= inNet[j] == inNet[k];
            }
            if (shorted && !problems.contains(Problem.INPUT_SHORTED)) {
                problems.add(Problem.INPUT_SHORTED);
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
        addEdge(0, nodeOfNet[vcc], d.supplyVoltage(), SHORT);
        supply = edgeSources[0];
        for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
            if (inNet[k] >= 0) {
                isInput[k] = true;
                circuit.add(new Resistor(nodeOfNet[inNet[k]], Circuit.GROUND, INPUT_PULLDOWN));
                addEdge(k, nodeOfNet[inNet[k]], 0, SHORT);
            } else if (outNet[k] >= 0) {
                int out = nodeOfNet[outNet[k]];
                int edge = circuit.addNode();
                outputNode[k] = out;
                outputResistors[k] = circuit.add(new Resistor(out, edge, OUTPUT_RESISTANCE));
                addEdge(k, edge, 0, OPEN);
            }
        }
    }

    private void addEdge(int port, int node, double voltage, double resistance) {
        int far = circuit.addNode();
        edgeNode[port] = node;
        edgeResistors[port] = circuit.add(new Resistor(node, far, resistance));
        edgeSources[port] = circuit.add(new EdgeSource(Circuit.GROUND, far, voltage));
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

    public double supplyVoltage() {
        return supply == null ? 0 : supply.voltage();
    }

    /** Feeds the board from an ideal supply of {@code v} volts. */
    public void setSupplyVoltage(double v) {
        setEdge(0, v, SHORT);
    }

    /** Current the supply delivers right now. */
    public double supplyCurrent() {
        return supply == null ? 0 : supply.current();
    }

    /**
     * Mean supply current over the sub-steps since the last
     * {@link #takeEdgeEquivalents}, weighting each by its length, so a short burst of
     * switching current counts for what it is.
     */
    public double meanSupplyCurrent() {
        return -meanEdgeCurrent[0];
    }

    /** Drives input pin {@code port} (1..4) from an ideal source. Ignored if the port isn't an input. */
    public void setInput(int port, double v) {
        if (isInput[port]) {
            setEdge(port, v, SHORT);
        }
    }

    public double input(int port) {
        return isInput[port] ? edgeSources[port].voltage() : 0;
    }

    /**
     * Sets what output pin {@code port} drives: {@code resistance} ohms into a source
     * of {@code voltage} volts (a Thevenin equivalent of the outside). Ignored if the
     * port isn't an output.
     */
    public void setOutside(int port, double voltage, double resistance) {
        if (outputResistors[port] != null) {
            setEdge(port, voltage, resistance);
        }
    }

    /** Whether port {@code port} (0 power, 1..4 a pin) meets the outside world. */
    public boolean hasEdge(int port) {
        return edgeSources[port] != null;
    }

    /**
     * Sets the outside world at port {@code port} (0 power, 1..4 an input or output
     * pin): a source of {@code voltage} volts behind {@code resistance} ohms, clamped
     * to [{@link #SHORT}, {@link #OPEN}].
     */
    public void setEdge(int port, double voltage, double resistance) {
        if (edgeSources[port] == null) {
            return;
        }
        edgeSources[port].setVoltage(voltage);
        double r = Math.max(SHORT, Math.min(OPEN, resistance));
        double old = edgeResistors[port].resistance();
        if (Math.abs(r - old) > 1e-3 * old) { // a new resistance means refactoring the board
            edgeResistors[port].setResistance(r);
        }
    }

    public double edgeVoltage(int port) {
        return edgeSources[port] == null ? 0 : edgeSources[port].voltage();
    }

    public double edgeResistance(int port) {
        return edgeResistors[port] == null ? OPEN : edgeResistors[port].resistance();
    }

    /**
     * The board as the outside world sees it at each port, over the sub-steps since the
     * last call: {@code {volts, ohms}} of a Thevenin equivalent (the board with that
     * port's outside branch taken away), or null for a port with no edge. Resistances
     * count capacitors and inductors as they behave over {@code timeScale} seconds and
     * are clamped to [{@link #SHORT}, {@link #OPEN}]. Resets the means.
     */
    public double[][] takeEdgeEquivalents(double timeScale) {
        double[][] out = new double[PORTS][];
        if (circuit == null) {
            return out;
        }
        int[] a = new int[PORTS], b = new int[PORTS];
        for (int k = 0; k < PORTS; k++) {
            a[k] = edgeSources[k] == null ? 0 : edgeNode[k];
        }
        double[] parallel = circuit.drivingPointResistances(a, b, timeScale);
        double lo = 0, hi = 0;
        for (int n = 1; n < circuit.nodeCount(); n++) {
            lo = Math.min(lo, circuit.nodeVoltage(n));
            hi = Math.max(hi, circuit.nodeVoltage(n));
        }
        for (int k = 0; k < PORTS; k++) {
            EdgeSource src = edgeSources[k];
            if (src == null) {
                continue;
            }
            // mean current from the board into the outside branch
            double i = -(src.time > 0 ? src.charge / src.time : src.current());
            src.charge = 0;
            src.time = 0;
            meanEdgeCurrent[k] = i;
            double rg = edgeResistors[k].resistance();
            double rb = without(parallel[k], rg);
            if (Double.isNaN(rb)) {
                out[k] = null;
                continue;
            }
            // the edge sits at Vg + i Rg; the board alone would hold it at that plus i Rb
            double v = src.voltage() + i * (rg + rb);
            // a board makes no voltage of its own beyond what its sources and charged
            // parts hold: anything far past them is rounding, magnified by a large Rb
            double margin = hi - lo;
            out[k] = new double[] {Math.max(lo - margin, Math.min(hi + margin, v)), rb};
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

    /** Voltage of output pin {@code port}'s net, before the output resistance; 0 if it isn't an output. */
    public double outputVoltage(int port) {
        return outputResistors[port] == null ? 0 : circuit.nodeVoltage(outputNode[port]);
    }

    /** Current flowing out of output pin {@code port}. */
    public double outputCurrent(int port) {
        return outputResistors[port] == null ? 0 : outputResistors[port].current();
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
