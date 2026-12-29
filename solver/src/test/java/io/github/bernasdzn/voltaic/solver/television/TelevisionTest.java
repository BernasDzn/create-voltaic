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
package io.github.bernasdzn.voltaic.solver.television;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The whole way of a picture: the station's coder and transmitter, the air, and a set. */
class TelevisionTest {
    private static final float[] MAINS = {1};

    /** A picture as a tube shows it, from what the beam draws. */
    static final class Tube {
        final int w = 320, h = 240;
        final float[] glow = new float[w * h];

        void draw(Receiver set) {
            for (int i = 0; i < glow.length; i++) {
                glow[i] *= 0.45f;
            }
            for (int k = 0; k < set.lineCount(); k++) {
                Receiver.Line l = set.lines()[k];
                for (int y = (int) (l.y * h - 2); y <= l.y * h + 2; y++) {
                    if (y < 0 || y >= h) {
                        continue;
                    }
                    double d = (y + 0.5 - l.y * h) / 0.9, spot = Math.exp(-d * d);
                    for (int x = Math.max(0, (int) (l.left * w)); x < Math.min(w, l.right * w); x++) {
                        int c = (int) ((x + 0.5 - l.left * w) / ((l.right - l.left) * w) * Standard.COLUMNS);
                        glow[y * w + x] += (float) spot * l.light[Math.max(0, Math.min(Standard.COLUMNS - 1, c))];
                    }
                }
            }
        }

        void save(String name) {
            String dir = System.getProperty("television.pictures", "");
            if (dir.isEmpty()) {
                return;
            }
            BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            for (int i = 0; i < glow.length; i++) {
                int v = (int) (255 * Math.pow(Math.min(1, glow[i]), 1 / 2.2));
                im.setRGB(i % w, i / w, v << 16 | v << 8 | v);
            }
            try {
                javax.imageio.ImageIO.write(im, "png", new File(dir, name + ".png"));
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private static Tube watch(double volts, int fields, Receiver set) {
        Transmitter station = new Transmitter("Channel 1");
        float[] out = new float[Standard.FIELD];
        Tube tube = new Tube();
        for (int i = 0; i < fields; i++) {
            station.send(null, out);
            set.fromAerial(List.of(new Receiver.Carrier(out, volts, 700, 5)), MAINS, 1);
            tube.draw(set);
        }
        return tube;
    }

    @Test
    void aStrongStationStandsStill() {
        Receiver set = new Receiver(3);
        watch(5e-3, 60, set).save("strong");
        assertTrue(set.steadiness() > 0.95, "steadiness " + set.steadiness());
    }

    @Test
    void fadesIntoSnow() {
        for (double uv : new double[] {500, 100, 50, 25, 12, 6, 2, 0}) {
            Receiver set = new Receiver(3);
            watch(uv * 1e-6, 80, set).save("fade" + (int) uv);
            System.out.println(uv + " uV: " + set.steadiness());
        }
    }

    /** What a tone sung into the camera comes out as: its size, and what isn't the tone. */
    private static double[] tone(double volts) {
        Coder coder = new Coder();
        Transmitter station = new Transmitter("x");
        Receiver set = new Receiver(9);
        float[] out = new float[Standard.FIELD], emf = new float[Standard.FIELD], light = new float[Standard.ROWS * Standard.COLUMNS];
        java.util.Arrays.fill(light, 0.4f);
        double re = 0, im = 0, all = 0;
        int n = 0;
        for (int f = 0; f < 80; f++) {
            float[] sound = new float[400];
            for (int i = 0; i < 400; i++) {
                sound[i] = (float) (0.5 * Math.sin(2 * Math.PI * 500 * (f * 400 + i) / 8000.0));
            }
            coder.code(light, sound, emf);
            station.send(emf, out);
            if (volts > 0) {
                set.fromAerial(List.of(new Receiver.Carrier(out, volts, 700, 5)), MAINS, 1);
            } else {
                set.fromLine(emf, MAINS, 1);
            }
            assertTrue(set.sound().length == 400);
            for (int i = 0; i < 400 && f >= 60; i++, n++) {
                double a = 2 * Math.PI * 500 * n / 8000.0;
                re += set.sound()[i] * Math.cos(a);
                im += set.sound()[i] * Math.sin(a);
                all += set.sound()[i] * set.sound()[i];
            }
        }
        double size = 2 * Math.hypot(re, im) / n;
        return new double[] {size, Math.sqrt(Math.max(0, all / n - size * size / 2)) / (size / Math.sqrt(2))};
    }

    @Test
    void soundComesAlong() {
        for (double v : new double[] {0, 5e-3, 1e-4, 2.5e-5, 1e-5}) {
            double[] t = tone(v);
            System.out.printf("%.0f uV: tone %.2f, rest %.3f%n", v * 1e6, t[0], t[1]);
            if (v == 0 || v > 5e-5) {
                assertTrue(t[0] > 0.4 && t[0] < 0.6 && t[1] < 0.1, "tone " + t[0] + " rest " + t[1]);
            }
        }
    }

    private static final class World {
        final ElectricalGrid grid = new ElectricalGrid();
        final SignalDevice camera = new SignalDevice(1, SignalDevice.Port.PICTURE_OUT), set = new SignalDevice(2, SignalDevice.Port.PICTURE_IN, SignalDevice.Port.CARRIER_IN),
            other = new SignalDevice(3, SignalDevice.Port.PICTURE_IN), aerial = new SignalDevice(4, SignalDevice.Port.AERIAL);

        World() {
            for (Device d : List.of(camera, set, other, aerial)) {
                grid.addDevice(d);
            }
        }

        void wire(SignalDevice a, int pa, SignalDevice b, int pb) {
            grid.connect(new Terminal(a.id(), 2 * pa), new Terminal(b.id(), 2 * pb), Wire.Gauge.LIGHT, 10);
            grid.connect(new Terminal(a.id(), 2 * pa + 1), new Terminal(b.id(), 2 * pb + 1), Wire.Gauge.LIGHT, 10);
        }

        double share(SignalDevice in, int pi, SignalDevice from, int po) {
            grid.tick(0.05);
            grid.networks().forEach(n -> n.prepareDrivingPoints(0.05));
            return in.share(pi, from, po);
        }
    }

    @Test
    void aLineGoesWhereItIsWired() {
        World w = new World();
        assertEquals(0, w.share(w.set, 0, w.camera, 0), 1e-6);
        w.wire(w.camera, 0, w.set, 0);
        assertEquals(1, w.share(w.set, 0, w.camera, 0), 0.01);
        w.wire(w.set, 0, w.other, 0);
        assertEquals(2 / 3.0, w.share(w.other, 0, w.camera, 0), 0.01);
        w.wire(w.aerial, 0, w.set, 1);
        assertEquals(1, w.share(w.set, 1, w.aerial, 0), 0.01);
        assertEquals(0, w.share(w.set, 1, w.camera, 0), 1e-6);
    }

    @Test
    void theMainsMayBeEither() {
        for (double hz : new double[] {0, 50}) {
            ElectricalGrid grid = new ElectricalGrid();
            Waveform mains = hz == 0 ? Waveform.dc(240) : Waveform.sineRms(240, hz, 0);
            grid.addDevice(new SignalSourceDevice(1, mains, 0.1, Device.Domain.ANY));
            SetSupplyDevice s = new SetSupplyDevice(2, 240, 90, true);
            grid.addDevice(s);
            grid.connect(new Terminal(1, 0), new Terminal(2, 0), Wire.Gauge.LIGHT, 5);
            grid.connect(new Terminal(1, 1), new Terminal(2, 1), Wire.Gauge.LIGHT, 5);
            long t0 = System.nanoTime();
            for (int i = 0; i < 200; i++) {
                grid.tick(0.05);
            }
            float lo = 9, hi = 0;
            for (float v : s.direct()) {
                lo = Math.min(lo, v);
                hi = Math.max(hi, v);
            }
            System.out.printf("%.0f Hz: %.1f W, direct %.3f to %.3f, heat %.2f, vigour %.2f, %.3f ms a tick%n", hz, s.power(), lo, hi, s.heat(), s.vigour(),
                (System.nanoTime() - t0) / 200e6);
            assertTrue(s.vigour() > 0.85 && hi < 1.15, "vigour " + s.vigour());
        }
    }

    @Test
    void reach() {
        for (double km : new double[] {0.1, 0.5, 1, 2, 3, 5, 8, 12, 20}) {
            Propagation.Aerial a = new Propagation.Aerial(0, 80, 0, 64, 0, 1, 0), b = new Propagation.Aerial(km * 1000, 72, 0, 64, 0, -1, 0);
            double[] hill = new double[31];
            java.util.Arrays.fill(hill, 64);
            double flat = Propagation.volts(1, 45e6, a, b, hill);
            hill[10] = 100;
            System.out.printf("%.1f km: %.0f uV, behind a hill %.0f uV%n", km, flat * 1e6 / 2, Propagation.volts(1, 45e6, a, b, hill) * 1e6 / 2);
        }
    }

    @Test
    void howLongItTakes() {
        Transmitter station = new Transmitter("Channel 1");
        Receiver set = new Receiver(3);
        CameraTube tube = new CameraTube(1);
        Coder coder = new Coder();
        float[] out = new float[Standard.FIELD], emf = new float[Standard.FIELD], light = new float[Standard.ROWS * Standard.COLUMNS];
        java.util.Arrays.fill(light, 0.4f);
        long[] t = new long[4];
        for (int i = 0; i < 400; i++) {
            if (i == 200) {
                t = new long[4];
            }
            long a = System.nanoTime();
            float[] p = tube.scan(light, coder.second(), 1);
            coder.code(p, new float[400], emf);
            long b = System.nanoTime();
            station.send(emf, out);
            long c = System.nanoTime();
            set.fromAerial(List.of(new Receiver.Carrier(out, 1e-4, 700, 5)), MAINS, 1);
            long d = System.nanoTime();
            t[0] += b - a;
            t[1] += c - b;
            t[2] += d - c;
        }
        System.out.printf("camera %.2f ms, transmitter %.2f ms, set %.2f ms%n", t[0] / 200e6, t[1] / 200e6, t[2] / 200e6);
    }
}
