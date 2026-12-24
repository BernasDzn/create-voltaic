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
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A board's transistor switches a contactor's coil, whose current goes on when it lets go. The
 * grid knows the board only by its last tick, an open pin then, and sees kilovolts there; the
 * board must burn for that only if it has nothing to take the current.
 */
class CoilKickTest {
    /** A Darlington from COIL to GND, worked by ON, and a diode from COIL to VCC. */
    private static final String DRIVER = "VB2|120.0|Coil driver|1|DQ,10,5,2,0.0;R,12,6,1,1000.0;R,12,4,1,10000.0;D,9,7,2,0.0;"
        + "W,8,7,1,0.0;W,9,7,0,0.0;W,10,4,0,0.0;W,10,6,1,0.0;W,11,4,0,0.0;W,11,5,0,0.0;W,12,5,1,0.0;W,12,7,1,0.0"
        + "|I,1,12,8,0.0,ON;O,1,10,7,0.0,COIL;V,1,8,8,0.0,VCC;G,1,11,4,0.0,GND";
    private static final double DT = 0.05;

    /** Switches a 120 V, 30 W coil ten times, with or without the diode. */
    private static BoardDevice drive(boolean diode) {
        ElectricalGrid g = new ElectricalGrid();
        BoardDevice b = new BoardDevice(1, BoardDesign.decode(diode ? DRIVER : DRIVER.replaceFirst(";D,[^;]*", "")), false);
        SignalSourceDevice mains = new SignalSourceDevice(2, Waveform.dc(120), 0.1, Device.Domain.DC);
        SignalSourceDevice on = new SignalSourceDevice(3, Waveform.dc(0), 0.1, Device.Domain.DC);
        RelayLink relay = new RelayLink(4, 5, 120, 30, 0.05, 100, false);
        for (Device d : List.of(b, mains, on, relay.coil())) {
            g.addDevice(d);
        }
        g.connect(mains.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(on.terminal(0), pin(b, "ON"), Wire.Gauge.LIGHT, 2);
        g.connect(on.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(0), relay.coil().terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(relay.coil().terminal(1), pin(b, "COIL"), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        for (int i = 0; i < 10 && !b.burnt(); i++) {
            for (double volts : new double[] {5, 0}) {
                on.setWaveform(Waveform.dc(volts));
                for (int n = 0; n < 14; n++) {
                    host.tick(DT);
                }
                if (!b.burnt()) {
                    assertEquals(volts > 0, relay.isPickedUp(), "round " + i);
                }
            }
        }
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
    void aDiodeCatchesTheCoilsKick() {
        BoardDevice b = drive(true);
        assertFalse(b.burnt(), b.burnCause());
    }

    @Test
    void withoutOneItBurnsTheBoard() {
        assertTrue(drive(false).burnt());
    }

    /**
     * A motor's field on a board's output: its current builds as on a stiff supply, and the network
     * steps by ticks. Traded as audio it took 500 steps a tick, or with a contactor's coil let go
     * 65,000, and the field got a tenth of its volts.
     */
    @Test
    void aFieldWindingBuildsAndCostsNothing() {
        ElectricalGrid g = new ElectricalGrid();
        BoardDevice b = new BoardDevice(1, BoardDesign.decode(DRIVER), false);
        SignalSourceDevice mains = new SignalSourceDevice(2, Waveform.dc(120), 0.1, Device.Domain.DC);
        SignalSourceDevice on = new SignalSourceDevice(3, Waveform.dc(5), 0.1, Device.Domain.DC);
        WoundDcMachineDevice motor = new WoundDcMachineDevice(4, new WoundDcMachineDevice.Rating(120, 128, 20, 0.05, 0.03, 0.6, false));
        for (Device d : List.of(b, mains, on, motor)) {
            g.addDevice(d);
        }
        g.connect(mains.terminal(0), pin(b, "VCC"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(on.terminal(0), pin(b, "ON"), Wire.Gauge.LIGHT, 2);
        g.connect(on.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        g.connect(mains.terminal(0), motor.terminal(2), Wire.Gauge.LIGHT, 2);
        g.connect(motor.terminal(3), pin(b, "COIL"), Wire.Gauge.LIGHT, 2);
        g.connect(motor.terminal(1), pin(b, "GND"), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        long steps = 0;
        for (int n = 0; n < 100; n++) {
            host.tick(DT);
            steps += motor.network().subSteps();
        }
        assertFalse(b.burnt(), b.burnCause());
        double settled = 119 / motor.rating().fieldWindingResistance();
        assertEquals(settled, motor.fieldCurrent(), 0.05 * settled);
        assertTrue(steps < 1000, steps + " steps in 100 ticks");
    }
}
