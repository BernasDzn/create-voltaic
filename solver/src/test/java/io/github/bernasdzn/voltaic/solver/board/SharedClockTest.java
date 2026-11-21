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

import static io.github.bernasdzn.voltaic.solver.board.AmplifierLayoutTest.pin;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Boards wired together keep one clock: when they can't keep up they slow down together,
 * the network between them too, and come back to full speed once they can.
 */
class SharedClockTest {
    private static final double DT = 0.05;

    private static BoardDesign not() throws IOException {
        return BoardDesign.decode(Files.readString(Path.of("..", "docs", "layouts", "logic", "not_gate.pcb")).trim());
    }

    /** A tick as the game runs one: swap values (and set the clock), then grid and boards step. */
    private static void gameTick(BoardHost host, ElectricalGrid g) {
        host.beginTick();
        g.tick(DT);
        host.simulator().tick(DT);
    }

    @Test
    void linkedBoardsSlowDownTogetherAndRecover() throws IOException {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign d = not();
        BoardDevice a = new BoardDevice(1, d, false), b = new BoardDevice(2, d, false);
        g.addDevice(a);
        g.addDevice(b);
        MorseLayoutsTest.supply(g, a, d, 1, 5);
        MorseLayoutsTest.supply(g, b, d, 1, 5);
        g.connect(a.terminal(pin(d, PinKind.OUT)), b.terminal(pin(d, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(a.terminal(pin(d, PinKind.GND)), b.terminal(pin(d, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        // a's input flips every tick: edges to work through, which one sub-step can't
        SignalSourceDevice key = new SignalSourceDevice(20, Waveform.dc(0), 100, Device.Domain.ANY);
        key.setKeyed(true);
        g.addDevice(key);
        g.connect(key.terminal(0), a.terminal(pin(d, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(key.terminal(1), a.terminal(pin(d, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        assertEquals(0, host.behind(a), 1e-12, "keeping up");
        // no budget at all: each board gets one sub-step a tick (a deterministic stand-in
        // for a machine far too slow for them, with no wall-clock timing in the test)
        long budget = host.simulator().budgetNanos();
        host.simulator().setBudgetNanos(0);
        double ta = 0, tb = 0, tn = 0;
        for (int k = 0; k < 60; k++) {
            key.setWaveform(Waveform.dc(k % 2 * 5));
            gameTick(host, g);
            ta += host.entry(a).lastAdvance().covered();
            tb += host.entry(b).lastAdvance().covered();
            tn += a.network().lastAdvance().covered();
            assertEquals(ta, tb, DT * 1.001, "the two boards stay within a tick of each other");
            assertEquals(ta, tn, DT * 1.001, "and of the wires between them");
        }
        assertTrue(ta < 0.95 * 60 * DT, "lagging: all in slow motion, " + ta + " s in " + 60 * DT);
        host.simulator().setBudgetNanos(budget);
        for (int k = 0; k < 40; k++) {
            key.setWaveform(Waveform.dc(k % 2 * 5));
            host.tick(DT);
        }
        assertEquals(0, host.behind(a), 1e-12, "keeping up again");
        assertEquals(0, host.behind(b), 1e-12, "keeping up again");
    }
}
