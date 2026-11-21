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

import io.github.bernasdzn.voltaic.solver.AdvanceResult;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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
        simulator.beginTick();
        List<BoardDevice> present = new ArrayList<>();
        for (Device d : grid.devices()) {
            if (d instanceof BoardDevice b) {
                present.add(b);
                if (b.running() && !running.containsKey(b)) {
                    running.put(b, simulator.add(b.board().circuit(), !b.board().streamsPerTick()));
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
            if (!b.running() || grid.device(b.id()) != b) {
                simulator.remove(e.getValue());
                it.remove();
            }
        }
        for (BoardDevice b : present) {
            // what it swaps covers the board time it ran: a tick, or less on a slowed clock
            LockstepSimulator.Board e = running.get(b);
            b.setExchangeSeconds(e == null || e.lastAdvance() == null ? Double.NaN : e.lastAdvance().covered());
        }
        for (BoardDevice b : present) {
            b.readGrid();
        }
        for (BoardDevice b : present) {
            b.exchange();
        }
        syncStations(present);
        radio.exchange(time, lastDt);
        clock(present, lastDt);
    }

    // ---- the shared clock --------------------------------------------------------

    /** How far each board and network on a shared clock is behind its group's leaders, s. */
    private final Map<Object, Double> owed = new IdentityHashMap<>();
    /** Networks given an ask last tick, to be let go when no board is on them any more. */
    private final java.util.Set<io.github.bernasdzn.voltaic.solver.grid.Network> clocked =
        java.util.Collections.newSetFromMap(new IdentityHashMap<>());
    private static final Object RADIO = new Object();

    /**
     * The shared clock. Boards wired to the same network, the network itself, and every board
     * with an aerial (the field links them all) keep one time: each tick the group's slowest
     * member sets how far all of them go. A member that fell behind is asked for a whole tick
     * (and what it can make up, if nothing in the group streams sound or a carrier); the
     * others only as far as that takes the laggard, so they wait for it. A board that fell
     * behind alone read real-time bits from a sender still at full speed and took them
     * wrong (a data receiver at 30 % speed read every word wrong); waiting for each other,
     * sender, transmitter, receiver and the wires between them stay within a tick of each
     * other however slow the machine, and the whole group runs in slow motion together.
     */
    private void clock(List<BoardDevice> present, double tick) {
        Map<Object, Object> parent = new IdentityHashMap<>();
        for (BoardDevice b : present) {
            LockstepSimulator.Board e = running.get(b);
            if (e == null) {
                continue;
            }
            parent.putIfAbsent(e, e);
            if (b.network() != null) {
                parent.putIfAbsent(b.network(), b.network());
                union(parent, e, b.network());
            }
            if (b.stations != null) {
                parent.putIfAbsent(RADIO, RADIO);
                union(parent, e, RADIO);
            }
        }
        Map<Object, List<Object>> groups = new IdentityHashMap<>();
        for (Object k : parent.keySet()) {
            if (k != RADIO) {
                groups.computeIfAbsent(find(parent, k), x -> new ArrayList<>()).add(k);
            }
        }
        java.util.Set<io.github.bernasdzn.voltaic.solver.grid.Network> nowClocked =
            java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (List<Object> members : groups.values()) {
            int boards = 0;
            for (Object m : members) {
                boards += m instanceof LockstepSimulator.Board ? 1 : 0;
            }
            if (boards < 2) {
                // a board on its own keeps its own time, making up what a clock edge cost it
                // on the cheap ticks after, and its network a tick a tick as ever
                for (Object m : members) {
                    owed.remove(m);
                    if (m instanceof LockstepSimulator.Board e) {
                        e.setAsk(Double.NaN);
                    }
                }
                continue;
            }
            // what each fell behind the others by over the last tick; one new to the group
            // starts level with its leaders
            double lead = Double.POSITIVE_INFINITY;
            for (Object m : members) {
                Double o = owed.get(m);
                if (o != null) {
                    AdvanceResult r = advanceOf(m);
                    double next = o + tick - (r == null ? 0 : r.covered());
                    owed.put(m, next);
                    lead = Math.min(lead, next);
                }
            }
            if (lead == Double.POSITIVE_INFINITY) {
                lead = 0;
            }
            // none is waited for past MAX_BEHIND: a member that hardly moves at all (every
            // step failing) runs on in slow motion by itself rather than stop the rest
            double behind = 0;
            for (Object m : members) {
                double o = owed.containsKey(m) ? Math.min(LockstepSimulator.MAX_BEHIND, owed.get(m) - lead) : 0;
                owed.put(m, o);
                behind = Math.max(behind, o);
            }
            // each goes as far as the laggard's place plus a tick: none gets more than a tick
            // ahead of it, and the laggard is asked for a whole tick. Time the group lost is
            // not made up (a member that failed to make it up would leave the rest further
            // ahead); the group just runs that much slower than the game
            for (Object m : members) {
                double ask = Math.max(0, tick + owed.get(m) - behind);
                if (Math.abs(ask - tick) < 1e-9 * tick) {
                    ask = tick; // in step: rounding in what they covered is no lag
                }
                if (m instanceof LockstepSimulator.Board e) {
                    e.setAsk(ask);
                } else if (m instanceof io.github.bernasdzn.voltaic.solver.grid.Network n) {
                    n.setAsk(ask);
                    nowClocked.add(n);
                }
            }
        }
        for (var n : clocked) {
            if (!nowClocked.contains(n)) {
                n.setAsk(Double.NaN);
            }
        }
        clocked.clear();
        clocked.addAll(nowClocked);
        owed.keySet().retainAll(parent.keySet());
    }

    private static AdvanceResult advanceOf(Object member) {
        if (member instanceof LockstepSimulator.Board e) {
            return e.lastAdvance();
        }
        return ((io.github.bernasdzn.voltaic.solver.grid.Network) member).lastAdvance();
    }

    private static Object find(Map<Object, Object> parent, Object x) {
        Object p = parent.get(x);
        while (p != x) {
            Object g = parent.get(p);
            parent.put(x, g);
            x = p;
            p = g;
        }
        return x;
    }

    private static void union(Map<Object, Object> parent, Object a, Object b) {
        Object ra = find(parent, a), rb = find(parent, b);
        if (ra != rb) {
            parent.put(ra, rb);
        }
    }

    /** How far the board is behind the leaders of its linked group, s (0 when all keep up). */
    public double behind(BoardDevice device) {
        LockstepSimulator.Board e = running.get(device);
        Double o = e == null ? null : owed.get(e);
        return o == null ? 0 : o;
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
            if (!wanted && b.stations != null) {
                for (var s : b.stations) {
                    if (s != null) {
                        radio.remove(s);
                    }
                }
                b.stations = null;
                b.stationsVersion = -1;
            }
            if (!wanted) {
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

    /** Starts every board on its next {@code dt} seconds. */
    public void endTick(double dt, Executor executor) {
        simulator.endTick(dt, executor);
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
