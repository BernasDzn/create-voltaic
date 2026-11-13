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

import static io.github.bernasdzn.voltaic.solver.grid.ElectricalGridTest.across;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ArcFurnaceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.InductionMotorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.MeterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RectifierLink;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SynchroscopeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import org.junit.jupiter.api.Test;

class AcGridTest {
    static final double DT = 0.05;

    static AlternatorDevice alternator(long id, double volts, double va) {
        AlternatorDevice a = new AlternatorDevice(id, volts, va, 128, 50);
        a.setRpm(128);
        return a;
    }

    static void run(ElectricalGrid g, double seconds) {
        for (int i = 0; i < Math.round(seconds / DT); i++) {
            g.tick(DT);
        }
    }

    @Test
    void alternatorLightsALamp() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 10_000);
        LampDevice lamp = new LampDevice(2, 240, 100);
        MeterDevice hz = new MeterDevice(3, MeterDevice.Kind.FREQUENCY);
        g.addDevice(alt);
        g.addDevice(lamp);
        g.addDevice(hz);
        across(g, alt, lamp, Wire.Gauge.LIGHT, 10);
        across(g, alt, hz, Wire.Gauge.LIGHT, 2);
        run(g, 2);
        Network n = g.networks().get(0);
        assertEquals(Network.Kind.AC, n.kind());
        assertEquals(50, n.frequency(), 1e-9);
        assertEquals(50, hz.reading(), 1e-9);
        assertTrue(lamp.brightness() > 0.9, "brightness " + lamp.brightness());
        assertEquals(lamp.power() + hz.power(), alt.outputPower(), 0.5);

        alt.setRpm(64);
        run(g, 2);
        assertEquals(25, n.frequency(), 1e-9, "frequency follows the shaft");
        assertTrue(lamp.brightness() < 0.2, "and so does the voltage");
    }

    @Test
    void mixingAcAndDcIsAFault() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 10_000);
        BatteryDevice bat = new BatteryDevice(2, 120, 40, 0.25, 1);
        g.addDevice(alt);
        g.addDevice(bat);
        across(g, alt, bat, Wire.Gauge.MEDIUM, 5);
        run(g, 0.5);
        Network n = g.networks().get(0);
        assertEquals(Network.Kind.MIXED, n.kind());
        assertNull(n.lastResult());
        assertEquals(0, alt.outputPower(), 1e-9);
    }

    @Test
    void transformersMakeLongLinesWorthIt() {
        // 10 kW over 400 m of light cable: direct at 240 V, then stepped up to 2400 V
        double load = 240 * 240 / 10_000.0;
        double direct;
        {
            ElectricalGrid g = new ElectricalGrid();
            AlternatorDevice alt = alternator(1, 240, 20_000);
            ResistorDevice r = new ResistorDevice(2, load);
            g.addDevice(alt);
            g.addDevice(r);
            across(g, alt, r, Wire.Gauge.LIGHT, 400);
            run(g, 1);
            direct = r.power();
        }
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 20_000);
        TransformerDevice up = new TransformerDevice(2, 240, 2400, 20_000, 50);
        TransformerDevice down = new TransformerDevice(3, 2400, 240, 20_000, 50);
        ResistorDevice r = new ResistorDevice(4, load);
        for (Device d : new Device[] {alt, up, down, r}) {
            g.addDevice(d);
        }
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 3);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.LIGHT, 400);
        g.connectPorts(3, 1, 4, 0, Wire.Gauge.HEAVY, 3);
        run(g, 1);
        assertTrue(direct < 0.2 * 10_000, "a long low-voltage run wastes most of the power: " + direct);
        assertTrue(r.power() > 0.85 * 10_000, "high voltage gets it there: " + r.power());
        assertEquals(2400, up.secondaryReading(), 250);

        double before = r.voltage();
        down.setTap(2);
        run(g, 0.2);
        assertTrue(r.voltage() > 1.08 * before, "raising the tap raises the voltage: " + r.voltage());
    }

    @Test
    void transformerOnDcIsAFault() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 40, 0.25, 1);
        TransformerDevice t = new TransformerDevice(2, 120, 12, 1000, 50);
        g.addDevice(bat);
        g.addDevice(t);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        run(g, 0.1);
        assertEquals(Network.Kind.MIXED, g.networks().get(0).kind());
    }

    @Test
    void inductionMotorSlipsUnderLoad() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 400, 50_000);
        InductionMotorDevice m = new InductionMotorDevice(2, 400, 10_000, 128, 50);
        g.addDevice(alt);
        g.addDevice(m);
        across(g, alt, m, Wire.Gauge.MEDIUM, 10);
        for (int i = 0; i < 25; i++) {
            m.setLoadFraction(0);
            g.tick(DT);
        }
        assertEquals(128, m.synchronousRpm(), 1e-9);
        double idle = m.current();
        assertTrue(m.rpm() > 127, "idles near synchronous speed: " + m.rpm());
        assertTrue(m.powerFactor() < 0.5, "an idling motor has a poor power factor: " + m.powerFactor());

        for (int i = 0; i < 10; i++) {
            m.setLoadFraction(1);
            g.tick(DT);
        }
        assertTrue(m.rpm() < 125 && m.rpm() > 122, "rated slip: " + m.rpm());
        assertTrue(m.shaftPower() > 0.6 * 10_000, "shaft power " + m.shaftPower());
        assertTrue(m.current() > 2 * idle);
        assertTrue(m.powerFactor() > 0.75, "loaded power factor " + m.powerFactor());

        m.setLoadFraction(3);
        g.tick(DT);
        assertTrue(m.isStalled(), "past breakdown it stalls");
    }

    @Test
    void inductionMotorWithoutSupplyStalls() {
        // found in game: a motor behind an open breaker still sees the alternator's
        // frequency, and with no load it used to run at synchronous speed on no voltage
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 400, 50_000);
        BreakerDevice breaker = new BreakerDevice(2, 60, false);
        InductionMotorDevice m = new InductionMotorDevice(3, 400, 10_000, 128, 50);
        g.addDevice(alt);
        g.addDevice(breaker);
        g.addDevice(m);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 5);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.MEDIUM, 5);
        for (int i = 0; i < 25; i++) {
            m.setLoadFraction(0);
            g.tick(DT);
        }
        assertTrue(m.voltage() < 1, "no supply: " + m.voltage());
        assertTrue(m.isStalled(), "an unsupplied motor can't turn, slip " + m.slip());

        breaker.setClosed(true);
        for (int i = 0; i < 25; i++) {
            m.setLoadFraction(0);
            g.tick(DT);
        }
        assertFalse(m.isStalled(), "it starts once the breaker closes");
        assertTrue(m.rpm() > 127, "and idles near synchronous speed: " + m.rpm());
    }

    @Test
    void rectifierFeedsADcLoad() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 20_000);
        RectifierLink rect = new RectifierLink(2, 3, 240, 240, 10_000);
        ResistorDevice heater = new ResistorDevice(4, 240 * 240 / 5000.0, false, Device.Domain.DC);
        g.addDevice(alt);
        g.addDevice(rect.acSide());
        g.addDevice(rect.dcSide());
        g.addDevice(heater);
        across(g, alt, rect.acSide(), Wire.Gauge.MEDIUM, 5);
        across(g, rect.dcSide(), heater, Wire.Gauge.MEDIUM, 5);
        run(g, 3);
        assertEquals(2, g.networks().size());
        assertTrue(heater.power() > 4000, "DC load power " + heater.power());
        assertEquals(heater.power() / RectifierLink.EFFICIENCY, rect.acSide().power(), 0.05 * heater.power());
        assertTrue(alt.outputPower() > heater.power());

        alt.setRpm(0);
        run(g, 1);
        assertTrue(heater.power() < 1, "no AC, no DC");
    }

    @Test
    void rectifierValveBlocksBackfeed() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 20_000);
        RectifierLink rect = new RectifierLink(2, 3, 240, 120, 5_000);
        BatteryDevice bat = new BatteryDevice(4, 120, 40, 0.25, 1);
        g.addDevice(alt);
        g.addDevice(rect.acSide());
        g.addDevice(rect.dcSide());
        g.addDevice(bat);
        across(g, alt, rect.acSide(), Wire.Gauge.MEDIUM, 5);
        // battery terminal 1 is positive
        g.connect(rect.dcSide().terminal(0), bat.terminal(1), Wire.Gauge.MEDIUM, 5);
        g.connect(rect.dcSide().terminal(1), bat.terminal(0), Wire.Gauge.MEDIUM, 5);
        alt.setRpm(0);
        run(g, 1);
        assertTrue(Math.abs(rect.dcSide().current()) < 1e-3, "the battery can't drive the rectifier backwards");
    }

    @Test
    void breakerTripsOnAShortAndRecloses() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 20_000);
        BreakerDevice cb = new BreakerDevice(2, 40, true);
        ResistorDevice load = new ResistorDevice(3, 240 / 20.0);
        g.addDevice(alt);
        g.addDevice(cb);
        g.addDevice(load);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.MEDIUM, 2);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.MEDIUM, 2);
        run(g, 2);
        assertTrue(cb.isClosed());
        assertEquals(20, load.current(), 1.5);

        load.setResistance(0.05);
        g.tick(DT);
        g.tick(DT);
        assertTrue(cb.isTripped(), "the magnetic trip opens on a short");
        assertFalse(cb.isClosed());
        g.tick(DT);
        assertTrue(load.current() < 0.01);

        load.setResistance(240 / 20.0);
        cb.setClosed(true);
        run(g, 1);
        assertTrue(cb.isClosed() && !cb.isTripped());
        assertEquals(20, load.current(), 1.5);
    }

    /** Two alternators joined by a breaker, with a synchroscope across it and a load on each side. */
    private static final class Parallel {
        final ElectricalGrid g = new ElectricalGrid();
        final AlternatorDevice a = alternator(1, 240, 10_000);
        final AlternatorDevice b = alternator(2, 240, 10_000);
        final BreakerDevice cb = new BreakerDevice(3, 50, false);
        final SynchroscopeDevice sync = new SynchroscopeDevice(4);
        final ResistorDevice loadA = new ResistorDevice(5, 240 * 240 / 6000.0);

        Parallel() {
            for (Device d : new Device[] {a, b, cb, sync, loadA}) {
                g.addDevice(d);
            }
            across(g, a, loadA, Wire.Gauge.HEAVY, 2);
            g.connectPorts(1, 0, 3, 0, Wire.Gauge.HEAVY, 2);
            g.connectPorts(2, 0, 3, 1, Wire.Gauge.HEAVY, 2);
            g.connectPorts(1, 0, 4, 0, Wire.Gauge.LIGHT, 2);
            g.connectPorts(2, 0, 4, 1, Wire.Gauge.LIGHT, 2);
        }
    }

    @Test
    void synchroscopeShowsSlipAndInPhaseMachinesShareLoad() {
        Parallel p = new Parallel();
        p.b.setRpm(130); // incoming machine fast
        run(p.g, 3);
        assertTrue(p.sync.isLive());
        double expected = (130 - 128) / 128.0 * 50;
        assertEquals(expected, p.sync.slipHz(), 0.1 * expected, "needle turns at the slip frequency");

        p.b.setRpm(128);
        run(p.g, 10);
        assertEquals(0, p.sync.slipHz(), 0.05);
        // the loaded machine's voltage lags its EMF by its load angle, a few degrees
        assertEquals(0, p.sync.angle(), 0.3, "same speed pulls into step");

        p.cb.setClosed(true);
        run(p.g, 3);
        assertTrue(p.cb.isClosed(), "closing in phase is smooth");
        assertEquals(p.a.outputPower(), p.b.outputPower(), 0.1 * p.a.outputPower(), "equal machines share the load");
        assertEquals(6000, p.a.outputPower() + p.b.outputPower(), 300);
    }

    @Test
    void closingOutOfPhaseTripsTheBreaker() {
        Parallel p = new Parallel();
        p.b.setRpm(140);
        run(p.g, 1);
        // wait until the machines are well out of phase, then close
        for (int i = 0; i < 200 && Math.abs(p.sync.angle()) < 2.5; i++) {
            p.g.tick(DT);
        }
        assertTrue(Math.abs(p.sync.angle()) >= 2.5);
        p.cb.setClosed(true);
        run(p.g, 0.5);
        assertTrue(p.cb.isTripped(), "closing out of phase drives a huge circulating current");
    }

    @Test
    void arcFurnaceIsAHeavyFlickeringLoad() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 2400, 100_000);
        ArcFurnaceDevice furnace = new ArcFurnaceDevice(2, 2400, 40_000, 50);
        g.addDevice(alt);
        g.addDevice(furnace);
        across(g, alt, furnace, Wire.Gauge.MEDIUM, 10);
        run(g, 1);
        assertTrue(Math.abs(furnace.power()) < 200, "idle draws little: " + furnace.power());

        furnace.setArcing(true);
        double min = Double.MAX_VALUE;
        double max = 0;
        for (int i = 0; i < 40; i++) {
            g.tick(DT);
            min = Math.min(min, furnace.power());
            max = Math.max(max, furnace.power());
        }
        assertTrue(min > 20_000 && max < 40_000, "about 30 kW: " + min + " .. " + max);
        assertTrue(max - min > 1000, "the arc wanders: " + min + " .. " + max);
        assertTrue(furnace.powerFactor() > 0.6 && furnace.powerFactor() < 0.85, "pf " + furnace.powerFactor());
        assertTrue(furnace.reactivePower() > 0, "inductive");
    }
}
