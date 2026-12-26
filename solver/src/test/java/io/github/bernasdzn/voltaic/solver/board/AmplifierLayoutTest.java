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
package io.github.bernasdzn.voltaic.solver.board;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Tap;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The audio amplifier board: a receiver's line out in, a horn speaker out. */
class AmplifierLayoutTest {
    private static final double DT = 0.05;
    private static final Path OUT = Path.of("build", "radio-layouts");

    static void trace(BoardDesign d, int x0, int y0, int x1, int y1) {
        SparkLinkTest.trace(d, x0, y0, x1, y1);
    }

    /**
     * A transistor amplifier on 12 V for a valve set's faint line out: volume pot, a MOSFET
     * input stage (its gate doesn't load the set) whose drain current feeds an NPN voltage
     * stage, and a complementary emitter-follower pair biased by two diodes, into the
     * speaker through 1000 uF. 10k from the output's midpoint back to the NPN's base holds
     * the midpoint near half the supply and turns the MOSFET's current into volts: a gain
     * of about 500 (its transconductance, near 0.1 S at 2 mA, times 10k, less what the
     * NPN's base lets by), so a millivolt of whistle sounds well in the speaker. Turn the volume down for a near station.
     */
    static BoardDesign amplifier() {
        BoardDesign d = new BoardDesign();
        // rails: VCC along the top, ground along the bottom
        trace(d, 0, 0, 15, 0);
        d.addPin(new Pin(PinKind.VCC, 1, 15, 0));
        trace(d, 0, 15, 15, 15);
        d.addPin(new Pin(PinKind.GND, 1, 0, 15));
        // input and volume: IN on the pot's top, wiper to the follower's gate through 100 nF
        d.addPin(new Pin(PinKind.IN, 1, 0, 11));
        trace(d, 0, 11, 2, 11);
        d.addPart(new Part(Kind.POT, 2, 13, 3, 500_000));          // (2,13) ground, (2,12) wiper, (2,11) in
        trace(d, 2, 13, 2, 15);
        trace(d, 2, 12, 3, 12);
        d.addPart(new Part(Kind.CAPACITOR, 3, 12, 0, 100e-9));     // (3,12)-(4,12)
        // gate bias: 1M up, 1M down
        trace(d, 4, 0, 4, 10);
        d.addPart(new Part(Kind.RESISTOR, 4, 10, 1, 1e6));         // (4,10)-(4,11)
        trace(d, 4, 11, 4, 13);
        d.addPart(new Part(Kind.RESISTOR, 4, 13, 1, 1e6));         // (4,13)-(4,14)
        trace(d, 4, 14, 4, 15);
        trace(d, 4, 12, 5, 12);
        // the input stage: a MOSFET whose drain current follows the gate, its source
        // resistor bypassed for audio, its drain into the voltage stage's base
        d.addPart(new Part(Kind.NMOS, 6, 12, 0, 2));             // G (5,12), D (6,11), S (6,13)
        trace(d, 6, 0, 6, 1);
        d.addPart(new Part(Kind.RESISTOR, 6, 1, 1, 2200));         // drain load, (6,1)-(6,2)
        trace(d, 6, 2, 6, 11);
        trace(d, 6, 13, 6, 14);
        d.addPart(new Part(Kind.RESISTOR, 6, 14, 1, 2200));        // (6,14)-(6,15)
        trace(d, 6, 13, 7, 13);
        d.addPart(new Part(Kind.CAPACITOR, 7, 13, 1, 470e-6));     // source bypass, (7,13)-(7,14)
        trace(d, 7, 14, 7, 15);
        trace(d, 6, 10, 7, 10);
        d.addPart(new Part(Kind.CAPACITOR, 7, 10, 0, 10e-6));      // (7,10)-(8,10)
        trace(d, 8, 10, 8, 13);
        d.addPart(new Part(Kind.RESISTOR, 8, 13, 0, 100));        // (8,13)-(9,13): into the NPN's base
        // the voltage stage
        d.addPart(new Part(Kind.NPN, 10, 13, 0, 100));             // B (9,13), C (10,12), E (10,14)
        trace(d, 10, 14, 10, 15);
        trace(d, 9, 13, 9, 14);
        d.addPart(new Part(Kind.RESISTOR, 9, 14, 1, 1500));      // base to ground, (9,14)-(9,15)
        // its collector load and the bias diodes, up column 10 to the supply
        trace(d, 10, 0, 10, 1);
        d.addPart(new Part(Kind.RESISTOR, 10, 1, 1, 470));         // (10,1)-(10,2)
        trace(d, 10, 2, 10, 4);
        d.addPart(new Part(Kind.DIODE, 10, 4, 1, 100));            // (10,4) -> (10,5)
        d.addPart(new Part(Kind.DIODE, 10, 5, 1, 100));            // (10,5) -> (10,6)
        trace(d, 10, 6, 10, 12);
        // the output pair
        trace(d, 10, 4, 11, 4);
        d.addPart(new Part(Kind.NPN, 12, 4, 0, 100));              // B (11,4), C (12,3), E (12,5)
        trace(d, 12, 3, 12, 0);
        trace(d, 12, 5, 12, 6);
        d.addPart(new Part(Kind.RESISTOR, 12, 6, 1, 1));           // (12,6)-(12,7): the midpoint at (12,7)
        trace(d, 12, 7, 12, 8);
        d.addPart(new Part(Kind.RESISTOR, 12, 8, 1, 1));           // (12,8)-(12,9)
        d.addPart(new Part(Kind.PNP, 12, 10, 2, 100));             // B (13,10), C (12,11), E (12,9)
        trace(d, 12, 11, 12, 15);
        trace(d, 10, 12, 11, 12);
        d.addPart(new Part(Kind.JUMPER, 11, 12, 0, 2));            // over the PNP's collector lead
        trace(d, 13, 12, 13, 10);
        // feedback from the midpoint to the NPN's base, over the bias string
        trace(d, 12, 7, 11, 7);
        d.addPart(new Part(Kind.JUMPER, 11, 7, 2, 2));             // (11,7) -> (9,7)
        trace(d, 9, 7, 9, 8);
        d.addPart(new Part(Kind.RESISTOR, 9, 8, 1, 10_000));       // (9,8)-(9,9)
        trace(d, 9, 9, 9, 13);
        // out to the speaker
        trace(d, 12, 7, 13, 7);
        d.addPart(new Part(Kind.CAPACITOR, 13, 7, 0, 1000e-6));    // (13,7)-(14,7)
        trace(d, 14, 7, 15, 7);
        d.addPin(new Pin(PinKind.OUT, 1, 15, 7));
        d.setSupplyVoltage(12);
        d.setName("Audio Amplifier");
        return d;
    }

    static int index(BoardDesign d, Kind kind) {
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    static int pin(BoardDesign d, PinKind kind) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    static double amplitude(List<double[]> s, double f) {
        double re = 0, im = 0, t0 = s.get(0)[0], t1 = s.get(s.size() - 1)[0], mean = 0;
        for (int k = 1; k < s.size(); k++) {
            mean += 0.5 * (s.get(k - 1)[1] + s.get(k)[1]) * (s.get(k)[0] - s.get(k - 1)[0]);
        }
        mean /= t1 - t0;
        for (int k = 1; k < s.size(); k++) {
            double ta = s.get(k - 1)[0], tb = s.get(k)[0], v = 0.5 * (s.get(k - 1)[1] + s.get(k)[1]) - mean;
            double w = 2 * Math.PI * f * 0.5 * (ta + tb);
            re += v * Math.cos(w) * (tb - ta);
            im += v * Math.sin(w) * (tb - ta);
        }
        return 2 * Math.hypot(re, im) / (t1 - t0);
    }

    @Test
    void itDrivesAnEightOhmSpeakerFromALineOut() throws IOException {
        BoardDesign d = amplifier();
        Board check = new Board(d);
        assertTrue(check.runnable(), "runnable: " + check.problems());
        ElectricalGrid g = new ElectricalGrid();
        BoardDevice amp = new BoardDevice(1, d, false);
        // a one-valve set's line out on a distant station: a millivolt behind 2k (810 Hz,
        // clear of the tick's 20 Hz harmonics)
        SignalSourceDevice line = new SignalSourceDevice(2, Waveform.sineRms(0.001 / Math.sqrt(2), 810, 0), 2_000,
            Device.Domain.ANY);
        BatteryDevice supply = new BatteryDevice(3, 12, 100, 0.01, 1);
        ResistorDevice speaker = new ResistorDevice(4, 8);
        g.addDevice(amp);
        g.addDevice(line);
        g.addDevice(supply);
        g.addDevice(speaker);
        int in = pin(d, PinKind.IN), out = pin(d, PinKind.OUT), gnd = pin(d, PinKind.GND), vcc = pin(d, PinKind.VCC);
        g.connect(line.terminal(0), amp.terminal(in), Wire.Gauge.LIGHT, 2);
        g.connect(line.terminal(1), amp.terminal(gnd), Wire.Gauge.LIGHT, 2);
        g.connect(supply.terminal(1), amp.terminal(vcc), Wire.Gauge.LIGHT, 2);
        g.connect(supply.terminal(0), amp.terminal(gnd), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(out), speaker.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(speaker.terminal(1), amp.terminal(gnd), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        int volume = index(d, Kind.POT);
        Tap tap = g.tapVoltage(speaker.terminal(0), speaker.terminal(1));
        double[] level = new double[3];
        double[] vols = {0.5, 1.0, 0.0};
        double full3 = 0;
        for (int v = 0; v < vols.length; v++) {
            amp.setControl(volume, vols[v]);
            for (int k = 0; k < 30; k++) {
                host.tick(DT);
            }
            tap.drain((t, x) -> {});
            List<double[]> s = new ArrayList<>();
            for (int k = 0; k < 3; k++) {
                host.tick(DT);
            }
            tap.drain((t, x) -> s.add(new double[] {t, x}));
            double a = amplitude(s, 810), h3 = amplitude(s, 2430);
            level[v] = a;
            if (vols[v] == 1.0) {
                full3 = h3 / a;
            }
            System.out.printf("amplifier at volume %.1f: %.3g V peak at 810 Hz on 8 ohms (%.3g W), third harmonic %.2g %%,"
                    + " midpoint %.3g V%n", vols[v], a, a * a / 16, 100 * h3 / a, amp.board().probe(12, 7));
        }
        assertTrue(level[1] > 0.4, "a millivolt in makes a fair sound in the speaker: " + level[1]);
        assertTrue(level[0] < 0.6 * level[1] && level[2] < 1e-3, "the volume knob turns it down: " + level[0] + ", " + level[2]);
        assertTrue(full3 < 0.05, "and it sounds clean: third harmonic " + full3);
        Files.createDirectories(OUT);
        Files.writeString(OUT.resolve("audio_amplifier.pcb"), d.encode());
    }

    private static long ids = 100;

    private static void supply(ElectricalGrid g, BoardDevice b, BoardDesign d, int vcc, double v) {
        BatteryDevice s = new BatteryDevice(ids++, v, 1000, 0.01, 1);
        g.addDevice(s);
        int p = -1;
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == PinKind.VCC && d.pins().get(i).index() == vcc) {
                p = i;
            }
        }
        g.connect(s.terminal(1), b.terminal(p), Wire.Gauge.LIGHT, 2);
        g.connect(s.terminal(0), b.terminal(pin(d, PinKind.GND)), Wire.Gauge.LIGHT, 2);
    }

    private static io.github.bernasdzn.voltaic.solver.rf.AerialGeometry mast(double x) {
        return io.github.bernasdzn.voltaic.solver.rf.AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 13, 0).build();
    }

    /** The whistle from the one-valve set's line out, through the amplifier, on a speaker. */
    @Test
    void theOneValveSetWhistlesThroughTheAmplifier() {
        // the valve transmitter keyed 200 blocks off; the one-valve set's line out wired to
        // the amplifier, the amplifier to an 8 ohm speaker
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign td = RadioLayoutsTest.valveTransmitter(), rd = RadioLayoutsTest.oneValveReceiver(), ad = amplifier();
        BoardDevice tx = new BoardDevice(1, td, false), rx = new BoardDevice(2, rd, false), amp = new BoardDevice(3, ad, false);
        ResistorDevice speaker = new ResistorDevice(4, 8);
        for (Device dv : List.of(tx, rx, amp, speaker)) {
            g.addDevice(dv);
        }
        supply(g, tx, td, 1, 90);
        supply(g, tx, td, 2, 6.3);
        supply(g, rx, rd, 1, 22.5);
        supply(g, rx, rd, 2, 6.3);
        supply(g, amp, ad, 1, 12);
        g.connect(rx.terminal(pin(rd, PinKind.OUT)), amp.terminal(pin(ad, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.GND)), amp.terminal(pin(ad, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(pin(ad, PinKind.OUT)), speaker.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(speaker.terminal(1), amp.terminal(pin(ad, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        tx.setAerial(pin(td, PinKind.AERIAL), mast(0), 25, 1e-6);
        rx.setAerial(pin(rd, PinKind.AERIAL), mast(200), 25, 1e-6);
        BoardHost host = new BoardHost(g);
        host.tick(DT);
        assertTrue(tx.running() && rx.running() && amp.running(), "all run: " + rx.board().problems() + amp.board().problems());
        ((io.github.bernasdzn.voltaic.solver.element.VacuumTube) tx.board().element(index(td, Kind.TRIODE))).setHeat(1);
        ((io.github.bernasdzn.voltaic.solver.element.VacuumTube) rx.board().element(index(rd, Kind.TRIODE))).setHeat(1);
        amp.setControl(index(ad, Kind.POT), 1);
        int key = index(td, Kind.KEY), reaction = index(rd, Kind.COUPLER), dial = index(rd, Kind.VARCAP);
        tx.setControl(key, 1);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        double fTx = tx.board().carrierBand().frequency();
        // the operator brings the reaction up until the set just oscillates, then tunes for
        // a whistle of about 800 Hz, as in RadioLayoutsTest's whistle
        rx.setControl(dial, 0.5);
        for (double c = 0; c <= 1.0001; c += 0.01) {
            rx.setControl(reaction, c);
            for (int k = 0; k < 3; k++) {
                host.tick(DT);
            }
            if (rx.board().largestCarrier() > 0.2) {
                break;
            }
        }
        for (int k = 0; k < 40; k++) {
            host.tick(DT);
            double miss = rx.board().carrierBand().frequency() - (fTx + 800);
            if (rx.board().largestCarrier() > 0.5 && Math.abs(miss) < 200) {
                break;
            }
            if (k % 2 == 1) {
                double c = rx.board().control(dial);
                rx.setControl(dial, Math.max(0, Math.min(1, c + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fTx))));
            }
        }
        Tap line = g.tapVoltage(rx.terminal(pin(rd, PinKind.OUT)), rx.terminal(pin(rd, PinKind.GND)));
        Tap tap = g.tapVoltage(speaker.terminal(0), speaker.terminal(1));
        // three ticks for the whistle to cross both boards
        for (int k = 0; k < 4; k++) {
            host.tick(DT);
        }
        // (read only now: right after a turn of the dial the receiver's own frequency is still being followed)
        double beat = rx.board().carrierBand().frequency() - tx.board().carrierBand().frequency();
        tap.drain((t, v) -> {});
        line.drain((t, v) -> {});
        List<double[]> s = new ArrayList<>(), l = new ArrayList<>();
        for (int k = 0; k < 2; k++) {
            host.tick(DT);
        }
        tap.drain((t, v) -> s.add(new double[] {t, v}));
        line.drain((t, v) -> l.add(new double[] {t, v}));
        double best = 0, bestF = 0;
        for (int f = 200; f <= 2000; f += 10) {
            double a = amplitude(s, f);
            if (a > best) {
                best = a;
                bestF = f;
            }
        }
        double lineLevel = amplitude(l, bestF);
        tx.setControl(key, 0);
        for (int k = 0; k < 6; k++) {
            host.tick(DT);
        }
        tap.drain((t, v) -> {});
        List<double[]> q = new ArrayList<>();
        for (int k = 0; k < 2; k++) {
            host.tick(DT);
        }
        tap.drain((t, v) -> q.add(new double[] {t, v}));
        double quiet = amplitude(q, bestF);
        System.out.printf("whistle through the amplifier: beat %.0f Hz, line out %.3g V, speaker %.3g V peak at %.0f Hz"
            + " (%.3g W), key up %.3g V%n", beat, lineLevel, best, bestF, best * best / 16, quiet);
        assertTrue(Math.abs(bestF - Math.abs(beat)) < 30, "the speaker sounds the whistle: " + bestF + " Hz, beat " + beat);
        assertTrue(best > 0.1 && best > 10 * quiet, "the whistle sounds on the speaker and stops with the key");
    }
}
