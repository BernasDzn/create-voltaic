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

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import org.junit.jupiter.api.Test;

class LedTest {
    static final double DT = 0.05;

    static void run(ElectricalGrid g, int ticks) {
        for (int i = 0; i < ticks; i++) {
            g.tick(DT);
        }
    }

    @Test
    void ratedSupplyGivesFullBrightnessEitherWayRound() {
        for (boolean reversed : new boolean[] {false, true}) {
            for (LedDevice.Colour colour : LedDevice.Colour.values()) {
                ElectricalGrid g = new ElectricalGrid();
                BatteryDevice bat = new BatteryDevice(1, 24, 10, 0.05, 1);
                LedDevice led = new LedDevice(2, 24, colour, false);
                g.addDevice(bat);
                g.addDevice(led);
                g.connect(bat.terminal(0), led.terminal(reversed ? 1 : 0), Wire.Gauge.LIGHT, 2);
                g.connect(bat.terminal(1), led.terminal(reversed ? 0 : 1), Wire.Gauge.LIGHT, 2);
                run(g, 4);
                assertEquals(1, led.brightness(), 0.15, colour + " reversed=" + reversed);
                assertEquals(LedDevice.RATED_CURRENT, Math.abs(led.current()), 0.004);
                assertEquals(24, Math.abs(led.voltage()), 2.0);
            }
        }
    }

    @Test
    void goesDarkWithinOneTickUnlikeAFilament() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 20, 0.05, 1);
        SwitchDevice sw = new SwitchDevice(2, false, true);
        LedDevice led = new LedDevice(3, 120, LedDevice.Colour.GREEN, false);
        SwitchDevice sw2 = new SwitchDevice(4, false, true);
        LampDevice lamp = new LampDevice(5, 120, 60);
        for (Device d : new Device[] {bat, sw, led, sw2, lamp}) {
            g.addDevice(d);
        }
        g.connect(bat.terminal(0), sw.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(sw.terminal(2), led.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(bat.terminal(1), led.terminal(1), Wire.Gauge.LIGHT, 2);
        g.connect(bat.terminal(0), sw2.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(sw2.terminal(2), lamp.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(bat.terminal(1), lamp.terminal(1), Wire.Gauge.LIGHT, 2);

        run(g, 5);
        assertTrue(led.brightness() < 0.01);
        // switching on: the LED is at full light as soon as the switch's tick is through
        // (the grid reports a tick behind the game)
        sw.setClosed(true);
        sw2.setClosed(true);
        run(g, 2);
        assertTrue(led.brightness() > 0.85, "led " + led.brightness());
        run(g, 40);
        assertTrue(lamp.brightness() > 0.5);

        sw.setClosed(false);
        sw2.setClosed(false);
        run(g, 2);
        assertTrue(led.brightness() < 0.01, "led " + led.brightness());
        assertTrue(lamp.brightness() > 0.05, "the filament is still glowing: " + lamp.brightness());
    }

    @Test
    void lightsOnAlternatingCurrent() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice ac = new SignalSourceDevice(1, Waveform.sineRms(120, 60, 0), 0.1, Device.Domain.ANY);
        LedDevice led = new LedDevice(2, 120, LedDevice.Colour.RED, false);
        g.addDevice(ac);
        g.addDevice(led);
        across(g, ac, led, Wire.Gauge.LIGHT, 2);
        run(g, 6);
        // full-wave rectified: the mean junction current is 2*sqrt(2)/pi of the RMS one,
        // a little less for the knee
        assertTrue(led.brightness() > 0.75 && led.brightness() < 1.0, "brightness " + led.brightness());
        assertFalse(led.isBurnt());
    }

    @Test
    void burnsOutWellAboveItsRatingAndStaysDark() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 20, 0.05, 1);
        LedDevice led = new LedDevice(2, 12, LedDevice.Colour.WHITE, false);
        g.addDevice(bat);
        g.addDevice(led);
        across(g, bat, led, Wire.Gauge.LIGHT, 2);
        run(g, 20);
        assertTrue(led.isBurnt());
        assertTrue(led.brightness() == 0);
        assertTrue(Math.abs(led.current()) < 1e-4, "open junction passes " + led.current());

        // a 24 V light on 24 V never wears
        ElectricalGrid g2 = new ElectricalGrid();
        BatteryDevice b2 = new BatteryDevice(1, 24, 20, 0.05, 1);
        LedDevice ok = new LedDevice(2, 24, LedDevice.Colour.WHITE, false);
        g2.addDevice(b2);
        g2.addDevice(ok);
        across(g2, b2, ok, Wire.Gauge.LIGHT, 2);
        run(g2, 200);
        assertFalse(ok.isBurnt());
    }

    @Test
    void rerating() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.05, 1);
        LedDevice led = new LedDevice(2, 120, LedDevice.Colour.AMBER, false);
        g.addDevice(bat);
        g.addDevice(led);
        across(g, bat, led, Wire.Gauge.LIGHT, 2);
        run(g, 4);
        assertTrue(led.brightness() < 0.1, "a 120 V light on 12 V glows dimly: " + led.brightness());
        led.setRatedVoltage(12);
        run(g, 2);
        assertEquals(1, led.brightness(), 0.15);
    }
}
