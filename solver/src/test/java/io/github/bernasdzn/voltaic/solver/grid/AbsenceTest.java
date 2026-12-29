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
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

/** What a grid does while part of it is out of the loaded world, or when a network fails. */
class AbsenceTest {
    private static final double DT = 0.05;

    private static void run(ElectricalGrid g, int ticks) {
        for (int i = 0; i < ticks; i++) {
            g.tick(DT);
        }
    }

    @Test
    void aReleasedDynamoFloatsOnItsBatteryInsteadOfShortingIt() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, WoundDcMachineTest.DYNAMO);
        BatteryDevice battery = new BatteryDevice(2, 120, 40, 0.25, 0.8);
        g.addDevice(dynamo);
        g.addDevice(battery);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        dynamo.setRpm(140);
        run(g, 200);
        double charging = -dynamo.current();
        assertTrue(charging > 5, "it charges the battery: " + charging);
        dynamo.releaseShaft();
        double most = 0;
        for (int i = 0; i < 400; i++) {
            g.tick(DT);
            most = Math.max(most, Math.abs(dynamo.current()));
        }
        assertTrue(most <= charging, "no surge on the way: " + most + " after " + charging);
        assertTrue(dynamo.current() > 0 && dynamo.current() < 2, "the battery turns it light: " + dynamo.current());
        assertEquals(128, dynamo.rpm(), 12, "at about the speed that matches the battery");
        // a held shaft is what a released one mustn't be: a dead short
        dynamo.setRpm(0);
        run(g, 5);
        assertTrue(dynamo.current() > 100, "held still, it takes a stalled motor's current: " + dynamo.current());
    }

    @Test
    void aReleasedDynamoAloneSpendsItsSpeedOnTheLoad() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, WoundDcMachineTest.DYNAMO);
        ResistorDevice load = new ResistorDevice(2, 6);
        g.addDevice(dynamo);
        g.addDevice(load);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        dynamo.setRpm(128);
        run(g, 200);
        assertTrue(load.voltage() > 90);
        dynamo.releaseShaft();
        run(g, 400);
        assertTrue(Math.abs(load.voltage()) < 10, "no shaft, no power: " + load.voltage());
        dynamo.setRpm(128);
        run(g, 200);
        assertTrue(load.voltage() > 90, "and it builds up again when the shaft takes hold: " + load.voltage());
    }

    @Test
    void aReleasedAlternatorStaysInStepWithTheOther() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice a = new AlternatorDevice(1, 240, 10_000, 128, 50), b = new AlternatorDevice(2, 240, 10_000, 128, 50);
        ResistorDevice load = new ResistorDevice(3, 240 * 240 / 4000.0);
        for (AlternatorDevice m : List.of(a, b)) {
            m.excite();
            m.setRpm(128);
            g.addDevice(m);
        }
        g.addDevice(load);
        g.connectPorts(1, 0, 3, 0, Wire.Gauge.HEAVY, 2);
        g.connectPorts(2, 0, 3, 0, Wire.Gauge.HEAVY, 2);
        run(g, 200);
        assertEquals(a.outputPower(), b.outputPower(), 300, "they share the load");
        b.releaseShaft();
        double most = 0;
        for (int i = 0; i < 300; i++) {
            g.tick(DT);
            most = Math.max(most, b.current());
        }
        assertTrue(most < 1.2 * 10_000 / 240, "it hands its load over quietly: " + most);
        assertEquals(a.rotorRpm(), b.rotorRpm(), 0.5, "and runs on in step");
        assertTrue(Math.abs(b.outputPower()) < 400, "giving nothing: " + b.outputPower());
        assertEquals(240, load.voltage(), 15);
    }

    @Test
    void aPausedNetworkKeepsItsStateWhileTheOthersRunOn() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice near = new BatteryDevice(1, 12, 1, 0.05, 1), far = new BatteryDevice(3, 12, 1, 0.05, 1);
        g.addDevice(near);
        g.addDevice(new ResistorDevice(2, 1.2));
        g.addDevice(far);
        g.addDevice(new ResistorDevice(4, 1.2));
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        g.connectPorts(3, 0, 4, 0, Wire.Gauge.MEDIUM, 2);
        run(g, 10);
        far.network().setPaused(true);
        double kept = far.stateOfCharge();
        run(g, 1200);
        assertEquals(kept, far.stateOfCharge(), 0, "the paused one stands still");
        assertTrue(near.stateOfCharge() < 0.9, "the other runs on");
        assertEquals(near.network().time(), far.network().time(), 1e-9, "its clock keeps up");
        far.network().setPaused(false);
        run(g, 1200);
        assertTrue(far.stateOfCharge() < 0.9, "and it carries on where it was");
    }

    /** A resistor that throws from the solver when told to. */
    private static final class Faulty extends TwoTerminalDevice<Resistor> {
        boolean broken;

        Faulty(long id) {
            super(id);
        }

        @Override
        public Domain domain() {
            return Domain.ANY;
        }

        @Override
        protected Resistor createElement(Circuit circuit, int a, int b) {
            return circuit.add(new Resistor(a, b, 10));
        }

        @Override
        protected void afterStep(double dt) {
            super.afterStep(dt);
            if (broken) {
                broken = false;
                throw new IllegalStateException("broken");
            }
        }
    }

    @Test
    void aFailedNetworkStartsAfreshAndTheOthersDontNotice() {
        ElectricalGrid g = new ElectricalGrid();
        List<ElectricalGrid.Fault> faults = new ArrayList<>();
        g.setFaultHandler(faults::add);
        Faulty bad = new Faulty(2);
        BatteryDevice b1 = new BatteryDevice(1, 12, 100, 0.05, 1), b2 = new BatteryDevice(3, 12, 100, 0.05, 1);
        ResistorDevice load = new ResistorDevice(4, 10);
        for (Device d : List.of(b1, bad, b2, load)) {
            g.addDevice(d);
        }
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        g.connectPorts(3, 0, 4, 0, Wire.Gauge.MEDIUM, 2);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 20; i++) {
                bad.broken = i == 5;
                g.endTick(DT, pool);
                g.beginTick();
            }
        } finally {
            pool.shutdown();
        }
        assertEquals(1, faults.size());
        assertEquals("broken", faults.get(0).cause().getMessage());
        assertTrue(faults.get(0).network().devices().contains(bad));
        assertFalse(bad.network() == faults.get(0).network(), "it runs on a new network");
        assertEquals(12.7, bad.voltage(), 0.3, "and works again");
        assertEquals(12.7, load.voltage(), 0.3);
    }
}
