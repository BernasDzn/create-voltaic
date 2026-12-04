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
import io.github.bernasdzn.voltaic.solver.grid.device.MotorSpeedFollower;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import org.junit.jupiter.api.Test;

class WoundDcMachineTest {
    static final double DT = 0.05;
    static final WoundDcMachineDevice.Rating DYNAMO =
        new WoundDcMachineDevice.Rating(120, 128, 20, 0.05, 0.03, 0.6, true);
    static final WoundDcMachineDevice.Rating MOTOR =
        new WoundDcMachineDevice.Rating(120, 128, 20, 0.05, 0.03, 0.6, false);

    static void run(ElectricalGrid g, int ticks) {
        for (int i = 0; i < ticks; i++) {
            g.tick(DT);
        }
    }

    @Test
    void shuntDynamoBuildsUpFromResidualMagnetism() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, DYNAMO);
        ResistorDevice load = new ResistorDevice(2, 1e4);
        g.addDevice(dynamo);
        g.addDevice(load);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        dynamo.setRpm(128);
        g.tick(DT);
        assertTrue(dynamo.voltage() < 15, "starts from the residual: " + dynamo.voltage());
        run(g, 200);
        assertEquals(120, dynamo.voltage(), 3, "builds up to its rated voltage");
        assertEquals(DYNAMO.ratedFieldCurrent(), dynamo.fieldCurrent(), 0.03);
    }

    @Test
    void shuntDynamoDoesNotBuildUpBelowCriticalSpeed() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, DYNAMO);
        ResistorDevice load = new ResistorDevice(2, 1e4);
        g.addDevice(dynamo);
        g.addDevice(load);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        dynamo.setRpm(64);
        run(g, 200);
        assertTrue(dynamo.voltage() < 10, "only the residual voltage: " + dynamo.voltage());
    }

    @Test
    void reversedFieldWiringKillsTheResidualInsteadOfBuildingUp() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, DYNAMO);
        ResistorDevice rheostat = new ResistorDevice(2, 50, true);
        g.addDevice(dynamo);
        g.addDevice(rheostat);
        // A+ -> rheostat -> F-, F+ -> A-: the field opposes the residual
        g.connect(dynamo.terminal(0), rheostat.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(rheostat.terminal(2), dynamo.terminal(3), Wire.Gauge.LIGHT, 1);
        g.connect(dynamo.terminal(2), dynamo.terminal(1), Wire.Gauge.LIGHT, 1);
        dynamo.setRpm(128);
        run(g, 200);
        assertTrue(Math.abs(dynamo.voltage()) < 5, "no build-up: " + dynamo.voltage());
    }

    @Test
    void separatelyExcitedFieldRisesWithItsTimeConstant() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, DYNAMO);
        BatteryDevice exciter = new BatteryDevice(2, 120, 200, 0.05, 1);
        ResistorDevice load = new ResistorDevice(3, 1e4);
        g.addDevice(dynamo);
        g.addDevice(exciter);
        g.addDevice(load);
        g.connectPorts(1, 0, 3, 0, Wire.Gauge.MEDIUM, 2);
        g.connectPorts(2, 0, 1, 1, Wire.Gauge.LIGHT, 2);
        dynamo.setRpm(128);
        g.tick(DT);
        double early = dynamo.fieldCurrent();
        run(g, 200);
        double settled = dynamo.fieldCurrent();
        double vf = exciter.terminalVoltage();
        assertEquals(vf / DYNAMO.fieldWindingResistance(), settled, 0.02);
        assertTrue(early < 0.4 * settled, "the field takes time to rise: " + early + " of " + settled);
        assertTrue(dynamo.voltage() > 120, "overexcited from a full 120 V across the winding: " + dynamo.voltage());
    }

    @Test
    void shuntMotorRunsAtRatedSpeedAndWeakeningTheFieldSpeedsItUp() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 500, 0.01, 1);
        WoundDcMachineDevice motor = new WoundDcMachineDevice(2, MOTOR);
        g.addDevice(bat);
        g.addDevice(motor);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 2);
        MotorSpeedFollower follower = new MotorSpeedFollower(motor, 20, 0.04);
        for (int i = 0; i < 300; i++) {
            motor.setRpm(follower.update(0.5));
            g.tick(DT);
        }
        double rated = follower.target();
        assertEquals(128 * 0.97, rated, 4, "near rated speed at half load");
        assertEquals(0.54 * 20, motor.current() - motor.fieldCurrent() * 0, 2.5);
        motor.setRheostat(0.8);
        for (int i = 0; i < 300; i++) {
            motor.setRpm(follower.update(0.5));
            g.tick(DT);
        }
        assertTrue(follower.target() > 1.15 * rated, "a weaker field runs faster: " + follower.target());
    }
}
