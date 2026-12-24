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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.github.bernasdzn.voltaic.solver.element.TapeHead;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TapeHeadDevice;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A tape recorder's head: what goes on the tape comes off it again. */
class TapeHeadTest {
    private static final double DT = 0.05;
    private static final int NORMAL = MagneticTape.CELLS_PER_SECOND;

    /** A generator behind 10 kilohms on the recording terminal, 100 kilohms on the playing one. */
    private static final class Deck {
        final ElectricalGrid grid = new ElectricalGrid();
        final SignalSourceDevice gen = new SignalSourceDevice(1, Waveform.dc(6), 0.01, Device.Domain.ANY);
        final TapeHeadDevice head = new TapeHeadDevice(4);
        final Tap tap;
        final MagneticTape tape = new MagneticTape();
        final List<double[]> heard = new ArrayList<>();

        Deck() {
            ResistorDevice in = new ResistorDevice(2, 1e4), out = new ResistorDevice(3, 1e5);
            for (Device d : new Device[] {gen, in, out, head}) {
                grid.addDevice(d);
            }
            wire(gen, 0, in, 0);
            wire(in, 1, head, TapeHeadDevice.RECORD);
            wire(gen, 1, head, TapeHeadDevice.COMMON);
            wire(out, 0, head, TapeHeadDevice.PLAY);
            wire(out, 1, head, TapeHeadDevice.COMMON);
            tap = grid.tapVoltage(out.terminal(0), out.terminal(1));
        }

        void wire(Device a, int i, Device b, int j) {
            grid.connect(a.terminal(i), b.terminal(j), Wire.Gauge.LIGHT, 2);
        }

        void record(Waveform w, double seconds) {
            gen.setWaveform(w);
            head.run(tape, 0, 0, true);
            tick(0.5);
            head.run(tape, 0, NORMAL, true);
            tick(seconds);
            head.run(tape, 0, 0, false);
            tick(0.25);
        }

        void play(double speed, double seconds) {
            head.run(tape, 0, speed, false);
            tap.drain((t, v) -> {});
            for (double t = 0; t < seconds - 1e-9; t += DT) {
                tick(DT);
                tap.drain((at, v) -> heard.add(new double[] {at, v}));
            }
        }

        void tick(double seconds) {
            for (int i = 0; i < Math.round(seconds / DT); i++) {
                grid.tick(DT);
            }
        }

        /** The peak of the part of what was heard at a frequency, from 0.1 s after the start of it. */
        double at(double hertz) {
            double re = 0, im = 0, span = 0, last = heard.get(0)[0], from = last + 0.1;
            for (double[] s : heard) {
                double dt = s[0] - last;
                last = s[0];
                if (s[0] > from) {
                    re += s[1] * Math.cos(2 * Math.PI * hertz * s[0]) * dt;
                    im += s[1] * Math.sin(2 * Math.PI * hertz * s[0]) * dt;
                    span += dt;
                }
            }
            return 2 * Math.hypot(re, im) / span;
        }
    }

    private static Waveform tone(double volts, double hertz, double bias) {
        Waveform w = Waveform.sineRms(volts / Math.sqrt(2), hertz, 0);
        w.offset = bias;
        return w;
    }

    @Test
    void aToneComesBackAtItsPitchAndItsStrengthGrowsWithIt() {
        double[] back = new double[3];
        double[] pitch = {300, 1000, 2000};
        for (int k = 0; k < 3; k++) {
            Deck d = new Deck();
            d.record(tone(1, pitch[k], 6), 1);
            d.play(NORMAL, 0.9);
            back[k] = d.at(pitch[k]);
            System.out.printf("tape: %.0f Hz comes back at %.2f mV, its second %.2f, third %.2f%n", pitch[k], 1e3 * back[k],
                1e3 * d.at(2 * pitch[k]), 1e3 * d.at(3 * pitch[k]));
            assertTrue(d.at(3 * pitch[k]) < 0.1 * back[k], "clean");
        }
        // 1 V through 10 kilohms: 0.1 mA, a third of what saturates it
        assertEquals(TapeHead.LINKAGE * 2 * Math.PI * 300 / 3, back[0], 0.1 * back[0]);
        assertEquals(1000.0 / 300, back[1] / back[0], 0.4); // (some of the highs is lost to the coil and to the length of a step)
    }

    @Test
    void twiceTheSpeedIsAnOctaveUp() {
        Deck d = new Deck();
        d.record(tone(1, 500, 6), 1);
        d.play(2 * NORMAL, 0.45);
        assertTrue(d.at(1000) > 20 * d.at(500), d.at(1000) + " V against " + d.at(500));
    }

    @Test
    void withoutBiasNextToNothingStaysOnTheTape() {
        Deck with = new Deck(), without = new Deck();
        with.record(tone(1, 1000, 6), 0.5);
        with.play(NORMAL, 0.45);
        without.record(tone(1, 1000, 0), 0.5);
        without.play(NORMAL, 0.45);
        assertTrue(without.at(1000) < 0.15 * with.at(1000), without.at(1000) + " V against " + with.at(1000));
    }

    @Test
    void recordingAgainWipesWhatWasThere() {
        Deck d = new Deck();
        d.record(tone(1, 700, 6), 0.5);
        d.record(tone(1, 1500, 6), 0.5);
        d.play(NORMAL, 0.45);
        assertTrue(d.at(700) < 0.02 * d.at(1500), d.at(700) + " V against " + d.at(1500));
    }

    @Test
    void freshTapeIsSilentAndCostsNoFineSteps() {
        Deck d = new Deck();
        d.play(NORMAL, 0.5);
        assertTrue(d.grid.networks().get(0).subSteps() < 10, d.grid.networks().get(0).subSteps() + " steps a tick");
        assertEquals(0, d.at(1000), 2e-5); // (6 V leaks through the open contact)
        assertEquals(0.5 * NORMAL, d.head.place(), 1);
    }

    /** Lamps make the network one that leaves out of the solve what hardly moves: not these millivolts. */
    @Test
    void millivoltsAreHeardOnABigNetworkToo() {
        Deck d = new Deck();
        for (int i = 0; i < 20; i++) {
            LampDevice lamp = new LampDevice(100 + i, 6, 5);
            d.grid.addDevice(lamp);
            d.wire(d.gen, 0, lamp, 0);
            d.wire(d.gen, 1, lamp, 1);
        }
        d.record(tone(0.3, 400, 6), 0.5);
        d.play(NORMAL, 0.45);
        assertEquals(TapeHead.LINKAGE * 2 * Math.PI * 400 / 10, d.at(400), 0.15 * d.at(400));
    }

    /** Nor do they make up any: a coil with nothing on it rang on the last digits of what such a network solved to. */
    @Test
    void aBigNetworkMakesNoNoiseInAStillHead() {
        Deck d = new Deck();
        LampDevice lamp = new LampDevice(100, 12, 5);
        d.grid.addDevice(lamp);
        d.wire(d.gen, 0, lamp, 0);
        d.wire(d.gen, 1, lamp, 1);
        d.gen.setWaveform(tone(0.5, 50, 6));
        d.play(0, 0.5);
        double worst = d.heard.stream().filter(s -> s[0] > d.heard.get(0)[0] + 0.1).mapToDouble(s -> Math.abs(s[1])).max().orElseThrow();
        assertTrue(worst < 1e-4, worst + " V");
    }

    @Test
    void aSavedTapeIsTheSameTape() {
        MagneticTape a = new MagneticTape(), b = new MagneticTape();
        for (int i = 9000; i < 20000; i++) {
            a.write(i, Math.sin(i * 0.3) * 0.7);
        }
        assertEquals(20000, a.used());
        b.load(a.save());
        assertArrayEquals(a.save(), b.save());
        assertTrue(b.fresh(0, 7000) && !b.fresh(0, 9000));
        assertEquals(Math.sin(12000 * 0.3) * 0.7, b.at(12000), 0.02);
        assertEquals(0.7 * 0.3 * Math.cos(12000.5 * 0.3), b.slope(12000.5), 0.02);
    }
}
