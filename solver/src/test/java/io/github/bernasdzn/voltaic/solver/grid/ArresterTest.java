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

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice.Stack;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import org.junit.jupiter.api.Test;

/** A surge arrester (4) on a 240 V AC line behind a 16 A fuse, its earth joined to the neutral. */
class ArresterTest {
    static final double DT = 0.05;

    static final class Rig {
        final ElectricalGrid g = new ElectricalGrid();
        final SignalSourceDevice supply;
        final FuseDevice fuse = new FuseDevice(2, 16);
        final ResistorDevice load = new ResistorDevice(3, 100);
        final ArresterDevice arrester;

        Rig(double rating) {
            Waveform w = new Waveform();
            w.shape = Waveform.Shape.SINE;
            w.frequency = 50;
            w.amplitude = 240 * Math.sqrt(2);
            supply = new SignalSourceDevice(1, w, 0.05, Device.Domain.AC);
            arrester = new ArresterDevice(4, rating);
            for (Device d : new Device[] {supply, fuse, load, arrester}) {
                g.addDevice(d);
            }
            g.connect(supply.terminal(0), fuse.terminal(0), Wire.Gauge.MEDIUM, 2);
            g.connect(fuse.terminal(1), load.terminal(0), Wire.Gauge.MEDIUM, 2);
            g.connect(load.terminal(1), supply.terminal(1), Wire.Gauge.MEDIUM, 2);
            g.connect(load.terminal(0), arrester.terminal(0), Wire.Gauge.MEDIUM, 1);
            g.connect(load.terminal(1), arrester.terminal(1), Wire.Gauge.MEDIUM, 1);
            g.connect(arrester.terminal(ArresterDevice.EARTH), supply.terminal(1), Wire.Gauge.MEDIUM, 1);
        }

        void run(double seconds) {
            for (int i = 0; i < Math.round(seconds / DT); i++) {
                g.tick(DT);
            }
        }
    }

    @Test
    void atItsWorkingVoltageItPassesNextToNothing() {
        Rig r = new Rig(240);
        r.run(5);
        assertFalse(r.arrester.isSpent());
        assertTrue(r.arrester.leakage(0) < 1e-3, "leaks " + r.arrester.leakage(0));
        assertEquals(25, r.arrester.temperature(), 1);
        assertEquals(2.4, r.load.current(), 0.1);
    }

    @Test
    void setForTooLowAVoltageItShortsTheLineUntilSomethingGoes() {
        Rig r = new Rig(120);
        r.run(20);
        assertTrue(r.fuse.isBlown() || r.arrester.stack(0) == Stack.DISCONNECTED, r.arrester.temperature() + " deg");
        assertEquals(Stack.SOUND, r.arrester.stack(1), "the wire at earth's own potential is no strain");
    }

    @Test
    void aFailedStackShortsAndThenItsFootBlowsOff() {
        Rig r = new Rig(240);
        r.run(1);
        r.arrester.tookSurge(0, 80e3, 1000);
        assertEquals(Stack.SHORTED, r.arrester.stack(0));
        r.run(2);
        assertTrue(r.fuse.isBlown() || r.arrester.stack(0) == Stack.DISCONNECTED);
        assertTrue(r.arrester.isSpent());
    }

    @Test
    void surgesWearItOutAndRenewingItKeepsItsCount() {
        ArresterDevice a = new ArresterDevice(1, 240);
        for (int i = 0; i < 3; i++) {
            a.tookSurge(0, 15e3, 2000);
            a.count(15e3);
        }
        assertEquals(3 / 16.0, a.wear(), 1e-6);
        assertFalse(a.isSpent());
        a.tookSurge(0, 60e3, 20e3);
        assertTrue(a.isSpent());
        ArresterDevice b = a.renewed(120);
        assertFalse(b.isSpent());
        assertEquals(3, b.surges());
        assertEquals(120, b.rating());
    }
}
