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

import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * All devices and wires of one dimension, split into independent
 * {@link Network networks} (connected components) that are solved separately,
 * in parallel when an executor is given.
 *
 * <p>The grid does not depend on chunks: it keeps simulating devices in
 * unloaded chunks, which is what lets long transmission lines work.
 *
 * <p><b>Tick protocol</b> (game thread):
 * <pre>
 *   grid.beginTick();          // wait for last tick's solves; results are now readable
 *   ...read readouts, apply inputs, add/remove devices and wires...
 *   grid.endTick(dt, executor) // start this tick's solves in the background
 * </pre>
 * {@link #tick(double)} does both synchronously, for tests and simple use.
 */
public final class ElectricalGrid {
    private final Map<Long, Device> devices = new LinkedHashMap<>();
    private final List<Connection> connections = new ArrayList<>();
    private final Map<Long, Network> networkByDevice = new HashMap<>();
    private final List<Network> networks = new ArrayList<>();
    private final Set<Long> touched = new HashSet<>();
    private boolean topologyDirty;
    private long budgetNanos = 2_000_000; // 2 ms per network per tick
    private CompletableFuture<Void> inFlight;

    // ---- topology ------------------------------------------------------------

    public void addDevice(Device device) {
        assertIdle();
        if (devices.putIfAbsent(device.id(), device) != null) {
            throw new IllegalArgumentException("device " + device.id() + " already exists");
        }
        touch(device.id());
    }

    /** Removes a device and every wire attached to it. Returns the removed device, or null. */
    public Device removeDevice(long id) {
        assertIdle();
        Device d = devices.remove(id);
        if (d == null) {
            return null;
        }
        touch(id);
        connections.removeIf(c -> {
            if (c.touches(id)) {
                touch(c.a().device());
                touch(c.b().device());
                return true;
            }
            return false;
        });
        d.network = null;
        return d;
    }

    public Connection connect(Terminal a, Terminal b, Wire.Gauge gauge, double length) {
        assertIdle();
        checkTerminal(a);
        checkTerminal(b);
        if (!(length > 0)) {
            throw new IllegalArgumentException("length must be positive");
        }
        Connection c = new Connection(a, b, gauge, length);
        connections.add(c);
        touch(a.device());
        touch(b.device());
        return c;
    }

    public boolean disconnect(Connection c) {
        assertIdle();
        if (!connections.remove(c)) {
            return false;
        }
        touch(c.a().device());
        touch(c.b().device());
        return true;
    }

    private void checkTerminal(Terminal t) {
        Device d = devices.get(t.device());
        if (d == null) {
            throw new IllegalArgumentException("no device " + t.device());
        }
        if (t.index() < 0 || t.index() >= d.terminalCount()) {
            throw new IllegalArgumentException("device " + t.device() + " has no terminal " + t.index());
        }
    }

    private void touch(long id) {
        touched.add(id);
        topologyDirty = true;
    }

    public Device device(long id) {
        return devices.get(id);
    }

    public Collection<Device> devices() {
        return Collections.unmodifiableCollection(devices.values());
    }

    public List<Connection> connections() {
        return Collections.unmodifiableList(connections);
    }

    public List<Connection> connectionsOf(long device) {
        List<Connection> out = new ArrayList<>();
        for (Connection c : connections) {
            if (c.touches(device)) {
                out.add(c);
            }
        }
        return out;
    }

    public List<Network> networks() {
        rebuildIfDirty();
        return Collections.unmodifiableList(networks);
    }

    /** Per-network solve time above which a network starts skipping ticks. */
    public void setBudgetNanos(long budgetNanos) {
        this.budgetNanos = budgetNanos;
    }

    // ---- ticking -----------------------------------------------------------------

    /** Steps every network on the calling thread. */
    public void tick(double dt) {
        beginTick();
        rebuildIfDirty();
        for (Network n : networks) {
            n.step(dt, budgetNanos);
        }
    }

    /** Waits for solves started by {@link #endTick}. Safe to call when none are running. */
    public void beginTick() {
        CompletableFuture<Void> f = inFlight;
        if (f != null) {
            inFlight = null;
            f.join();
        }
    }

    /** Rebuilds changed networks, then starts this tick's solves on {@code executor}. */
    public void endTick(double dt, Executor executor) {
        assertIdle();
        rebuildIfDirty();
        CompletableFuture<?>[] futures = new CompletableFuture<?>[networks.size()];
        for (int i = 0; i < futures.length; i++) {
            Network n = networks.get(i);
            futures[i] = CompletableFuture.runAsync(() -> n.step(dt, budgetNanos), executor);
        }
        inFlight = CompletableFuture.allOf(futures);
    }

    public boolean isSolving() {
        return inFlight != null && !inFlight.isDone();
    }

    private void assertIdle() {
        if (inFlight != null) {
            throw new IllegalStateException("grid changed while a solve is in flight; call beginTick() first");
        }
    }

    // ---- network splitting -------------------------------------------------------

    private void rebuildIfDirty() {
        if (!topologyDirty) {
            return;
        }
        // union-find over device ids
        Map<Long, Long> parent = new HashMap<>();
        for (long id : devices.keySet()) {
            parent.put(id, id);
        }
        for (Connection c : connections) {
            union(parent, c.a().device(), c.b().device());
        }
        Map<Long, List<Device>> groups = new LinkedHashMap<>();
        for (Device d : devices.values()) {
            groups.computeIfAbsent(find(parent, d.id()), k -> new ArrayList<>()).add(d);
        }
        Map<Long, List<Connection>> groupConnections = new HashMap<>();
        for (Connection c : connections) {
            groupConnections.computeIfAbsent(find(parent, c.a().device()), k -> new ArrayList<>()).add(c);
        }

        List<Network> next = new ArrayList<>();
        Map<Long, Network> nextByDevice = new HashMap<>();
        for (Map.Entry<Long, List<Device>> e : groups.entrySet()) {
            List<Device> members = e.getValue();
            List<Connection> wires = groupConnections.getOrDefault(e.getKey(), new ArrayList<>());
            Network reuse = reusable(members);
            Network n = reuse != null ? reuse : new Network(members, wires);
            if (reuse == null) {
                n.build();
            }
            next.add(n);
            for (Device d : members) {
                nextByDevice.put(d.id(), n);
            }
        }
        networks.clear();
        networks.addAll(next);
        networkByDevice.clear();
        networkByDevice.putAll(nextByDevice);
        touched.clear();
        topologyDirty = false;
    }

    /** An existing network can be kept if none of its devices changed and the membership is identical. */
    private Network reusable(List<Device> members) {
        Network old = networkByDevice.get(members.get(0).id());
        if (old == null || old.devices().size() != members.size()) {
            return null;
        }
        for (Device d : members) {
            if (touched.contains(d.id()) || networkByDevice.get(d.id()) != old) {
                return null;
            }
        }
        return old;
    }

    private static long find(Map<Long, Long> parent, long x) {
        long root = x;
        while (parent.get(root) != root) {
            root = parent.get(root);
        }
        while (parent.get(x) != root) {
            long next = parent.get(x);
            parent.put(x, root);
            x = next;
        }
        return root;
    }

    private static void union(Map<Long, Long> parent, long a, long b) {
        long ra = find(parent, a);
        long rb = find(parent, b);
        if (ra != rb) {
            parent.put(ra, rb);
        }
    }
}
