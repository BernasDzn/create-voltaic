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
import io.github.bernasdzn.voltaic.solver.lockstep.Share;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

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
 * Topology changes (adding devices or wires) may happen at any time: they
 * first wait for any solve in flight.
 */
public final class ElectricalGrid {
    private final Map<Long, Device> devices = new LinkedHashMap<>();
    private final List<Connection> connections = new ArrayList<>();
    private final Map<Long, Network> networkByDevice = new HashMap<>();
    private final List<Network> networks = new ArrayList<>();
    private final Set<Long> touched = new HashSet<>();
    private boolean topologyDirty;
    // 20 ms per network per tick. Tests lift it (voltaic.grid.budgetNanos) so a slow or cold
    // JVM can't make a network fall behind and change what they measure.
    private long budgetNanos = Long.getLong("voltaic.grid.budgetNanos", 20_000_000L);
    private CompletableFuture<Void> inFlight;
    /** Game time solved so far, seconds: networks built later start their clocks here. */
    private double time;
    private final List<Tap> taps = new ArrayList<>();

    // ---- topology ------------------------------------------------------------

    public void addDevice(Device device) {
        assertIdle();
        if (devices.putIfAbsent(device.id(), device) != null) {
            throw new IllegalArgumentException("device " + device.id() + " already exists");
        }
        touch(device.id());
    }

    /**
     * Swaps a device for another with the same id, keeping its wires (e.g. a fuse holder
     * fitted with a different rating, a board given a card with more pins). Wires on
     * terminals the replacement doesn't have are removed.
     */
    public void replaceDevice(Device device) {
        assertIdle();
        Device old = devices.get(device.id());
        if (old == null) {
            throw new IllegalArgumentException("no device " + device.id());
        }
        if (old.frame() != null && device.frame() == null && device.terminalCount() == old.terminalCount()) {
            device.setFrame(old.frame()); // the same machine, refitted: its frame and its earth wire stay
        }
        if (device.allTerminals() < old.allTerminals()) {
            long id = device.id();
            int n = device.allTerminals();
            connections.removeIf(c -> {
                boolean gone = (c.a().device() == id && c.a().index() >= n) || (c.b().device() == id && c.b().index() >= n);
                if (gone) {
                    touch(c.a().device());
                    touch(c.b().device());
                }
                return gone;
            });
        }
        devices.put(device.id(), device);
        old.network = null;
        touch(device.id());
    }

    /**
     * Gives a device a metal frame (and so an earth terminal), rated for windings of
     * {@code ratedVolts}; a device that has one keeps it.
     */
    public Frame fitFrame(Device device, double ratedVolts) {
        assertIdle();
        if (device.frame() == null) {
            device.setFrame(new Frame(ratedVolts));
            if (devices.get(device.id()) == device) {
                touch(device.id());
            }
        }
        return device.frame();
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

    /**
     * Connects port {@code portA} of device {@code a} to port {@code portB} of
     * device {@code b} with a two-conductor cable: positive to positive and
     * negative to negative.
     */
    public Cable connectPorts(long a, int portA, long b, int portB, Wire.Gauge gauge, double length) {
        Device da = requireDevice(a);
        Device db = requireDevice(b);
        checkPort(da, portA);
        checkPort(db, portB);
        Connection pos = connect(new Terminal(a, da.positiveTerminal(portA)),
            new Terminal(b, db.positiveTerminal(portB)), gauge, length);
        Connection neg = connect(new Terminal(a, da.negativeTerminal(portA)),
            new Terminal(b, db.negativeTerminal(portB)), gauge, length);
        return new Cable(pos, neg);
    }

    public void disconnect(Cable cable) {
        disconnect(cable.positive());
        disconnect(cable.negative());
    }

    private Device requireDevice(long id) {
        Device d = devices.get(id);
        if (d == null) {
            throw new IllegalArgumentException("no device " + id);
        }
        return d;
    }

    private static void checkPort(Device d, int port) {
        if (port < 0 || port >= d.portCount()) {
            throw new IllegalArgumentException("device " + d.id() + " has no port " + port);
        }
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
        if (t.index() < 0 || t.index() >= d.allTerminals()) {
            throw new IllegalArgumentException("device " + t.device() + " has no terminal " + t.index());
        }
    }

    /** Has the networks of {@code devices} made anew: what they are linked to has changed (see {@link Device#linkedDevices}). */
    public void relink(Collection<? extends Device> devices) {
        beginTick();
        devices.forEach(d -> touch(d.id()));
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

    /**
     * Records the voltage between two terminals at every sub-step, for an oscilloscope.
     * Keep the tap and {@linkplain Tap#drain drain} it each tick; {@link #removeTap} when done.
     */
    public Tap tapVoltage(Terminal a, Terminal b) {
        assertIdle();
        Tap t = new Tap(Tap.Kind.VOLTAGE, a, b);
        taps.add(t);
        topologyDirty = true; // bind it on the next rebuild
        forceRebind = true;
        return t;
    }

    /** Records the current flowing into a terminal from its wires at every sub-step. */
    public Tap tapCurrent(Terminal a) {
        assertIdle();
        Tap t = new Tap(Tap.Kind.CURRENT, a, null);
        taps.add(t);
        topologyDirty = true;
        forceRebind = true;
        return t;
    }

    public void removeTap(Tap tap) {
        assertIdle();
        taps.remove(tap);
        if (tap.network != null) {
            tap.network.detach(tap);
            tap.network = null;
        }
    }

    private boolean forceRebind;

    /** Game time the grid has been solved for, in seconds. */
    public double time() {
        return time;
    }

    /**
     * Wall time the solves may take per tick, however busy the server is, before networks give up
     * for that tick and their simulated time falls behind (they {@linkplain Network#isRunningSlow run slow}).
     */
    public long budgetNanos() {
        return budgetNanos;
    }

    public void setBudgetNanos(long budgetNanos) {
        this.budgetNanos = budgetNanos;
    }

    // ---- ticking -----------------------------------------------------------------

    /** Steps every network on the calling thread. */
    public void tick(double dt) {
        beginTick();
        rebuildIfDirty();
        for (Network n : networks) {
            if (n.isPaused()) {
                n.skip(dt);
            } else {
                n.step(dt, budgetNanos);
            }
        }
        time += dt;
    }

    /** Waits for solves started by {@link #endTick}. Safe to call when none are running. */
    public void beginTick() {
        CompletableFuture<Void> f = inFlight;
        if (f != null) {
            inFlight = null;
            f.join();
            for (Fault fault = faults.poll(); fault != null; fault = faults.poll()) {
                for (Device d : fault.network().devices()) {
                    touch(d.id()); // start it afresh from what its devices remember
                }
                onFault.accept(fault);
            }
        }
    }

    /** A network whose solve threw. It is built anew on the next tick; the others don't notice. */
    public record Fault(Network network, RuntimeException cause) {}

    private final Queue<Fault> faults = new ConcurrentLinkedQueue<>();
    private Consumer<Fault> onFault = f -> {};

    /** Called on the thread that waits for the solves, once per network that failed in a tick. */
    public void setFaultHandler(Consumer<Fault> handler) {
        this.onFault = handler;
    }

    /** A network that gets a thread just before the deadline still gets this part of the budget. */
    private static final int MIN_SLICE_PARTS = 10;

    private void stepGuarded(Network n, double dt, long deadline) {
        long left = deadline - System.nanoTime();
        if (left <= 0) {
            n.sitOut(dt); // the tick's time is spent: those that have had least of it go first in the next
            return;
        }
        try {
            n.step(dt, Math.max(left, budgetNanos / MIN_SLICE_PARTS));
        } catch (RuntimeException e) {
            faults.add(new Fault(n, e));
        }
    }

    /** {@link #endTick(double, Executor, long)} with nothing to spare beyond the budget. */
    public void endTick(double dt, Executor executor) {
        endTick(dt, executor, 0);
    }

    /**
     * Rebuilds changed networks, then starts this tick's solves on {@code executor}.
     * {@code spareNanos} is the wall time from now that nobody is waiting for them (the rest
     * of a game tick the server has finished early). All the networks together get that, or the
     * {@linkplain #setBudgetNanos budget} if it is more; those that find it spent sit the
     * tick out (see {@link Share}).
     */
    public void endTick(double dt, Executor executor, long spareNanos) {
        assertIdle();
        rebuildIfDirty();
        long nanos = Math.max(budgetNanos, spareNanos);
        long deadline = System.nanoTime() + nanos;
        List<Network> order = new ArrayList<>(networks.size());
        for (Network n : networks) {
            if (n.isPaused()) {
                n.skip(dt);
            } else {
                order.add(n);
            }
        }
        Share.inTurn(order, Network::share, nanos, executor);
        List<CompletableFuture<?>> futures = new ArrayList<>(order.size());
        for (Network n : order) {
            futures.add(CompletableFuture.runAsync(() -> stepGuarded(n, dt, deadline), executor));
        }
        inFlight = CompletableFuture.allOf(futures.toArray(new CompletableFuture<?>[0]));
        time += dt;
    }

    public boolean isSolving() {
        return inFlight != null && !inFlight.isDone();
    }

    /** Topology changes wait for the solves in flight, so they never race a solver thread. */
    private void assertIdle() {
        beginTick();
    }

    // ---- network splitting -------------------------------------------------------

    private void rebuildIfDirty() {
        if (!topologyDirty) {
            return;
        }
        if (forceRebind) {
            forceRebind = false;
            // only the taps changed: bind them to the networks as they are
            if (touched.isEmpty() && !networks.isEmpty()) {
                bindTaps();
                topologyDirty = false;
                return;
            }
        }
        // the networks that something was done to are taken apart, with those their devices are
        // now joined to; all the others stay as they are, and aren't even looked at: a base has
        // thousands of circuits, and a schematic going up strings a wire every tick
        Set<Network> apart = Collections.newSetFromMap(new IdentityHashMap<>());
        for (long id : touched) {
            Network n = networkByDevice.get(id);
            if (n != null) {
                apart.add(n);
            }
            if (!devices.containsKey(id)) {
                networkByDevice.remove(id);
            }
        }
        findLinked(apart);
        // union-find over the ids of their devices and of the new ones
        Map<Long, Long> parent = new HashMap<>();
        List<Device> loose = new ArrayList<>();
        for (Device d : devices.values()) {
            if (d.network == null || apart.contains(d.network)) {
                parent.put(d.id(), d.id());
                loose.add(d);
            }
        }
        List<Connection> looseWires = new ArrayList<>();
        for (Connection c : connections) {
            Device d = devices.get(c.a().device());
            if (d.network == null || apart.contains(d.network)) {
                union(parent, c.a().device(), c.b().device());
                looseWires.add(c);
            }
        }
        for (Device d : loose) {
            for (Device other : d.linkedDevices()) {
                if (devices.get(other.id()) == other) {
                    union(parent, d.id(), other.id());
                }
            }
        }
        Map<Long, List<Device>> groups = new LinkedHashMap<>();
        for (Device d : loose) {
            groups.computeIfAbsent(find(parent, d.id()), k -> new ArrayList<>()).add(d);
        }
        Map<Long, List<Connection>> groupConnections = new HashMap<>();
        for (Connection c : looseWires) {
            groupConnections.computeIfAbsent(find(parent, c.a().device()), k -> new ArrayList<>()).add(c);
        }
        networks.removeIf(apart::contains);
        for (Map.Entry<Long, List<Device>> e : groups.entrySet()) {
            Network n = new Network(e.getValue(), groupConnections.getOrDefault(e.getKey(), new ArrayList<>()), time);
            n.build();
            networks.add(n);
            for (Device d : e.getValue()) {
                networkByDevice.put(d.id(), n);
            }
        }
        touched.clear();
        topologyDirty = false;
        bindTaps();
    }

    /** Adds to the networks taken apart those that a device in them, or a new one, is linked to without a wire. */
    private void findLinked(Set<Network> apart) {
        for (boolean more = true; more; ) {
            more = false;
            for (Device d : devices.values()) {
                for (Device other : d.linkedDevices()) {
                    if (devices.get(other.id()) != other || d.network == other.network && d.network != null) {
                        continue;
                    }
                    more |= d.network != null && apart.add(d.network);
                    more |= other.network != null && apart.add(other.network);
                }
            }
        }
    }

    private void bindTaps() {
        for (Tap t : taps) {
            Network n = networkByDevice.get(t.a().device());
            if (t.network != null && t.network != n) {
                t.network.detach(t);
            }
            t.network = null;
            t.setLive(false);
            if (n != null && (t.kind() == Tap.Kind.CURRENT || networkByDevice.get(t.b().device()) == n)) {
                n.detach(t);
                n.attach(t);
            }
        }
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
