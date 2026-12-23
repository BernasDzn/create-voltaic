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
package io.github.bernasdzn.voltaic.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Battery;
import io.github.bernasdzn.voltaic.solver.element.CurrentSource;
import io.github.bernasdzn.voltaic.solver.element.DcMachine;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Fuse;
import io.github.bernasdzn.voltaic.solver.element.Lamp;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import org.junit.jupiter.api.Test;

class ElementTest {
    static final double DT = 0.05;
    static final int G = Circuit.GROUND;

    @Test
    void diodeForwardBiasMatchesShockley() {
        Circuit c = new Circuit();
        int top = c.addNode(), a = c.addNode();
        c.add(new VoltageSource(G, top, 5));
        Resistor r = c.add(new Resistor(top, a, 100));
        Diode d = c.add(new Diode(a, G, 1e-14, 1, 0));
        StepResult res = c.step(DT);
        assertTrue(res.ok(), "converged in " + res.iterations());
        double vd = d.voltageDiff();
        double i = r.current();
        // KCL and the diode equation must both hold
        // (to Newton's tolerance of 10 mV on the junction voltage)
        assertEquals(i, 1e-14 * (Math.exp(vd / Diode.VT) - 1), i * 0.02);
        assertEquals(5, vd + i * 100, 1e-6);
        // independent reference: solve 5 = Vd + 100 * Is * (exp(Vd/Vt) - 1) by bisection
        double lo = 0, hi = 1;
        for (int k = 0; k < 100; k++) {
            double mid = (lo + hi) / 2;
            if (mid + 100 * 1e-14 * (Math.exp(mid / Diode.VT) - 1) > 5) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        assertEquals(lo, vd, 1e-3);
    }

    @Test
    void diodeBlocksReverse() {
        Circuit c = new Circuit();
        int top = c.addNode(), a = c.addNode();
        c.add(new VoltageSource(G, top, -5));
        Resistor r = c.add(new Resistor(top, a, 100));
        c.add(Diode.rectifier(a, G));
        assertTrue(c.step(DT).ok());
        assertTrue(Math.abs(r.current()) < 1e-6);
    }

    @Test
    void zenerRegulates() {
        Circuit c = new Circuit();
        int top = c.addNode(), k = c.addNode();
        c.add(new VoltageSource(G, top, 12));
        c.add(new Resistor(top, k, 500));
        Diode z = c.add(new Diode(G, k, 1e-14, 1, 5.6)); // reverse biased
        assertTrue(c.step(DT).ok());
        assertEquals(-5.6, z.voltageDiff(), 0.15);
    }

    @Test
    void rectifierRecoversAfterSourceFlip() {
        Circuit c = new Circuit();
        int top = c.addNode(), a = c.addNode();
        VoltageSource src = c.add(new VoltageSource(G, top, 10));
        c.add(Diode.rectifier(a, G));
        Resistor r = c.add(new Resistor(top, a, 10));
        for (int i = 0; i < 20; i++) {
            src.setVoltage(i % 2 == 0 ? 10 : -10);
            assertTrue(c.step(DT).ok());
            if (i % 2 == 1) {
                assertTrue(Math.abs(r.current()) < 1e-6);
            } else {
                assertTrue(r.current() > 0.9);
            }
        }
    }

    @Test
    void fuseBlowsOnShortAndCanBeReplaced() {
        Circuit c = new Circuit();
        int top = c.addNode(), mid = c.addNode();
        c.add(new VoltageSource(G, top, 12));
        Fuse f = c.add(new Fuse(top, mid, 10));
        Switch shorting = c.add(new Switch(mid, G, false));
        c.add(new Resistor(mid, G, 2)); // 6 A load, within rating
        for (int i = 0; i < 100; i++) {
            c.step(DT);
        }
        assertFalse(f.isBlown());
        shorting.setClosed(true);
        c.step(DT);
        assertTrue(f.isBlown(), "a dead short blows the fuse within one tick");
        c.step(DT);
        assertTrue(Math.abs(f.current()) < 1e-6);
        shorting.setClosed(false);
        f.replace();
        c.step(DT);
        assertEquals(6, f.current(), 0.01);
    }

    @Test
    void fuseTakesTimeAtModerateOverload() {
        Circuit c = new Circuit();
        int top = c.addNode();
        c.add(new VoltageSource(G, top, 20));
        Fuse f = c.add(new Fuse(top, G, 10, 1, 100)); // 20 A through 1 ohm = 2x rating
        int ticks = 0;
        while (!f.isBlown() && ticks < 100) {
            c.step(DT);
            ticks++;
        }
        // (20^2 - 10^2) * t = 100 -> t = 1/3 s -> 7 ticks
        assertEquals(7, ticks);
    }

    @Test
    void lampWarmsUpWithInrush() {
        Circuit c = new Circuit();
        int top = c.addNode();
        c.add(new VoltageSource(G, top, 120));
        Lamp lamp = c.add(new Lamp(top, G, 120, 60));
        c.step(DT);
        double inrush = lamp.current();
        for (int i = 0; i < 40; i++) {
            assertTrue(c.step(DT).ok());
        }
        double running = lamp.current();
        assertEquals(0.5, running, 0.01, "60 W at 120 V");
        assertTrue(inrush > 3 * running, "cold filament draws inrush, got " + inrush);
        assertEquals(1.0, lamp.brightness(), 0.02);
        assertEquals(Lamp.RATED_FILAMENT_K, lamp.temperature(), 20);
    }

    @Test
    void lampDimsWhenVoltageSags() {
        Circuit c = new Circuit();
        int top = c.addNode();
        VoltageSource src = c.add(new VoltageSource(G, top, 120));
        Lamp lamp = c.add(new Lamp(top, G, 120, 60));
        for (int i = 0; i < 40; i++) {
            c.step(DT);
        }
        src.setVoltage(90);
        for (int i = 0; i < 40; i++) {
            c.step(DT);
        }
        double b = lamp.brightness();
        assertTrue(b > 0.2 && b < 0.6, "about (90/120)^3.4 = 0.38, got " + b);
    }

    @Test
    void aFlatBatteryGivesNoMoreThanItHeld() {
        Circuit c = new Circuit();
        int pos = c.addNode();
        Battery bat = c.add(new Battery(G, pos, 12, 1, 0.05, 0.3));
        Resistor load = c.add(new Resistor(pos, G, 1.2));
        double joules = 0;
        for (int i = 0; i < 30 * 60 * 20; i++) { // it held under two minutes' worth
            c.step(DT);
            joules += load.current() * load.current() * load.resistance() * DT;
        }
        assertTrue(joules < 0.3 * 3600 * 12.6, "gave " + joules + " J");
        assertTrue(joules > 0.85 * 0.3 * 3600 * 11.7, "but most of what it held: " + joules + " J");
        assertTrue(load.current() < 0.05, "and is dead: " + load.current() + " A");
        assertTrue(bat.resistance() > 10 * 0.05);
        // a charger brings it back, gently at first
        int chg = c.addNode();
        c.add(new VoltageSource(G, chg, 14.4));
        c.add(new Resistor(chg, pos, 0.1));
        load.setResistance(1e6);
        c.step(DT);
        assertTrue(-bat.current() < 20, "first charge " + -bat.current() + " A");
        for (int i = 0; i < 10 * 60 * 20; i++) {
            c.step(DT);
        }
        assertTrue(bat.stateOfCharge() > 0.5, "recharged to " + bat.stateOfCharge());
        assertEquals(0.05, bat.resistance(), 0.001);
    }

    @Test
    void aWireResistsMoreAsItWarms() {
        Circuit c = new Circuit();
        int top = c.addNode();
        c.add(new CurrentSource(G, top, Wire.Gauge.LIGHT.ampacity));
        Wire w = c.add(new Wire(top, G, Wire.Gauge.LIGHT, 100));
        double cold = w.resistance();
        for (int i = 0; i < 20 * 600; i++) {
            c.step(DT);
            w.followTemperature();
        }
        double rise = Wire.Gauge.LIGHT.maxTemperatureC - Wire.AMBIENT_C;
        assertEquals(Wire.Gauge.LIGHT.maxTemperatureC, w.temperatureC(), 1, "at its ampacity");
        assertEquals(cold * (1 + 0.00393 * rise), w.resistance(), 0.025 * cold);
        w.setTemperatureC(Wire.AMBIENT_C);
        assertEquals(cold, w.resistance(), 1e-9);
    }

    @Test
    void batteryDischargesAndRecharges() {
        Circuit c = new Circuit();
        int pos = c.addNode();
        Battery bat = c.add(new Battery(G, pos, 12, 1, 0.05, 1.0));
        Resistor load = c.add(new Resistor(pos, G, 1.2));
        c.step(DT);
        assertTrue(bat.current() > 9, "about 10 A discharge");
        assertEquals(bat.terminalVoltage(), c.nodeVoltage(pos), 1e-9);
        assertTrue(bat.terminalVoltage() < bat.openCircuitVoltage());
        // 1 Ah at ~10 A lasts ~6 minutes; run 3 minutes
        for (int i = 0; i < 3 * 60 * 20; i++) {
            c.step(DT);
        }
        assertEquals(0.5, bat.stateOfCharge(), 0.06);
        load.setResistance(1e6);
        double before = bat.stateOfCharge();
        // now charge it from a 14.4 V source through 0.1 ohm
        int chg = c.addNode();
        c.add(new VoltageSource(G, chg, 14.4));
        c.add(new Resistor(chg, pos, 0.1));
        for (int i = 0; i < 20 * 60; i++) {
            c.step(DT);
        }
        assertTrue(bat.current() < 0, "charging current is negative");
        assertTrue(bat.stateOfCharge() > before);
    }

    @Test
    void dcMotorStallAndNoLoadSpeed() {
        Circuit c = new Circuit();
        int pos = c.addNode();
        c.add(new VoltageSource(G, pos, 24));
        DcMachine m = c.add(new DcMachine(pos, G, 0.5, 0.1));
        // stalled: I = V / R, torque = k I
        c.step(DT);
        assertEquals(48, m.current(), 1e-6);
        assertEquals(4.8, m.torque(), 1e-6);
        // at no-load speed the back-EMF cancels the supply
        m.setAngularVelocity(240);
        c.step(DT);
        assertEquals(0, m.current(), 1e-6);
        // above it, the machine regenerates and brakes the shaft
        m.setAngularVelocity(300);
        c.step(DT);
        assertTrue(m.current() < 0);
        assertTrue(m.torque() < 0);
        assertTrue(m.mechanicalPower() < 0);
    }

    @Test
    void dynamoLightsLampAndFeelsTheLoad() {
        Circuit c = new Circuit();
        int pos = c.addNode();
        DcMachine dynamo = c.add(DcMachine.fromRating(pos, G, 120, 256, 10, 0.05));
        Lamp lamp = c.add(new Lamp(pos, G, 120, 60));
        dynamo.setRpm(256);
        for (int i = 0; i < 40; i++) {
            assertTrue(c.step(DT).ok());
        }
        assertTrue(lamp.brightness() > 0.95, "rated speed gives about rated voltage");
        // the lamp's power comes from the shaft: generator torque opposes rotation
        assertTrue(dynamo.torque() < 0);
        double shaftPower = -dynamo.mechanicalPower();
        assertEquals(lamp.power() + dynamo.current() * dynamo.current() * dynamo.armatureResistance(),
            shaftPower, 0.01);
        // half speed: much dimmer
        dynamo.setRpm(128);
        for (int i = 0; i < 40; i++) {
            c.step(DT);
        }
        assertTrue(lamp.brightness() < 0.2);
    }

    @Test
    void wireHeatsUnderOverload() {
        Circuit c = new Circuit();
        int top = c.addNode(), end = c.addNode();
        c.add(new VoltageSource(G, top, 12));
        Wire w = c.add(new Wire(top, end, Wire.Gauge.LIGHT, 10));
        assertEquals(0.112, w.resistance(), 1e-3);
        Resistor load = c.add(new Resistor(end, G, 12.0 / 8)); // ~8 A, half the ampacity
        for (int i = 0; i < 20 * 120; i++) {
            c.step(DT);
        }
        assertFalse(w.isOverheated());
        load.setResistance(0.2); // ~38 A, more than twice the ampacity
        for (int i = 0; i < 20 * 120; i++) {
            c.step(DT);
        }
        assertTrue(w.isOverheated());
    }
}
