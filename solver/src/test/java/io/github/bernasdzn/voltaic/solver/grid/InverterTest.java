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
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink.Duty;
import io.github.bernasdzn.voltaic.solver.grid.device.InverterLink.Status;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import org.junit.jupiter.api.Test;

/** Inverters as supplies and as drives, and the motor that belongs to them. */
class InverterTest {
    private static final double TICK = 0.05;

    private final ElectricalGrid grid = new ElectricalGrid();
    private long nextId = 100;

    private InverterLink inverter(Duty duty, double volts, double ohms) {
        InverterLink inv = new InverterLink(nextId++, nextId++, duty);
        BatteryDevice battery = battery(volts, 400, ohms, 0.6);
        grid.addDevice(inv.dcSide());
        grid.addDevice(inv.acSide());
        join(battery, inv.dcSide());
        return inv;
    }

    private BatteryDevice battery(double volts, double hours, double ohms, double charge) {
        BatteryDevice b = new BatteryDevice(nextId++, volts, hours, ohms, charge);
        grid.addDevice(b);
        return b;
    }

    private ResistorDevice load(Device on, double watts) {
        ResistorDevice r = new ResistorDevice(nextId++, 240 * 240 / watts);
        grid.addDevice(r);
        join(on, r);
        return r;
    }

    private void join(Device a, Device b) {
        grid.connect(a.terminal(0), b.terminal(0), Wire.Gauge.HEAVY, 3);
        grid.connect(a.terminal(1), b.terminal(1), Wire.Gauge.HEAVY, 3);
    }

    private ThreePhaseMotorDevice motor(Device on, int first, int second, int third) {
        ThreePhaseMotorDevice m = new ThreePhaseMotorDevice(nextId++, 240, 12_000, 128, 50);
        grid.addDevice(m);
        int[] lines = {first, second, third};
        for (int n = 0; n < 3; n++) {
            if (lines[n] >= 0) {
                grid.connect(on.terminal(lines[n]), m.terminal(n), Wire.Gauge.HEAVY, 3);
            }
        }
        return m;
    }

    private void run(double seconds) {
        for (int i = 0; i < Math.round(seconds / TICK); i++) {
            grid.tick(TICK);
        }
    }

    private void untilRunning(InverterLink inv) {
        for (int i = 0; i < 400 && !inv.acSide().state().closed; i++) {
            grid.tick(TICK);
        }
        assertTrue(inv.acSide().state().closed, "still " + inv.status());
        run(1);
    }

    @Test
    void itMakesMainsOfABattery() {
        InverterLink inv = inverter(Duty.SUPPLY, 120, 0.05);
        ResistorDevice load = load(inv.acSide(), 8000);
        untilRunning(inv);
        run(3);
        assertEquals(Status.RUNNING, inv.status());
        assertEquals(240, inv.acSide().volts(), 7);
        assertEquals(50, inv.acSide().hertz(), 2);
        assertEquals(240 * Math.sqrt(2), load.meter().voltage().peak(), 12, "a sine, not a square");
        double in = inv.dcSide().watts(), out = load.power();
        assertTrue(out > 7400 && out / in > 0.93 && out / in < 0.99, out + " W out of " + in);
        assertTrue(grid.networks().size() == 2, "the two sides are apart");
    }

    @Test
    void aShortGetsItsLimitAndNoMore() {
        InverterLink inv = inverter(Duty.SUPPLY, 120, 0.05);
        untilRunning(inv);
        ResistorDevice shorted = new ResistorDevice(5, 0.02);
        grid.addDevice(shorted);
        join(inv.acSide(), shorted);
        double most = 0;
        boolean gaveUp = false;
        for (int i = 0; i < 60; i++) {
            grid.tick(TICK);
            most = Math.max(most, inv.acSide().peakAmps());
            gaveUp |= inv.status() == Status.OVERLOADED;
        }
        assertTrue(gaveUp && most < 150, most + " A, " + inv.status());
        assertTrue(inv.dcSide().watts() < 2500, "and the battery hardly notices: " + inv.dcSide().watts());
        grid.removeDevice(5);
        run(8);
        assertEquals(240, inv.acSide().volts(), 5, "it comes back by itself");
    }

    @Test
    void itStartsAnInductionMotor() {
        InverterLink inv = inverter(Duty.SUPPLY, 120, 0.05);
        untilRunning(inv);
        InductionMotorDevice m = new InductionMotorDevice(5, 240, 6000, 128, 50);
        m.setLoadFraction(0.6);
        grid.addDevice(m);
        join(inv.acSide(), m);
        run(4);
        assertEquals(124, m.rpm(), 3);
        // and its speed follows the frequency
        inv.acSide().setHertz(60);
        run(4);
        assertEquals(148, m.rpm(), 4);
    }

    @Test
    void itGetsInStepWithAnAlternatorAndSharesTheLoad() {
        AlternatorDevice alt = AcGridTest.alternator(1, 240, 20_000);
        grid.addDevice(alt);
        load(alt, 9000);
        run(1);
        InverterLink inv = inverter(Duty.SUPPLY, 120, 0.05);
        join(alt, inv.acSide());
        double most = 0;
        for (int i = 0; i < 400 && !inv.acSide().state().closed; i++) {
            grid.tick(TICK);
        }
        for (int i = 0; i < 10; i++) {
            grid.tick(TICK);
            most = Math.max(most, inv.acSide().peakAmps());
        }
        assertTrue(most < 0.7 * 59, "joins without a bang: " + most + " A");
        run(5);
        assertEquals(alt.outputPower() / 20_000, inv.acSide().watts() / 10_000, 0.05, "each by its rating");

        inv.acSide().setHertz(46.5); // slower than the line: it takes from it, into the battery
        run(6);
        assertEquals(Status.FEEDING_BACK, inv.status());
        assertTrue(inv.dcSide().amps() < -40, "charges with " + inv.dcSide().amps());
        assertTrue(alt.outputPower() > 14_000);
    }

    @Test
    void aFullBatteryIsNotOvercharged() {
        AlternatorDevice alt = AcGridTest.alternator(1, 240, 20_000);
        grid.addDevice(alt);
        InverterLink inv = new InverterLink(2, 3, Duty.SUPPLY);
        BatteryDevice small = battery(120, 10, 0.3, 0.97);
        grid.addDevice(inv.dcSide());
        grid.addDevice(inv.acSide());
        join(small, inv.dcSide());
        join(alt, inv.acSide());
        inv.acSide().setHertz(47);
        run(60);
        assertTrue(inv.dcSide().volts() < 134, "at " + inv.dcSide().volts() + " V");
        assertTrue(inv.dcSide().burning() < 300, "nor is it all burnt: " + inv.dcSide().burning() + " W");
        assertTrue(inv.acSide().state().closed);
    }

    @Test
    void twoOnOneLineShareIt() {
        InverterLink a = inverter(Duty.SUPPLY, 120, 0.05), b = inverter(Duty.SUPPLY, 240, 0.1);
        join(a.acSide(), b.acSide());
        ResistorDevice load = load(a.acSide(), 14_000);
        run(16);
        assertEquals(a.acSide().watts(), b.acSide().watts(), 500);
        assertTrue(load.power() > 12_500, load.power() + " W");
    }

    @Test
    void aSupplyTooWeakForItsLoadMakesItGiveUpAndTryAgain() {
        InverterLink inv = inverter(Duty.SUPPLY, 120, 1.5); // 2.4 kW at the very best
        load(inv.acSide(), 6000);
        boolean starved = false, back = false;
        for (int i = 0; i < 600; i++) {
            grid.tick(TICK);
            starved |= inv.status() == Status.STARVED;
            back |= starved && inv.acSide().state().closed;
            assertTrue(Double.isFinite(inv.acSide().volts()) && inv.linkShare() < 1.1);
        }
        assertTrue(starved && back);
    }

    @Test
    void aDriveKeepsItsSpeedWhateverTheLoad() {
        InverterLink inv = inverter(Duty.DRIVE, 120, 0.05);
        ThreePhaseMotorDevice m = motor(inv.acSide(), 0, 1, 2);
        for (double hz : new double[] {5, 25, 50, -50, -5}) {
            inv.acSide().setHertz(hz);
            for (double load : new double[] {0, 1}) {
                m.setLoadFraction(load);
                run(hz == 5 ? 6 : 5);
                assertEquals(hz * 2.56, m.rpm(), 1.5, hz + " Hz with a load of " + load);
            }
        }
        inv.acSide().setHertz(100);
        m.setLoadFraction(0.5);
        run(8);
        assertEquals(256, m.rpm(), 6, "twice its rated speed with half its torque");
        assertTrue(inv.acSide().amps() < 1.2 * Duty.DRIVE.ratedAmps());
    }

    @Test
    void aDriveNeverDrawsAStartingCurrent() {
        InverterLink inv = inverter(Duty.DRIVE, 120, 0.05);
        ThreePhaseMotorDevice m = motor(inv.acSide(), 0, 1, 2);
        m.setLoadFraction(1);
        run(5);
        inv.acSide().setHertz(50);
        double most = 0;
        for (int i = 0; i < 80; i++) {
            grid.tick(TICK);
            most = Math.max(most, m.current());
        }
        assertEquals(128, m.rpm(), 1.5);
        assertTrue(most < 1.6 * Duty.DRIVE.ratedAmps(), most + " A");
        // the same motor straight on the mains
        ThreePhaseSourceDevice mains = new ThreePhaseSourceDevice(5, 240, 50, 0, 0.01);
        grid.addDevice(mains);
        ThreePhaseMotorDevice direct = motor(mains, ThreePhaseSourceDevice.L1, ThreePhaseSourceDevice.L2, ThreePhaseSourceDevice.L3);
        direct.setLoadFraction(1);
        run(0.2);
        assertTrue(direct.current() > 4 * Duty.DRIVE.ratedAmps(), direct.current() + " A");
        run(3);
        assertEquals(124, direct.rpm(), 2);
        assertEquals(0.034, direct.slip(), 0.01);
    }

    @Test
    void whatABrakedMotorHasGoesBackIntoTheBattery() {
        InverterLink inv = inverter(Duty.DRIVE, 120, 0.05);
        ThreePhaseMotorDevice m = motor(inv.acSide(), 0, 1, 2);
        inv.acSide().setHertz(80);
        run(10);
        inv.acSide().setHertz(0);
        double back = 0, burnt = 0;
        for (int i = 0; i < 100; i++) {
            grid.tick(TICK);
            back += Math.max(0, -inv.dcSide().watts()) * TICK;
            burnt += inv.dcSide().burning() * TICK;
        }
        assertEquals(0, m.rpm(), 0.5);
        assertEquals(Status.AT_REST, inv.status());
        double turning = 0.4 * 12_000 * 1.6 * 1.6;
        assertTrue(back > 0.5 * turning, back + " J of " + turning + ", " + burnt + " burnt");
    }

    @Test
    void theMotorTurnsAsItsLinesFollowEachOther() {
        ThreePhaseSourceDevice mains = new ThreePhaseSourceDevice(5, 240, 50, 0, 0.05);
        grid.addDevice(mains);
        ThreePhaseMotorDevice there = motor(mains, ThreePhaseSourceDevice.L1, ThreePhaseSourceDevice.L2, ThreePhaseSourceDevice.L3);
        ThreePhaseMotorDevice back = motor(mains, ThreePhaseSourceDevice.L2, ThreePhaseSourceDevice.L1, ThreePhaseSourceDevice.L3);
        ThreePhaseMotorDevice lame = motor(mains, ThreePhaseSourceDevice.L1, ThreePhaseSourceDevice.L2, -1);
        run(4);
        assertEquals(127.9, there.rpm(), 0.2);
        assertEquals(-there.rpm(), back.rpm(), 0.5);
        assertEquals(0, lame.rpm(), 2, "with a line missing it hums and stands");
        assertTrue(lame.current() > 60, lame.current() + " A");
    }

    @Test
    void aLongLineOfDcAtHighVolts() {
        BatteryDevice b = battery(2400, 40, 1, 0.6);
        InverterLink inv = new InverterLink(2, 3, Duty.SUPPLY);
        grid.addDevice(inv.dcSide());
        grid.addDevice(inv.acSide());
        grid.connect(b.terminal(0), inv.dcSide().terminal(1), Wire.Gauge.LIGHT, 800);
        grid.connect(b.terminal(1), inv.dcSide().terminal(0), Wire.Gauge.LIGHT, 800);
        ResistorDevice load = load(inv.acSide(), 9000);
        untilRunning(inv);
        run(3);
        double sent = -b.power();
        assertTrue(load.power() > 0.9 * sent && load.power() > 8000, load.power() + " W of " + sent);
    }

    @Test
    void tooManyVoltsKeepItOff() {
        InverterLink inv = inverter(Duty.SUPPLY, 3000, 1);
        run(5);
        assertEquals(Status.OVER_VOLTS, inv.status());
        assertEquals(0, inv.linkShare(), 0.01);
    }
}
