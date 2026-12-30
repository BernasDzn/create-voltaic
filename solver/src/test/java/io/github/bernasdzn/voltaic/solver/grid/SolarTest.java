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
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink.Status;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import io.github.bernasdzn.voltaic.solver.solar.Sky;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The sky, solar panels alone and in strings, in the shade and in the dark, and the charger that gets the most out of them. */
class SolarTest {
    private static final double TICK = 0.05;
    private static final Sky NOON = Sky.of(0, 0, 0), NIGHT = Sky.of(Math.PI, 0, 0);

    private final ElectricalGrid grid = new ElectricalGrid();
    private long nextId = 100;

    private SolarPanelDevice panel(Sky sky, double celsius) {
        SolarPanelDevice p = new SolarPanelDevice(nextId++);
        p.setAir(celsius);
        p.setSky(sky);
        grid.addDevice(p);
        return p;
    }

    /** Panels one after another, the + of the first and the &minus; of the last left free. */
    private List<SolarPanelDevice> string(int n, Sky sky) {
        List<SolarPanelDevice> out = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            out.add(panel(sky, 20));
            if (k > 0) {
                wire(out.get(k - 1), 1, out.get(k), 0);
            }
        }
        return out;
    }

    private void wire(Device a, int s, Device b, int t) {
        grid.connect(pole(a, s), pole(b, t), Wire.Gauge.HEAVY, 1);
    }

    /** The + of a device for 0, the &minus; for 1: a battery counts its terminals the other way. */
    private static Terminal pole(Device d, int minus) {
        return d.terminal(minus == 0 ? d.positiveTerminal(0) : d.negativeTerminal(0));
    }

    private ResistorDevice load(Device plus, Device minus, double ohms) {
        ResistorDevice r = new ResistorDevice(nextId++, ohms);
        grid.addDevice(r);
        wire(plus, 0, r, 0);
        wire(minus, 1, r, 1);
        return r;
    }

    private BatteryDevice battery(double charge) {
        BatteryDevice b = new BatteryDevice(nextId++, 120, 40, 0.15, charge);
        grid.addDevice(b);
        return b;
    }

    private SolarChargerLink charger(List<SolarPanelDevice> string) {
        SolarChargerLink c = new SolarChargerLink(nextId++, nextId++);
        grid.addDevice(c.panelSide());
        grid.addDevice(c.batterySide());
        wire(string.get(0), 0, c.panelSide(), 0);
        wire(string.get(string.size() - 1), 1, c.panelSide(), 1);
        return c;
    }

    private void run(double seconds) {
        for (int i = 0; i < Math.round(seconds / TICK); i++) {
            grid.tick(TICK);
        }
    }

    private static double could(List<SolarPanelDevice> string) {
        return string.stream().mapToDouble(SolarPanelDevice::peakPower).sum();
    }

    @Test
    void theSunRisesAndSets() {
        assertEquals(1000, NOON.level(), 10);
        assertEquals(0, NIGHT.level(), 1e-9);
        assertEquals(1, Sky.of(1.5 * Math.PI, 0, 0).x(), 1e-9, "in the morning it is in the east");
        double eight = Sky.of(-Math.PI / 3, 0, 0).level();
        assertTrue(eight > 350 && eight < 500, "thirty degrees up: " + eight);
        assertEquals(200, Sky.of(0, 1, 0).level(), 5, "rain");
        assertEquals(70, Sky.of(0, 1, 1).level(), 3, "thunder");
        // one that is turned after the sun gets half as much again over a day
        double flat = 0, turned = 0;
        for (double a = -Math.PI / 2; a < Math.PI / 2; a += 0.01) {
            Sky s = Sky.of(a, 0, 0);
            double b = Math.max(-1, Math.min(1, a));
            flat += s.level();
            turned += s.on(-Math.sin(b), Math.cos(b), 0, 1, 1);
        }
        assertEquals(1.3, turned / flat, 0.1);
    }

    @Test
    void itsCurveIsThatOfASiliconPanel() {
        SolarPanelDevice p = panel(NOON, 25);
        assertEquals(44.6, p.openCircuitVolts(), 1);
        assertEquals(200, p.peakPower(), 5);
        p.restore(65, false);
        assertEquals(0.84, p.peakPower() / 200, 0.03, "0.4 % less for each degree");
        p.restore(25, false);
        ResistorDevice r = load(p, p, 0.05);
        run(0.5);
        assertEquals(5.9, r.current(), 0.15, "a short takes what the light makes and no more");
        double best = 0;
        for (double ohms : new double[] {3, 5, 6, 6.8, 8, 12, 30, 100}) {
            p.restore(25, false);
            r.setResistance(ohms);
            run(0.2);
            best = Math.max(best, r.power());
            assertEquals(r.power(), p.outputPower(), 0.6);
        }
        assertEquals(200, best, 6);
        assertTrue(r.voltage() > 42, "a small load hardly lowers it: " + r.voltage());
    }

    @Test
    void heatComesWithLight() {
        SolarPanelDevice p = panel(NOON, 20);
        load(p, p, 1000);
        run(600);
        assertEquals(52, p.temperature(), 4);
        p.setSky(NIGHT);
        run(600);
        assertEquals(20, p.temperature(), 2);
        assertEquals(0, p.voltage(), 0.05);
    }

    @Test
    void aShadowTakesAStripAndNotTheString() {
        List<SolarPanelDevice> s = string(4, NOON);
        ResistorDevice r = load(s.get(0), s.get(3), 27);
        run(0.5);
        double all = r.power();
        s.get(1).setShade(2, 0);
        r.setResistance(24);
        run(0.5);
        assertTrue(r.power() < 0.95 * all && r.power() > 0.85 * all, all + " W, then " + r.power());
        assertTrue(s.get(1).voltage() < 0.75 * s.get(0).voltage());
        for (int k = 0; k < 3; k++) {
            s.get(1).setShade(k, 0);
        }
        run(0.5);
        assertTrue(s.get(1).voltage() < 0 && s.get(1).voltage() > -4, "the current goes round it: " + s.get(1).voltage());
        assertTrue(r.power() > 0.45 * all, "and three still work: " + r.power());
    }

    @Test
    void fourInARowChargeABattery() {
        List<SolarPanelDevice> s = string(4, NOON);
        BatteryDevice b = battery(0.5);
        wire(s.get(0), 0, b, 0);
        wire(s.get(3), 1, b, 1);
        run(5);
        assertTrue(b.current() < -4.5, "charging: " + b.current());
        for (SolarPanelDevice p : s) {
            p.setSky(NIGHT);
        }
        run(5);
        assertTrue(b.current() > 0 && b.current() < 0.05, "at night it leaks a little back: " + b.current());
    }

    @Test
    void aBatteryTheWrongWayRoundBurnsIt() {
        SolarPanelDevice p = panel(NOON, 20);
        BatteryDevice b = battery(0.8);
        wire(p, 1, b, 0);
        wire(p, 0, b, 1);
        run(1);
        assertTrue(p.isBurnt());
        assertEquals(0, b.current(), 0.01);
        p.repair();
        assertTrue(!p.isBurnt() && p.peakPower() > 190);
    }

    @Test
    void theChargerFindsTheBestVoltage() {
        List<SolarPanelDevice> s = string(8, NOON);
        SolarChargerLink c = charger(s);
        BatteryDevice b = battery(0.5);
        wire(c.batterySide(), 0, b, 0);
        wire(c.batterySide(), 1, b, 1);
        run(15);
        assertEquals(Status.CHARGING, c.status());
        assertTrue(c.panelSide().watts() > 0.985 * could(s), c.panelSide().watts() + " W of " + could(s));
        double out = c.batterySide().watts(), in = c.panelSide().watts();
        assertEquals(0.97, out / in, 0.015);
        assertTrue(b.current() < -10, "into the battery " + b.current());

        // three of eight in the shade of a wall: two hills to choose from
        for (int k = 0; k < 3; k++) {
            for (int j = 0; j < 3; j++) {
                s.get(k).setShade(j, 0);
            }
        }
        run(20);
        double five = could(s.subList(3, 8));
        assertTrue(c.panelSide().watts() > 0.92 * five, c.panelSide().watts() + " W of " + five + " at " + c.panelSide().volts());

        for (SolarPanelDevice p : s) {
            p.setSky(NIGHT);
        }
        run(10);
        assertEquals(Status.DARK, c.status());
        assertEquals(0, b.current(), 0.002, "nothing runs back at night");
        for (SolarPanelDevice p : s) {
            p.setSky(Sky.of(0, 1, 0));
        }
        run(10);
        assertEquals(Status.CHARGING, c.status(), "in the rain it goes on, at " + c.panelSide().watts());
    }

    /** It wakes while the light is still coming, and must not stay at the volts of that first look. */
    @Test
    void theChargerIsSoonAtItsBestAfterDawn() {
        List<SolarPanelDevice> s = string(6, NIGHT);
        SolarChargerLink c = charger(s);
        BatteryDevice b = battery(0.5);
        wire(c.batterySide(), 0, b, 0);
        wire(c.batterySide(), 1, b, 1);
        run(1);
        s.get(0).setSky(NOON); // one panel after another
        run(2.5);
        s.get(1).setSky(NOON);
        run(1);
        for (SolarPanelDevice p : s) {
            p.setSky(NOON);
        }
        run(12);
        assertTrue(c.panelSide().watts() > 0.97 * could(s), c.panelSide().watts() + " W of " + could(s));
    }

    @Test
    void aFullBatteryGetsNoMore() {
        List<SolarPanelDevice> s = string(6, NOON);
        SolarChargerLink c = charger(s);
        BatteryDevice b = battery(1);
        wire(c.batterySide(), 0, b, 0);
        wire(c.batterySide(), 1, b, 1);
        run(40);
        assertEquals(Status.FULL, c.status());
        assertEquals(132, c.batterySide().volts(), 1);
        assertTrue(c.batterySide().amps() < 2, "takes " + c.batterySide().amps());
        ResistorDevice lamp = load(b, b, 24); // 600 W
        run(20);
        assertTrue(c.batterySide().amps() > 4.5, "a lamp is fed from the panels: " + c.batterySide().amps() + ", " + c.status());
        assertEquals(132, lamp.voltage(), 1.5);
        c.batterySide().setChargeVolts(1.2);
        grid.removeDevice(lamp.id());
        run(120);
        assertTrue(c.batterySide().floats(), "after its full charge it is let down: " + c.batterySide().amps());
        assertEquals(132, c.batterySide().volts(), 2);
    }

    @Test
    void withoutABatteryItHoldsItsVolts() {
        List<SolarPanelDevice> s = string(4, NOON);
        SolarChargerLink c = charger(s);
        ResistorDevice r = load(c.batterySide(), c.batterySide(), 60);
        double least = 1e9, most = 0;
        run(20);
        for (int i = 0; i < 200; i++) {
            grid.tick(TICK);
            least = Math.min(least, r.voltage());
            most = Math.max(most, r.voltage());
        }
        assertTrue(least > 130 && most < 133, least + " to " + most);
        r.setResistance(5); // more than the panels have
        run(20);
        assertEquals(Math.sqrt(0.97 * could(s) * 5), r.voltage(), 4);
    }

    @Test
    void aBigFieldIsCheap() {
        BatteryDevice b = battery(0.2);
        SolarChargerLink c = null;
        for (int row = 0; row < 12; row++) {
            List<SolarPanelDevice> s = string(10, NOON);
            if (c == null) {
                c = charger(s);
            } else {
                wire(s.get(0), 0, c.panelSide(), 0);
                wire(s.get(9), 1, c.panelSide(), 1);
            }
            s.get(row % 10).setShade(row % 3, 0);
        }
        wire(c.batterySide(), 0, b, 0);
        wire(c.batterySide(), 1, b, 1);
        c.batterySide().setChargeVolts(1.25);
        run(10);
        long t = System.nanoTime();
        run(20);
        double ms = (System.nanoTime() - t) / 1e6 / 400;
        System.out.println("120 panels: " + ms + " ms a tick, " + c.panelSide().watts() + " W, " + c.status());
        assertTrue(c.panelSide().watts() > 5000);
    }
}
