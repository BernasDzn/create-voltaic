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
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.ElectronicLoad;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.CurrentSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ElectronicLoadDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ThreePhaseSourceDevice;
import org.junit.jupiter.api.Test;

/** The creative test sources and the electronic load, on real networks. */
class CreativeSourcesTest {
    static final double DT = 0.05;

    static void run(ElectricalGrid g, double seconds) {
        for (int i = 0; i < Math.round(seconds / DT); i++) {
            g.tick(DT);
        }
    }

    static Waveform wave(Waveform.Shape shape, double f, double amplitude) {
        Waveform w = new Waveform();
        w.shape = shape;
        w.frequency = f;
        w.amplitude = amplitude;
        return w;
    }

    /** A source and a resistor joined by a metre of heavy wire. */
    static ElectricalGrid loaded(Device source, double ohms) {
        ElectricalGrid g = new ElectricalGrid();
        ResistorDevice r = new ResistorDevice(99, ohms);
        g.addDevice(source);
        g.addDevice(r);
        across(g, source, r, Wire.Gauge.HEAVY, 1);
        return g;
    }

    @Test
    void dcSupplyDrivesItsVoltageThroughALoad() {
        SignalSourceDevice dc = new SignalSourceDevice(1, Waveform.dc(24), 0.01, Device.Domain.DC);
        ElectricalGrid g = loaded(dc, 12);
        run(g, 0.5);
        assertEquals(24 * 12 / 12.01, -dc.voltage() * -1, 0.05); // terminal voltage, + over -
        assertEquals(2, -dc.current(), 0.01); // delivering: current flows into + from outside reads negative
        assertEquals(48, dc.outputPower(), 0.3);
    }

    @Test
    void openRelayDisconnectsTheSupply() {
        SignalSourceDevice dc = new SignalSourceDevice(1, Waveform.dc(24), 0.01, Device.Domain.DC);
        ElectricalGrid g = loaded(dc, 12);
        run(g, 0.2);
        dc.setConnected(false);
        run(g, 0.2);
        assertTrue(Math.abs(dc.current()) < 1e-6, "open: " + dc.current());
    }

    @Test
    void functionGeneratorShapesHaveTheirTrueRms() {
        double[][] cases = {
            {Waveform.Shape.SINE.ordinal(), 10 / Math.sqrt(2)},
            {Waveform.Shape.SQUARE.ordinal(), 10},
            {Waveform.Shape.TRIANGLE.ordinal(), 10 / Math.sqrt(3)},
            {Waveform.Shape.SAWTOOTH.ordinal(), 10 / Math.sqrt(3)},
        };
        for (double[] c : cases) {
            Waveform.Shape shape = Waveform.Shape.values()[(int) c[0]];
            SignalSourceDevice gen = new SignalSourceDevice(1, wave(shape, 1000, 10), 0.001, Device.Domain.ANY);
            ElectricalGrid g = loaded(gen, 1000);
            run(g, 0.2);
            assertEquals(c[1], Math.abs(gen.voltage()), c[1] * 0.02, shape + " rms");
            assertTrue(gen.isAlternating(), shape + " alternates");
        }
    }

    @Test
    void pulseMeanFollowsDuty() {
        Waveform w = wave(Waveform.Shape.PULSE, 100, 8);
        w.duty = 0.25;
        assertEquals(2, meanOf(w, 0.01), 0.05);
        w.shape = Waveform.Shape.SQUARE;
        w.offset = 1;
        assertEquals(1 + 8 * (2 * 0.25 - 1), meanOf(w, 0.01), 0.1);
    }

    static double meanOf(Waveform w, double period) {
        int n = 100_000;
        double s = 0;
        for (int i = 0; i < n; i++) {
            s += w.value(period * (i + 0.5) / n);
        }
        return s / n;
    }

    @Test
    void cornersAreBreakpoints() {
        Waveform w = wave(Waveform.Shape.SQUARE, 10, 1);
        w.duty = 0.3;
        double t = 0.0123;
        double b = w.nextBreakpoint(t);
        assertTrue(b > t && b < t + 0.1, "next corner within a period: " + b);
        // just before the falling edge the wave is high, just after the edge it is low
        double fall = 0.1 + 0.03;
        assertEquals(1, w.value(fall - 1e-6), 1e-9);
        assertEquals(-1, w.value(fall + w.edgeSeconds() + 1e-6), 1e-9);
        assertTrue(w.maxStep() <= 0.1 / Waveform.SAMPLES_PER_PERIOD + 1e-12);
    }

    @Test
    void fmStaysContinuous() {
        Waveform w = wave(Waveform.Shape.SINE, 1000, 1);
        w.modulation = Waveform.Modulation.FM;
        w.modFrequency = 10;
        w.deviation = 200;
        double prev = w.value(0);
        double h = 1e-6;
        for (int i = 1; i < 200_000; i++) {
            double v = w.value(i * h);
            // the fastest a 1.2 kHz unit sine moves in a microsecond
            assertTrue(Math.abs(v - prev) < 2 * Math.PI * 1200 * h * 1.01, "jump at " + i);
            prev = v;
        }
    }

    @Test
    void keyingFadesTheCarrierOutAndBack() {
        Waveform w = wave(Waveform.Shape.SINE, 2000, 5);
        SignalSourceDevice rf = new SignalSourceDevice(1, w, 50, Device.Domain.ANY);
        ElectricalGrid g = loaded(rf, 50);
        run(g, 0.2);
        double on = Math.abs(rf.voltage());
        assertEquals(5 / Math.sqrt(2) / 2, on, 0.05);
        rf.setKeyed(false);
        run(g, 0.1);
        assertTrue(Math.abs(rf.voltage()) < 0.01, "keyed off: " + rf.voltage());
        rf.setKeyed(true);
        run(g, 0.1);
        assertEquals(on, Math.abs(rf.voltage()), 0.05);
    }

    @Test
    void threePhaseStarLoadIsBalanced() {
        ElectricalGrid g = new ElectricalGrid();
        ThreePhaseSourceDevice src = new ThreePhaseSourceDevice(1, 400, 50, 0, 0.01);
        g.addDevice(src);
        ResistorDevice[] loads = new ResistorDevice[3];
        int[] lines = {ThreePhaseSourceDevice.L1, ThreePhaseSourceDevice.L2, ThreePhaseSourceDevice.L3};
        for (int k = 0; k < 3; k++) {
            loads[k] = new ResistorDevice(10 + k, 23.1);
            g.addDevice(loads[k]);
            g.connect(src.terminal(lines[k]), loads[k].terminal(0), Wire.Gauge.HEAVY, 1);
            g.connect(src.terminal(ThreePhaseSourceDevice.N), loads[k].terminal(1), Wire.Gauge.HEAVY, 1);
        }
        run(g, 0.5);
        assertEquals(400, src.measuredLineVoltage(), 2);
        for (int k = 0; k < 3; k++) {
            assertEquals(400 / Math.sqrt(3), Math.abs(loads[k].voltage()), 2, "phase " + k);
        }
        double expected = 3 * Math.pow(400 / Math.sqrt(3), 2) / 23.1;
        assertEquals(expected, src.outputPower(), expected * 0.02);
        assertTrue(Math.abs(src.reactivePower()) < expected * 0.01, "resistive: " + src.reactivePower());
    }

    @Test
    void currentSourceRegulatesThenHitsCompliance() {
        CurrentSourceDevice cs = new CurrentSourceDevice(1, Waveform.dc(2), 50);
        ElectricalGrid g = loaded(cs, 10);
        run(g, 0.2);
        assertEquals(20, Math.abs(cs.voltage()), 0.1);
        assertEquals(2, Math.abs(cs.current()), 0.01);
        assertTrue(!cs.isLimiting());
        cs.setWaveform(Waveform.dc(10)); // 100 V needed, 50 V allowed
        run(g, 0.2);
        assertTrue(cs.isLimiting());
        assertEquals(50, Math.abs(cs.voltage()), 0.5);
        assertEquals(5, Math.abs(cs.current()), 0.1);
    }

    @Test
    void electronicLoadHoldsCurrentAndPower() {
        SignalSourceDevice dc = new SignalSourceDevice(1, Waveform.dc(12), 0.05, Device.Domain.DC);
        ElectronicLoadDevice load = new ElectronicLoadDevice(2, ElectronicLoad.Mode.CURRENT, 10, 3, 50);
        ElectricalGrid g = new ElectricalGrid();
        g.addDevice(dc);
        g.addDevice(load);
        across(g, dc, load, Wire.Gauge.HEAVY, 1);
        run(g, 0.3);
        assertEquals(3, load.current(), 0.01);
        load.configure(ElectronicLoad.Mode.POWER, 10, 3, 50, true);
        run(g, 0.5);
        assertEquals(50, load.power(), 0.5);
        load.configure(ElectronicLoad.Mode.RESISTANCE, 6, 3, 50, true);
        run(g, 0.3);
        assertEquals(load.voltage() / 6, load.current(), 0.01);
        load.configure(ElectronicLoad.Mode.RESISTANCE, 6, 3, 50, false);
        run(g, 0.3);
        assertTrue(Math.abs(load.current()) < 1e-6);
    }

    @Test
    void constantPowerOnAWeakSupplySettlesHighOrCollapses() {
        // 120 V behind 1 ohm can give 3600 W: below that the load finds the higher of its two voltages
        SignalSourceDevice dc = new SignalSourceDevice(1, Waveform.dc(120), 1, Device.Domain.DC);
        ElectronicLoadDevice load = new ElectronicLoadDevice(2, ElectronicLoad.Mode.POWER, 10, 3, 1000);
        ElectricalGrid g = new ElectricalGrid();
        g.addDevice(dc);
        g.addDevice(load);
        across(g, dc, load, Wire.Gauge.HEAVY, 1);
        run(g, 1);
        assertEquals(1000, load.power(), 5);
        assertEquals(60 + Math.sqrt(60 * 60 - 1000), load.voltage(), 0.5);
        load.configure(ElectronicLoad.Mode.POWER, 10, 3, 4500, true);
        run(g, 2);
        assertTrue(load.voltage() < 10, "collapsed: " + load.voltage());
    }

    @Test
    void electronicLoadSinksConstantPowerFromAc() {
        SignalSourceDevice ac = new SignalSourceDevice(1, Waveform.sineRms(240, 50, 0), 0.01, Device.Domain.AC);
        ElectronicLoadDevice load = new ElectronicLoadDevice(2, ElectronicLoad.Mode.POWER, 10, 3, 1000);
        ElectricalGrid g = new ElectricalGrid();
        g.addDevice(ac);
        g.addDevice(load);
        across(g, ac, load, Wire.Gauge.HEAVY, 1);
        run(g, 1);
        assertEquals(1000, load.power(), 15);
    }
}
