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
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.DcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import org.junit.jupiter.api.Test;

/** Earth electrodes: their resistance from the soil, and earth as a return path. */
class EarthingTest {
    static final double DT = 0.05;

    @Test
    void rodResistanceIsDwights() {
        double rho = 100, l = 3, a = Earthing.ROD_RADIUS;
        double dwight = rho / (2 * Math.PI * l) * (Math.log(4 * l / a) - 1);
        assertEquals(dwight, Earthing.rodResistance(rho, l, a), dwight * 0.01);
        // a longer rod or a wetter soil earths better
        assertTrue(Earthing.rodResistance(rho, 1, a) > Earthing.rodResistance(rho, 3, a));
        assertTrue(Earthing.rodResistance(30, 3, a) < Earthing.rodResistance(rho, 3, a));
    }

    @Test
    void rodsCloseTogetherShareTheirSoil() {
        double near = pair(1), far = pair(8), single = rod(0, 0).resistance();
        assertTrue(far < near, "far " + far + " near " + near);
        assertTrue(near < single, "two rods beat one even close together");
        assertTrue(far > single / 2, "but never halve it: " + far + " vs " + single);
        assertTrue(near > 0.6 * single, "rods a block apart share much of their soil: " + near + " vs " + single);
    }

    private static double pair(double spacing) {
        ElectricalGrid g = new ElectricalGrid();
        EarthElectrodeDevice a = rod(1, 0), b = rod(2, spacing);
        g.addDevice(a);
        g.addDevice(b);
        g.connect(a.terminal(0), b.terminal(0), Wire.Gauge.HEAVY, spacing);
        g.tick(DT);
        return a.networkResistance();
    }

    private static EarthElectrodeDevice rod(long id, double x) {
        EarthElectrodeDevice e = new EarthElectrodeDevice(id);
        e.setSoil(x, 64, 0, 3, 100);
        return e;
    }

    @Test
    void earthCarriesAFaultBetweenTwoRods() {
        // a dynamo with its - (neutral) earthed at one rod, and its + earthed by a fault
        // through a machine frame bonded to another rod far away: the earth closes the loop
        ElectricalGrid g = new ElectricalGrid();
        DcMachineDevice dynamo = DcMachineDevice.fromRating(1, 120, 256, 10, 0.05);
        EarthElectrodeDevice neutral = rod(2, 0), frame = rod(3, 60);
        g.addDevice(dynamo);
        g.addDevice(neutral);
        g.addDevice(frame);
        g.connect(dynamo.terminal(1), neutral.terminal(0), Wire.Gauge.MEDIUM, 2);
        g.connect(dynamo.terminal(0), frame.terminal(0), Wire.Gauge.MEDIUM, 60);
        dynamo.setRpm(256);
        for (int i = 0; i < 10; i++) {
            g.tick(DT);
        }
        double r = neutral.resistance() + frame.resistance();
        double expected = 120 / (r + 0.6);
        assertEquals(expected, frame.earthCurrent(), expected * 0.05);
        assertEquals(frame.earthCurrent(), neutral.earthCurrent(), expected * 0.01);
        // the frame rod rises to about half the source voltage over remote earth
        assertEquals(60, frame.potentialRise(), 5);
    }

    @Test
    void aSingleEarthCarriesNoCurrent() {
        // one earthed point fixes a network's potential but closes no loop
        ElectricalGrid g = new ElectricalGrid();
        DcMachineDevice dynamo = DcMachineDevice.fromRating(1, 120, 256, 10, 0.05);
        EarthElectrodeDevice e = rod(2, 0);
        g.addDevice(dynamo);
        g.addDevice(e);
        g.connect(dynamo.terminal(1), e.terminal(0), Wire.Gauge.MEDIUM, 2);
        dynamo.setRpm(256);
        for (int i = 0; i < 10; i++) {
            g.tick(DT);
        }
        assertTrue(e.earthCurrent() < 1e-5, "earth current " + e.earthCurrent());
        assertTrue(e.potentialRise() < 1e-3, "earthed neutral stays at earth: " + e.potentialRise());
    }
}
