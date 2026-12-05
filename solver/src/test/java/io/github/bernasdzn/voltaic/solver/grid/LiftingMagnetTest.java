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
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LiftingMagnetDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import org.junit.jupiter.api.Test;

/**
 * The electro-permanent lifting magnet: a grab pulse magnetises the AlNiCo and the face holds with
 * no power, a release pulse reverses it, and the windings heat and burn out. Simulated ticks only.
 */
class LiftingMagnetTest {
    static final double DT = 0.05;
    /**
     * A pulse long enough to reverse the AlNiCo. Reversing its 0.5 Wb through 400 turns takes
     * 2 N Phi (1 - Pa/Sigma) of the order of 200 volt-seconds from the supply; the 4.8 ohm winding drops 50 to
     * 90 V of the 120 V at the 10 to 19 A the coercive field needs (the switching inductance plateau), so
     * the AlNiCo turns over in about 4 s at 120 V and the current then runs up to 26 A.
     */
    static final double PULSE = 5.0;
    static final double BLOCK_KG = 7874; // 1 m^3 of iron
    static final double BLOCK_WEIGHT = BLOCK_KG * 9.81;

    static void run(ElectricalGrid g, double seconds) {
        for (int i = 0; i < Math.round(seconds / DT); i++) {
            g.tick(DT);
            assertTrue(g.networks().stream().allMatch(n -> n.lastResult().ok()), "solver ok");
        }
    }

    private record Rig(ElectricalGrid g, BatteryDevice bat, SwitchDevice grab, SwitchDevice release,
                       LiftingMagnetDevice mag) {
        void pulse(SwitchDevice sw, double seconds) {
            sw.setClosed(true);
            run(g, seconds);
            sw.setClosed(false);
        }
    }

    /** A 120 V battery feeding the grab and release windings through two push buttons. */
    private static Rig rig() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 10_000, 0.01, 1);
        SwitchDevice grab = new SwitchDevice(2, false, true);
        SwitchDevice release = new SwitchDevice(3, false, true);
        LiftingMagnetDevice mag = new LiftingMagnetDevice(4);
        g.addDevice(bat);
        g.addDevice(grab);
        g.addDevice(release);
        g.addDevice(mag);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 1);
        g.connectPorts(1, 0, 3, 0, Wire.Gauge.HEAVY, 1);
        g.connectPorts(2, 1, 4, 0, Wire.Gauge.HEAVY, 1);
        g.connectPorts(3, 1, 4, 1, Wire.Gauge.HEAVY, 1);
        mag.setLoad(0, 1); // a block lying on the face
        return new Rig(g, bat, grab, release, mag);
    }

    private static Rig held() {
        Rig r = rig();
        r.pulse(r.grab(), PULSE);
        run(r.g(), 2);
        return r;
    }

    @Test
    void startsReleasedAndDoesNotHoldTheBlock() {
        Rig r = rig();
        run(r.g(), 1);
        assertEquals(-1, r.mag().magnetisation(), 0.01);
        assertTrue(r.mag().loadForce() < 100, "released pull " + r.mag().loadForce());
        assertFalse(r.mag().holdsLoad(BLOCK_KG));
        assertTrue(r.mag().faceField() < 0.01, "face " + r.mag().faceField());
    }

    @Test
    void aGrabPulseMagnetisesAndHoldsWithoutPower() {
        Rig r = rig();
        double peak = 0;
        r.grab().setClosed(true);
        for (int i = 0; i < Math.round(PULSE / DT); i++) {
            r.g().tick(DT);
            peak = Math.max(peak, r.mag().grabCurrent());
        }
        r.grab().setClosed(false);
        System.out.println("grab pulse: peak current " + peak + " A, m " + r.mag().magnetisation());
        assertTrue(peak > 20 && peak < 30, "pulse current " + peak);
        assertTrue(r.mag().magnetisation() > 0.9, "m " + r.mag().magnetisation());
        run(r.g(), 0.5);
        double f0 = r.mag().loadForce();
        assertTrue(r.mag().holdsLoad(BLOCK_KG), "force " + f0);
        assertTrue(f0 > 2 * BLOCK_WEIGHT, "wide margin: " + f0 / 9.81 + " kg");
        // no power: a long time later with both windings dead it still holds
        run(r.g(), 20);
        assertEquals(0, r.mag().grabCurrent(), 0.01);
        assertEquals(0, r.mag().releaseCurrent(), 0.01);
        System.out.println("held force at contact " + r.mag().loadForce() + " N = " + r.mag().loadForce() / 9.81 / 1000 + " t, m "
            + r.mag().magnetisation());
        assertTrue(r.mag().holdsLoad(BLOCK_KG));
        assertEquals(f0, r.mag().loadForce(), 0.03 * f0);
    }

    @Test
    void aSingleTickPulseDoesNotReachFullMagnetisation() {
        Rig r = rig();
        r.pulse(r.grab(), DT);
        run(r.g(), 3);
        double partial = r.mag().magnetisation();
        Rig full = held();
        System.out.println("one tick pulse: m " + partial + " (full pulse " + full.mag().magnetisation() + ")");
        assertTrue(partial < full.mag().magnetisation() - 0.5, "partial " + partial);
        assertFalse(r.mag().holdsLoad(BLOCK_KG));
    }

    @Test
    void aReleasePulseLetsGo() {
        Rig r = held();
        assertTrue(r.mag().holdsLoad(BLOCK_KG));
        r.pulse(r.release(), PULSE);
        run(r.g(), 2);
        System.out.println("released: m " + r.mag().magnetisation() + ", force " + r.mag().loadForce() + " N");
        assertTrue(r.mag().magnetisation() < -0.95, "m " + r.mag().magnetisation());
        assertTrue(r.mag().loadForce() < 0.01 * BLOCK_WEIGHT, "force " + r.mag().loadForce());
        assertFalse(r.mag().holdsLoad(BLOCK_KG));
        // and it grabs again
        r.pulse(r.grab(), PULSE);
        run(r.g(), 2);
        assertTrue(r.mag().holdsLoad(BLOCK_KG));
    }

    /**
     * Lifting the block away is what a real AlNiCo keeper effect looks like: the NdFeB's field across the
     * AlNiCo grows as the face opens (F = flux / permeance), passes the coercive field within a millimetre
     * or so, and the AlNiCo turns back until the field it sees is below Hc. So the held pull at a gap is the
     * steady state of a magnet that has had time to settle there, and it falls steeply.
     */
    @Test
    void pullFallsWithTheGap() {
        double[] gaps = {0, 0.001, 0.005, 0.02, 0.05};
        double prev = Double.MAX_VALUE;
        StringBuilder sb = new StringBuilder();
        for (double gap : gaps) {
            Rig r = held();
            r.mag().setLoad(gap, 1);
            run(r.g(), 5);
            double f = r.mag().loadForce();
            sb.append(String.format(" %.0f mm: %.0f N (%.2f t, m %.3f);", gap * 1000, f, f / 9.81 / 1000,
                r.mag().magnetisation()));
            assertTrue(f < prev, "monotonic at gap " + gap + ": " + f + " vs " + prev);
            prev = f;
            if (gap == 0 || gap == 0.001) {
                assertTrue(r.mag().holdsLoad(BLOCK_KG), "holds at " + gap + ": " + f);
            }
            if (gap >= 0.005) {
                assertFalse(r.mag().holdsLoad(BLOCK_KG), "no hold at " + gap + ": " + f);
            }
        }
        System.out.println("pull by gap:" + sb);
    }

    @Test
    void liftingTheLoadOffDoesNotDemagnetise() {
        Rig r = held();
        r.mag().setLoad(0, 0); // block lifted away: bare face
        run(r.g(), 5);
        System.out.println("bare face: m " + r.mag().magnetisation() + ", faceField " + r.mag().faceField());
        assertTrue(r.mag().magnetisation() > 0.95, "m " + r.mag().magnetisation());
        r.mag().setLoad(0, 1);
        run(r.g(), 1);
        assertTrue(r.mag().holdsLoad(BLOCK_KG), "force " + r.mag().loadForce());
    }

    @Test
    void faceFieldOfAGrabbingMagnetWithNoLoad() {
        LiftingMagnetDevice mag = new LiftingMagnetDevice(1);
        mag.restore(1, 20, false);
        mag.setLoad(1, 0);
        ElectricalGrid g = new ElectricalGrid();
        g.addDevice(mag);
        run(g, 1);
        System.out.println("bare face m=+1: faceField " + mag.faceField() + " T, m " + mag.magnetisation());
        assertTrue(mag.faceField() > 0.01);
        assertTrue(mag.magnetisation() > 0.95);
    }

    @Test
    void openingASwitchMidPulseClampsTheKick() {
        Rig r = rig();
        r.grab().setClosed(true);
        run(r.g(), 0.3);
        double i0 = r.mag().grabCurrent();
        assertTrue(i0 > 2, "mid pulse " + i0);
        r.grab().setClosed(false);
        double peak = 0;
        for (int i = 0; i < 40; i++) {
            r.g().tick(DT);
            peak = Math.max(peak, r.mag().peakVoltage());
            assertTrue(r.g().networks().stream().allMatch(n -> n.lastResult().ok()), "solver ok");
        }
        System.out.println("switch-off at " + i0 + " A: peak winding voltage " + peak + " V");
        assertTrue(peak > 100 && peak < 800, "clamp " + peak);
        assertTrue(Math.abs(r.mag().grabCurrent()) < 0.5);
    }

    @Test
    void aSwitchHeldClosedHeatsTheCoilAndEventuallyBurnsIt() {
        Rig r = held();
        double m = r.mag().magnetisation();
        r.grab().setClosed(true);
        run(r.g(), 20);
        double t = r.mag().temperature();
        System.out.println("held on 20 s: " + t + " C, current " + r.mag().grabCurrent());
        assertTrue(t > LiftingMagnetDevice.AMBIENT + 5, "heating " + t);
        assertTrue(t < 60, "slow: " + t);
        assertFalse(r.mag().isBurnt());
        // 25 A through 4.8 ohm is 3 kW: ten more minutes (analytic step) passes 200 C
        r.mag().advanceThermal(3000, 600);
        assertTrue(r.mag().temperature() > 200);
        assertTrue(r.mag().isBurnt());
        run(r.g(), 2);
        assertEquals(0, r.mag().grabCurrent(), 1e-3, "burnt open");
        assertEquals(m, r.mag().magnetisation(), 0.05, "still magnetised");
        assertTrue(r.mag().holdsLoad(BLOCK_KG), "still holds");

        r.grab().setClosed(false);
        r.pulse(r.release(), 1);
        run(r.g(), 1);
        assertEquals(m, r.mag().magnetisation(), 0.05, "pulses no longer change it");
        assertTrue(r.mag().holdsLoad(BLOCK_KG));

        r.mag().repair();
        assertFalse(r.mag().isBurnt());
        r.pulse(r.release(), PULSE);
        run(r.g(), 1);
        assertTrue(r.mag().magnetisation() < -0.9, "works again");
    }

    @Test
    void thermalStepIsExact() {
        double t = LiftingMagnetDevice.AMBIENT;
        for (int i = 0; i < 1000; i++) {
            t = LiftingMagnetDevice.thermalStep(t, 100, 100);
        }
        assertEquals(LiftingMagnetDevice.AMBIENT + 100 * LiftingMagnetDevice.R_TH, t, 0.01);
        assertEquals(LiftingMagnetDevice.thermalStep(20, 100, 100),
            LiftingMagnetDevice.thermalStep(LiftingMagnetDevice.thermalStep(20, 100, 40), 100, 60), 1e-9);
    }

    @Test
    void aRebuildMidPulseKeepsMagnetisationAndCurrent() {
        Rig r = rig();
        r.grab().setClosed(true);
        run(r.g(), 0.3);
        double m = r.mag().magnetisation();
        double i = r.mag().grabCurrent();
        assertTrue(i > 2 && m > -1, "mid pulse " + i + " " + m);
        r.g().addDevice(new ResistorDevice(9, 1e6));
        r.g().connectPorts(1, 0, 9, 0, Wire.Gauge.LIGHT, 1);
        r.g().tick(DT);
        assertTrue(r.mag().grabCurrent() > i, "current keeps rising: " + r.mag().grabCurrent() + " vs " + i);
        assertTrue(r.mag().grabCurrent() < i * 1.5);
        assertTrue(r.mag().magnetisation() >= m - 1e-6, "m " + r.mag().magnetisation() + " vs " + m);
        run(r.g(), PULSE);
        r.grab().setClosed(false);
        run(r.g(), 1);
        assertTrue(r.mag().magnetisation() > 0.9);
    }

    @Test
    void restoredMagnetHoldsOnTheFirstTick() {
        ElectricalGrid g = new ElectricalGrid();
        LiftingMagnetDevice mag = new LiftingMagnetDevice(1);
        mag.restore(1, 35, false);
        mag.setLoad(0, 1);
        g.addDevice(mag);
        g.tick(DT);
        assertTrue(mag.magnetisation() > 0.9, "m " + mag.magnetisation());
        assertTrue(mag.holdsLoad(BLOCK_KG), "force " + mag.loadForce());
        assertEquals(35, mag.temperature(), 1);
        assertFalse(mag.isBurnt());
    }
}
