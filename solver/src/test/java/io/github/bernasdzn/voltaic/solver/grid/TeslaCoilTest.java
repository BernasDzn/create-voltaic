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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ReceivingCoilDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.rf.CoupledCoils;
import io.github.bernasdzn.voltaic.solver.tesla.Burst;
import io.github.bernasdzn.voltaic.solver.tesla.Catcher;
import io.github.bernasdzn.voltaic.solver.tesla.Channel;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import org.junit.jupiter.api.Test;

/** A Tesla coil: its two circuits, its sparks, and a second coil that catches what it sends. */
class TeslaCoilTest {
    private static final double TICK = 0.05;

    private final ElectricalGrid grid = new ElectricalGrid();
    private final TeslaCoilDevice coil = new TeslaCoilDevice(2);

    private void supply(double rpm) {
        AlternatorDevice alt = new AlternatorDevice(1, 240, 25_000, 128, 50);
        alt.setRpm(128);
        grid.addDevice(alt);
        grid.addDevice(coil);
        join(alt, coil);
        coil.setTower(3, true, true);
        coil.setTurns(TeslaCoilDevice.matchingTurns(3, true) + 0.4);
        coil.setEarthOhms(20);
        coil.setRpm(rpm);
    }

    private void join(Device a, Device b) {
        grid.connect(a.terminal(0), b.terminal(0), Wire.Gauge.HEAVY, 3);
        grid.connect(a.terminal(1), b.terminal(1), Wire.Gauge.HEAVY, 3);
    }

    private double[] meanOver(int ticks) {
        double w = 0, l = 0, top = 0, n = 0;
        for (int k = 0; k < ticks; k++) {
            grid.tick(TICK);
            w += coil.watts() / ticks;
            l += coil.sparkLength() / ticks;
            top += coil.topVolts() / ticks;
            n += coil.bangs() / (ticks * TICK);
        }
        return new double[] {w, l, top, n};
    }

    private void run(double seconds) {
        for (int k = 0; k < Math.round(seconds / TICK); k++) {
            grid.tick(TICK);
        }
    }

    /** The two coils of a burst against the same circuit made of the mod's ordinary elements, sparks and arc left out. */
    @Test
    void ringsAsTheCircuitDoes() {
        double r2 = 200, v0 = 20e3;
        Burst.Coil c = TeslaCoilDevice.coilOf(6, 3, true, false, r2 - CoilShape.windingOhms(3, CoilShape.windingHertz(3, true)));
        Circuit circuit = new Circuit();
        circuit.setIntegration(Circuit.Integration.TRAPEZOIDAL);
        int a = circuit.addNode(), b = circuit.addNode(), top = circuit.addNode(), foot = circuit.addNode();
        circuit.add(new Capacitor(a, 0, c.c1(), v0, true));
        circuit.add(new Resistor(a, b, 0.06 + 4 / Math.PI * 120 / 700));
        circuit.add(new CoupledCoils(b, 0, top, foot, c.l1(), c.l2(), c.coupling()));
        circuit.add(new Resistor(foot, 0, r2));
        circuit.add(new Capacitor(top, 0, c.c2(), 0, true));
        double most = 0, dt = 1 / c.windingHertz() / 200;
        for (int k = 0; k < 200 * 8; k++) {
            circuit.step(dt);
            most = Math.max(most, Math.abs(circuit.nodeVoltage(top)));
        }
        Burst.Outcome o = Burst.fire(c, v0, 4e-4, new Channel(), null);
        // (the arc's constant 120 V stand there as the resistance that takes as much of 700 A)
        assertEquals(most, o.peak(), 0.03 * most);
        assertTrue(o.peak() < Math.sqrt(c.c1() / c.c2()) * v0, "more than all the energy there is");
    }

    @Test
    void energyIsKept() {
        for (int blocks = 1; blocks <= CoilShape.MOST_BLOCKS; blocks++) {
            Burst.Coil c = TeslaCoilDevice.coilOf(TeslaCoilDevice.matchingTurns(blocks, true), blocks, true, true, 20);
            Channel ch = new Channel();
            for (int k = 0; k < 50; k++) {
                Burst.Outcome o = Burst.fire(c, 21e3, 4e-4, ch, k % 2 == 0 ? null : new Burst.Target(1.5, 1000));
                double in = c.c1() * (21e3 * 21e3 - o.left() * o.left()) / 2, out = o.air() + o.target() + o.tank();
                assertTrue(out < 1.02 * in && out > 0.7 * in, blocks + " blocks: " + out + " J of " + in);
                ch.rest(0.005);
            }
        }
    }

    /** Coil builders find that sparks are 1.7 inches times the root of the watts long (Freau). */
    @Test
    void sparksAreAsLongAsMeasured() {
        supply(64);
        run(3);
        for (double rpm : new double[] {64, 128, 256}) {
            coil.setRpm(rpm);
            run(2);
            double[] m = meanOver(40);
            double measured = 1.7 * 0.0254 * Math.sqrt(m[0]);
            assertEquals(measured, m[1], 0.35 * measured, rpm + " RPM, " + m[0] + " W");
            assertEquals(TeslaCoilDevice.bangsPerSecond(rpm), m[3], 2);
        }
    }

    @Test
    void morePowerWithMoreSpeed() {
        supply(32);
        run(3);
        double slow = meanOver(40)[0];
        coil.setRpm(128);
        run(2);
        double fast = meanOver(40)[0];
        assertEquals(4, fast / slow, 0.8);
        coil.setRpm(0);
        run(1);
        assertTrue(meanOver(20)[0] < 5);
        assertEquals(0, coil.bangs());
    }

    @Test
    void hasToBeTuned() {
        supply(128);
        run(4);
        double tuned = meanOver(20)[1];
        coil.setTurns(coil.turns() + 3);
        run(2);
        assertTrue(meanOver(20)[1] < 0.4 * tuned);
        coil.setTurns(coil.turns() - 5);
        run(2);
        assertTrue(meanOver(20)[1] < 0.6 * tuned);
    }

    @Test
    void wantsAnEarth() {
        supply(128);
        run(4);
        double earthed = meanOver(20)[1];
        coil.setEarthOhms(TeslaCoilDevice.UNEARTHED_OHMS);
        run(2);
        assertTrue(meanOver(20)[1] < 0.6 * earthed);
    }

    @Test
    void aSmoothTopKeepsItsSparks() {
        supply(128);
        coil.setTower(3, true, false);
        run(4);
        double[] m = meanOver(20);
        assertEquals(0, m[1]);
        assertTrue(m[2] > 400e3, "only " + m[2] + " V on top");
        assertEquals(0, coil.airWatts());
    }

    @Test
    void hitsWhatIsNear() {
        supply(128);
        coil.setTarget(new Burst.Target(2, 1200));
        run(4);
        assertTrue(coil.hits() > 0.8 * coil.bangs());
        assertTrue(coil.struckJoules() > 1);
        coil.setTarget(new Burst.Target(8, 1200));
        run(1);
        assertEquals(0, coil.hits());
        assertEquals(0, coil.struckJoules());
    }

    @Test
    void needsAlternatingCurrent() {
        BatteryDevice battery = new BatteryDevice(1, 240, 100, 0.5, 0.8);
        grid.addDevice(battery);
        grid.addDevice(coil);
        join(battery, coil);
        coil.setTower(3, true, true);
        coil.setRpm(128);
        run(2);
        assertTrue(coil.saturation() > 1.5);
    }

    /** A second coil {@code apart} metres away with {@code ohms} on it; returns {watts it gives, watts the sender takes}. */
    private double[] send(double apart, int blocks, double ohms, boolean point, int ratio) {
        supply(64);
        coil.setTower(3, true, point);
        coil.setTurns(TeslaCoilDevice.matchingTurns(3, true));
        ReceivingCoilDevice other = new ReceivingCoilDevice(3);
        ResistorDevice r = new ResistorDevice(4, ohms);
        grid.addDevice(other);
        grid.addDevice(r);
        join(other, r);
        other.setTower(blocks, true);
        other.setEarthOhms(20);
        other.setRatio(ratio);
        double out = 0, in = 0;
        for (int k = 0; k < 160; k++) {
            Catcher c = other.catcher(coil.coil().c2(), CoilShape.topHeight(3), CoilShape.topHeight(blocks), apart);
            coil.setCatchers(c);
            grid.tick(TICK);
            other.caught(c);
            if (k >= 120) {
                out += other.watts() / 40;
                in += coil.watts() / 40;
            }
        }
        return new double[] {out, in, other.volts()};
    }

    @Test
    void sendsPowerThroughTheAir() {
        double[] p = send(10, 3, 144, false, ReceivingCoilDevice.USUAL_RATIO);
        assertTrue(p[0] > 60 && p[2] < 1.1 * Catcher.FULL_VOLTS, p[0] + " W at " + p[2] + " V of " + p[1] + " W");
    }

    @Test
    void anotherHeightHearsNothing() {
        double tuned = send(10, 3, 12, false, ReceivingCoilDevice.USUAL_RATIO)[0];
        double other = new TeslaCoilTest().send(10, 5, 12, false, ReceivingCoilDevice.USUAL_RATIO)[0];
        assertTrue(other < 0.1 * tuned, other + " W, tuned " + tuned + " W");
    }
}
