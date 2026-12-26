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

import static io.github.bernasdzn.voltaic.solver.board.AmplifierLayoutTest.index;
import static io.github.bernasdzn.voltaic.solver.board.AmplifierLayoutTest.pin;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.VacuumTube;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Tap;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SignalSourceDevice;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Boards for sending and receiving keyed signals: the tone detector, which turns a
 * receiver's whistle (after the audio amplifier) into a clean on/off, and the valve
 * transmitter keyed from an IN pin, so another board (or the tone detector, for a relay
 * station) can key it.
 */
class MorseLayoutsTest {
    private static final double DT = 0.05;
    private static final Path OUT = Path.of("build", "radio-layouts");

    static void trace(BoardDesign d, int x0, int y0, int x1, int y1) {
        SparkLinkTest.trace(d, x0, y0, x1, y1);
    }

    /**
     * Tone detector, 12 V (the audio amplifier's supply). The sensitivity pot feeds a
     * transistor amplifier (gain about 47, set by its 470k collector-to-base feedback over
     * the 10k input resistor), which a strong whistle drives into clipping. A diode pump
     * rectifies that onto 220 nF; once it charges past a base-emitter drop the switch
     * transistor turns on, and an inverter after it takes OUT 1 up to about 4 V (safe for
     * 5 V logic) and lights the LED. The 220 nF bleeds through 100k and the switch's
     * 47k base resistor in about 7 ms, so OUT follows marks and spaces as short as a tick or two
     * but not each cycle of the whistle. Too little sensitivity misses a weak station; too
     * much lets the hiss through.
     */
    static BoardDesign toneDetector() {
        BoardDesign d = new BoardDesign();
        trace(d, 0, 0, 15, 0);
        d.addPin(new Pin(PinKind.VCC, 1, 15, 0));
        trace(d, 0, 15, 15, 15);
        d.addPin(new Pin(PinKind.GND, 1, 0, 15));
        // input and sensitivity
        d.addPin(new Pin(PinKind.IN, 1, 0, 8));
        trace(d, 0, 8, 1, 8);
        d.addPart(new Part(Kind.POT, 1, 10, 3, 10_000));            // (1,10) ground, (1,9) wiper, (1,8) in
        trace(d, 1, 10, 1, 15);
        trace(d, 1, 9, 2, 9);
        d.addPart(new Part(Kind.RESISTOR, 2, 9, 0, 10_000));        // (2,9)-(3,9)
        d.addPart(new Part(Kind.CAPACITOR, 3, 9, 0, 47e-9));        // (3,9)-(4,9): small, so a loud burst of whistle leaves no long bias shift
        // the amplifier
        d.addPart(new Part(Kind.NPN, 5, 9, 0, 100));                // B (4,9), C (5,8), E (5,10)
        trace(d, 5, 10, 5, 15);
        trace(d, 5, 0, 5, 1);
        d.addPart(new Part(Kind.RESISTOR, 5, 1, 1, 10_000));        // collector load, (5,1)-(5,2)
        trace(d, 5, 2, 5, 8);
        trace(d, 5, 5, 4, 5);
        d.addPart(new Part(Kind.RESISTOR, 4, 5, 1, 470_000));       // feedback, (4,5)-(4,6)
        trace(d, 4, 6, 4, 9);
        // the diode pump onto the 470 nF
        trace(d, 5, 7, 6, 7);
        d.addPart(new Part(Kind.CAPACITOR, 6, 7, 0, 220e-9));       // (6,7)-(7,7)
        d.addPart(new Part(Kind.DIODE, 7, 8, 3, 100));              // ground (7,8) -> (7,7)
        trace(d, 7, 8, 7, 15);
        d.addPart(new Part(Kind.DIODE, 7, 7, 0, 100));              // (7,7) -> (8,7)
        d.addPart(new Part(Kind.CAPACITOR, 8, 7, 1, 220e-9));       // (8,7)-(8,8)
        trace(d, 8, 8, 8, 15);
        d.addPart(new Part(Kind.RESISTOR, 8, 7, 0, 100_000));       // bleed, (8,7)-(9,7) on the switch's emitter
        // the switch
        d.addPart(new Part(Kind.RESISTOR, 8, 6, 1, 47_000));        // (8,6)-(8,7)
        d.addPart(new Part(Kind.NPN, 9, 6, 0, 100));                // B (8,6), C (9,5), E (9,7)
        trace(d, 9, 7, 9, 15);
        trace(d, 9, 0, 9, 1);
        d.addPart(new Part(Kind.RESISTOR, 9, 1, 1, 10_000));        // (9,1)-(9,2)
        trace(d, 9, 2, 9, 5);
        // the inverter to OUT
        trace(d, 9, 4, 10, 4);
        d.addPart(new Part(Kind.RESISTOR, 10, 4, 0, 47_000));       // (10,4)-(11,4)
        d.addPart(new Part(Kind.NPN, 12, 4, 0, 100));               // B (11,4), C (12,3), E (12,5)
        trace(d, 12, 5, 12, 15);
        trace(d, 12, 0, 12, 1);
        d.addPart(new Part(Kind.RESISTOR, 12, 1, 1, 3_300));        // (12,1)-(12,2)
        trace(d, 12, 2, 12, 3);
        trace(d, 12, 3, 15, 3);
        d.addPin(new Pin(PinKind.OUT, 1, 15, 3));
        d.addPart(new Part(Kind.LED, 14, 3, 1, 1));                 // (14,3) -> (14,4)
        d.addPart(new Part(Kind.RESISTOR, 14, 4, 1, 1_000));        // (14,4)-(14,5)
        trace(d, 14, 5, 14, 15);
        // 1 uF across the switch's base: a crash of static charges the pump for a few hundredths
        // of a second, a mark for as long as it lasts, and only the mark gets through the 47k
        d.addPart(new Part(Kind.CAPACITOR, 7, 6, 0, 1e-6));         // (7,6)-(8,6)
        d.addPart(new Part(Kind.JUMPER, 7, 6, 1, 2));               // over the pump, to ground at (7,8)
        d.setSupplyVoltage(12);
        d.setName("Tone Detector");
        return d;
    }

    /**
     * The valve Morse transmitter with a transistor across its key: IN 1 high (2 V or more,
     * from logic, a tone detector or a battery; it draws about half a milliamp) keys it as the key does. Unwired, the 47k
     * holds the transistor off. B+ 90 V on VCC 1, heater 6.3 V on VCC 2.
     */
    static BoardDesign keyedTransmitter() {
        BoardDesign d = RadioLayoutsTest.valveTransmitter();
        d.addPart(new Part(Kind.NPN, 11, 9, 0, 100));               // B (10,9), C (11,8), E (11,10)
        // through a diode, so the cathode's radio-frequency swing can't drive the transistor
        // backwards (collector below emitter) and keep the valve running with IN low
        d.addPart(new Part(Kind.DIODE, 12, 8, 2, 100));             // (12,8) -> (11,8)
        // and a diode under the emitter, so it needs about 1.2 V to turn on: the heater's half
        // amp through the board's ground pin lifts an idle line half a volt above the board's
        // ground, which would leave the transistor half on and the valve ticking over
        d.addPart(new Part(Kind.DIODE, 11, 10, 1, 100));            // (11,10) -> (11,11)
        trace(d, 11, 11, 11, 13);
        d.addPart(new Part(Kind.RESISTOR, 10, 9, 1, 4_700));        // (10,9)-(10,10)
        trace(d, 10, 10, 10, 11);
        d.addPin(new Pin(PinKind.IN, 1, 10, 11));
        d.addPart(new Part(Kind.RESISTOR, 10, 11, 1, 47_000));      // (10,11)-(10,12)
        trace(d, 10, 12, 10, 13);
        // the cathode bypassed to ground for radio frequency, as the key grounds it: without
        // it the cathode swings with the carrier, the transistor's junctions rectify that, and
        // the valve can hold itself on with IN low (it did, now and then, depending on the
        // last bits of the floating point)
        trace(d, 12, 9, 13, 9);
        d.addPart(new Part(Kind.CAPACITOR, 13, 9, 1, 10e-9));       // (13,9)-(13,10)
        trace(d, 13, 10, 13, 13);
        d.setName("Keyed Valve Transmitter");
        return d;
    }

    /** Time integral of a tap's samples since the last drain (volt-seconds). */
    private static double mean(Tap tap) {
        double[] s = {0, 0, Double.NaN};
        tap.drain((t, v) -> {
            if (!Double.isNaN(s[2])) {
                s[0] += 0.5 * (v + s[1]) * (t - s[2]);
            }
            s[1] = v;
            s[2] = t;
        });
        return s[0];
    }

    /** Per tick: OUT's mean volts, for a whistle keyed by {@code pattern} ('1' on, '0' off). */
    private static double[] detect(double amplitude, double sensitivity, String pattern) {
        BoardDesign d = toneDetector();
        Board check = new Board(d);
        assertTrue(check.runnable(), "runnable: " + check.problems());
        ElectricalGrid g = new ElectricalGrid();
        BoardDevice det = new BoardDevice(1, d, false);
        // the audio amplifier's output: a whistle behind about an ohm
        SignalSourceDevice whistle = new SignalSourceDevice(2, Waveform.sineRms(amplitude / Math.sqrt(2), 670, 0), 1,
            Device.Domain.ANY);
        whistle.setKeyRamp(0.002);
        BatteryDevice supply = new BatteryDevice(3, 12, 100, 0.01, 1);
        g.addDevice(det);
        g.addDevice(whistle);
        g.addDevice(supply);
        int in = pin(d, PinKind.IN), out = pin(d, PinKind.OUT), gnd = pin(d, PinKind.GND), vcc = pin(d, PinKind.VCC);
        g.connect(whistle.terminal(0), det.terminal(in), Wire.Gauge.LIGHT, 2);
        g.connect(whistle.terminal(1), det.terminal(gnd), Wire.Gauge.LIGHT, 2);
        g.connect(supply.terminal(1), det.terminal(vcc), Wire.Gauge.LIGHT, 2);
        g.connect(supply.terminal(0), det.terminal(gnd), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        det.setControl(index(d, Kind.POT), sensitivity);
        whistle.setKeyed(false);
        for (int k = 0; k < 10; k++) {
            host.tick(DT);
        }
        Tap tap = g.tapVoltage(det.terminal(out), det.terminal(gnd));
        tap.drain((t, v) -> {});
        double[] level = new double[pattern.length()];
        for (int k = 0; k < pattern.length(); k++) {
            whistle.setKeyed(pattern.charAt(k) == '1');
            host.tick(DT);
            level[k] = mean(tap) / DT;
        }
        return level;
    }

    /** The detector's OUT, as ones and zeros (high over 2 V), against the keying, for the log. */
    private static String bits(double[] level) {
        StringBuilder b = new StringBuilder();
        for (double v : level) {
            b.append(v > 2 ? '1' : '0');
        }
        return b.toString();
    }

    @Test
    void theToneDetectorFollowsTheKeyingAndIgnoresHiss() throws IOException {
        String pattern = "00011100011111111100000011100000";
        // a whistle as the amplifier gives it for a station 200 blocks off (0.4 V), at full
        // sensitivity and at half
        for (double sens : new double[] {1, 0.5}) {
            double[] level = detect(0.4, sens, pattern);
            String got = bits(level);
            double high = 0;
            for (double v : level) {
                high = Math.max(high, v);
            }
            System.out.printf("tone detector, 0.4 V whistle, sensitivity %.1f:%n  key %s%n  out %s (high %.2f V)%n",
                sens, pattern, got, high);
            // OUT is the keying, a tick or two late
            assertTrue(matchesLate(pattern, got, 2), "OUT follows the key: " + got);
            assertTrue(high > 3 && high < 5.5, "high is logic-level: " + high);
        }
        // the hiss with the key up (about 6 mV at the amplifier's output) never trips it
        double[] hiss = detect(0.006, 1, "11111111");
        assertTrue(bits(hiss).equals("00000000"), "hiss stays low: " + bits(hiss));
        // and the sensitivity knob turned down far enough ignores a weak station
        double[] low = detect(0.05, 0.1, "11111111");
        assertTrue(bits(low).equals("00000000"), "a weak station under the threshold: " + bits(low));
        Files.createDirectories(OUT);
        Files.writeString(OUT.resolve("tone_detector.pcb"), toneDetector().encode());
    }

    /**
     * Whether {@code got} has the marks of {@code key}, in order, each starting 0 to
     * {@code late} ticks later and lasting within a tick of its length.
     */
    static boolean matchesLate(String key, String got, int late) {
        List<int[]> a = runs(key), b = runs(got);
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            int d = b.get(i)[0] - a.get(i)[0];
            if (d < 0 || d > late || Math.abs(b.get(i)[1] - a.get(i)[1]) > 1) {
                return false;
            }
        }
        return true;
    }

    /** Runs of '1': start and length. */
    private static List<int[]> runs(String s) {
        List<int[]> r = new java.util.ArrayList<>();
        for (int k = 0; k < s.length(); k++) {
            if (s.charAt(k) == '1' && (k == 0 || s.charAt(k - 1) == '0')) {
                int e = k;
                while (e < s.length() && s.charAt(e) == '1') {
                    e++;
                }
                r.add(new int[] {k, e - k});
            }
        }
        return r;
    }

    private static long ids = 100;

    static void supply(ElectricalGrid g, BoardDevice b, BoardDesign d, int vcc, double v) {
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

    static AerialGeometry mast(double x) {
        return AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 13, 0).build();
    }

    /**
     * Tunes the one-valve set to a keyed transmitter as a player would: reaction up until it
     * just oscillates, then the dial until the whistle is about 800 Hz.
     */
    static void tune(BoardHost host, BoardDevice tx, BoardDevice rx, BoardDesign rd) {
        double fTx = tx.board().carrierBand().frequency();
        int reaction = index(rd, Kind.COUPLER), dial = index(rd, Kind.VARCAP);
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
    }

    /**
     * Key down means carrier, however the key line comes up: from the grid it may take a tick
     * through a fraction of a volt, or stand at its full voltage behind a high resistance
     * first. A look for the oscillation that came before the valve's bias had settled once
     * left the transmitter silent for the next half second, and a data link lost a bit. One
     * key press in a hundred went silent again a tick later, over a step far too long.
     */
    @Test
    void aKeyedTransmitterStartsHoweverItsLineRises() {
        BoardDesign d = keyedTransmitter();
        Board b = new Board(d);
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == PinKind.VCC) {
                b.setInput(i, d.pins().get(i).index() == 1 ? 90 : 6.3);
            }
        }
        ((VacuumTube) b.element(index(d, Kind.TRIODE))).setHeat(1);
        int in = pin(d, PinKind.IN);
        for (int press = 0; press < 300; press++) {
            int k = press % 40;
            b.setInput(in, 0);
            ticks(b, 2 + press % 7);
            assertTrue(b.largestCarrier() < 1, "key " + press + " is up");
            if (k % 2 == 0) {
                b.setInput(in, 0.5 + 0.03 * k);
                ticks(b, 1);
            } else {
                b.setPinDrive(in, 4.5, 100 * Math.pow(10, k / 10.0));
                ticks(b, k == 39 ? 60 : 1);
            }
            b.setInput(in, 4.5);
            ticks(b, 2);
            assertTrue(b.largestCarrier() > 10, "no carrier two ticks after key " + press + " went down");
        }
    }

    private static void ticks(Board b, int n) {
        for (int k = 0; k < n; k++) {
            b.tickRadio();
            b.circuit().advance(DT, Long.MAX_VALUE);
        }
    }

    /**
     * The whole chain: a 5 V line keys the keyed transmitter through its IN pin; 200 blocks
     * off, the one-valve set, the audio amplifier and the tone detector give it back as a
     * clean on/off on the detector's OUT, a few ticks late.
     */
    @Test
    void aKeyedTransmitterReachesTheToneDetectorOverTheAir() throws IOException {
        ElectricalGrid g = new ElectricalGrid();
        BoardDesign td = keyedTransmitter(), rd = RadioLayoutsTest.oneValveReceiver(), ad = AmplifierLayoutTest.amplifier(),
            dd = toneDetector();
        BoardDevice tx = new BoardDevice(1, td, false), rx = new BoardDevice(2, rd, false),
            amp = new BoardDevice(3, ad, false), det = new BoardDevice(4, dd, false);
        SignalSourceDevice line = new SignalSourceDevice(5, Waveform.dc(5), 100, Device.Domain.ANY);
        line.setKeyRamp(0.001);
        for (Device dv : List.of(tx, rx, amp, det, line)) {
            g.addDevice(dv);
        }
        supply(g, tx, td, 1, 90);
        supply(g, tx, td, 2, 6.3);
        supply(g, rx, rd, 1, 22.5);
        supply(g, rx, rd, 2, 6.3);
        supply(g, amp, ad, 1, 12);
        supply(g, det, dd, 1, 12);
        g.connect(line.terminal(0), tx.terminal(pin(td, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(line.terminal(1), tx.terminal(pin(td, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.OUT)), amp.terminal(pin(ad, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(rx.terminal(pin(rd, PinKind.GND)), amp.terminal(pin(ad, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(pin(ad, PinKind.OUT)), det.terminal(pin(dd, PinKind.IN)), Wire.Gauge.LIGHT, 2);
        g.connect(amp.terminal(pin(ad, PinKind.GND)), det.terminal(pin(dd, PinKind.GND)), Wire.Gauge.LIGHT, 2);
        tx.setAerial(pin(td, PinKind.AERIAL), mast(0), 25, 1e-6);
        rx.setAerial(pin(rd, PinKind.AERIAL), mast(200), 25, 1e-6);
        BoardHost host = new BoardHost(g);
        line.setKeyed(true);
        host.tick(DT);
        assertTrue(tx.running() && rx.running() && amp.running() && det.running(),
            "all run: " + tx.board().problems() + rx.board().problems() + det.board().problems());
        ((VacuumTube) tx.board().element(index(td, Kind.TRIODE))).setHeat(1);
        ((VacuumTube) rx.board().element(index(rd, Kind.TRIODE))).setHeat(1);
        amp.setControl(index(ad, Kind.POT), 1);
        // sensitivity up only as far as the LED follows the keying: overdriven, it holds each
        // mark a few ticks long
        det.setControl(index(dd, Kind.POT), 0.3);
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        assertTrue(tx.board().largestCarrier() > 1, "IN keys the transmitter: " + tx.board().largestCarrier());
        tune(host, tx, rx, rd);
        double beat = rx.board().carrierBand().frequency() - tx.board().carrierBand().frequency();
        Tap tap = g.tapVoltage(det.terminal(pin(dd, PinKind.OUT)), det.terminal(pin(dd, PinKind.GND)));
        // data at four ticks a bit (5 bits a second), after a few idle bits
        String data = "000101101001110100";
        String pattern = data.replaceAll("0", "0000").replaceAll("1", "1111");
        double[] level = new double[pattern.length()];
        line.setKeyed(true);
        line.setWaveform(Waveform.dc(0));
        for (int k = 0; k < 20; k++) {
            host.tick(DT);
        }
        tap.drain((t, v) -> {});
        for (int k = 0; k < pattern.length(); k++) {
            line.setWaveform(Waveform.dc(pattern.charAt(k) == '1' ? 5 : 0));
            host.tick(DT);
            level[k] = mean(tap) / DT;
        }
        String got = bits(level);
        System.out.printf("over the air (beat %.0f Hz, tx %s, det %s):%n  key %s%n  out %s%n", beat,
            tx.board().problems(), det.board().problems(), pattern, got);
        assertTrue(!tx.burnt() && !det.burnt(), "nothing burns: " + tx.burnCause() + " " + det.burnCause());
        // a tick each way between each board and the grid, and one through the air, make it
        // about seven ticks late, and each hop can blur an edge by a tick: read in the middle
        // of each bit, as a receiver clocked by the start bit would
        int best = -1;
        for (int late = 0; late <= 10 && best < 0; late++) {
            boolean ok = true;
            for (int b = 0; b < data.length() && ok; b++) {
                int at = 4 * b + 2 + late;
                ok = at >= got.length() || got.charAt(at) == data.charAt(b);
            }
            if (ok) {
                best = late;
            }
        }
        System.out.println("  read mid-bit " + best + " ticks late");
        assertTrue(best >= 0, "the bits come back, read mid-bit: " + got);
        Files.createDirectories(OUT);
        Files.writeString(OUT.resolve("keyed_valve_transmitter.pcb"), td.encode());
    }
}
