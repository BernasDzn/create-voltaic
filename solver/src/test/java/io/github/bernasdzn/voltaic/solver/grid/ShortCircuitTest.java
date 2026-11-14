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

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.DcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import org.junit.jupiter.api.Test;

/** A single wire from a source's + terminal straight to its own - terminal is a dead short. */
class ShortCircuitTest {
    static final double DT = 0.05;

    @Test
    void dynamoShortedOnItselfDrawsFaultCurrentAndHeatsTheWire() {
        ElectricalGrid g = new ElectricalGrid();
        DcMachineDevice dynamo = DcMachineDevice.fromRating(1, 120, 256, 10, 0.05);
        g.addDevice(dynamo);
        Connection wire = g.connect(dynamo.terminal(0), dynamo.terminal(1), Wire.Gauge.LIGHT, 2);
        dynamo.setRpm(256);
        for (int i = 0; i < 20; i++) {
            g.tick(DT);
        }
        // armature 0.6 ohm, so roughly 120 / 0.6 = 200 A, twenty times the rating
        assertTrue(Math.abs(dynamo.current()) > 100, "fault current " + dynamo.current());
        assertTrue(wire.temperatureC() > 100, "wire temperature " + wire.temperatureC());
    }

    @Test
    void fuseInTheShortBlows() {
        ElectricalGrid g = new ElectricalGrid();
        DcMachineDevice dynamo = DcMachineDevice.fromRating(1, 120, 256, 10, 0.05);
        FuseDevice fuse = new FuseDevice(2, 15);
        g.addDevice(dynamo);
        g.addDevice(fuse);
        g.connect(dynamo.terminal(0), fuse.terminal(0), Wire.Gauge.MEDIUM, 2);
        g.connect(fuse.terminal(1), dynamo.terminal(1), Wire.Gauge.MEDIUM, 2);
        dynamo.setRpm(256);
        for (int i = 0; i < 40 && !fuse.isBlown(); i++) {
            g.tick(DT);
        }
        assertTrue(fuse.isBlown(), "fuse should blow on a dead short");
    }
}
