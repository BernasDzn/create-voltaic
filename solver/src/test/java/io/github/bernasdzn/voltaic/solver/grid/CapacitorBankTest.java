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

import static io.github.bernasdzn.voltaic.solver.grid.ElectricalGridTest.across;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ArcFurnaceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.CapacitorBankDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import org.junit.jupiter.api.Test;

class CapacitorBankTest {
    static final double DT = 0.05;

    static CapacitorBankDevice bank(long id) {
        return new CapacitorBankDevice(id, 2400, 50, 5000, 4);
    }

    /** Mean alternator load (apparent power over rating) over two seconds. */
    static double meanLoad(ElectricalGrid g, AlternatorDevice alt) {
        double sum = 0;
        int n = 40;
        for (int i = 0; i < n; i++) {
            g.tick(DT);
            sum += alt.loadFraction();
        }
        return sum / n;
    }

    @Test
    void eachStepSuppliesItsRatedVarsAtRatedVoltage() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = AcGridTest.alternator(1, 2400, 100_000);
        CapacitorBankDevice caps = bank(2);
        g.addDevice(alt);
        g.addDevice(caps);
        across(g, alt, caps, Wire.Gauge.MEDIUM, 2);
        AcGridTest.run(g, 1);
        assertTrue(Math.abs(caps.reactivePower()) < 50, "all steps out: " + caps.reactivePower());
        caps.setSteps(2);
        AcGridTest.run(g, 1);
        double v = caps.voltage();
        double expected = -2 * 5000 * (v / 2400) * (v / 2400);
        assertEquals(expected, caps.reactivePower(), Math.abs(expected) * 0.02);
        assertTrue(caps.power() >= 0 && caps.power() < 50, "nearly lossless: " + caps.power());
    }

    /** Mean of the alternator's power factor and the furnace's power over two seconds. */
    static double[] means(ElectricalGrid g, AlternatorDevice alt, ArcFurnaceDevice furnace) {
        double pf = 0;
        double kw = 0;
        int n = 40;
        for (int i = 0; i < n; i++) {
            g.tick(DT);
            pf += Math.abs(alt.power()) / Math.hypot(alt.power(), alt.reactivePower());
            kw += furnace.power();
        }
        return new double[] {pf / n, kw / n};
    }

    @Test
    void correctingTheArcFurnaceFreesTheAlternator() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = AcGridTest.alternator(1, 2400, 40_000);
        ArcFurnaceDevice furnace = new ArcFurnaceDevice(2, 2400, 40_000, 50);
        CapacitorBankDevice caps = bank(3);
        g.addDevice(alt);
        g.addDevice(furnace);
        g.addDevice(caps);
        across(g, alt, furnace, Wire.Gauge.HEAVY, 10);
        across(g, alt, caps, Wire.Gauge.HEAVY, 10);
        furnace.setArcing(true);
        AcGridTest.run(g, 1);
        double[] before = means(g, alt, furnace);
        caps.setSteps(4);
        AcGridTest.run(g, 1);
        double[] after = means(g, alt, furnace);
        // the alternator's current goes into real work instead of circulating vars...
        assertTrue(before[0] < 0.8 && after[0] > 0.9, "alternator pf " + before[0] + " -> " + after[0]);
        // ...and with the voltage held up, the same machine melts with more power
        assertTrue(after[1] > before[1] * 1.1, "furnace " + before[1] + " -> " + after[1] + " W");
    }

    @Test
    void overcorrectingALightLoadRaisesTheVoltage() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = AcGridTest.alternator(1, 2400, 40_000);
        ResistorDevice load = new ResistorDevice(2, 2400.0 * 2400 / 5000);
        CapacitorBankDevice caps = bank(3);
        g.addDevice(alt);
        g.addDevice(load);
        g.addDevice(caps);
        across(g, alt, load, Wire.Gauge.LIGHT, 200);
        across(g, load, caps, Wire.Gauge.LIGHT, 1);
        AcGridTest.run(g, 1);
        double before = caps.voltage();
        caps.setSteps(4);
        AcGridTest.run(g, 1);
        assertTrue(caps.voltage() > before, before + " -> " + caps.voltage());
    }

    @Test
    void onDcTheStepsChargeAndBleedDown() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        CapacitorBankDevice caps = new CapacitorBankDevice(2, 12, 50, 1, 2);
        g.addDevice(bat);
        g.addDevice(caps);
        across(g, bat, caps, Wire.Gauge.LIGHT, 2);
        caps.setSteps(2);
        AcGridTest.run(g, 2);
        assertEquals(bat.terminalVoltage(), Math.abs(caps.stepVoltages()[0]), 0.05);
        caps.setSteps(0);
        AcGridTest.run(g, 30);
        double v = Math.abs(caps.stepVoltages()[0]);
        assertTrue(v > 0.1 && v < bat.terminalVoltage() * 0.2, "bled down: " + v);
    }
}
