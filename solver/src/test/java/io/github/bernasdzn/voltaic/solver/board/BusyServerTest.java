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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Boards on one supply on a server too busy to finish them: each covers a part of its tick, a
 * different part each time. Switched on like that, a lamp board and a display wired together
 * once told each other of ever higher voltages, 30 V on their 5 V supply, and burnt. Nothing
 * on them can hold a pin past the supply, however little of a tick they get.
 */
class BusyServerTest {
    private static final double DT = 0.05;
    private static final Path DIR = Path.of("..", "docs", "layouts", "machines");

    private final ElectricalGrid g = new ElectricalGrid();
    private final List<BoardDevice> boards = new ArrayList<>();
    private long ids = 1;

    private BoardDevice board(String file) throws IOException {
        BoardDevice b = new BoardDevice(ids++, BoardDesign.decode(Files.readString(DIR.resolve(file)).trim()), false);
        g.addDevice(b);
        boards.add(b);
        return b;
    }

    private static Terminal pin(BoardDevice b, String name) {
        List<BoardDesign.Pin> pins = b.design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).name().equals(name)) {
                return b.terminal(i);
            }
        }
        throw new AssertionError("no pin " + name);
    }

    @Test
    void boardsThatFallBehindNeverTalkEachOtherUp() throws IOException {
        BoardDevice status = board("voltaic16_status.pcb"), sign = board("voltaic16_sign.pcb"), digits = board("voltaic16_digit_in.pcb");
        for (int i = 0; i < 6; i++) {
            BoardDevice display = board("voltaic16_display.pcb");
            g.connect(pin(status, "NEG"), pin(display, "NEG"), Wire.Gauge.LIGHT, 2);
        }
        g.connect(pin(sign, "S"), pin(status, "S"), Wire.Gauge.LIGHT, 2);
        g.connect(pin(digits, "ANY"), pin(status, "ANY"), Wire.Gauge.LIGHT, 2);
        SignalSourceDevice supply = new SignalSourceDevice(ids++, Waveform.dc(5), 0.01, Device.Domain.DC);
        g.addDevice(supply);
        for (BoardDevice b : boards) {
            g.connect(supply.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
            g.connect(supply.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        }
        BoardHost host = new BoardHost(g);
        Random part = new Random(16);
        double highest = 0;
        for (int t = 0; t < 600; t++) {
            supply.setConnected(t % 60 >= 30);
            host.simulator().setBudgetNanos((long) (part.nextDouble() * part.nextDouble() * 4_000_000));
            host.tick(DT);
            for (BoardDevice b : boards) {
                assertFalse(b.burnt(), b.design().name() + " burnt at tick " + t + ": " + b.burnCause());
                for (int i = 0; i < b.design().pins().size(); i++) {
                    highest = Math.max(highest, Math.abs(b.pinVoltage(i)));
                }
            }
        }
        assertTrue(highest < 6, "a pin stood at " + highest + " V on a 5 V supply");
    }
}
