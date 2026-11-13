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
                    running.put(b, simulator.add(b.board().circuit()));
                }
            }
        }
        for (Iterator<Map.Entry<BoardDevice, LockstepSimulator.Board>> it = running.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            BoardDevice b = e.getKey();
            if (!b.running() || grid.device(b.id()) != b) {
                simulator.remove(e.getValue());
                it.remove();
            }
        }
        for (BoardDevice b : present) {
            b.exchange();
        }
    }

    /** Starts every board on its next {@code dt} seconds. */
    public void endTick(double dt, Executor executor) {
        simulator.endTick(dt, executor);
    }

    /** One whole tick of grid and boards on the calling thread, for tests. */
    public void tick(double dt) {
        grid.tick(dt);
        beginTick();
        simulator.tick(dt);
    }
}
