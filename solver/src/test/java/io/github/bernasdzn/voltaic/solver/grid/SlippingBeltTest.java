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

import io.github.bernasdzn.voltaic.solver.element.DcMachine;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RelayLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import org.junit.jupiter.api.Test;

/** A dynamo on a water wheel: 256 W at 128 RPM and not a watt more, whatever is wired to it. */
class SlippingBeltTest {
    private static final double DT = 0.05;
    private static final double WHEEL = 256;

    private double most;

    private void run(ElectricalGrid g, WoundDcMachineDevice dynamo, double watts, int ticks) {
        most = 0;
        for (int i = 0; i < ticks; i++) {
            dynamo.drive(watts == 0 ? 0 : 128, watts / DcMachine.rpmToRadPerSec(128));
            g.tick(DT);
            most = Math.max(most, Math.abs(dynamo.current()));
            assertTrue(dynamo.shaftLoad() * DcMachine.rpmToRadPerSec(128) <= watts + 1e-6, "never more than the wheel has");
        }
    }

    private static WoundDcMachineDevice dynamo(ElectricalGrid g) {
        WoundDcMachineDevice d = new WoundDcMachineDevice(1, WoundDcMachineTest.DYNAMO);
        g.addDevice(d);
        return d;
    }

    @Test
    void lightsALampAtFullSpeed() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice d = dynamo(g);
        g.addDevice(new ResistorDevice(2, 144)); // 100 W at 120 V
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 3);
        run(g, d, WHEEL, 400);
        assertFalse(d.isSlipping(), "100 W is within a water wheel's reach");
        assertEquals(119, d.voltage(), 3);
    }

    @Test
    void tooMuchLoadSagsInsteadOfStalling() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice d = dynamo(g);
        g.addDevice(new ResistorDevice(2, 7.2)); // a 2 kW heater
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 3);
        run(g, d, WHEEL, 600);
        assertTrue(d.rpm() < 127 && d.rpm() > 40, "the rotor slips and keeps turning: " + d.rpm());
        double low = 1e9, high = 0;
        for (int i = 0; i < 200; i++) {
            run(g, d, WHEEL, 1);
            low = Math.min(low, d.voltage());
            high = Math.max(high, d.voltage());
        }
        assertTrue(high < 60, "the voltage has sagged: " + low + " to " + high);
        assertTrue(high - low < 6, "and holds still: " + low + " to " + high);
    }

    @Test
    void chargesABatteryWithWhatThereIs() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice d = dynamo(g);
        d.setRheostat(1.1);
        run(g, d, WHEEL, 300);
        g.addDevice(new BatteryDevice(2, 120, 40, 0.25, 0.5));
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 3);
        run(g, d, WHEEL, 400);
        assertTrue(most < 30, "no surge when they are joined: " + most);
        assertTrue(-d.current() > 0.8 && -d.current() < 2.2, "a trickle, for what the wheel has left: " + -d.current());
        run(g, d, 0, 400);
        assertTrue(most < 10, "with the wheel stopped the battery turns the dynamo light, it isn't shorted: " + most);
    }

    @Test
    void aStrongShaftIsNeverLeftBehind() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice d = dynamo(g);
        g.addDevice(new ResistorDevice(2, 7.2));
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 3);
        run(g, d, 16384, 400);
        assertFalse(d.isSlipping());
        assertEquals(113, d.voltage(), 5);
    }

    @Test
    void aCutOutLetsTheBatteryGoWhenTheWheelStops() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice d = dynamo(g);
        d.setRheostat(1.1);
        RelayLink cutOut = new RelayLink(3, 4, 120, 30, 0.05, 100, false);
        cutOut.contact().setCutOut(true);
        g.addDevice(cutOut.coil());
        g.addDevice(cutOut.contact());
        BatteryDevice battery = new BatteryDevice(2, 120, 40, 0.25, 0.5);
        g.addDevice(battery);
        g.connect(new Terminal(1, d.positiveTerminal(0)), new Terminal(3, 0), Wire.Gauge.LIGHT, 2);
        g.connect(new Terminal(1, d.negativeTerminal(0)), new Terminal(3, 1), Wire.Gauge.LIGHT, 2);
        g.connect(new Terminal(1, d.positiveTerminal(0)), new Terminal(4, 0), Wire.Gauge.MEDIUM, 2);
        g.connect(new Terminal(4, 2), new Terminal(2, battery.positiveTerminal(0)), Wire.Gauge.MEDIUM, 2);
        g.connect(new Terminal(1, d.negativeTerminal(0)), new Terminal(2, battery.negativeTerminal(0)), Wire.Gauge.MEDIUM, 2);
        run(g, d, WHEEL, 40);
        assertFalse(cutOut.isPickedUp(), "not before the dynamo is up");
        for (int turn = 0; turn < 2; turn++) {
            run(g, d, WHEEL, 400);
            int changes = 0;
            for (int i = 0; i < 200; i++) {
                boolean was = cutOut.isPickedUp();
                run(g, d, WHEEL, 1);
                changes += was != cutOut.isPickedUp() ? 1 : 0;
            }
            assertTrue(cutOut.isPickedUp() && changes == 0, "in, and it stays in: " + changes);
            assertTrue(battery.current() < -0.5, "charging: " + battery.current());
            run(g, d, 0, 100);
            assertFalse(cutOut.isPickedUp(), "the wheel stops: it lets go");
            assertEquals(0, battery.current(), 0.01, "and nothing leaks back");
        }
    }
}
