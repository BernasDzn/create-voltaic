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

import io.github.bernasdzn.voltaic.solver.board.Audio;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.LoudspeakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import org.junit.jupiter.api.Test;

/** A horn loudspeaker in the grid plays the waveform the grid puts through its coil. */
class LoudspeakerTest {
    private static final double DT = 0.05;

    @Test
    void itPlaysWhatTheGeneratorMakesAtThePitchItMakesIt() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice gen = new SignalSourceDevice(1, Waveform.sineRms(2, 440, 0), 0.01, Device.Domain.ANY);
        LoudspeakerDevice horn = new LoudspeakerDevice(2, 8, 10, 1, false);
        g.addDevice(gen);
        g.addDevice(horn);
        g.connect(gen.terminal(0), horn.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(gen.terminal(1), horn.terminal(1), Wire.Gauge.LIGHT, 2);
        for (int k = 0; k < 10; k++) {
            g.tick(DT);
            horn.takeAudio();
        }
        float[] all = new float[0];
        for (int k = 0; k < 10; k++) {
            g.tick(DT);
            float[] a = horn.takeAudio();
            float[] j = java.util.Arrays.copyOf(all, all.length + a.length);
            System.arraycopy(a, 0, j, all.length, a.length);
            all = j;
        }
        // half a second at 8 kHz, give or take a sample per tick
        assertEquals(Audio.RATE * 10 * DT, all.length, 12);
        int crossings = 0;
        double peak = 0;
        for (int i = 1; i < all.length; i++) {
            if (all[i - 1] < 0 && all[i] >= 0) {
                crossings++;
            }
            peak = Math.max(peak, Math.abs(all[i]));
        }
        double pitch = crossings / (all.length / (double) Audio.RATE);
        // full volume is the current of 1 W in the coil's resistance, 0.354 A; 2 V rms peaks at 2.83 V,
        // through 8 ohm and the voice coil's 1.3 ohm of reactance at 440 Hz
        System.out.printf("horn: %d samples, pitch %.1f Hz, peak %.3f, loudness %.3f%n", all.length, pitch, peak,
            horn.loudness());
        assertEquals(440, pitch, 6);
        double z = Math.hypot(8, 2 * Math.PI * 440 * 8 * LoudspeakerDevice.COIL_TIME_CONSTANT);
        assertEquals(2 * Math.sqrt(2) / z / Math.sqrt(1 / 8.0), peak, 0.03);
        assertEquals(0.25 / Math.sqrt(10 / 8.0), horn.loudness(), 0.02, "rms over the rated current");
        assertFalse(horn.burnt());
    }

    @Test
    void heldFarOverItsRatingTheCoilBurnsOpen() {
        ElectricalGrid g = new ElectricalGrid();
        SignalSourceDevice gen = new SignalSourceDevice(1, Waveform.sineRms(40, 200, 0), 0.01, Device.Domain.ANY);
        LoudspeakerDevice horn = new LoudspeakerDevice(2, 8, 10, 1, false);
        g.addDevice(gen);
        g.addDevice(horn);
        g.connect(gen.terminal(0), horn.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(gen.terminal(1), horn.terminal(1), Wire.Gauge.LIGHT, 2);
        for (int k = 0; k < 60 && !horn.burnt(); k++) {
            g.tick(DT);
        }
        assertTrue(horn.burnt(), "200 W into a 10 W horn");
        g.tick(DT);
        g.tick(DT);
        assertTrue(horn.current() < 0.01, "open coil: " + horn.current());
    }
}
