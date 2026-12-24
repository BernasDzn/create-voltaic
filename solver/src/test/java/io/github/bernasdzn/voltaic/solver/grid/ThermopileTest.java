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
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThermopileDevice;
import org.junit.jupiter.api.Test;

/** The thermopile: voltage and power from the plates' temperatures, the heat balance, overheating. */
class ThermopileTest {
    static final double DT = 0.05;
    /** Five faces of fins in still air at 20 degrees. */
    static final double AIR = 6;

    private record Rig(ElectricalGrid g, ThermopileDevice pile, ResistorDevice load) {
        Rig run(double seconds, double dt) {
            for (long i = 0; i < Math.round(seconds / dt); i++) {
                g.tick(dt);
            }
            return this;
        }
    }

    /** A pile over a campfire (650 degrees, 1 W/K) with {@code ohms} across it. */
    private static Rig campfire(boolean series, double ohms) {
        return over(650, 1, AIR, 20, series, ohms);
    }

    private static Rig over(double source, double conductance, double cooling, double air, boolean series, double ohms) {
        ElectricalGrid g = new ElectricalGrid();
        ThermopileDevice pile = new ThermopileDevice(1, series);
        pile.setSurroundings(conductance, source, cooling, air);
        ResistorDevice load = new ResistorDevice(2, ohms);
        g.addDevice(pile);
        g.addDevice(load);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 1);
        return new Rig(g, pile, load);
    }

    @Test
    void cellsGiveWhatTheirMaterialsGive() {
        // zinc antimonide against constantan: 215 uV/K at 0 degrees, rising to about 270 at 300
        assertEquals(215e-6, ThermopileDevice.seebeck(0), 1e-9);
        assertEquals(272e-6, ThermopileDevice.seebeck(300), 1e-6);
        double sum = 0;
        for (int t = 50; t < 300; t++) {
            sum += ThermopileDevice.seebeck(t + 0.5);
        }
        assertEquals(sum, ThermopileDevice.coupleVoltage(50, 300), 1e-7);
    }

    @Test
    void noVoltageWithoutADifference() {
        Rig r = over(20, 1, AIR, 20, true, 15).run(20, DT);
        assertEquals(0, r.pile().voltage(), 1e-6);
        // as hot all round as underneath
        r = over(200, 5, 5, 200, true, 1e6).run(600, DT);
        assertEquals(0, r.pile().voltage(), 0.05);
        assertEquals(200, r.pile().hotTemperature(), 1);
    }

    @Test
    void campfireGivesTwelveOrTwentyFiveVolts() {
        Rig series = campfire(true, 1e6).run(900, DT);
        assertEquals(25, series.pile().voltage(), 0.5);
        assertEquals(319, series.pile().hotTemperature(), 5);
        assertEquals(75, series.pile().coldTemperature(), 3);
        Rig parallel = campfire(false, 1e6).run(900, DT);
        assertEquals(series.pile().voltage() / 2, parallel.pile().voltage(), 0.01);
        assertEquals(series.pile().internalResistance() / 4, parallel.pile().internalResistance(), 0.05);
    }

    @Test
    void mostPowerIntoItsOwnResistance() {
        double r = campfire(true, 16).run(900, DT).pile().internalResistance();
        double best = campfire(true, r).run(900, DT).pile().outputPower();
        assertEquals(8.5, best, 0.4);
        assertTrue(campfire(true, r / 3).run(900, DT).pile().outputPower() < 0.85 * best);
        assertTrue(campfire(true, r * 3).run(900, DT).pile().outputPower() < 0.85 * best);
        // in parallel the same power, into a quarter of the resistance
        assertEquals(best, campfire(false, r / 4).run(900, DT).pile().outputPower(), 0.05);
    }

    @Test
    void whatGoesInComesOut() {
        for (boolean series : new boolean[] {true, false}) {
            Rig r = campfire(series, 10).run(3000, DT);
            ThermopileDevice p = r.pile();
            assertEquals(p.outputPower(), p.heatIn() - p.heatOut(), 0.01, "heat in less heat out");
            assertTrue(p.outputPower() / p.heatIn() < 0.03, "a thermopile is a poor engine");
            // and while it warms up, the plates hold the rest
            r = campfire(series, 10);
            double in = 0, out = 0, watts = 0;
            for (int i = 0; i < 1200; i++) {
                r.g().tick(DT);
                in += r.pile().heatIn() * DT;
                out += r.pile().heatOut() * DT;
                watts += r.pile().outputPower() * DT;
            }
            double held = ThermopileDevice.HOT_CAPACITY * (r.pile().hotTemperature() - 20)
                + ThermopileDevice.COLD_CAPACITY * (r.pile().coldTemperature() - 20);
            assertEquals(in, out + watts + held, in * 2e-4);
        }
    }

    @Test
    void loadCoolsTheHotPlate() {
        double idle = campfire(true, 1e6).run(900, DT).pile().hotTemperature();
        double loaded = campfire(true, 15).run(900, DT).pile().hotTemperature();
        double shorted = campfire(true, 0.01).run(900, DT).pile().hotTemperature();
        assertTrue(loaded < idle - 10, idle + " to " + loaded);
        assertTrue(shorted < loaded - 5, loaded + " to " + shorted);
    }

    @Test
    void betterCoolingGivesMore() {
        double air = campfire(true, 15).run(900, DT).pile().outputPower();
        double water = over(650, 1, 240, 15, true, 15).run(900, DT).pile().outputPower();
        double pocket = over(650, 1, 1.8, 20, true, 15).run(1500, DT).pile().outputPower();
        assertTrue(water > 1.15 * air, air + " to " + water);
        assertTrue(pocket < 0.75 * air, air + " to " + pocket);
    }

    @Test
    void heatFromTheWrongSideTurnsItRound() {
        // fins over a fire, the hot plate in a pool
        Rig r = over(15, 60, 5, 300, true, 1e6).run(900, DT);
        assertTrue(r.pile().voltage() < -5, "" + r.pile().voltage());
    }

    @Test
    void drivenFromOutsideItPumpsHeat() {
        for (int sign : new int[] {1, -1}) {
            ElectricalGrid g = new ElectricalGrid();
            ThermopileDevice pile = new ThermopileDevice(1, true);
            pile.setSurroundings(0.3, 20, AIR, 20);
            BatteryDevice bat = new BatteryDevice(2, 6, 1000, 0.05, 1);
            g.addDevice(pile);
            g.addDevice(bat);
            // terminal 0 of a battery is its negative one
            g.connect(pile.terminal(0), bat.terminal(sign > 0 ? 1 : 0), Wire.Gauge.HEAVY, 1);
            g.connect(pile.terminal(1), bat.terminal(sign > 0 ? 0 : 1), Wire.Gauge.HEAVY, 1);
            new Rig(g, pile, null).run(1200, DT);
            // current into the positive terminal warms the hot plate, current out of it cools it
            double moved = pile.hotTemperature() - 20;
            assertTrue(sign * moved > 4, "hot plate at " + pile.hotTemperature());
            assertEquals(pile.outputPower(), pile.heatIn() - pile.heatOut(), 0.02);
        }
    }

    @Test
    void alternatingCurrentOnlyWarmsIt() {
        ElectricalGrid g = new ElectricalGrid();
        ThermopileDevice pile = new ThermopileDevice(1, true);
        pile.setSurroundings(0.3, 20, AIR, 20);
        g.addDevice(pile);
        g.addDevice(new SignalSourceDevice(2, Waveform.sineRms(10, 10, 0), 0.1, Device.Domain.ANY));
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 1);
        new Rig(g, pile, null).run(600, DT);
        assertTrue(pile.hotTemperature() > 20.5 && pile.coldTemperature() > 20.1);
        assertEquals(pile.power(), pile.heatOut() - pile.heatIn(), 0.05);
    }

    @Test
    void lavaMeltsIt() {
        Rig r = over(1100, 3, AIR, 20, true, 15);
        double t = 0;
        while (!r.pile().isBurnt() && t < 300) {
            r.g().tick(DT);
            t += DT;
        }
        assertTrue(t > 10 && t < 60, "melts after " + t + " s");
        r.run(1, DT);
        assertEquals(0, r.pile().current(), 1e-6);
        // over a campfire again, with new legs
        r.pile().setSurroundings(1, 650, AIR, 20);
        r.run(600, DT);
        assertTrue(r.pile().isBurnt(), "it doesn't mend itself");
        r.pile().repair();
        r.run(600, DT);
        assertFalse(r.pile().isBurnt());
        assertEquals(8.5, r.pile().outputPower(), 0.4);
    }

    @Test
    void lossFollowsTheTemperature() {
        assertEquals(300, ThermopileDevice.life(500), 1);
        assertEquals(3600, ThermopileDevice.life(450), 400);
        assertTrue(ThermopileDevice.life(330) > 1000 * 3600, "a campfire doesn't wear it");
        // a worn pile has a higher resistance and gives less, at the same voltage
        Rig worn = campfire(true, 15);
        worn.pile().restore(20, 20, 0.5);
        worn.run(900, DT);
        Rig fresh = campfire(true, 15).run(900, DT);
        assertTrue(worn.pile().internalResistance() > 1.6 * fresh.pile().internalResistance());
        assertTrue(worn.pile().outputPower() < 0.9 * fresh.pile().outputPower());
    }

    @Test
    void sameWarmUpWhateverTheTick() {
        double fine = campfire(true, 15).run(60, 0.01).pile().hotTemperature();
        double coarse = campfire(true, 15).run(60, 0.1).pile().hotTemperature();
        assertEquals(fine, coarse, 0.5);
        assertTrue(fine > 150 && fine < 280, "a minute in: " + fine);
    }
}
