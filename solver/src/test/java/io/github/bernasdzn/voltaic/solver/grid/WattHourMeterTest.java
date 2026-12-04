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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WattHourMeterDevice;
import org.junit.jupiter.api.Test;

class WattHourMeterTest {
    static final double DT = 0.05;

    /** A load of resistance and inductance in series: a motor-like lagging power factor. */
    static final class RlLoad extends TwoTerminalDevice<SeriesRl> {
        final double r, l;

        RlLoad(long id, double r, double l) {
            super(id);
            this.r = r;
            this.l = l;
        }

        @Override
        public Domain domain() {
            return Domain.ANY;
        }

        Signal vi;

        @Override
        protected SeriesRl createElement(Circuit circuit, int a, int b) {
            return circuit.add(new SeriesRl(a, b, r, l));
        }

        @Override
        protected void builtExtra(Circuit circuit, int[] t) {
            SeriesRl e = element;
            vi = measure(() -> e.voltageDiff() * e.current());
        }

        /** The exact mean of v times i over the last tick. */
        double exactPower() {
            return vi == null ? 0 : vi.timeMean();
        }
    }

    /** source + and - into the meter's line side, the meter's load side to the load. */
    static Connection meter(ElectricalGrid g, Device src, int srcPlus, int srcMinus, WattHourMeterDevice m,
                            Device load) {
        g.connect(src.terminal(srcPlus), m.terminal(0), Wire.Gauge.HEAVY, 2);
        g.connect(src.terminal(srcMinus), m.terminal(1), Wire.Gauge.HEAVY, 2);
        g.connect(m.terminal(2), load.terminal(0), Wire.Gauge.HEAVY, 2);
        return g.connect(m.terminal(3), load.terminal(1), Wire.Gauge.HEAVY, 2);
    }

    /** Runs {@code ticks} ticks and returns the energy the load took meanwhile, watt-hours. */
    static double run(ElectricalGrid g, TwoTerminalDevice<?> load, int ticks) {
        double wh = 0;
        for (int i = 0; i < ticks; i++) {
            g.tick(DT);
            wh += (load instanceof RlLoad rl ? rl.exactPower() : load.power()) * DT / 3600;
        }
        return wh;
    }

    @Test
    void countsTheEnergyOfADcLoad() {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice bat = new BatteryDevice(1, 120, 400, 0.01, 1);
        WattHourMeterDevice m = new WattHourMeterDevice(2);
        ResistorDevice load = new ResistorDevice(3, 12);   // about 1.2 kW
        g.addDevice(bat);
        g.addDevice(m);
        g.addDevice(load);
        Connection neutral = meter(g, bat, 1, 0, m, load);
        double wh = run(g, load, 1200);                     // a minute
        assertTrue(m.speed() > 0, "disc turns forwards");
        assertEquals(load.power(), m.discPower(), 0.01 * load.power(), "the disc's speed is the power");
        // the disc lags its load by its time constant; give it time to run down, then compare
        g.disconnect(neutral);
        run(g, load, 200);
        assertEquals(0, m.speed(), "stops on no load");
        double registered = m.registerKwh() * 1000;
        assertEquals(wh, registered, 0.005 * wh, "registered " + registered + " Wh of " + wh);
        assertTrue(wh > 15, "about 20 Wh in a minute at 1.2 kW: " + wh);
    }

    @Test
    void readsTruePowerNotVoltAmperesOnAc() {
        for (double hz : new double[] {50, 60}) {
            ElectricalGrid g = new ElectricalGrid();
            SignalSourceDevice ac = new SignalSourceDevice(1, Waveform.sineRms(240, hz, 0), 0.05, Device.Domain.ANY);
            WattHourMeterDevice m = new WattHourMeterDevice(2);
            // 10 ohm + 40 mH: X = 12.6 to 15.1 ohm, power factor 0.55 to 0.62
            RlLoad load = new RlLoad(3, 10, 0.04);
            g.addDevice(ac);
            g.addDevice(m);
            g.addDevice(load);
            Connection neutral = meter(g, ac, 0, 1, m, load);
            double wh = run(g, load, 600);
            double pf = load.powerFactor();
            assertTrue(pf > 0.45 && pf < 0.7, hz + " Hz: lagging load, pf " + pf);
            double va = load.voltage() * load.current();
            assertEquals(load.power(), m.discPower(), 0.015 * load.power(), hz + " Hz: disc follows watts, not " + va + " VA");
            g.disconnect(neutral);
            run(g, load, 200);
            assertEquals(wh, m.registerKwh() * 1000, 0.01 * wh, hz + " Hz");
        }
    }

    @Test
    void runsBackwardsWhenPowerFlowsBack() {
        ElectricalGrid g = new ElectricalGrid();
        // a battery on the load side, charged from nothing: it feeds back into a resistor on the line side
        ResistorDevice lineLoad = new ResistorDevice(1, 12);
        WattHourMeterDevice m = new WattHourMeterDevice(2, 1000, 0);
        BatteryDevice bat = new BatteryDevice(3, 120, 400, 0.01, 1);
        g.addDevice(lineLoad);
        g.addDevice(m);
        g.addDevice(bat);
        g.connect(lineLoad.terminal(0), m.terminal(0), Wire.Gauge.HEAVY, 2);
        g.connect(lineLoad.terminal(1), m.terminal(1), Wire.Gauge.HEAVY, 2);
        g.connect(m.terminal(2), bat.terminal(1), Wire.Gauge.HEAVY, 2);
        g.connect(m.terminal(3), bat.terminal(0), Wire.Gauge.HEAVY, 2);
        run(g, lineLoad, 400);
        assertTrue(m.speed() < 0, "disc turns backwards: " + m.speed());
        // 20 s at about 1.2 kW back is 6.7 Wh, a turn and a half
        assertTrue(m.revolutions() < 1000 - 1.2, "the dials run down: " + m.revolutions());
    }

    @Test
    void tooSmallALoadDoesNotStartTheDisc() {
        for (double watts : new double[] {8, 40}) {
            ElectricalGrid g = new ElectricalGrid();
            BatteryDevice bat = new BatteryDevice(1, 120, 400, 0.01, 1);
            WattHourMeterDevice m = new WattHourMeterDevice(2);
            ResistorDevice load = new ResistorDevice(3, 120 * 120 / watts);
            g.addDevice(bat);
            g.addDevice(m);
            g.addDevice(load);
            meter(g, bat, 1, 0, m, load);
            run(g, load, 100);
            if (watts < WattHourMeterDevice.STARTING_WATTS) {
                assertEquals(0, m.revolutions(), watts + " W");
            } else {
                assertTrue(m.revolutions() > 0, watts + " W");
            }
        }
    }

    static void advance(WattHourMeterDevice m, double watts, double dt) {
        m.advanceDisc(watts, dt);
    }

    @Test
    void stepLengthDoesNotChangeTheCount() {
        // the disc integrates exactly whatever the step: one long step or many short ones
        WattHourMeterDevice a = new WattHourMeterDevice(1);
        WattHourMeterDevice b = new WattHourMeterDevice(2);
        advance(a, 3000, 2.0);
        for (int i = 0; i < 40; i++) {
            advance(b, 3000, 0.05);
        }
        assertEquals(a.revolutions(), b.revolutions(), 1e-9);
        assertEquals(a.speed(), b.speed(), 1e-9);
    }

    @Test
    void ownConsumptionIsAFewWatts() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice ac = new SignalSourceDevice(1, Waveform.sineRms(240, 60, 0), 0.05, Device.Domain.ANY);
        WattHourMeterDevice m = new WattHourMeterDevice(2);
        ResistorDevice load = new ResistorDevice(3, 1e6);
        g.addDevice(ac);
        g.addDevice(m);
        g.addDevice(load);
        meter(g, ac, 0, 1, m, load);
        run(g, load, 10);
        assertEquals(240 * 240 / WattHourMeterDevice.SHUNT_RESISTANCE, m.ownConsumption(), 0.2);
        assertEquals(0, m.speed(), "no creep on no load");
    }
}
