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
 */
public final class Network {
    static final int MAX_STRIDE = 16;

    private final List<Device> devices;
    private final List<Connection> connections;
    private final Map<Terminal, Integer> nodes = new HashMap<>();
    private Circuit circuit;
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
        circuit = new Circuit();
        nodes.clear();
        for (Device d : devices) {
            int[] tn = new int[d.terminalCount()];
            for (int i = 0; i < tn.length; i++) {
                tn[i] = circuit.addNode();
                nodes.put(new Terminal(d.id(), i), tn[i]);
            }
            d.network = this;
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
        lastResult = circuit.step(stepDt);
        if (lastResult.ok()) {
            for (Device d : devices) {
                d.afterStep(stepDt);
            }
            for (Connection c : connections) {
                c.current = c.element.current();
                c.temperatureC = c.element.temperatureC();
            }
        }
        lastSolveNanos = System.nanoTime() - t0;
        if (lastSolveNanos > budgetNanos && stride < MAX_STRIDE) {
            stride *= 2;
        } else if (lastSolveNanos < budgetNanos / 4 && stride > 1) {
            stride /= 2;
        }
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
        return circuit == null ? 0 : circuit.nodeCount();
    }

    /** Solved voltage of a terminal relative to the network's reference, or 0 if unknown. */
    public double voltage(Device device, int terminal) {
        return circuit == null ? 0 : circuit.nodeVoltage(nodeOf(device, terminal));
    }

    private int nodeOf(Device device, int terminal) {
        Integer node = nodes.get(new Terminal(device.id(), terminal));
        if (node == null) {
            throw new IllegalArgumentException("terminal not in this network");
        }
        return node;
    }
}
