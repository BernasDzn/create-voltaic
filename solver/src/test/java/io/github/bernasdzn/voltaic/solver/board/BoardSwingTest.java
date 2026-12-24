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

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Tap;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Audio through a board's signal posts: the grid plays what the board did a tick ago, and the other way. */
class BoardSwingTest {
    private static final double DT = 0.05;

    /** IN through a 1k/1k divider to OUT: OUT holds half of IN. */
    static BoardDesign divider() {
        BoardDesign d = new BoardDesign();
        d.addPin(new Pin(PinKind.IN, 0, 0, 0));
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 1000));   // (0,0)-(1,0)
        d.addPart(new Part(Kind.RESISTOR, 1, 0, 1, 1000));   // (1,0)-(1,1)
        d.addPart(new Part(Kind.WIRE, 1, 1, 1, 0));          // (1,1)-(1,2)
        d.addPin(new Pin(PinKind.OUT, 0, 1, 0));
        d.addPin(new Pin(PinKind.GND, 0, 1, 2));
        d.setSupplyVoltage(5);
        return d;
    }

    private static int pin(BoardDesign d, PinKind kind) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    /** Amplitude of the {@code f} Hz component of samples (t, v). */
    private static double amplitude(List<double[]> s, double f) {
        double re = 0, im = 0, t0 = s.get(0)[0], t1 = s.get(s.size() - 1)[0];
        for (int k = 1; k < s.size(); k++) {
            double ta = s.get(k - 1)[0], tb = s.get(k)[0], v = 0.5 * (s.get(k - 1)[1] + s.get(k)[1]);
            double w = 2 * Math.PI * f * 0.5 * (ta + tb);
            re += v * Math.cos(w) * (tb - ta);
            im += v * Math.sin(w) * (tb - ta);
        }
        return 2 * Math.hypot(re, im) / (t1 - t0);
    }

    @Test
    void aToneCrossesTheBoardBothWays() {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign d = divider();
        BoardDevice board = new BoardDevice(1, d, false);
        SignalSourceDevice gen = new SignalSourceDevice(2, Waveform.sineRms(1 / Math.sqrt(2), 440, 0), 1, Device.Domain.ANY);
        ResistorDevice load = new ResistorDevice(3, 10_000);
        g.addDevice(board);
        g.addDevice(gen);
        g.addDevice(load);
        int in = pin(d, PinKind.IN), out = pin(d, PinKind.OUT), gnd = pin(d, PinKind.GND);
        g.connect(gen.terminal(0), board.terminal(in), Wire.Gauge.LIGHT, 2);
        g.connect(gen.terminal(1), board.terminal(gnd), Wire.Gauge.LIGHT, 2);
        g.connect(board.terminal(out), load.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(load.terminal(1), board.terminal(gnd), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        Tap tap = g.tapVoltage(load.terminal(0), load.terminal(1));
        for (int k = 0; k < 10; k++) {
            host.tick(DT);
        }
        List<double[]> s = new ArrayList<>();
        tap.drain((t, v) -> {});
        for (int k = 0; k < 4; k++) {
            host.tick(DT);
        }
        tap.drain((t, v) -> s.add(new double[] {t, v}));
        double a = amplitude(s, 440);
        // half the generator's 1 V peak, behind the divider's 500 ohms and the output's own
        // resistance, into 10k
        double expect = 0.5 * 10_000 / (10_000 + 500 + Board.OUTPUT_RESISTANCE);
        System.out.printf("tone across the board: %.4g V peak at 440 Hz on the load (expected %.4g), %d samples%n", a,
            expect, s.size());
        assertTrue(Math.abs(a - expect) < 0.05 * expect, "the 440 Hz tone reaches the load: " + a);
    }

    /** Chips trade levels, and the insulator their wire hangs on moves nothing of its own: nothing to record. */
    @Test
    void nothingIsRecordedFromChipsOverAnInsulator() {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign chips = divider();
        chips.addPart(new Part(Kind.HEX_INVERTER, 4, 4, 0, 0));
        BoardDesign d = divider();
        BoardDevice logic = new BoardDevice(1, chips, false), chipless = new BoardDevice(2, divider(), false);
        BoardDevice byChips = new BoardDevice(3, d, false), byBoard = new BoardDevice(4, d, false);
        JunctionDevice one = new JunctionDevice(5), two = new JunctionDevice(6);
        for (Device x : List.of(logic, chipless, byChips, byBoard, one, two)) {
            g.addDevice(x);
        }
        int in = pin(d, PinKind.IN), out = pin(d, PinKind.OUT);
        g.connect(logic.terminal(out), one.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(one.terminal(0), byChips.terminal(in), Wire.Gauge.LIGHT, 2);
        g.connect(chipless.terminal(out), two.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(two.terminal(0), byBoard.terminal(in), Wire.Gauge.LIGHT, 2);
        new BoardHost(g).tick(DT);
        assertFalse(byChips.swingSent(in), "only chips drive it");
        assertTrue(byBoard.swingSent(in), "a board without chips may send it sound");
    }
}
