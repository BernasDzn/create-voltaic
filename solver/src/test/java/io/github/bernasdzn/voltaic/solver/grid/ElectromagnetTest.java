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

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import org.junit.jupiter.api.Test;

/** The lifting electromagnet: inductance, saturation, force, switch-off kick, heat. */
class ElectromagnetTest {
    static final double DT = 0.05;
    static final double BLOCK_WEIGHT = 7874 * 9.81;

    static void run(ElectricalGrid g, double seconds) {
        for (int i = 0; i < Math.round(seconds / DT); i++) {
            g.tick(DT);
        }
    }

    private record Rig(ElectricalGrid g, BatteryDevice bat, SwitchDevice sw, ElectromagnetDevice mag) {}

    private static Rig rig(double volts) {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, volts, 10_000, 0.01, 1);
        SwitchDevice sw = new SwitchDevice(2, false, true);
        ElectromagnetDevice mag = new ElectromagnetDevice(3);
        g.addDevice(bat);
        g.addDevice(sw);
        g.addDevice(mag);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 1);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.HEAVY, 1);
        return new Rig(g, bat, sw, mag);
    }

    private static Rig steady(double volts, double gap, double fill, double seconds) {
        Rig r = rig(volts);
        r.mag().setLoad(gap, fill);
        r.sw().setClosed(true);
        run(r.g(), seconds);
        return r;
    }

    @Test
    void noLoadCurrentAndFaceField() {
        Rig r = steady(120, 1, 0, 10);
        assertEquals(120 / 4.4, r.mag().current(), 3);
        assertTrue(r.mag().faceField() > 0.2 && r.mag().faceField() < 0.4, "face " + r.mag().faceField());
        assertTrue(r.mag().loadForce() < 1, "no iron, no pull");
    }

    @Test
    void ironAtContactIsSlowThenSaturatesAndHolds() {
        Rig none = steady(120, 1, 0, 1);
        Rig r = rig(120);
        r.mag().setLoad(0, 1);
        r.sw().setClosed(true);
        run(r.g(), 1);
        double at1 = r.mag().current();
        assertTrue(at1 < 0.5 * none.mag().current(), "lags: " + at1 + " vs " + none.mag().current());
        double tSat = -1;
        for (int i = 0; i < 400; i++) {
            r.g().tick(DT);
            if (tSat < 0 && r.mag().saturation() > 1) {
                tSat = 1 + (i + 1) * DT;
            }
        }
        assertTrue(tSat > 0 && tSat < 10, "saturates in seconds: " + tSat);
        assertEquals(120 / 4.4, r.mag().current(), 3);
        assertTrue(r.mag().loadForce() > 3 * BLOCK_WEIGHT);
        assertTrue(r.mag().holdsLoad(7874));

        Rig far = steady(120, 0.05, 1, 40);
        assertTrue(far.mag().loadForce() < 0.25 * r.mag().loadForce());
        assertFalse(far.mag().holdsLoad(7874));
    }

    @Test
    void forceGrowsWithCurrent() {
        Rig lo = steady(60, 0.03, 1, 30);
        Rig hi = steady(120, 0.03, 1, 30);
        double ratio = hi.mag().loadForce() / lo.mag().loadForce();
        assertTrue(ratio > 3 && ratio < 4.5, "ratio " + ratio);
    }

    @Test
    void loadArrivingWhileEnergisedDipsTheCurrent() {
        Rig r = steady(120, 1, 0, 5);
        double before = r.mag().current();
        r.mag().setLoad(0, 1);
        r.g().tick(DT);
        double dip = r.mag().current();
        run(r.g(), 20);
        assertTrue(dip < 0.5 * before, "dip " + dip);
        assertTrue(r.mag().current() > 2 * dip, "recovers " + r.mag().current());
    }

    @Test
    void switchOffClampsTheKick() {
        Rig r = steady(120, 0, 1, 25);
        double i0 = r.mag().current();
        assertTrue(i0 > 20, "i0 " + i0);
        r.sw().setClosed(false);
        double peak = 0;
        for (int i = 0; i < 100; i++) {
            r.g().tick(DT);
            peak = Math.max(peak, r.mag().peakVoltage());
            assertTrue(r.g().networks().stream().allMatch(n -> n.lastResult().ok()), "solver ok");
        }
        assertTrue(peak > 150 && peak < 1000, "clamp " + peak);
        assertTrue(Math.abs(r.mag().current()) < 0.5);
        assertTrue(Math.abs(r.mag().flux()) < 30, "flux " + r.mag().flux());
    }

    @Test
    void alternatingCurrentIsHeldBackByTheInductance() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice src = new SignalSourceDevice(1, Waveform.sineRms(120, 60, 0), 0.05,
            io.github.bernasdzn.voltaic.solver.grid.Device.Domain.ANY);
        ElectromagnetDevice mag = new ElectromagnetDevice(2);
        g.addDevice(src);
        g.addDevice(mag);
        g.connect(src.terminal(0), mag.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(src.terminal(1), mag.terminal(1), Wire.Gauge.HEAVY, 1);
        run(g, 3);
        assertTrue(mag.current() < 0.2 * 120 / 4.4, "reactance: " + mag.current());
        assertTrue(mag.current() > 0.01);
        assertTrue(mag.faceField() > 0 && mag.faceField() < 0.05, "rms field " + mag.faceField());
    }

    @Test
    void heatingBurnsTheCoilOut() {
        Rig r = steady(120, 1, 0, 2);
        double t = ElectromagnetDevice.AMBIENT;
        for (int i = 0; i < 24 * 3600 / 10; i++) {
            t = ElectromagnetDevice.thermalStep(t, 2400, 10);
        }
        assertTrue(t > 90 && t < 105, "rated steady " + t);
        r.mag().advanceThermal(2400, 24 * 3600);
        assertFalse(r.mag().isBurnt());
        assertTrue(r.mag().temperature() < 200);

        r.mag().advanceThermal(9600, 8 * 3600);
        assertTrue(r.mag().temperature() > 200);
        assertTrue(r.mag().isBurnt());
        run(r.g(), 2);
        assertEquals(0, r.mag().current(), 1e-6);
        assertEquals(0, r.bat().current(), 0.01, "only varistor leakage");

        r.mag().repair();
        assertFalse(r.mag().isBurnt());
        run(r.g(), 10);
        assertTrue(r.mag().current() > 5);
    }

    @Test
    void rebuildKeepsTheFlux() {
        Rig r = steady(120, 0, 1, 3);
        double flux = r.mag().flux();
        double i = r.mag().current();
        assertTrue(flux > 100);
        r.g().addDevice(new ResistorDevice(9, 1e6));
        r.g().connectPorts(1, 0, 9, 0, Wire.Gauge.LIGHT, 1);
        r.g().tick(DT);
        assertTrue(r.mag().flux() > flux, "continues rising");
        assertEquals(i, r.mag().current(), 0.2 * i);
    }

    @Test
    void fringeFieldHelpers() {
        double b = 0.27;
        double near = ElectromagnetDevice.liftRatio(b, 0.2, 1);
        double far = ElectromagnetDevice.liftRatio(b, 0.6, 1);
        assertTrue(near > 1);
        assertTrue(far < 0.2);
        assertEquals(0.5 * ElectromagnetDevice.liftRatio(b, 0.2, 1), ElectromagnetDevice.liftRatio(b, 0.2, 0.5), 1e-9);
        assertEquals(b, ElectromagnetDevice.fieldAt(b, 0), 1e-12);
        assertEquals(0, ElectromagnetDevice.gradientAt(b, 0), 1e-12);
        double hematite = ElectromagnetDevice.weakLiftRatio(b, 0.1, 0.005, 5300);
        double magnetite = ElectromagnetDevice.weakLiftRatio(b, 0.1, 3, 5200);
        assertTrue(hematite < 0.01 * magnetite);
    }
}
