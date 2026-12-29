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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.DcMachineDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MotorSpeedFollower;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SwitchDevice;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class ElectricalGridTest {
    static final double DT = 0.05;

    /** Wires a two-terminal device's terminals to the + and - rails of a source. */
    static void across(ElectricalGrid g, Device src, Device load, Wire.Gauge gauge, double len) {
        g.connect(src.terminal(0), load.terminal(0), gauge, len);
        g.connect(src.terminal(1), load.terminal(1), gauge, len);
    }

    @Test
    void dynamoLightsLampThroughWire() {
        ElectricalGrid g = new ElectricalGrid();
        DcMachineDevice dynamo = DcMachineDevice.fromRating(1, 120, 256, 10, 0.05);
        LampDevice lamp = new LampDevice(2, 120, 60);
        g.addDevice(dynamo);
        g.addDevice(lamp);
        across(g, dynamo, lamp, Wire.Gauge.LIGHT, 20);
        dynamo.setRpm(256);
        for (int i = 0; i < 40; i++) {
            g.tick(DT);
        }
        assertEquals(1, g.networks().size());
        assertTrue(lamp.brightness() > 0.9, "brightness " + lamp.brightness());
        assertTrue(dynamo.torque() < 0, "the load brakes the shaft");
        // the current leaving the dynamo flows through the lamp
        assertEquals(-dynamo.current(), lamp.current(), 1e-3); // less only the insulation leakage
    }

    @Test
    void separateCircuitsAreSeparateNetworks() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice b1 = new BatteryDevice(1, 12, 10, 0.05, 1);
        ResistorDevice r1 = new ResistorDevice(2, 6);
        BatteryDevice b2 = new BatteryDevice(3, 12, 10, 0.05, 1);
        ResistorDevice r2 = new ResistorDevice(4, 12);
        for (Device d : new Device[] {b1, r1, b2, r2}) {
            g.addDevice(d);
        }
        // battery terminal 1 is positive; resistor terminal order doesn't matter
        across(g, b1, r1, Wire.Gauge.MEDIUM, 2);
        across(g, b2, r2, Wire.Gauge.MEDIUM, 2);
        g.tick(DT);
        assertEquals(2, g.networks().size());
        assertNotSame(b1.network(), b2.network());
        assertEquals(2 * Math.abs(r2.current()), Math.abs(r1.current()), 0.05);
    }

    @Test
    void cuttingAWireSplitsTheNetworkAndUntouchedNetworksAreKept() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.05, 1);
        LampDevice lamp = new LampDevice(2, 12, 24);
        BatteryDevice other = new BatteryDevice(10, 12, 10, 0.05, 1);
        ResistorDevice otherLoad = new ResistorDevice(11, 100);
        g.addDevice(bat);
        g.addDevice(lamp);
        g.addDevice(other);
        g.addDevice(otherLoad);
        Connection pos = g.connect(bat.terminal(1), lamp.terminal(0), Wire.Gauge.LIGHT, 3);
        g.connect(bat.terminal(0), lamp.terminal(1), Wire.Gauge.LIGHT, 3);
        across(g, other, otherLoad, Wire.Gauge.LIGHT, 3);
        for (int i = 0; i < 20; i++) {
            g.tick(DT);
        }
        assertTrue(lamp.brightness() > 0.8);
        Network untouched = other.network();

        g.disconnect(pos);
        for (int i = 0; i < 20; i++) {
            g.tick(DT);
        }
        assertEquals(2, g.networks().size(), "battery+lamp still joined by the other wire");
        assertEquals(0, lamp.current(), 1e-4); // only the insulation leakage
        assertTrue(lamp.brightness() < 0.01, "the filament has gone dark: " + lamp.brightness());
        assertSame(untouched, other.network(), "a network nobody touched is not rebuilt");
    }

    @Test
    void stateSurvivesRebuild() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 1, 0.05, 1);
        ResistorDevice load = new ResistorDevice(2, 1.2);
        g.addDevice(bat);
        g.addDevice(load);
        across(g, bat, load, Wire.Gauge.HEAVY, 1);
        for (int i = 0; i < 20 * 60; i++) {
            g.tick(DT);
        }
        double soc = bat.stateOfCharge();
        assertTrue(soc < 0.9);
        // adding a device to the network forces a rebuild with fresh elements
        ResistorDevice extra = new ResistorDevice(3, 1000);
        g.addDevice(extra);
        across(g, bat, extra, Wire.Gauge.LIGHT, 1);
        g.tick(DT);
        assertEquals(soc, bat.stateOfCharge(), 1e-3);
    }

    @Test
    void blownFuseStaysBlownAcrossRebuild() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.01, 1);
        FuseDevice fuse = new FuseDevice(2, 5);
        SwitchDevice shorting = new SwitchDevice(3, false);
        g.addDevice(bat);
        g.addDevice(fuse);
        g.addDevice(shorting);
        g.connect(bat.terminal(1), fuse.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(fuse.terminal(1), shorting.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(shorting.terminal(1), bat.terminal(0), Wire.Gauge.HEAVY, 1);
        g.tick(DT);
        shorting.setClosed(true);
        g.tick(DT);
        g.tick(DT);
        assertTrue(fuse.isBlown());
        g.addDevice(new ResistorDevice(4, 10));
        g.connect(bat.terminal(1), new Terminal(4, 0), Wire.Gauge.LIGHT, 1);
        g.tick(DT);
        assertTrue(fuse.isBlown());
        assertEquals(0, fuse.current(), 1e-6);
        fuse.replace();
        shorting.setClosed(false);
        g.tick(DT);
        assertTrue(!fuse.isBlown());
    }

    @Test
    void metersReadCurrentAndVoltage() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 100, 0.05, 1);
        MeterDevice amm = new MeterDevice(2, MeterDevice.Kind.AMMETER);
        ResistorDevice load = new ResistorDevice(3, 6);
        MeterDevice volt = new MeterDevice(4, MeterDevice.Kind.VOLTMETER);
        for (Device d : new Device[] {bat, amm, load, volt}) {
            g.addDevice(d);
        }
        g.connect(bat.terminal(1), amm.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(amm.terminal(1), load.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(load.terminal(1), bat.terminal(0), Wire.Gauge.HEAVY, 1);
        g.connect(volt.terminal(0), load.terminal(0), Wire.Gauge.LIGHT, 1);
        g.connect(volt.terminal(1), load.terminal(1), Wire.Gauge.LIGHT, 1);
        g.tick(DT);
        double v = volt.reading();
        assertEquals(v / 6, amm.reading(), 1e-3);
        assertTrue(v > 12 && v < 12.8, "about the battery's open-circuit voltage, got " + v);
    }

    @Test
    void asyncTickingMatchesSyncAndGuardsMutation() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            ElectricalGrid g = new ElectricalGrid();
            LampDevice[] lamps = new LampDevice[20];
            for (int i = 0; i < 20; i++) {
                BatteryDevice b = new BatteryDevice(i * 2L, 12, 10, 0.05, 1);
                lamps[i] = new LampDevice(i * 2L + 1, 12, 24);
                g.addDevice(b);
                g.addDevice(lamps[i]);
                g.connect(b.terminal(1), lamps[i].terminal(0), Wire.Gauge.LIGHT, 2);
                g.connect(b.terminal(0), lamps[i].terminal(1), Wire.Gauge.LIGHT, 2);
            }
            for (int t = 0; t < 40; t++) {
                g.beginTick();
                g.endTick(DT, pool);
            }
            // topology changes wait for the solve in flight instead of racing it
            g.addDevice(new ResistorDevice(999, 1));
            g.beginTick();
            assertEquals(21, g.networks().size());
            for (LampDevice l : lamps) {
                assertTrue(l.brightness() > 0.8);
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void removingADeviceRemovesItsWires() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.05, 1);
        LampDevice lamp = new LampDevice(2, 12, 24);
        g.addDevice(bat);
        g.addDevice(lamp);
        across(g, bat, lamp, Wire.Gauge.LIGHT, 1);
        g.tick(DT);
        g.removeDevice(2);
        assertEquals(0, g.connections().size());
        g.tick(DT);
        assertEquals(1, g.networks().size());
    }

    @Test
    void wiresOverheatAndReportIt() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 100, 0.005, 1);
        ResistorDevice load = new ResistorDevice(2, 0.25); // ~45 A through light wire rated 16 A
        g.addDevice(bat);
        g.addDevice(load);
        across(g, bat, load, Wire.Gauge.LIGHT, 2);
        for (int i = 0; i < 20 * 60; i++) {
            g.tick(DT);
        }
        assertTrue(g.connections().get(0).isOverheated());
    }

    @Test
    void cablesConnectPortsAndInlineDevicesSwitchThePositiveLine() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.05, 1);
        SwitchDevice sw = new SwitchDevice(2, false, true);
        MeterDevice amm = new MeterDevice(3, MeterDevice.Kind.AMMETER, true);
        LampDevice lamp = new LampDevice(4, 12, 24);
        for (Device d : new Device[] {bat, sw, amm, lamp}) {
            g.addDevice(d);
        }
        assertEquals(1, bat.portCount());
        assertEquals(2, sw.portCount());
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 5);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.LIGHT, 1);
        Cable toLamp = g.connectPorts(3, 1, 4, 0, Wire.Gauge.LIGHT, 5);
        for (int i = 0; i < 20; i++) {
            g.tick(DT);
        }
        assertEquals(0, lamp.brightness(), 1e-9);
        sw.setClosed(true);
        for (int i = 0; i < 20; i++) {
            g.tick(DT);
        }
        assertTrue(lamp.brightness() > 0.8, "brightness " + lamp.brightness());
        assertTrue(lamp.voltage() > 11, "lamp sees the battery's polarity, got " + lamp.voltage());
        assertEquals(lamp.current(), amm.reading(), 1e-3);
        assertEquals(lamp.current(), toLamp.current(), 1e-3);
        g.disconnect(toLamp);
        g.tick(DT);
        assertEquals(2, g.networks().size());
        assertThrows(IllegalArgumentException.class, () -> g.connectPorts(1, 1, 4, 0, Wire.Gauge.LIGHT, 1));
    }

    @Test
    void replacingADeviceKeepsItsWires() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 12, 10, 0.05, 1);
        FuseDevice small = new FuseDevice(2, 1, true);
        LampDevice lamp = new LampDevice(3, 12, 24);
        for (Device d : new Device[] {bat, small, lamp}) {
            g.addDevice(d);
        }
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.LIGHT, 2);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.LIGHT, 2);
        // twice its rating: the fuse wire takes a few seconds to melt
        for (int i = 0; i < 100 && !small.isBlown(); i++) {
            g.tick(DT);
        }
        assertTrue(small.isBlown(), "a 1 A fuse can't feed a 2 A lamp");
        FuseDevice big = new FuseDevice(2, 5, true);
        g.replaceDevice(big);
        assertEquals(4, g.connections().size());
        for (int i = 0; i < 20; i++) {
            g.tick(DT);
        }
        assertFalse(big.isBlown(), "5 A fuse blew");
        assertTrue(lamp.brightness() > 0.8, "brightness " + lamp.brightness());
    }

    @Test
    void motorSettlesOnItsLoadLine() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 100, 0.25, 1);
        DcMachineDevice motor = DcMachineDevice.fromRating(2, 120, 128, 20, 0.05);
        g.addDevice(bat);
        g.addDevice(motor);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 4);
        MotorSpeedFollower follower = new MotorSpeedFollower(motor, 20, 0);
        for (int i = 0; i < 200; i++) {
            motor.setRpm(follower.update(0.5));
            g.tick(DT);
        }
        // half load: 10 A, and the speed drops by the armature and supply losses
        assertEquals(10, motor.current(), 0.1);
        double v = bat.terminalVoltage();
        assertEquals((v - motor.armatureResistance() * 10) / motor.torqueConstant() * 60 / (2 * Math.PI),
            motor.rpm(), 0.5);
        assertTrue(motor.rpm() < 128 * v / 120);
    }

    @Test
    void rejectsBadTerminals() {
        ElectricalGrid g = new ElectricalGrid();
        g.addDevice(new ResistorDevice(1, 1));
        assertThrows(IllegalArgumentException.class,
            () -> g.connect(new Terminal(1, 0), new Terminal(2, 0), Wire.Gauge.LIGHT, 1));
        assertThrows(IllegalArgumentException.class,
            () -> g.connect(new Terminal(1, 0), new Terminal(1, 2), Wire.Gauge.LIGHT, 1));
        assertThrows(IllegalArgumentException.class, () -> g.addDevice(new ResistorDevice(1, 1)));
    }
}
