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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Voltaic-4 computer hosted on the grid as the world hosts it: four board devices, a
 * 5 V supply, a bench function generator's 2 Hz square wave for the clock and a DC source
 * for CLR, all joined by light wires pin to pin. No board may burn (a clock edge inside a
 * tick once read as 9 V on a meter and burnt the inputs), and it must count in threes
 * (boards wired in a loop once took values they were never given).
 */
class ComputerGridTest {
    private static final double DT = 0.05;
    private static final Path DIR = Path.of("..", "docs", "layouts", "computer");

    private final ElectricalGrid g = new ElectricalGrid();
    private long ids = 1;

    private BoardDevice board(String file) throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(DIR.resolve(file)).trim());
        BoardDevice b = new BoardDevice(ids++, d, false);
        g.addDevice(b);
        return b;
    }

    private static int pin(BoardDevice b, BoardDesign.PinKind kind, int index) {
        List<BoardDesign.Pin> pins = b.board().design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).kind() == kind && pins.get(i).index() == index) {
                return i;
            }
        }
        throw new AssertionError("no " + kind + index);
    }

    private void wire(Device a, int ta, BoardDevice b, BoardDesign.PinKind kind, int index) {
        g.connect(a.terminal(ta), b.terminal(pin(b, kind, index)), Wire.Gauge.LIGHT, 3);
    }

    private void pins(BoardDevice a, int out, BoardDevice b, int in) {
        g.connect(a.terminal(pin(a, BoardDesign.PinKind.OUT, out)), b.terminal(pin(b, BoardDesign.PinKind.IN, in)),
            Wire.Gauge.LIGHT, 3);
    }

    private static int word(BoardDevice b, int bits) {
        int w = 0;
        for (int i = 0; i < bits; i++) {
            double v = b.pinVoltage(pin(b, BoardDesign.PinKind.OUT, 1 + i));
            if (v > 0.5 && v < 4.5) {
                return -1;
            }
            w |= (v > 2.5 ? 1 : 0) << i;
        }
        return w;
    }

    @Test
    void theComputerRunsOnTheGrid() throws IOException {
        BoardDevice pc = board("program_counter.pcb"), rom = board("program_memory.pcb"),
            acc = board("accumulator.pcb"), out = board("output.pcb");
        SignalSourceDevice supply = new SignalSourceDevice(ids++, Waveform.dc(5), 0.01, Device.Domain.DC);
        g.addDevice(supply);
        Waveform square = new Waveform();
        square.shape = Waveform.Shape.SQUARE;
        square.frequency = 2;
        square.amplitude = 2.5;
        square.offset = 2.5;
        SignalSourceDevice clock = new SignalSourceDevice(ids++, square, 50, Device.Domain.DC);
        g.addDevice(clock);
        SignalSourceDevice clear = new SignalSourceDevice(ids++, Waveform.dc(5), 0.01, Device.Domain.DC);
        g.addDevice(clear);
        for (BoardDevice b : List.of(pc, rom, acc, out)) {
            wire(supply, 0, b, BoardDesign.PinKind.VCC, 1);
            wire(supply, 1, b, BoardDesign.PinKind.GND, 1);
        }
        g.connect(clock.terminal(1), supply.terminal(1), Wire.Gauge.LIGHT, 3);
        g.connect(clear.terminal(1), supply.terminal(1), Wire.Gauge.LIGHT, 3);
        for (BoardDevice b : List.of(pc, acc, out)) {
            wire(clock, 0, b, BoardDesign.PinKind.IN, 1);
            wire(clear, 0, b, BoardDesign.PinKind.IN, 2);
        }
        for (int i = 0; i < 4; i++) {
            pins(rom, 1 + i, pc, 4 + i);   // D0-3 (IMM) to the jump address
            pins(rom, 1 + i, acc, 5 + i);  // and to the adder
            pins(pc, 1 + i, rom, 1 + i);   // PC0-3 address the memory
            pins(acc, 1 + i, out, 4 + i);  // A0-3 to the output register
        }
        pins(rom, 8, pc, 3);   // D7 JMP
        pins(rom, 7, acc, 3);  // D6 LDA
        pins(rom, 6, acc, 4);  // D5 ZERO
        pins(rom, 5, out, 3);  // D4 OUT
        BoardHost host = new BoardHost(g);
        List<Integer> shown = new ArrayList<>();
        for (int t = 0; t < 400 && shown.size() < 5; t++) {
            if (t == 17) {
                // CLR lets go in the middle of a low clock, well before the next rising edge
                clear.setWaveform(Waveform.dc(0));
            }
            host.tick(DT);
            for (BoardDevice b : List.of(pc, rom, acc, out)) {
                assertFalse(b.burnt(), b.board().design().name() + " burnt at tick " + t + ": " + b.burnCause());
            }
            int o = word(out, 4);
            if (t > 22 && o >= 0 && (shown.isEmpty() || shown.get(shown.size() - 1) != o)) {
                shown.add(o);
            }
        }
        assertEquals(List.of(0, 3, 6, 9, 12), shown, "output");
    }
}
