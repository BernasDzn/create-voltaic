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

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FuseDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import org.junit.jupiter.api.Test;

/**
 * A 240 V supply feeding a 24 Ω heater through a 16 A fuse, the heater's winding failing to
 * its frame: what happens depends on how the neutral and the frame are earthed.
 */
class GroundFaultTest {
    static final double DT = 0.05;

    /** Supply (1), fuse (2) in the line, heater (3) with a frame; the neutral earthed at a stake (4) unless {@code it}. */
    static final class Rig {
        final ElectricalGrid g = new ElectricalGrid();
        final SignalSourceDevice supply;
        final FuseDevice fuse = new FuseDevice(2, 16);
        final ResistorDevice heater = new ResistorDevice(3, 24);
        final EarthElectrodeDevice neutralStake = stake(4, 0);
        final Frame frame;

        Rig(boolean it, double volts) {
            Waveform w = new Waveform();
            w.shape = Waveform.Shape.SINE;
            w.frequency = 50;
            w.amplitude = volts * Math.sqrt(2);
            supply = new SignalSourceDevice(1, w, 0.05, Device.Domain.AC);
            g.addDevice(supply);
            g.addDevice(fuse);
            g.addDevice(heater);
            frame = g.fitFrame(heater, 240);
            g.connect(supply.terminal(0), fuse.terminal(0), Wire.Gauge.MEDIUM, 5);
            g.connect(fuse.terminal(1), heater.terminal(0), Wire.Gauge.MEDIUM, 5);
            g.connect(heater.terminal(1), supply.terminal(1), Wire.Gauge.MEDIUM, 10);
            if (!it) {
                g.addDevice(neutralStake);
                g.connect(supply.terminal(1), neutralStake.terminal(0), Wire.Gauge.MEDIUM, 2);
            }
        }

        void run(double seconds) {
            for (int i = 0; i < Math.round(seconds / DT); i++) {
                g.tick(DT);
            }
        }
    }

    static EarthElectrodeDevice stake(long id, double x) {
        EarthElectrodeDevice e = new EarthElectrodeDevice(id);
        e.setSoil(x, 64, 0, 3, 100);
        return e;
    }

    @Test
    void soundDryMachineKeepsItsFrameDead() {
        Rig r = new Rig(false, 240);
        r.frame.setFooting(300);
        r.run(0.5);
        assertTrue(r.frame.frameVoltage() < 1, "frame " + r.frame.frameVoltage());
        assertTrue(r.frame.leakageCurrent() < 1e-5, "leakage " + r.frame.leakageCurrent());
        assertFalse(r.frame.isFaulted());
        // standing on nothing it floats, but through a hundred megohms: nothing to feel
        r.frame.setFooting(Double.POSITIVE_INFINITY);
        r.frame.setTouch(1 / 1500.0);
        r.run(0.5);
        assertTrue(r.frame.touchCurrent() < 1e-4, "touch " + r.frame.touchCurrent());
    }

    @Test
    void frameBondedToTheNeutralBlowsTheFuse() {
        // TN: a protective wire from the frame back to the earthed neutral
        Rig r = new Rig(false, 240);
        r.g.connect(r.heater.terminal(r.heater.frameTerminal()), r.supply.terminal(1), Wire.Gauge.MEDIUM, 10);
        r.run(0.5);
        r.frame.fail(0);
        for (int i = 0; i < 40 && !r.fuse.isBlown(); i++) {
            r.run(DT);
        }
        assertTrue(r.fuse.isBlown(), "a winding bolted to a bonded frame is a short: the fuse blows");
    }

    @Test
    void frameEarthedAtItsOwnStakeLeaksAFewAmpsAndStaysLive() {
        // TT: the frame's own earth stake far away; the soil carries the fault back
        Rig r = new Rig(false, 240);
        EarthElectrodeDevice frameStake = stake(5, 40);
        r.g.addDevice(frameStake);
        r.g.connect(r.heater.terminal(r.heater.frameTerminal()), frameStake.terminal(0), Wire.Gauge.MEDIUM, 2);
        r.run(0.5);
        r.frame.fail(0);
        r.run(2);
        double expected = 240 / (r.neutralStake.resistance() + frameStake.resistance());
        assertEquals(expected, frameStake.earthCurrent(), expected * 0.15);
        assertFalse(r.fuse.isBlown(), "a few amps through the soil never blow a 16 A fuse");
        // and the frame rises to about half the supply: dangerous to touch
        assertEquals(120, r.frame.frameVoltage(), 25);
    }

    @Test
    void touchingALiveUnearthedFrameDrivesCurrentThroughTheBody() {
        Rig r = new Rig(false, 240);
        r.run(0.5);
        r.frame.fail(0);
        r.run(0.2);
        assertTrue(r.frame.frameVoltage() > 200, "the unearthed frame floats at line voltage: " + r.frame.frameVoltage());
        r.frame.setTouch(1 / 1500.0);
        r.run(0.2);
        double expected = 240 / (1500 + r.neutralStake.resistance());
        assertEquals(expected, r.frame.touchCurrent(), expected * 0.1);
    }

    @Test
    void anUnearthedSupplyIsSafeOnTheFirstFault() {
        // IT: nothing of the supply is earthed, so a body on a live frame closes no loop
        Rig r = new Rig(true, 240);
        r.run(0.5);
        r.frame.fail(0);
        r.frame.setTouch(1 / 1500.0);
        r.run(0.5);
        assertTrue(r.frame.touchCurrent() < 1e-3, "touch current " + r.frame.touchCurrent());
    }

    @Test
    void floodingSoaksTheInsulationAndItLeaks() {
        Rig r = new Rig(false, 240);
        r.g.connect(r.heater.terminal(r.heater.frameTerminal()), r.supply.terminal(1), Wire.Gauge.MEDIUM, 10);
        r.frame.setExposure(Frame.Exposure.FLOODED);
        r.run(240);
        assertTrue(r.frame.moisture() > 0.9, "moisture " + r.frame.moisture());
        assertTrue(r.frame.leakageCurrent() > 0.03, "a soaked machine leaks tens of milliamps: " + r.frame.leakageCurrent());
        r.frame.setExposure(Frame.Exposure.DRY);
        r.run(1200);
        assertTrue(r.frame.leakageCurrent() < 0.005, "and dries out again: " + r.frame.leakageCurrent());
    }

    @Test
    void overvoltageFlashesTheInsulationOver() {
        // a 240 V heater put on 5 kV, its frame standing on damp ground
        Rig r = new Rig(false, 5000);
        r.frame.setFooting(100);
        r.run(0.1);
        assertTrue(r.frame.isFaulted(), "7 kV peak is past what 240 V insulation stands");
    }
}
