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

import io.github.bernasdzn.voltaic.solver.element.LongStator;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice;
import org.junit.jupiter.api.Test;

/** The power station of a maglev guideway and the motor in the track. */
class GuidewayTest {
    private static final double TICK = 0.05;

    /** A station on a battery of so many volts and ohms, through some metres of heavy wire. */
    private static final class Yard {
        final ElectricalGrid grid = new ElectricalGrid();
        final GuidewayStationDevice station = new GuidewayStationDevice(9);
        final double mass;
        final int bogeys;
        double v, x, work, drawn, back;

        Yard(double volts, double ohms, boolean right, int bogeys, double mass) {
            this.bogeys = bogeys;
            this.mass = mass;
            station.setLineAmps(GuidewayStationDevice.MOST_LINE_AMPS);
            BatteryDevice battery = new BatteryDevice(1, volts, 400, ohms, 0.6);
            grid.addDevice(battery);
            grid.addDevice(station);
            grid.connect(battery.terminal(1), station.terminal(right ? 0 : 1), Wire.Gauge.CONTACT, 10);
            grid.connect(battery.terminal(0), station.terminal(right ? 1 : 0), Wire.Gauge.CONTACT, 10);
        }

        double drag() {
            return 0.07 * v * v;
        }

        void tick(double newtons, double distance) {
            station.drive(newtons, v, bogeys, distance, 0);
            grid.tick(TICK);
            work += Math.max(0, station.force()) * v * TICK;
            drawn += Math.max(0, station.watts()) * TICK;
            back += Math.max(0, -station.watts()) * TICK;
            v = Math.max(0, v + (station.force() - drag()) / mass * TICK);
            x += v * TICK;
        }

        void ready() {
            for (int i = 0; i < 400 && !station.isLive(); i++) {
                grid.tick(TICK);
            }
            assertTrue(station.isLive(), "link " + station.linkShare() + " at " + station.volts() + " V");
        }
    }

    @Test
    void itFillsItsLinkAndWaits() {
        Yard y = new Yard(240, 0.05, true, 2, 550);
        y.grid.tick(TICK);
        assertFalse(y.station.isLive());
        y.ready();
        assertTrue(y.grid.time() > 1 && y.grid.time() < 6, "filled in " + y.grid.time() + " s");
        for (int i = 0; i < 100; i++) {
            y.grid.tick(TICK);
        }
        assertEquals(1, y.station.linkShare(), 0.01);
        assertEquals(150, y.station.watts(), 30);
    }

    @Test
    void itRunsATrainUpOnAnySupplyThatHasThePower() {
        for (double volts : new double[] {240, 1200, 2400}) {
            for (boolean right : new boolean[] {true, false}) {
                Yard y = new Yard(volts, 0.05 * (volts / 240) * (volts / 240), right, 2, 550);
                y.ready();
                double least = 1;
                while (y.v < 100 && y.grid.time() < 60) {
                    y.tick(3000, 100);
                    least = Math.min(least, y.station.linkShare());
                }
                String s = volts + " V: " + y.v + " m/s after " + y.grid.time() + " s, " + y.station.watts() + " W, link " + least;
                assertTrue(y.v >= 100, s);
                assertTrue(least > 0.75, s);
                assertTrue(y.work < y.drawn && y.work > 0.78 * y.drawn, s + ", work " + y.work + " of " + y.drawn);
            }
        }
    }

    /** What a train had in it comes back, less what the winding, the switches and the choke burn. */
    @Test
    void brakingFillsTheBattery() {
        Yard y = new Yard(1200, 0.25, true, 6, 1450);
        y.ready();
        y.v = 80;
        y.drawn = 0;
        double had = y.mass * y.v * y.v / 2, air = 0;
        while (y.v > 5 && y.grid.time() < 60) {
            air += y.drag() * y.v * TICK;
            y.tick(-4000, 200);
        }
        double left = y.mass * y.v * y.v / 2, brought = had - left - air;
        assertTrue(y.back > 0.8 * brought && y.back < brought, "back " + y.back + " J of " + brought);
    }

    @Test
    void whatNobodyTakesTheResistorBurns() {
        Yard y = new Yard(240, 0.05, true, 2, 550);
        y.ready();
        y.grid.removeDevice(1);
        double most = 0, burnt = 0;
        y.v = 60;
        for (int i = 0; i < 40; i++) {
            y.tick(-1500, 100);
            most = Math.max(most, Math.abs(y.station.volts()));
            burnt += y.station.burning() * TICK;
        }
        assertTrue(most < 400, most + " V");
        assertTrue(y.back < 2000, "back " + y.back);
        // without a line the station drops out, and its brakes with it
        assertFalse(y.station.isLive());
    }

    @Test
    void aWeakSupplyMakesASlowTrainNotADeadOne() {
        Yard y = new Yard(240, 0.6, true, 6, 1450); // 24 kW at the very most
        y.ready();
        double least = 1;
        for (int i = 0; i < 1200; i++) {
            y.tick(8000, 100);
            least = Math.min(least, y.station.linkShare());
        }
        String s = y.v + " m/s, " + y.station.watts() + " W at " + y.station.volts() + " V, link " + least;
        assertTrue(y.v > 30 && least > 0.75, s);
        assertTrue(y.drawn > 0.6 * 24000 * 60, s + ", " + y.drawn + " J");
    }

    /** Set to what the wires carry, it takes that and no more, evenly. */
    @Test
    void itTakesNoMoreThanItIsSetTo() {
        for (double volts : new double[] {240, 1200}) {
            Yard y = new Yard(volts, 0.02, true, 6, 1450);
            y.station.setLineAmps(100);
            y.ready();
            double most = 0, least = 1e9;
            for (int i = 0; i < 1200; i++) {
                y.tick(8000, 100);
                most = Math.max(most, y.station.amps());
                if (i > 200) {
                    least = Math.min(least, y.station.amps());
                }
            }
            String s = volts + " V: " + least + " to " + most + " A, " + y.v + " m/s, link " + y.station.linkShare();
            assertTrue(most < 101 && least > 90 && y.station.linkShare() > 0.9, s);
        }
    }

    @Test
    void theFartherTheTrainTheLessItPushes() {
        double near = new LongStator(6, 0, 150, 0).mostAmps(1500), far = new LongStator(6, 2000, 150, 0).mostAmps(1500);
        assertTrue(far < 0.4 * near && far > 0.1 * near, near + " A near, " + far + " A far");
        LongStator m = new LongStator(4, 500, 60, 0);
        double i = m.ampsFor(100_000, 0);
        assertEquals(100_000, m.watts(i), 1);
        assertTrue(m.watts(-m.bestBrakingAmps()) < m.watts(-m.bestBrakingAmps() * 0.8));
    }
}
