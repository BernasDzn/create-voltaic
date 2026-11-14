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
package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.StepResult;
import io.github.bernasdzn.voltaic.solver.ac.AcCircuit;
import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.ac.element.AcWire;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One connected group of devices and wires, solved as a single {@link Circuit}.
 *
 * <p>If a network's solves take longer than the grid's time budget, it steps
 * less often (every 2, 4, 8... ticks) with a proportionally larger timestep, and
 * speeds back up when it gets cheap again.
 *
 * <p>A network is AC if any of its devices is {@link Device.Domain#AC}; it is then
 * solved as phasors by an {@link AcCircuit} at the frequency its alternators set.
 * A network mixing DC-only and AC-only devices is a {@link Kind#MIXED fault} and
 * is not solved: its devices read zero until the wiring is fixed.
 */
public final class Network {
    static final int MAX_STRIDE = 16;

    public enum Kind {
        DC, AC, MIXED
    }

    private final List<Device> devices;
    private final List<Connection> connections;
    private final Map<Terminal, Integer> nodes = new HashMap<>();
    private Kind kind = Kind.DC;
    private Circuit circuit;
    private AcCircuit acCircuit;
    private double frequency;
    private StepResult lastResult;
    private long lastSolveNanos;
    private int stride = 1;
    private int tickCounter;
    private double pendingDt;

    Network(List<Device> devices, List<Connection> connections) {
        this.devices = devices;
        this.connections = connections;
    }

    void build() {
        kind = kindOf(devices);
        circuit = null;
        acCircuit = null;
        nodes.clear();
        for (Device d : devices) {
            d.network = this;
        }
        if (kind == Kind.AC) {
            buildAc();
        } else if (kind == Kind.DC) {
            buildDc();
        }
    }

    static Kind kindOf(Iterable<Device> devices) {
        boolean dc = false, ac = false;
        for (Device d : devices) {
            dc |= d.domain() == Device.Domain.DC;
            ac |= d.domain() == Device.Domain.AC;
        }
        return dc && ac ? Kind.MIXED : ac ? Kind.AC : Kind.DC;
    }

    private void buildAc() {
        acCircuit = new AcCircuit();
        for (Device d : devices) {
            int[] tn = new int[d.terminalCount()];
            for (int i = 0; i < tn.length; i++) {
                tn[i] = acCircuit.addNode();
                nodes.put(new Terminal(d.id(), i), tn[i]);
            }
            d.buildAc(acCircuit, tn);
        }
        for (Connection c : connections) {
            AcWire w = acCircuit.add(new AcWire(nodes.get(c.a()), nodes.get(c.b()), c.gauge(), c.length()));
            w.setTemperatureC(c.temperatureC);
            c.acElement = w;
        }
    }

    private void buildDc() {
        circuit = new Circuit();
        for (Device d : devices) {
            int[] tn = new int[d.terminalCount()];
            for (int i = 0; i < tn.length; i++) {
                tn[i] = circuit.addNode();
                nodes.put(new Terminal(d.id(), i), tn[i]);
            }
            d.build(circuit, tn);
        }
        for (Connection c : connections) {
            Wire w = circuit.add(new Wire(nodes.get(c.a()), nodes.get(c.b()), c.gauge(), c.length()));
            w.setTemperatureC(c.temperatureC);
            c.element = w;
        }
    }

    void step(double dt, long budgetNanos) {
        pendingDt += dt;
        if (++tickCounter % stride != 0) {
            return;
        }
        double stepDt = pendingDt;
        pendingDt = 0;
        long t0 = System.nanoTime();
        if (kind == Kind.MIXED) {
            lastResult = null;
            return;
        }
        if (kind == Kind.AC) {
            stepAc(stepDt);
        } else {
            stepDc(stepDt);
        }
        lastSolveNanos = System.nanoTime() - t0;
        if (lastSolveNanos > budgetNanos && stride < MAX_STRIDE) {
            stride *= 2;
        } else if (lastSolveNanos < budgetNanos / 4 && stride > 1) {
            stride /= 2;
        }
    }

    private void stepAc(double dt) {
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
        acCircuit.setFrequency(frequency);
        lastResult = acCircuit.step(dt);
        if (lastResult.ok()) {
            for (Device d : devices) {
                d.afterAcStep(dt);
            }
            for (Connection c : connections) {
                c.phasor = c.acElement.current();
                c.current = c.phasor.abs();
                c.temperatureC = c.acElement.temperatureC();
            }
        }
    }

    private void stepDc(double stepDt) {
        lastResult = circuit.step(stepDt);
        if (lastResult.ok()) {
            for (Device d : devices) {
                d.afterStep(stepDt);
            }
            for (Connection c : connections) {
                c.phasor = null;
                c.current = c.element.current();
                c.temperatureC = c.element.temperatureC();
            }
        }
    }

    /** Whether this network is DC, AC or a mixed-domain fault. */
    public Kind kind() {
        return kind;
    }

    public boolean isAc() {
        return kind == Kind.AC;
    }

    /** Frequency of an AC network at the last solve, in hertz (0 for DC or when no alternator runs). */
    public double frequency() {
        return frequency;
    }

    public List<Device> devices() {
        return Collections.unmodifiableList(devices);
    }

    public List<Connection> connections() {
        return Collections.unmodifiableList(connections);
    }

    /** Result of the last solve, or null if it hasn't stepped yet. */
    public StepResult lastResult() {
        return lastResult;
    }

    public long lastSolveNanos() {
        return lastSolveNanos;
    }

    /** How many ticks pass between solves (1 = every tick). */
    public int stride() {
        return stride;
    }

    /** Number of circuit nodes, including internal ones. */
    public int nodeCount() {
        return circuit != null ? circuit.nodeCount() : acCircuit != null ? acCircuit.nodeCount() : 0;
    }

    /**
     * Solved voltage of a terminal relative to the network's reference, or 0 if
     * unknown. On AC this is the real part of the phasor; use {@link #phasor} or
     * {@link #voltageBetween}.
     */
    public double voltage(Device device, int terminal) {
        return phasor(device, terminal).re();
    }

    /** Solved voltage of a terminal as a phasor (a real number on DC). */
    public Complex phasor(Device device, int terminal) {
        if (circuit != null) {
            return Complex.real(circuit.nodeVoltage(nodeOf(device, terminal)));
        }
        if (acCircuit != null) {
            return acCircuit.nodeVoltage(nodeOf(device, terminal));
        }
        return Complex.ZERO;
    }

    /**
     * What a voltmeter across two terminals reads: the signed difference on DC,
     * the RMS magnitude on AC.
     */
    public double voltageBetween(Device device, int a, int b) {
        Complex v = phasor(device, a).minus(phasor(device, b));
        return isAc() ? v.abs() : v.re();
    }

    private int nodeOf(Device device, int terminal) {
        Integer node = nodes.get(new Terminal(device.id(), terminal));
        if (node == null) {
            throw new IllegalArgumentException("terminal not in this network");
        }
        return node;
    }
}
