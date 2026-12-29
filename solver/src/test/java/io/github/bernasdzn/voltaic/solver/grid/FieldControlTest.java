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
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MotorSpeedFollower;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import org.junit.jupiter.api.Test;

/** Automatic voltage regulators and the Ward Leonard drive, on real field circuits. */
class FieldControlTest {
    static final double DT = 0.05;

    static void run(ElectricalGrid g, int ticks) {
        for (int i = 0; i < ticks; i++) {
            g.tick(DT);
        }
    }

    /** A shunt dynamo with the regulator's pile in its field: A+ -> pile -> F+, F- -> A-, sensing A+/A-. */
    static void regulated(ElectricalGrid g, WoundDcMachineDevice dynamo, VoltageRegulatorDevice avr) {
        g.connect(dynamo.terminal(0), avr.terminal(2), Wire.Gauge.LIGHT, 1);
        g.connect(avr.terminal(3), dynamo.terminal(2), Wire.Gauge.LIGHT, 1);
        g.connect(dynamo.terminal(3), dynamo.terminal(1), Wire.Gauge.LIGHT, 1);
        g.connect(dynamo.terminal(0), avr.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(dynamo.terminal(1), avr.terminal(1), Wire.Gauge.LIGHT, 1);
    }

    @Test
    void regulatorHoldsADynamoFromNoLoadToFullLoadAndAcrossSpeeds() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, WoundDcMachineTest.DYNAMO);
        VoltageRegulatorDevice avr = new VoltageRegulatorDevice(2, 115);
        ResistorDevice load = new ResistorDevice(3, 6); // ~19 A at 115 V
        SwitchDevice breaker = new SwitchDevice(4, false, true);
        g.addDevice(dynamo);
        g.addDevice(avr);
        g.addDevice(load);
        g.addDevice(breaker);
        regulated(g, dynamo, avr);
        g.connect(dynamo.terminal(0), breaker.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(breaker.terminal(2), load.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(dynamo.terminal(1), load.terminal(1), Wire.Gauge.HEAVY, 1);
        dynamo.setRpm(128);
        run(g, 200);
        double noLoad = dynamo.voltage();
        assertEquals(115, noLoad, 3, "no load");
        breaker.setClosed(true);
        run(g, 200);
        double full = dynamo.voltage();
        assertEquals(115, full, 3, "full load");
        assertTrue(dynamo.current() < -15, "it carries the load: " + dynamo.current());
        dynamo.setRpm(180);
        run(g, 200);
        assertEquals(115, dynamo.voltage(), 3, "faster shaft");
        assertTrue(avr.travel() > 0.05 && avr.travel() < 0.95, "regulating, not on a stop: " + avr.travel());
    }

    /** Once it has settled the volts stand still, at any speed and load: the pile doesn't swing from stop to stop. */
    @Test
    void regulatorDoesNotHunt() {
        StringBuilder wrong = new StringBuilder();
        for (double rpm : new double[] {128, 140, 150, 180}) {
            for (double ohms : new double[] {6, 7, 14, 30, 300}) {
                ElectricalGrid g = new ElectricalGrid();
                WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, WoundDcMachineTest.DYNAMO);
                VoltageRegulatorDevice avr = new VoltageRegulatorDevice(2, 115);
                ResistorDevice load = new ResistorDevice(3, ohms);
                g.addDevice(dynamo);
                g.addDevice(avr);
                g.addDevice(load);
                regulated(g, dynamo, avr);
                g.connectPorts(1, 0, 3, 0, Wire.Gauge.HEAVY, 1);
                dynamo.setRpm(rpm);
                double most = 0;
                for (int i = 0; i < 300; i++) {
                    g.tick(DT);
                    most = Math.max(most, dynamo.voltage());
                }
                double low = 1e9, high = 0;
                for (int i = 0; i < 60; i++) {
                    g.tick(DT);
                    low = Math.min(low, dynamo.voltage());
                    high = Math.max(high, dynamo.voltage());
                }
                if (high - low > 1 || Math.abs(high - 115) > 4 || most > 125) {
                    wrong.append(String.format("%.0f RPM, %.0f ohm: %.1f to %.1f V, at most %.1f; ", rpm, ohms, low, high, most));
                }
            }
        }
        assertEquals("", wrong.toString());
    }

    @Test
    void unregulatedShuntDynamoSagsUnderLoad() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice dynamo = new WoundDcMachineDevice(1, WoundDcMachineTest.DYNAMO);
        ResistorDevice load = new ResistorDevice(3, 6);
        g.addDevice(dynamo);
        g.addDevice(load);
        g.connectPorts(1, 0, 3, 0, Wire.Gauge.HEAVY, 1);
        dynamo.setRpm(128);
        run(g, 300);
        assertTrue(dynamo.voltage() < 112, "shunt dynamo droops: " + dynamo.voltage());
    }

    @Test
    void regulatorHoldsAnAlternatorThroughASeparateExciter() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = new AlternatorDevice(1, 2400, 40_000, 128, 50);
        BatteryDevice exciter = new BatteryDevice(2, 125, 400, 0.05, 1);
        VoltageRegulatorDevice avr = new VoltageRegulatorDevice(3, 2400);
        ResistorDevice load = new ResistorDevice(4, 2400.0 * 2400 / 30_000);
        SwitchDevice breaker = new SwitchDevice(5, false, true);
        for (Device d : new Device[] {alt, exciter, avr, load, breaker}) {
            g.addDevice(d);
        }
        // exciter + -> pile -> F+, F- -> exciter -
        g.connect(exciter.terminal(exciter.positiveTerminal(0)), avr.terminal(2), Wire.Gauge.LIGHT, 1);
        g.connect(avr.terminal(3), alt.terminal(2), Wire.Gauge.LIGHT, 1);
        g.connect(alt.terminal(3), exciter.terminal(exciter.negativeTerminal(0)), Wire.Gauge.LIGHT, 1);
        g.connect(alt.terminal(0), avr.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(alt.terminal(1), avr.terminal(1), Wire.Gauge.LIGHT, 1);
        g.connect(alt.terminal(0), breaker.terminal(0), Wire.Gauge.MEDIUM, 1);
        g.connect(breaker.terminal(2), load.terminal(0), Wire.Gauge.MEDIUM, 1);
        g.connect(alt.terminal(1), load.terminal(1), Wire.Gauge.MEDIUM, 1);
        alt.setRpm(128);
        run(g, 200);
        assertEquals(2400, alt.voltage(), 70, "no load");
        breaker.setClosed(true);
        run(g, 200);
        assertEquals(2400, alt.voltage(), 70, "30 kW load");
    }

    @Test
    void alternatorExcitesItselfFromItsShaftExciter() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = new AlternatorDevice(1, 2400, 40_000, 128, 50);
        ResistorDevice load = new ResistorDevice(2, 1e6);
        g.addDevice(alt);
        g.addDevice(load);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 1);
        alt.setRpm(128);
        g.tick(DT);
        assertTrue(alt.voltage() < 1000, "starts low: " + alt.voltage());
        run(g, 200);
        assertEquals(2400, alt.voltage(), 100);
        alt.setExcitation(1.1);
        run(g, 200);
        assertEquals(2640, alt.voltage(), 120);
    }

    @Test
    void wardLeonardDriveRunsTheMotorSmoothlyBothWays() {
        ElectricalGrid g = new ElectricalGrid();
        WoundDcMachineDevice generator = new WoundDcMachineDevice(1, WoundDcMachineTest.DYNAMO);
        WoundDcMachineDevice motor = new WoundDcMachineDevice(2, WoundDcMachineTest.MOTOR);
        BatteryDevice exciter = new BatteryDevice(3, 120, 400, 0.05, 1);
        FieldControllerDevice controller = new FieldControllerDevice(4, 0);
        for (Device d : new Device[] {generator, motor, exciter, controller}) {
            g.addDevice(d);
        }
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 4);        // generator armature -> motor armature
        g.connectPorts(3, 0, 4, 0, Wire.Gauge.LIGHT, 2);        // exciter -> controller supply
        g.connectPorts(4, 1, 1, 1, Wire.Gauge.LIGHT, 2);        // controller output -> generator field
        g.connectPorts(3, 0, 2, 1, Wire.Gauge.LIGHT, 2);        // exciter -> motor field, constant
        generator.setRpm(128);
        MotorSpeedFollower follower = new MotorSpeedFollower(motor, 20, 0.04);
        double[] speeds = new double[5];
        double[] settings = {0, 0.25, 0.5, 1, -0.5};
        for (int k = 0; k < settings.length; k++) {
            controller.setTarget(settings[k]);
            for (int i = 0; i < 300; i++) {
                motor.setRpm(follower.update(0.5));
                g.tick(DT);
            }
            speeds[k] = follower.target();
        }
        assertTrue(Math.abs(speeds[0]) < 15, "centre notch: only the residual creep, " + speeds[0]);
        assertTrue(speeds[1] > 15 && speeds[2] > 1.6 * speeds[1] && speeds[3] > 1.5 * speeds[2],
            "speed climbs with the handle: " + java.util.Arrays.toString(speeds));
        assertTrue(speeds[4] < -0.6 * speeds[2], "reverse: " + speeds[4]);
        assertTrue(Math.abs(motor.current()) < 2 * 20, "no current surge: " + motor.current());
    }

    /** A motor of 120 V at a battery, armature and field behind one contact. */
    private static ElectricalGrid behindAContact(WoundDcMachineDevice motor, boolean closed) {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice supply = new BatteryDevice(2, 120, 400, 0.05, 1);
        SwitchDevice contact = new SwitchDevice(3, closed);
        for (Device d : new Device[] {motor, supply, contact}) {
            g.addDevice(d);
        }
        g.connect(supply.terminal(0), contact.terminal(0), Wire.Gauge.HEAVY, 2);
        g.connect(contact.terminal(1), motor.terminal(0), Wire.Gauge.HEAVY, 2);
        g.connect(contact.terminal(1), motor.terminal(2), Wire.Gauge.LIGHT, 2);
        g.connect(motor.terminal(1), supply.terminal(1), Wire.Gauge.HEAVY, 2);
        g.connect(motor.terminal(3), supply.terminal(1), Wire.Gauge.LIGHT, 2);
        return g;
    }

    /**
     * What its coils make of being cut off isn't a supply. In a world that was loaded with the contact open for its first tick,
     * a motor took 13 kV for one and raced to twice its speed, and tripped its breaker when the contact closed again.
     */
    @Test
    void aMotorThatIsCutOffDoesNotRace() {
        WoundDcMachineDevice motor = new WoundDcMachineDevice(1, WoundDcMachineTest.MOTOR);
        ElectricalGrid g = behindAContact(motor, true);
        run(g, 40); // (the field first)
        MotorSpeedFollower follower = new MotorSpeedFollower(motor, 20, 0.04);
        for (int i = 0; i < 300; i++) {
            motor.setRpm(follower.update(0.5));
            g.tick(DT);
        }
        double speed = follower.target();
        assertTrue(speed > 90, "speed " + speed);

        WoundDcMachineDevice again = new WoundDcMachineDevice(1, WoundDcMachineTest.MOTOR);
        again.setRpm(motor.rpm());
        again.machineState().fieldCurrent = motor.machineState().fieldCurrent;
        again.machineState().armatureCurrent = motor.machineState().armatureCurrent;
        g = behindAContact(again, false);
        follower = new MotorSpeedFollower(again, 20, 0.04);
        follower.setTarget(speed);
        double most = 0;
        for (int i = 0; i < 6; i++) {
            g.setBudgetNanos(i < 3 ? 1 : Long.MAX_VALUE); // (a server that has just come up covers next to nothing in a tick)
            g.tick(DT);
            most = Math.max(most, Math.abs(again.voltage()));
            again.setRpm(follower.update(0.5));
            assertTrue(Math.abs(follower.target()) < 1.05 * speed, "cut off it runs at " + follower.target());
        }
        assertTrue(most > 1000, "its coils do make a spark, " + most);
    }
}
