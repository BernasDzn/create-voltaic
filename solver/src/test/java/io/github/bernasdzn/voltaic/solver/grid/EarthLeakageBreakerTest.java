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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import org.junit.jupiter.api.Test;

/** An earth-leakage breaker between an earthed-neutral supply and a heater with a frame. */
class EarthLeakageBreakerTest {
    static final double DT = 0.05;

    final ElectricalGrid g = new ElectricalGrid();
    final SignalSourceDevice supply;
    final EarthLeakageBreakerDevice rcd = new EarthLeakageBreakerDevice(2, 240, 0.03, true);
    final ResistorDevice heater = new ResistorDevice(3, 24);
    final Frame frame;

    EarthLeakageBreakerTest() {
        Waveform w = new Waveform();
        w.shape = Waveform.Shape.SINE;
        w.frequency = 50;
        w.amplitude = 240 * Math.sqrt(2);
        supply = new SignalSourceDevice(1, w, 0.05, Device.Domain.AC);
        g.addDevice(supply);
        g.addDevice(rcd);
        g.addDevice(heater);
        frame = g.fitFrame(heater, 240);
        g.connect(supply.terminal(0), rcd.terminal(0), Wire.Gauge.MEDIUM, 2);
        g.connect(supply.terminal(1), rcd.terminal(1), Wire.Gauge.MEDIUM, 2);
        g.connect(rcd.terminal(2), heater.terminal(0), Wire.Gauge.MEDIUM, 5);
        g.connect(rcd.terminal(3), heater.terminal(1), Wire.Gauge.MEDIUM, 5);
        EarthElectrodeDevice n = new EarthElectrodeDevice(4);
        n.setSoil(0, 64, 0, 3, 100);
        g.addDevice(n);
        g.connect(supply.terminal(1), n.terminal(0), Wire.Gauge.MEDIUM, 2);
    }

    void run(double seconds) {
        for (int i = 0; i < Math.round(seconds / DT); i++) {
            g.tick(DT);
        }
    }

    @Test
    void carriesAHealthyLoadWithoutTripping() {
        run(2);
        assertTrue(rcd.isClosed());
        assertTrue(rcd.loadCurrent() > 9, "load " + rcd.loadCurrent());
        assertTrue(rcd.residualCurrent() < 1e-3, "residual " + rcd.residualCurrent());
    }

    @Test
    void tripsOnAPersonTouchingALiveFrameWithinATick() {
        run(0.5);
        frame.fail(0);
        frame.setTouch(1 / 1500.0); // about 150 mA through a body: five times the rating
        run(DT);
        assertFalse(rcd.isClosed(), "it opens within the tick: residual " + rcd.residualCurrent());
        assertTrue(rcd.isTripped());
        run(0.2);
        assertTrue(frame.touchCurrent() < 1e-3, "and the frame is dead: " + frame.touchCurrent());
    }

    @Test
    void ignoresLeakageBelowHalfItsRating() {
        run(0.5);
        frame.setTouch(1 / 20000.0); // 12 mA: tingles, under the pick-up
        frame.fail(0);
        run(1);
        assertTrue(rcd.isClosed(), "12 mA is below a 30 mA breaker's pick-up");
    }

    @Test
    void testButtonTripsIt() {
        run(0.5);
        rcd.setTest(true);
        run(DT);
        rcd.setTest(false);
        assertTrue(rcd.isTripped());
        rcd.setClosed(true);
        run(0.5);
        assertTrue(rcd.isClosed(), "and it closes again");
    }
}
