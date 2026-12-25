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
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Waveform;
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
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SynchroscopeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TransformerDevice;
import org.junit.jupiter.api.Test;

/** AC on the time-domain engine: real waves from real machines, measured like instruments do. */
class AcGridTest {
    static final double DT = 0.05;

    static AlternatorDevice alternator(long id, double volts, double va) {
        AlternatorDevice a = new AlternatorDevice(id, volts, va, 128, 50);
        a.setRpm(128);
        a.excite(); // already running: its field is up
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
        MeterDevice volts = new MeterDevice(4, MeterDevice.Kind.VOLTMETER);
        g.addDevice(alt);
        g.addDevice(lamp);
        g.addDevice(hz);
        g.addDevice(volts);
        across(g, alt, lamp, Wire.Gauge.LIGHT, 10);
        across(g, alt, hz, Wire.Gauge.LIGHT, 2);
        across(g, alt, volts, Wire.Gauge.LIGHT, 2);
        run(g, 2);
        Network n = g.networks().get(0);
        assertEquals(Network.Kind.AC, n.kind());
        assertTrue(n.lastResult().ok());
        assertEquals(50, n.frequency(), 0.05, "a light load barely slows the machine");
        assertEquals(50, hz.reading(), 0.05);
        assertEquals(240, volts.reading(), 3, "true RMS of the solved sine");
        assertTrue(volts.isAlternating());
        assertEquals(240 * Math.sqrt(2), volts.meter().voltage().peak(), 6, "the peak of a real sine");
        assertTrue(lamp.brightness() > 0.9, "brightness " + lamp.brightness());
        assertEquals(lamp.power() + hz.power() + volts.power(), alt.outputPower(), 2);
        assertFalse(n.isRunningSlow());

        alt.setRpm(64);
        run(g, 2);
        assertEquals(25, n.frequency(), 0.2, "frequency follows the shaft");
        assertTrue(lamp.brightness() < 0.2, "and so does the voltage");
    }

    @Test
    void loadSlowsTheMachineByItsDroop() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 10_000);
        ResistorDevice load = new ResistorDevice(2, 240 * 240 / 10_000.0);
        g.addDevice(alt);
        g.addDevice(load);
        across(g, alt, load, Wire.Gauge.HEAVY, 2);
        run(g, 3);
        double f = g.networks().get(0).frequency();
        assertTrue(f < 49.2 && f > 47.5, "full load pulls the frequency down by the droop: " + f);
        assertEquals(alt.outputPower(), alt.shaftPower(), 0.05 * alt.outputPower(), "the shaft supplies it");
    }

    @Test
    void acAndDcShareANetworkAndDoWhatPhysicsSays() {
        // no "mixed network" fault: a battery across an alternator simply drives a DC
        // current through its low-resistance armature, on top of the AC
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 10_000);
        BatteryDevice bat = new BatteryDevice(2, 120, 40, 0.25, 1);
        g.addDevice(alt);
        g.addDevice(bat);
        across(g, alt, bat, Wire.Gauge.MEDIUM, 5);
        run(g, 1);
        Network n = g.networks().get(0);
        assertEquals(1, g.networks().size());
        assertTrue(n.lastResult().ok());
        assertTrue(Math.abs(bat.meter().current().mean()) > 100, "the battery shorts through the armature: "
            + bat.meter().current().mean());
        assertTrue(bat.meter().current().acRms() > 100, "with the alternator's AC on top: "
            + bat.meter().current().acRms());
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
        run(g, 2);
        assertTrue(direct < 0.2 * 10_000, "a long low-voltage run wastes most of the power: " + direct);
        assertTrue(r.power() > 0.85 * 10_000, "high voltage gets it there: " + r.power());
        assertEquals(2400, up.secondaryReading(), 250);
        assertTrue(up.losses() > 0 && up.losses() < 0.03 * 20_000, "copper and iron losses: " + up.losses());
        assertTrue(up.saturation() < 1, "a core at rated voltage stays below the knee: " + up.saturation());

        double before = r.voltage();
        down.setTap(2);
        run(g, 0.5);
        assertTrue(r.voltage() > 1.08 * before, "raising the tap raises the voltage: " + r.voltage());
    }

    @Test
    void transformerOnDcSaturates() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 40, 0.25, 1);
        TransformerDevice t = new TransformerDevice(2, 120, 12, 1000, 50);
        g.addDevice(bat);
        g.addDevice(t);
        g.connect(bat.terminal(1), t.terminal(0), Wire.Gauge.MEDIUM, 2);
        g.connect(bat.terminal(0), t.terminal(1), Wire.Gauge.MEDIUM, 2);
        run(g, 1);
        assertTrue(g.networks().get(0).lastResult().ok());
        assertTrue(t.saturation() > 1.5, "DC drives the core into saturation: " + t.saturation());
        assertTrue(Math.abs(t.primaryCurrent()) > 20 * 1000 / 120.0,
            "and only the winding resistance limits the current: " + t.primaryCurrent());
        assertTrue(Math.abs(t.secondaryCurrent()) < 0.5, "nothing comes out of the secondary: " + t.secondaryCurrent());
    }

    @Test
    void switchingOnAtAVoltageZeroDrawsAnInrush() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 100_000);
        BreakerDevice cb = new BreakerDevice(2, 400, false);
        TransformerDevice t = new TransformerDevice(3, 240, 2400, 10_000, 50);
        g.addDevice(alt);
        g.addDevice(cb);
        g.addDevice(t);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 1);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.HEAVY, 1);
        run(g, 1);
        alt.setAngle(Math.PI / 2); // the EMF, sqrt2 E cos(angle), crosses zero as the breaker closes
        cb.setClosed(true);
        g.tick(DT);
        double ratedPeak = 10_000 / 240.0 * Math.sqrt(2);
        assertTrue(cb.peakCurrent() > 2 * ratedPeak, "inrush " + cb.peakCurrent() + " A vs rated peak " + ratedPeak);
        // the core's offset flux dies away over seconds, as a real transformer's does
        run(g, 8);
        assertTrue(cb.peakCurrent() < 0.1 * ratedPeak, "then only the magnetizing current: " + cb.peakCurrent());
    }

    @Test
    void inductionMotorStartsAndSlipsUnderLoad() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 400, 100_000);
        InductionMotorDevice m = new InductionMotorDevice(2, 400, 10_000, 128, 50);
        g.addDevice(alt);
        g.addDevice(m);
        across(g, alt, m, Wire.Gauge.HEAVY, 10);
        g.tick(DT);
        double ratedCurrent = 10_000 / 400.0;
        assertTrue(m.current() > 3 * ratedCurrent, "starting current " + m.current());
        assertTrue(m.isStarting());
        run(g, 4);
        assertFalse(m.isStarting(), "the centrifugal switch cut the start capacitor out");
        assertTrue(m.rpm() > 126, "idles near synchronous speed: " + m.rpm());
        double idle = m.current();

        m.setLoadFraction(1);
        run(g, 2);
        double slip = m.slip();
        assertTrue(slip > 0.015 && slip < 0.08, "slips under rated load: " + slip);
        assertTrue(m.shaftPower() > 0.6 * 10_000, "shaft power " + m.shaftPower());
        assertTrue(m.current() > 1.5 * idle, "draws more current: " + idle + " -> " + m.current());
        assertTrue(m.powerFactor() > 0.75, "loaded power factor " + m.powerFactor());

        m.setLoadFraction(4);
        run(g, 3);
        assertTrue(m.isStalled(), "past breakdown it stalls: " + m.rpm());
    }

    @Test
    void inductionMotorWithoutSupplyStalls() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 400, 50_000);
        BreakerDevice breaker = new BreakerDevice(2, 200, false);
        InductionMotorDevice m = new InductionMotorDevice(3, 400, 10_000, 128, 50);
        g.addDevice(alt);
        g.addDevice(breaker);
        g.addDevice(m);
        g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 5);
        g.connectPorts(2, 1, 3, 0, Wire.Gauge.HEAVY, 5);
        run(g, 1);
        assertTrue(m.voltage() < 1, "no supply: " + m.voltage());
        assertTrue(m.isStalled(), "an unsupplied motor can't turn");

        breaker.setClosed(true);
        run(g, 4);
        assertFalse(m.isStalled(), "it starts once the breaker closes");
        assertTrue(m.rpm() > 124, "and comes up near synchronous speed: " + m.rpm());
    }

    @Test
    void rectifierFeedsADcLoad() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 20_000);
        RectifierLink rect = new RectifierLink(2, 3, 240, 240, 10_000);
        ResistorDevice heater = new ResistorDevice(4, 240 * 240 / 5000.0, false, Device.Domain.DC);
        MeterDevice dcVolts = new MeterDevice(5, MeterDevice.Kind.VOLTMETER);
        g.addDevice(alt);
        g.addDevice(rect.acSide());
        g.addDevice(rect.dcSide());
        g.addDevice(heater);
        g.addDevice(dcVolts);
        across(g, alt, rect.acSide(), Wire.Gauge.MEDIUM, 5);
        across(g, rect.dcSide(), heater, Wire.Gauge.MEDIUM, 5);
        across(g, rect.dcSide(), dcVolts, Wire.Gauge.LIGHT, 1);
        run(g, 3);
        assertEquals(1, g.networks().size(), "AC and DC halves share one network");
        assertTrue(heater.power() > 4000, "DC load power " + heater.power());
        assertFalse(dcVolts.isAlternating(), "the reactor smooths it to DC");
        assertTrue(dcVolts.reading() > 200 && dcVolts.reading() < 260, "DC volts " + dcVolts.reading());
        double efficiency = heater.power() / rect.acSide().power();
        assertTrue(efficiency > 0.85 && efficiency < 0.99, "valve and copper losses: " + efficiency);
        assertTrue(rect.acSide().powerFactor() < 0.97, "a rectifier draws a distorted current: "
            + rect.acSide().powerFactor());

        alt.setRpm(0);
        run(g, 2);
        assertTrue(heater.power() < 1, "no AC, no DC: " + heater.power());
    }

    @Test
    void rectifierValvesBlockBackfeed() {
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
        assertTrue(Math.abs(rect.dcSide().current()) < 0.01, "the battery can't drive the rectifier backwards: "
            + rect.dcSide().current());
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

    /** Two alternators joined by a breaker, with a synchroscope across it and a load on machine A. */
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
    void synchronizingAndSharingLoad() {
        Parallel p = new Parallel();
        p.b.setRpm(130); // incoming machine fast
        run(p.g, 3);
        assertTrue(p.sync.isLive());
        double expected = p.b.sourceFrequency() - p.a.sourceFrequency();
        assertTrue(expected > 1, "the loaded machine runs slow by its droop: " + expected);
        assertEquals(expected, p.sync.slipHz(), 0.1 * expected, "the needle turns at the slip frequency");

        // match the incoming machine's speed to the loaded bus, wait for the needle near 12 o'clock
        p.b.setRpm(125);
        run(p.g, 3);
        assertTrue(Math.abs(p.sync.slipHz()) < 0.2, "nearly in step: " + p.sync.slipHz());
        for (int i = 0; i < 400 && Math.abs(p.sync.angle()) > 0.15; i++) {
            p.g.tick(DT);
        }
        p.cb.setClosed(true);
        run(p.g, 3);
        assertTrue(p.cb.isClosed(), "closing in phase is smooth");
        assertTrue(Math.abs(p.b.outputPower()) < 0.3 * p.a.outputPower(), "at a lower set point B takes little: "
            + p.a.outputPower() + " / " + p.b.outputPower());

        p.b.setRpm(128);
        run(p.g, 6);
        assertEquals(p.a.outputPower(), p.b.outputPower(), 0.1 * p.a.outputPower(), "equal machines share the load");
        assertEquals(p.loadA.power(), p.a.outputPower() + p.b.outputPower(), 0.03 * p.loadA.power());
        assertEquals(p.a.sourceFrequency(), p.b.sourceFrequency(), 0.01, "one frequency once in step");
    }

    @Test
    void closingOutOfPhaseTripsTheBreaker() {
        Parallel p = new Parallel();
        p.b.setRpm(140);
        run(p.g, 1);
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
            if (i > 4) {
                min = Math.min(min, furnace.power());
                max = Math.max(max, furnace.power());
            }
        }
        assertTrue(min > 15_000 && max < 45_000, "about 30 kW: " + min + " .. " + max);
        assertTrue(max - min > 1000, "the arc wanders: " + min + " .. " + max);
        assertTrue(furnace.powerFactor() > 0.55 && furnace.powerFactor() < 0.85, "pf " + furnace.powerFactor());
        assertTrue(furnace.reactivePower() > 0, "inductive");
        double thd = Math.sqrt(Math.pow(furnace.meter().current().rms() / furnace.meter().current().fundamental().abs(), 2) - 1);
        assertTrue(thd > 0.05, "harmonics in the current: THD " + thd);
    }

    @Test
    void anOverloadedNetworkRunsSlowInsteadOfCheating() {
        ElectricalGrid g = new ElectricalGrid();
        AlternatorDevice alt = alternator(1, 240, 10_000);
        LampDevice lamp = new LampDevice(2, 240, 100);
        g.addDevice(alt);
        g.addDevice(lamp);
        across(g, alt, lamp, Wire.Gauge.LIGHT, 10);
        g.setBudgetNanos(1); // one sub-step a tick, far short of a tick of 50 Hz
        run(g, 1);
        Network n = g.networks().get(0);
        assertTrue(n.isRunningSlow(), "speed " + n.simulationSpeed());
        assertTrue(n.simulationSpeed() < 0.5);
        assertTrue(n.lastResult().ok());
        // the same grid on a server that has finished its tick early
        g.endTick(0.05, Runnable::run, Long.MAX_VALUE / 4);
        g.beginTick();
        assertEquals(0.05, n.lastAdvance().covered(), 1e-12, "time to spare: the whole tick");
    }

    /** A window that isn't a whole number of cycles must not bend a resistor's power (at 10 Hz it read -4 W for 10). */
    @Test
    void resistorPowerAtAnyFrequency() {
        for (double hz : new double[] {10, 12, 17, 30, 50}) {
            ElectricalGrid g = new ElectricalGrid();
            ResistorDevice load = new ResistorDevice(1, 10);
            g.addDevice(load);
            g.addDevice(new SignalSourceDevice(2, Waveform.sineRms(10, hz, 0), 0.1, Device.Domain.ANY));
            g.connectPorts(1, 0, 2, 0, Wire.Gauge.HEAVY, 1);
            for (int i = 0; i < 40; i++) {
                g.tick(0.05);
                if (i > 5) {
                    assertEquals(load.voltage() * load.current(), load.power(), 0.03, hz + " Hz, tick " + i);
                }
            }
        }
    }
}
