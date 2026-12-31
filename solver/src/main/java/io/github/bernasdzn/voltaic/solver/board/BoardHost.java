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

import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.TakesTurns;
import io.github.bernasdzn.voltaic.solver.grid.device.NetworkLineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * Runs the boards of every {@link BoardDevice} in a grid, alongside the grid:
 *
 * <pre>
 *   grid.beginTick(); host.beginTick();   // both finished the last tick; values swapped
 *   ...game code...
 *   grid.endTick(dt, ex); host.endTick(dt, ex);
 * </pre>
 *
 * Boards join and leave as their devices do.
 */
public final class BoardHost {
    private final ElectricalGrid grid;
    private final LockstepSimulator simulator = new LockstepSimulator();
    private final Map<BoardDevice, LockstepSimulator.Board> running = new IdentityHashMap<>();
    private final io.github.bernasdzn.voltaic.solver.rf.RadioField radio =
        new io.github.bernasdzn.voltaic.solver.rf.RadioField();
    /** Game time at the end of the last tick the boards ran, s. */
    private double time;
    private double lastDt = BoardDevice.EXCHANGE_SECONDS;

    public BoardHost(ElectricalGrid grid) {
        this.grid = grid;
    }

    public LockstepSimulator simulator() {
        return simulator;
    }

    /** The lockstep entry of a device's board, or null if it isn't running. */
    public LockstepSimulator.Board entry(BoardDevice device) {
        return running.get(device);
    }

    /**
     * Waits for the boards, picks up added and removed cards, then swaps values with
     * the grid. Call after {@link ElectricalGrid#beginTick()}.
     */
    public void beginTick() {
        long t0 = System.nanoTime();
        simulator.beginTick();
        long t1 = System.nanoTime();
        swap();
        waitNanos = t1 - t0;
        swapNanos = System.nanoTime() - t1;
    }

    private long waitNanos, swapNanos;

    /** Wall time the last {@link #beginTick} waited for boards that were still at work, in nanoseconds. */
    public long waitNanos() {
        return waitNanos;
    }

    /** Wall time the last {@link #beginTick} took to swap values between the boards and the grid, in nanoseconds. */
    public long swapNanos() {
        return swapNanos;
    }

    private void swap() {
        List<BoardDevice> present = new ArrayList<>();
        Map<BoardBus, Boolean> waiting = new IdentityHashMap<>();
        for (Device d : grid.devices()) {
            if (d instanceof BoardDevice b && !paused(b)) {
                present.add(b);
                if (b.running() && !running.containsKey(b)
                    && !(b.bus() != null && waiting.computeIfAbsent(b.bus(), BoardBus::waits))) {
                    running.put(b, start(b));
                }
            }
        }
        for (Iterator<Map.Entry<BoardDevice, LockstepSimulator.Board>> it = running.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            BoardDevice b = e.getKey();
            RuntimeException fault = e.getValue().fault();
            if (fault != null && b.running()) {
                // its circuit failed outright: it burns, as a board driven past all reason would
                System.err.println("[voltaic] board " + b.id() + " (" + b.design().name() + ") failed and burnt out: " + fault);
                b.burn();
            }
            if (!b.running() || grid.device(b.id()) != b || paused(b)) {
                LockstepSimulator.Board entry = e.getValue();
                it.remove();
                if (!running.containsValue(entry)) { // (none is left of the boards on its bus)
                    simulator.remove(entry);
                }
                dropStations(b);
            }
        }
        keepStep(present);
        // (in this order a network is looked at once for each time scale that any of them goes by, mostly one)
        List<BoardDevice> looking = new ArrayList<>(present);
        looking.sort(java.util.Comparator.comparingDouble(b -> b.running() && b.network() != null ? b.scale() : 0));
        looking.forEach(BoardDevice::readGrid);
        Map<TakesTurns, Set<LockstepSimulator.Board>> tapes = takingTurns();
        Set<LockstepSimulator.Board> held = takeTurns(tapes);
        Map<BoardBus, List<BoardDevice>> buses = new IdentityHashMap<>();
        for (BoardDevice b : present) {
            LockstepSimulator.Board e = running.get(b);
            if (b.bus() != null && e != null) {
                buses.computeIfAbsent(b.bus(), k -> new ArrayList<>()).add(b);
                continue;
            }
            if (e != null && e.inRound()) {
                continue;
            }
            if (e != null && (held.contains(e) || b.waitsForGrid(e.keepsStep()))) {
                e.setMains(0, 0);
                continue;
            }
            b.exchange();
            if (e != null) {
                e.setMains(b.mains(), b.network() == null ? 0 : b.network().frequency());
            }
        }
        buses.forEach((bus, boards) -> {
            LockstepSimulator.Board e = running.get(boards.get(0));
            if (e.inRound()) {
                return;
            }
            if (held.contains(e) || boards.stream().anyMatch(b -> b.waitsForGrid(e.keepsStep()))) {
                e.setMains(0, 0);
                return;
            }
            bus.exchange(boards);
            BoardDevice b = boards.stream().min(java.util.Comparator.comparingDouble(BoardDevice::mains)).get();
            e.setMains(b.mains(), b.network() == null ? 0 : b.network().frequency());
        });
        tapes.forEach((head, boards) -> {
            if (Collections.disjoint(boards, held)) {
                boards.forEach(e -> e.setMains(BoardDevice.EXCHANGE_SECONDS, 0));
            }
        });
        syncStations(present);
        radio.exchange(time, lastDt);
    }

    /**
     * The tapes that run past a head on a running board's pins, and the cables between computers, each with all the boards that are to
     * keep step with it.
     */
    private Map<TakesTurns, Set<LockstepSimulator.Board>> takingTurns() {
        Map<TakesTurns, Set<LockstepSimulator.Board>> turns = new IdentityHashMap<>();
        Set<Network> on = Collections.newSetFromMap(new IdentityHashMap<>());
        List<TakesTurns> all = new ArrayList<>();
        for (Device d : grid.devices()) {
            if (d instanceof TakesTurns t && d.network() != null) {
                all.add(t);
                if (d instanceof TapeHeadDevice && t.isRunning()) {
                    on.add(d.network());
                }
            }
        }
        if (all.isEmpty()) {
            return turns;
        }
        running.forEach((b, e) -> {
            if (on.contains(b.network())) {
                b.runningTapes().forEach(head -> turns.computeIfAbsent(head, k -> new java.util.HashSet<>()).addAll(e.inStep()));
            }
        });
        cables().forEach((n, computers) -> computers.forEach((line, e) -> {
            line.share(computers.size() > 1);
            if (line.isRunning()) {
                Set<LockstepSimulator.Board> boards = new java.util.HashSet<>();
                computers.values().forEach(c -> boards.addAll(c.inStep()));
                turns.put(line, boards);
            }
        }));
        for (TakesTurns t : all) {
            if (!turns.containsKey(t)) {
                t.letRun(Double.POSITIVE_INFINITY);
            }
        }
        return turns;
    }

    /** The computers that run and have a cable to others, by the cable. */
    private Map<Network, Map<NetworkLineDevice, LockstepSimulator.Board>> cables() {
        Map<Network, Map<NetworkLineDevice, LockstepSimulator.Board>> cables = new IdentityHashMap<>();
        running.forEach((b, e) -> {
            if (b.bus() != null) {
                for (NetworkLineDevice line : b.bus().lines()) {
                    if (line.network() != null && grid.device(line.id()) == line) {
                        cables.computeIfAbsent(line.network(), n -> new IdentityHashMap<>()).put(line, e);
                    }
                }
            }
        });
        return cables;
    }

    /**
     * Has each of those tapes (or cables) run just as long as its boards do. On a busy server a board covers a part of a tick, and
     * another time it makes up for that; the tape, which runs by the network's time, went on without it, and what the board
     * said meanwhile was never written, or what the tape said never heard: a computer saved its programs full of holes,
     * and when it was to load one it waited for ever for a start that it couldn't make out. So they take turns: all have a tick, and
     * the next only when all are through with it. Behind the game they fall together.
     *
     * @return the boards that are to wait
     */
    private Set<LockstepSimulator.Board> takeTurns(Map<TakesTurns, Set<LockstepSimulator.Board>> tapes) {
        Set<LockstepSimulator.Board> held = new java.util.HashSet<>();
        if (tapes.isEmpty()) {
            return held;
        }
        running.forEach((b, e) -> {
            if (e.inRound() || b.waitsForGrid(e.keepsStep())) {
                held.add(e);
            }
        });
        for (boolean more = true; more; ) {
            more = false;
            for (var t : tapes.entrySet()) {
                double left = t.getKey().toRun();
                if (left > 0 && left < Double.POSITIVE_INFINITY || !Collections.disjoint(t.getValue(), held)) {
                    more |= held.addAll(t.getValue());
                }
            }
        }
        tapes.forEach((head, boards) -> {
            if (Collections.disjoint(boards, held)) {
                head.letRun(BoardDevice.EXCHANGE_SECONDS);
            } else if (head.toRun() == Double.POSITIVE_INFINITY) {
                head.letRun(0);
            }
        });
        return held;
    }

    /** Has the simulator run a board's circuit, which for one on a bus is that of all boards there. */
    private LockstepSimulator.Board start(BoardDevice b) {
        BoardBus bus = b.bus();
        if (bus == null) {
            return simulator.add(b.board().circuit(), !b.board().streamsPerTick(), b::settle);
        }
        for (BoardDevice other : bus.devices()) {
            if (running.containsKey(other)) {
                return running.get(other);
            }
        }
        return simulator.add(bus.circuit(), !b.board().streamsPerTick(), bus::settle);
    }

    /** The boards that ran when the teams were last made up, each with the network it was on. */
    private final Map<BoardDevice, Network> teamed = new IdentityHashMap<>();
    /**
     * How much longer than a tick a round may be for a machine that has time to make up: a
     * machine that takes in what a radio or a sound board sends must keep up with that. Any
     * other just runs late, and right: rounds only a fifth longer had a calculator read its
     * carries before they had come round.
     */
    private static final double LIVE_STRETCH = 1;

    /**
     * Makes teams of the boards that work each other: those a wire joins from an output of one
     * to a pin of the other. A supply they share makes no team of them.
     */
    private void keepStep(List<BoardDevice> present) {
        boolean same = teamed.size() == running.size();
        for (BoardDevice b : running.keySet()) {
            same &= teamed.containsKey(b) && teamed.get(b) == b.network();
        }
        Map<Network, Map<NetworkLineDevice, LockstepSimulator.Board>> cables = cables();
        if (same && cables.equals(cabled)) {
            return;
        }
        teamed.clear();
        cabled = cables;
        Map<Network, List<BoardDevice>> onNetwork = new IdentityHashMap<>();
        for (BoardDevice b : present) {
            if (running.containsKey(b)) {
                teamed.put(b, b.network());
                if (b.network() != null) {
                    onNetwork.computeIfAbsent(b.network(), n -> new ArrayList<>()).add(b);
                }
            }
        }
        List<LockstepSimulator.Team> teams = new ArrayList<>();
        // the computers with a radio, wherever they are: the air joins them as a wire would
        Set<LockstepSimulator.Board> byAir = new java.util.HashSet<>();
        onNetwork.forEach((n, boards) -> {
            // (two machines that both have a board on one bus are one)
            Map<Set<LockstepSimulator.Board>, Boolean> found = new java.util.HashMap<>();
            for (Wired w : Wired.in(n, boards)) {
                Set<LockstepSimulator.Board> members = new java.util.HashSet<>();
                w.boards().forEach(b -> members.add(running.get(b)));
                boolean live = w.live();
                for (var it = found.entrySet().iterator(); it.hasNext(); ) {
                    var f = it.next();
                    if (!Collections.disjoint(f.getKey(), members)) {
                        members.addAll(f.getKey());
                        live |= f.getValue();
                        it.remove();
                    }
                }
                found.put(members, live);
            }
            found.forEach((members, live) -> {
                if (boards.stream().anyMatch(b -> b.worksForComputer() && members.contains(running.get(b)))) {
                    byAir.addAll(members);
                } else if (members.size() > 1) {
                    teams.add(new LockstepSimulator.Team(members, live ? LIVE_STRETCH : 0));
                }
            });
        });
        if (!byAir.isEmpty()) {
            teams.add(new LockstepSimulator.Team(byAir, 0));
        }
        // and those that a cable joins, with whatever each of them keeps step with already
        for (var computers : cables.values()) {
            Set<LockstepSimulator.Board> members = new java.util.HashSet<>(computers.values());
            if (members.size() > 1) {
                for (Iterator<LockstepSimulator.Team> it = teams.iterator(); it.hasNext(); ) {
                    LockstepSimulator.Team t = it.next();
                    if (!Collections.disjoint(t.members(), members)) {
                        members.addAll(t.members());
                        it.remove();
                    }
                }
                teams.add(new LockstepSimulator.Team(members, 0));
            }
        }
        simulator.setTeams(teams);
    }

    /** The cables there were then. */
    private Map<Network, Map<NetworkLineDevice, LockstepSimulator.Board>> cabled = Map.of();

    /** A board on a network that stands still stands still with it, and is off the air. */
    private static boolean paused(BoardDevice b) {
        return b.network() != null && b.network().isPaused();
    }

    private void dropStations(BoardDevice b) {
        if (b.stations == null) {
            return;
        }
        for (var s : b.stations) {
            if (s != null) {
                radio.remove(s);
            }
        }
        b.stations = null;
        b.stationsVersion = -1;
    }

    /** The radio field the boards' aerials share. */
    public io.github.bernasdzn.voltaic.solver.rf.RadioField radio() {
        return radio;
    }

    /** Gives each running board with aerial posts its stations in the field, and drops the rest. */
    private void syncStations(List<BoardDevice> present) {
        java.util.Set<BoardDevice> live = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (BoardDevice b : present) {
            if (running.containsKey(b) && b.board().hasCarrierBand()) {
                live.add(b);
            }
        }
        for (BoardDevice b : present) {
            boolean wanted = live.contains(b);
            if (!wanted) {
                dropStations(b);
                continue;
            }
            Board board = b.board();
            if (b.stations == null) {
                var st = new io.github.bernasdzn.voltaic.solver.rf.RadioField.Station[board.pinCount()];
                for (int p = 0; p < st.length; p++) {
                    if (board.aerial(p) != null) {
                        st[p] = radio.add(board.circuit(), board.carrierBand(), board.aerial(p),
                            b.id() * 31 + p, board::naturalFrequency, board::largestCarrier).at(p);
                    }
                }
                b.stations = st;
            }
            LockstepSimulator.Board entry = running.get(b);
            for (var s : b.stations) {
                if (s != null) {
                    s.keepStep(entry.keepsStep() && b.worksForComputer(), entry.inRound());
                }
            }
            if (b.stationsVersion != b.aerialVersion()) {
                b.stationsVersion = b.aerialVersion();
                for (int p = 0; p < b.stations.length; p++) {
                    var s = b.stations[p];
                    if (s == null) {
                        continue;
                    }
                    Object[] set = b.aerialSetting(p);
                    if (set == null) {
                        s.setGeometry(null, 100, 30e-12);
                    } else {
                        s.setGeometry((io.github.bernasdzn.voltaic.solver.rf.AerialGeometry) set[0], (double) set[1],
                            (double) set[2]);
                    }
                }
            }
        }
        // stations of devices no longer in the grid
        for (var s : new ArrayList<>(radio.stations())) {
            boolean kept = false;
            for (BoardDevice b : live) {
                if (b.stations != null) {
                    for (var x : b.stations) {
                        kept |= x == s;
                    }
                }
            }
            if (!kept) {
                radio.remove(s);
            }
        }
    }

    /** {@link #endTick(double, Executor, long)} with nothing to spare beyond the budget. */
    public void endTick(double dt, Executor executor) {
        endTick(dt, executor, 0);
    }

    /**
     * Starts every board on its next {@code dt} seconds; they may use {@code spareNanos} of
     * wall time when that is more than their budget
     * (see {@link LockstepSimulator#endTick(double, Executor, long)}).
     */
    public void endTick(double dt, Executor executor, long spareNanos) {
        simulator.endTick(dt, executor, spareNanos);
        time += dt;
        lastDt = dt;
    }

    /** One whole tick of grid and boards on the calling thread, for tests. */
    public void tick(double dt) {
        grid.tick(dt);
        beginTick();
        simulator.tick(dt);
        time += dt;
        lastDt = dt;
    }
}
