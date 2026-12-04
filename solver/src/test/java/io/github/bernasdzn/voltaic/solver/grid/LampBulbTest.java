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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Lamp;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import org.junit.jupiter.api.Test;

/** Bulbs with a filament life: wear with temperature, burnout, melting, and open when burnt. */
class LampBulbTest {
    static final double DT = 0.05;

    static void run(ElectricalGrid g, int ticks) {
        for (int i = 0; i < ticks; i++) {
            g.tick(DT);
        }
    }

    /** A stiff supply (an ideal source, short heavy wire) so the lamp sees what the test sets. */
    static LampDevice bulbOn(ElectricalGrid g, double volts, double ratedV, double ratedW, double life) {
        SignalSourceDevice bat = new SignalSourceDevice(1, Waveform.dc(volts), 0.001, Device.Domain.ANY);
        LampDevice lamp = new LampDevice(2, ratedV, ratedW, LampDevice.DEFAULT_TIME_CONSTANT, life, 0, false);
        g.addDevice(bat);
        g.addDevice(lamp);
        across(g, bat, lamp, Wire.Gauge.HEAVY, 1);
        return lamp;
    }

    /** Wear per second of running, measured over {@code seconds} after the filament has settled. */
    static double wearRate(LampDevice lamp, ElectricalGrid g, double seconds) {
        run(g, 20);
        double w0 = lamp.wear();
        int ticks = (int) Math.round(seconds / DT);
        run(g, ticks);
        return (lamp.wear() - w0) / (ticks * DT);
    }

    @Test
    void atItsRatingABulbUsesItsLifeAtTheRatedRate() {
        ElectricalGrid g = new ElectricalGrid();
        LampDevice lamp = bulbOn(g, 120, 120, 60, 100);
        double rate = wearRate(lamp, g, 5);
        assertEquals(1.0 / 100, rate, 0.1 / 100, "rated life 100 s");
        assertEquals(1, lamp.brightness(), 0.05);
        assertEquals(Lamp.RATED_FILAMENT_K, lamp.temperature(), 30);
        assertFalse(lamp.isBurnt());
    }

    @Test
    void lifeFollowsTheThirteenthPowerOfTheVoltage() {
        double[] ratios = {0.9, 1.1, 1.2};
        ElectricalGrid ref = new ElectricalGrid();
        LampDevice refLamp = bulbOn(ref, 120, 120, 60, 1000);
        double rated = wearRate(refLamp, ref, 4);
        for (double k : ratios) {
            ElectricalGrid g = new ElectricalGrid();
            LampDevice lamp = bulbOn(g, 120 * k, 120, 60, 1000);
            double rate = wearRate(lamp, g, 4);
            double expected = Math.pow(Math.abs(lamp.voltage()) / 120, 13);
            assertEquals(expected, rate / rated, 0.08 * expected, "at " + k + " x rated voltage");
        }
    }

    @Test
    void underRunningDimsTheLight() {
        ElectricalGrid g = new ElectricalGrid();
        LampDevice lamp = bulbOn(g, 108, 120, 60, 1000);
        run(g, 40);
        // luminous output falls about as V^3.4: 90% volts is roughly 70% light
        assertTrue(lamp.brightness() > 0.6 && lamp.brightness() < 0.8, "brightness " + lamp.brightness());
    }

    @Test
    void doubleItsVoltageBurnsABulbOutInSecondsAndLeavesItOpen() {
        ElectricalGrid g = new ElectricalGrid();
        // 1000 game hours (50 000 s); at 2x the voltage that is 50 000 / 2^13 = 6.1 s
        LampDevice lamp = bulbOn(g, 240, 120, 60, 50_000);
        run(g, 40);
        assertFalse(lamp.isBurnt(), "still alight after 2 s");
        assertTrue(lamp.brightness() > 1.5, "far brighter than rated: " + lamp.brightness());
        for (int i = 0; i < 400 && !lamp.isBurnt(); i++) {
            run(g, 1);
        }
        assertTrue(lamp.isBurnt(), "burnt out");
        run(g, 40);
        assertEquals(0, lamp.current(), 1e-4, "a burnt bulb is open");
        // it cools by radiation alone, so the last dull red fades slowly; nothing you'd see
        assertTrue(lamp.brightness() < 0.002, "and dark once it cools: " + lamp.brightness());
    }

    @Test
    void farAboveItsRatingTheFilamentMeltsAtOnce() {
        ElectricalGrid g = new ElectricalGrid();
        LampDevice lamp = bulbOn(g, 12 * 3, 12, 10, 50_000);
        run(g, 10);
        assertTrue(lamp.isBurnt(), "a 12 V bulb on 36 V melts within half a second");
        assertTrue(lamp.wear() < 0.1, "it melted, it didn't wear out: " + lamp.wear());
    }

    @Test
    void wearCarriesOverAndAWornBulbFailsSooner() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice bat = new SignalSourceDevice(1, Waveform.dc(120), 0.001, Device.Domain.ANY);
        LampDevice lamp = new LampDevice(2, 120, 60, LampDevice.DEFAULT_TIME_CONSTANT, 10, 0.9, false);
        g.addDevice(bat);
        g.addDevice(lamp);
        across(g, bat, lamp, Wire.Gauge.HEAVY, 1);
        run(g, 10);
        assertTrue(lamp.wear() > 0.9);
        assertFalse(lamp.isBurnt());
        // the last tenth of a 10 s life is about a second at rated voltage
        run(g, 40);
        assertTrue(lamp.isBurnt());
        assertEquals(1, lamp.wear(), 1e-9);
    }

    @Test
    void anEmptySocketIsOpen() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice bat = new SignalSourceDevice(1, Waveform.dc(120), 0.001, Device.Domain.ANY);
        LampDevice socket = new LampDevice(2, 120, 60, LampDevice.DEFAULT_TIME_CONSTANT, 1, 0, true);
        g.addDevice(bat);
        g.addDevice(socket);
        across(g, bat, socket, Wire.Gauge.HEAVY, 1);
        run(g, 10);
        assertEquals(0, socket.current(), 1e-4);
        assertEquals(0, socket.brightness(), 1e-9);
    }

    @Test
    void tenLowVoltageBulbsInSeriesShareAHundredAndTwentyVolts() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice bat = new SignalSourceDevice(1, Waveform.dc(120), 0.001, Device.Domain.ANY);
        g.addDevice(bat);
        LampDevice[] string = new LampDevice[10];
        for (int i = 0; i < string.length; i++) {
            string[i] = new LampDevice(2 + i, 12, 10, 0.12, 50_000, 0, false);
            g.addDevice(string[i]);
            if (i > 0) {
                g.connect(string[i - 1].terminal(1), string[i].terminal(0), Wire.Gauge.LIGHT, 1);
            }
        }
        g.connect(bat.terminal(0), string[0].terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(string[9].terminal(1), bat.terminal(1), Wire.Gauge.LIGHT, 1);
        run(g, 60);
        for (LampDevice b : string) {
            assertEquals(12, Math.abs(b.voltage()), 0.5);
            assertEquals(1, b.brightness(), 0.15);
        }
    }

    @Test
    void onAlternatingCurrentItLightsByTheRmsVoltage() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice ac = new SignalSourceDevice(1, Waveform.sineRms(240, 50, 0), 0.01, Device.Domain.ANY);
        LampDevice lamp = new LampDevice(2, 240, 100, 0.06, 50_000, 0, false);
        g.addDevice(ac);
        g.addDevice(lamp);
        across(g, ac, lamp, Wire.Gauge.HEAVY, 1);
        run(g, 40);
        assertEquals(1, lamp.brightness(), 0.08);
        assertEquals(240, lamp.voltage(), 3);
    }
}
