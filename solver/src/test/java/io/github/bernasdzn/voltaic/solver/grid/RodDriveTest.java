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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RodDriveDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SlideWireDevice;
import org.junit.jupiter.api.Test;

/** The drive of a control rod, and the slide wire of a gauge. */
class RodDriveTest {
    private final ElectricalGrid grid = new ElectricalGrid();
    private final RodDriveDevice drive = new RodDriveDevice(1);
    private final SignalSourceDevice magnet = new SignalSourceDevice(2, Waveform.dc(120), 0.2, Device.Domain.DC);
    private final SignalSourceDevice motor = new SignalSourceDevice(3, Waveform.dc(120), 0.2, Device.Domain.DC);

    private void wire() {
        grid.addDevice(drive);
        grid.addDevice(magnet);
        grid.addDevice(motor);
        for (int k = 0; k < 2; k++) {
            grid.connect(magnet.terminal(k), drive.terminal(k), Wire.Gauge.HEAVY, 1);
            grid.connect(motor.terminal(k), drive.terminal(2 + k), Wire.Gauge.HEAVY, 1);
        }
    }

    private void run(double seconds) {
        for (int k = 0; k < seconds * 20; k++) {
            grid.tick(0.05);
        }
    }

    @Test
    void drawsTheRodOutAndDropsItWithoutCurrent() {
        wire();
        run(45);
        assertTrue(drive.holds());
        assertEquals(0.5, drive.rod(), 0.02);
        assertEquals(0.5, drive.magnetAmps(), 0.02);

        // the motor stops: it stays
        motor.setConnected(false);
        run(5);
        assertEquals(0.5, drive.rod(), 0.02);

        // the magnet's current goes: the rod falls, the carriage stays
        magnet.setConnected(false);
        run(2);
        assertFalse(drive.holds());
        assertEquals(0, drive.rod(), 1e-9);
        assertEquals(0.5, drive.carriage(), 0.02);

        // the current comes back, but the carriage has to fetch it
        magnet.setConnected(true);
        motor.setConnected(true);
        run(5);
        assertFalse(drive.holds());
        assertEquals(0.5, drive.carriage(), 0.02); // it doesn't go further out without it
        motor.setWaveform(Waveform.dc(-120));
        run(60);
        assertTrue(drive.holds());
        assertEquals(0, drive.carriage(), 1e-9);
        assertEquals(0, drive.motorAmps(), 1e-3); // stopped by its limit switch

        // without the magnet it doesn't start out at all
        magnet.setConnected(false);
        motor.setWaveform(Waveform.dc(120));
        run(5);
        assertEquals(0, drive.carriage(), 0.002);
        magnet.setConnected(true);

        // and all the way
        motor.setWaveform(Waveform.dc(120));
        run(100);
        assertEquals(1, drive.rod(), 1e-9);
        assertEquals(0, drive.motorAmps(), 1e-3);
    }

    @Test
    void halfTheVoltageHalfTheSpeed() {
        wire();
        motor.setWaveform(Waveform.dc(60));
        run(45);
        assertEquals(0.24, drive.rod(), 0.02);
    }

    @Test
    void aGaugeSharesOutTheVoltage() {
        SlideWireDevice gauge = new SlideWireDevice(1);
        MeterDevice meter = new MeterDevice(4, MeterDevice.Kind.VOLTMETER);
        grid.addDevice(gauge);
        grid.addDevice(magnet);
        grid.addDevice(meter);
        magnet.setWaveform(Waveform.dc(10));
        grid.connect(magnet.terminal(0), gauge.terminal(2), Wire.Gauge.HEAVY, 1);
        grid.connect(magnet.terminal(1), gauge.terminal(0), Wire.Gauge.HEAVY, 1);
        grid.connect(meter.terminal(0), gauge.terminal(1), Wire.Gauge.HEAVY, 1);
        grid.connect(meter.terminal(1), gauge.terminal(0), Wire.Gauge.HEAVY, 1);
        gauge.setPlace(0.7);
        run(0.2);
        assertEquals(7, meter.voltage(), 0.1);
        gauge.setPlace(0.2);
        run(0.2);
        assertEquals(2, meter.voltage(), 0.1);
    }
}
