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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SlidingContact;
import io.github.bernasdzn.voltaic.solver.element.TractionMotor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TractionDevice;
import org.junit.jupiter.api.Test;

/** An overhead line, rails and an electric train on them. */
class TractionTest {
    private static final double TICK = 0.05;

    /** Two contacts on one wire read and draw as if it were cut in three resistors there. */
    @Test
    void contactsOnAWireAreAsTheWireCutThere() {
        double length = 20, r = Wire.Gauge.LIGHT.resistancePerMetre() * length, x = 0.3, y = 0.8, touch = 0.01;
        Circuit slid = new Circuit(), cut = new Circuit();
        double[][] at = new double[2][];
        for (Circuit c : new Circuit[] {slid, cut}) {
            int a = c.addNode(), b = c.addNode(), p = c.addNode(), q = c.addNode();
            c.add(new VoltageSource(0, a, 100));
            c.add(new Resistor(b, 0, 7));
            c.add(new Resistor(p, 0, 3));
            c.add(new Resistor(q, 0, 5));
            if (c == slid) {
                Wire w = c.add(new Wire(a, b, Wire.Gauge.LIGHT, length));
                SlidingContact one = c.add(new SlidingContact(p, touch)), two = c.add(new SlidingContact(q, touch));
                one.touch(w, 0.9);
                two.touch(w, 0.1);
                c.step(1e-6);
                one.touch(w, x);
                two.touch(w, y);
            } else {
                int m = c.addNode(), n = c.addNode();
                c.add(new Resistor(a, m, r * x));
                c.add(new Resistor(m, n, r * (y - x)));
                c.add(new Resistor(n, b, r * (1 - y)));
                c.add(new Resistor(m, p, touch));
                c.add(new Resistor(n, q, touch));
            }
            c.step(1e-6);
            at[c == slid ? 0 : 1] = new double[] {c.nodeVoltage(b), c.nodeVoltage(p), c.nodeVoltage(q)};
        }
        for (int i = 0; i < 3; i++) {
            assertEquals(at[1][i], at[0][i], 1e-4, "node " + i);
        }
    }

    /** A line of {@code spans} spans of 20 m over rails, fed at its near end by a battery bank of 240 V. */
    private static final class Line {
        final ElectricalGrid grid = new ElectricalGrid();
        final Connection[] wire, rail;
        final JunctionDevice[] poles, ties;
        final BatteryDevice[] battery = new BatteryDevice[2];
        final TractionDevice train;
        double metres;

        Line(int spans, int motors, Wire.Gauge gauge) {
            this(spans, motors, gauge, true);
        }

        Line(int spans, int motors, Wire.Gauge gauge, boolean wirePositive) {
            poles = new JunctionDevice[spans + 1];
            ties = new JunctionDevice[spans + 1];
            wire = new Connection[spans];
            rail = new Connection[spans];
            for (int i = 0; i <= spans; i++) {
                grid.addDevice(poles[i] = new JunctionDevice(100 + i));
                grid.addDevice(ties[i] = new JunctionDevice(500 + i));
                if (i > 0) {
                    wire[i - 1] = grid.connect(poles[i - 1].terminal(0), poles[i].terminal(0), gauge, 20);
                    rail[i - 1] = grid.connect(ties[i - 1].terminal(0), ties[i].terminal(0), Wire.Gauge.RAILS, 20);
                }
            }
            for (int i = 0; i < 2; i++) {
                grid.addDevice(battery[i] = new BatteryDevice(1 + i, 120, 400, 0.02, 0.6));
            }
            int out = wirePositive ? 1 : 0; // (a battery's terminal 1 is its +)
            grid.connect(battery[0].terminal(1 - out), battery[1].terminal(out), Wire.Gauge.HEAVY, 1);
            grid.connect(battery[0].terminal(out), poles[0].terminal(0), Wire.Gauge.HEAVY, 4);
            grid.connect(battery[1].terminal(1 - out), ties[0].terminal(0), Wire.Gauge.HEAVY, 4);
            grid.addDevice(train = new TractionDevice(9, motors, 1));
        }

        void put(double metres) {
            this.metres = metres;
            int i = (int) Math.min(wire.length - 1, metres / 20);
            double along = metres / 20 - i;
            if (train.slide(0, wire[i], along, poles[i]) | train.slide(1, rail[i], along, ties[i])) {
                grid.relink(java.util.List.of(train));
            }
        }

        void tick(int n) {
            for (int i = 0; i < n; i++) {
                grid.tick(TICK);
            }
        }
    }

    @Test
    void aTrainJoinsTheLineItTouchesAndLeavesItAgain() {
        Line l = new Line(4, 2, Wire.Gauge.CONTACT);
        l.tick(2);
        assertEquals(0, l.train.volts(), 1e-6);
        assertFalse(l.train.isLive());
        l.put(30);
        l.tick(2);
        assertTrue(l.train.isLive());
        double full = l.train.volts();
        assertTrue(full > 235 && full < 265, "volts " + full);
        Network before = l.train.network();
        l.put(50);
        l.tick(2);
        assertEquals(before, l.train.network(), "the next span is no new network");
        assertEquals(full, l.train.volts(), 0.5);
        l.train.slide(0, null, 0, null);
        l.tick(2);
        assertFalse(l.train.isLive());
        assertEquals(0, l.train.volts(), 1);
    }

    @Test
    void theFartherFromTheFeederTheWeakerThePull() {
        double last = Double.POSITIVE_INFINITY;
        for (double at : new double[] {10, 210, 390}) {
            Line l = new Line(20, 2, Wire.Gauge.MEDIUM);
            l.put(at);
            l.tick(2);
            for (int i = 0; i < 100; i++) {
                l.train.ask(TractionDevice.strongestPull(2), 20);
                l.tick(1);
            }
            double f = l.train.force();
            assertTrue(f > 50 && f < last * 0.9, "at " + at + " m: " + f + " N, " + l.train.volts() + " V, " + l.train.amps() + " A");
            last = f;
        }
    }

    /** What the motors put into the train is what they take from the line, less what their copper and the resistor burn. */
    @Test
    void aTrainRunsUpAndBrakesBackIntoTheLine() {
        runUpAndBrake(new Line(60, 2, Wire.Gauge.CONTACT));
    }

    @Test
    void itDoesSoTooWithTheWireNegative() {
        runUpAndBrake(new Line(60, 2, Wire.Gauge.CONTACT, false));
    }

    private static void runUpAndBrake(Line l) {
        double mass = 900, v = 0, x = 0, drawn = 0, given = 0, work = 0, peak = 0;
        l.put(0);
        l.tick(3);
        while (v < 28 && l.grid.time() < 40) {
            l.train.ask(TractionDevice.strongestPull(2), v);
            l.put(x);
            l.tick(1);
            work += l.train.force() * v * TICK;
            drawn += l.train.watts() * TICK;
            peak = Math.max(peak, l.train.amps());
            v += l.train.force() / mass * TICK;
            x += v * TICK;
        }
        assertTrue(v >= 28, "speed " + v);
        double t = l.grid.time();
        assertTrue(t > 8 && t < 20, "ran up in " + t + " s");
        assertTrue(peak > 100 && peak < 190, "peak " + peak + " A");
        assertTrue(work < drawn && work > 0.6 * drawn, "work " + work + " J of " + drawn);
        double top = v;
        while (v > 1 && l.grid.time() < 90) {
            l.train.ask(-1.2 * mass, v);
            l.put(x);
            l.tick(1);
            given -= l.train.watts() * TICK;
            assertTrue(l.train.force() <= 1e-6, "pulls while braking");
            v -= 1.2 * TICK;
            x += v * TICK;
        }
        double had = mass * top * top / 2;
        assertTrue(given > 0.5 * had && given < 0.95 * had, "gave back " + given + " J of " + had);
    }

    @Test
    void withNobodyToTakeItBrakingGivesNothingBack() {
        Line l = new Line(4, 2, Wire.Gauge.CONTACT);
        l.put(30);
        l.tick(3);
        l.grid.removeDevice(1);
        for (int i = 0; i < 60; i++) {
            l.train.ask(-1800, 20);
            l.tick(1);
            assertTrue(Math.abs(l.train.volts()) < 330, "volts " + l.train.volts());
        }
        assertEquals(0, l.train.watts(), 20);
    }

    @Test
    void onTooManyVoltsTheLineSwitchStaysOpenAndTwoMotorsShareThem() {
        for (int motors = 1; motors <= 2; motors++) {
            Line l = new Line(2, motors, Wire.Gauge.CONTACT);
            l.grid.removeDevice(1);
            l.grid.addDevice(l.battery[0] = new BatteryDevice(1, 360, 400, 0.05, 0.6));
            l.grid.connect(l.battery[0].terminal(0), l.battery[1].terminal(1), Wire.Gauge.HEAVY, 1);
            l.grid.connect(l.battery[0].terminal(1), l.poles[0].terminal(0), Wire.Gauge.HEAVY, 4);
            l.put(10);
            l.tick(2);
            for (int i = 0; i < 40; i++) {
                l.train.ask(5000, 5);
                l.tick(1);
            }
            assertEquals(motors == 1, l.train.isOverVolts());
            assertEquals(motors == 1 ? TractionMotor.Mode.OPEN : TractionMotor.Mode.PULLING, l.train.mode());
            assertEquals(motors, l.train.series());
        }
    }

    @Test
    void theLineBetweenTheFeederAndTheTrainWarms() {
        Line l = new Line(3, 2, Wire.Gauge.MEDIUM);
        l.put(30);
        l.tick(2);
        for (int i = 0; i < 200; i++) {
            l.train.ask(5000, 10);
            l.tick(1);
        }
        double near = l.wire[0].temperatureC(), under = l.wire[1].temperatureC(), beyond = l.wire[2].temperatureC();
        assertTrue(near > under + 5 && under > beyond + 5, near + ", " + under + ", " + beyond);
        assertEquals(Wire.AMBIENT_C, beyond, 0.5);
        // half the span carries all of it
        assertEquals((near - 20) / 2, under - 20, (near - 20) * 0.1);
    }
}
