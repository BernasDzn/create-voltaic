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
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Boards that switch a heavy load, and chips whose input takes its time. */
class SwitchedLoadTest {
    /** An IGBT from COIL to GND behind an optocoupler, worked by ON. */
    private static final String DRIVER = "VB2|120.0|Packing drive|2|OC,5,10,0,100.0;R,4,14,0,330.0;R,5,9,3,100000.0;TV,4,10,1,15.0;R,7,11,1,100000.0;IG,8,"
        + "10,0,5.0;D,7,8,2,0.0;W,3,14,0,0.0;W,4,8,0,0.0;W,4,10,0,0.0;W,4,11,0,0.0;W,5,8,0,0.0;W,5,9,1,0.0;W,5,11,0,0.0;W,5"
        + ",13,1,0.0;W,6,10,0,0.0;W,6,11,1,0.0;W,6,12,0,0.0;W,6,12,1,0.0;W,7,8,0,0.0;W,7,10,1,0.0;W,7,12,0,0.0;W,8,8,1,0.0;"
        + "W,8,11,1,0.0|I,1,3,14,0.0,ON;O,1,8,8,0.0,COIL;V,1,4,8,0.0,VCC;G,1,8,12,0.0,GND";
    /** A Schmitt NAND with its inputs joined on A. */
    private static final String SCHMITT = "VB2|12.0|Schmitt|2|U4132,3,6,0,0.0;W,2,6,0,0.0;W,3,9,0,0.0;W,3,9,1,0.0;W,4,6,0,0.0;W,5,5,0,0.0;"
        + "W,5,5,1,0.0;W,5,9,1,0.0;W,6,5,0,0.0;W,6,9,0,0.0;W,7,5,1,0.0;W,7,6,0,0.0;W,7,6,1,0.0;W,7,7,1,0.0;W,7,8,0,0.0;W,7,8,1,0.0;"
        + "W,8,8,0,0.0;W,9,8,1,0.0|I,1,3,10,0.0,A;O,1,5,10,0.0,Y;V,1,2,6,0.0,VCC;G,1,5,5,0.0,GND";
    /** A triac from LIVE to OUT, its gate a kilohm from LIVE: on all the time. */
    private static final String TRIAC = "VB2|120.0|Triac|1|TA,1,11,2,0.01;R,3,11,1,1000.0;W,1,9,1,0.0;W,1,12,0,0.0;W,2,11,0,0.0;W,2,12,0,0.0|"
        + "I,1,2,12,0.0,LIVE;O,1,1,9,0.0,OUT;V,1,4,6,0.0,VCC;G,1,11,13,0.0,GND";
    private static final double DT = 0.05;

    private static Terminal pin(BoardDevice b, String name) {
        List<BoardDesign.Pin> pins = b.design().pins();
        for (int i = 0; i < pins.size(); i++) {
            if (pins.get(i).name().equals(name)) {
                return b.terminal(i);
            }
        }
        throw new AssertionError("no pin " + name);
    }

    /**
     * Flashing 200 W from 120 V a few times a second warms the transistor by its own volt or two, not by
     * the supply the grid still saw across it a tick before; and nothing puts more than the
     * supply on the pin as it opens and closes.
     */
    @Test
    void flashingAHeavyLoadDoesntBurnTheBoard() {
        ElectricalGrid g = new ElectricalGrid();
        BoardDevice b = new BoardDevice(1, BoardDesign.decode(DRIVER), false);
        SignalSourceDevice mains = new SignalSourceDevice(2, Waveform.dc(120), 0.1, Device.Domain.DC);
        SignalSourceDevice on = new SignalSourceDevice(3, Waveform.dc(0), 2200, Device.Domain.DC);
        ResistorDevice load = new ResistorDevice(4, 72);
        for (Device d : List.of(b, mains, on, load)) {
            g.addDevice(d);
        }
        g.connect(mains.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(on.terminal(0), pin(b, "ON"), Wire.Gauge.LIGHT, 2);
        g.connect(on.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(0), load.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(load.terminal(1), pin(b, "COIL"), Wire.Gauge.LIGHT, 2);
        int out = pin(b, "COIL").index();
        BoardHost host = new BoardHost(g);
        double peak = 0;
        for (int n = 0; n < 200; n++) {
            on.setWaveform(Waveform.dc(n / 3 % 2 == 0 ? 12 : 0));
            host.tick(DT);
            peak = Math.max(peak, b.pinPeak(out));
        }
        assertFalse(b.burnt(), b.burnCause());
        assertTrue(peak < 130, "peak " + peak);
    }

    /** What a triac lets through is alternating: a lamp gets the mains' volts from it, not the mean of each tick. */
    @Test
    void aTriacLightsItsLampOnMains() {
        ElectricalGrid g = new ElectricalGrid();
        BoardDevice b = new BoardDevice(1, BoardDesign.decode(TRIAC), false);
        SignalSourceDevice mains = new SignalSourceDevice(2, Waveform.sineRms(120, 50, 0), 0.1, Device.Domain.AC);
        LampDevice lamp = new LampDevice(3, 120, 60);
        for (Device d : List.of(b, mains, lamp)) {
            g.addDevice(d);
        }
        g.connect(mains.terminal(0), pin(b, "LIVE"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(pin(b, "OUT"), lamp.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(lamp.terminal(1), mains.terminal(1), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        for (int n = 0; n < 60; n++) {
            host.tick(DT);
        }
        assertFalse(b.burnt(), b.burnCause());
        // (99 V and 44.8 W behind the triac; the mean of each tick would leave it a seventh of its volts)
        assertTrue(lamp.power() > 40, "the lamp gets " + lamp.power() + " W of its 60");
    }

    /** A Schmitt trigger is there for inputs that take their time: halfway, on 12 V, it draws a few milliamps. */
    @Test
    void aSchmittTriggerStaysCoolOnASlowInput() {
        Board b = new Board(BoardDesign.decode(SCHMITT));
        b.setSupplyVoltage(12);
        int in = 0; // the first pin
        double most = 0;
        for (double v = 0; v <= 12; v += 0.5) {
            b.setInput(in, v);
            for (int n = 0; n < 4; n++) {
                b.circuit().advance(DT, Long.MAX_VALUE);
            }
            most = Math.max(most, b.supplyCurrent());
        }
        assertTrue(most > 1e-3 && most < 0.01, "draws " + most + " A");
    }
}
