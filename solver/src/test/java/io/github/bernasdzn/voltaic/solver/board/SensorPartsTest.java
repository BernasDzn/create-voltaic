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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The parts that connect a board to the world (a thermistor, a photocell, a photodiode, a
 * microphone, a search coil) and the dual op-amp: every one runs on its device equations,
 * so these check behaviour (a divider's voltage, a ring's frequency, a loop holding a
 * temperature), not tables.
 */
class SensorPartsTest {
    private static final long FOREVER = Long.MAX_VALUE;

    private static void run(Board b, double seconds) {
        double done = 0;
        while (done < seconds - 1e-9) {
            double dt = Math.min(0.05, seconds - done);
            b.circuit().advance(dt, FOREVER);
            done += dt;
        }
    }

    private static Board board(BoardDesign d, double vcc) {
        d.setSupplyVoltage(vcc);
        Board b = new Board(d);
        assertTrue(b.runnable(), b.problems().toString());
        b.setSupplyVoltage(vcc);
        return b;
    }

    private static int index(BoardDesign d, Kind kind) {
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static int pin(BoardDesign d, int x, int y) {
        return d.pins().indexOf(d.pinAt(x, y));
    }

    private static Surroundings air(double celsius) {
        return new Surroundings(celsius, 300, 0);
    }

    private static Surroundings light(double lux) {
        return new Surroundings(20, lux, 0);
    }

    /** VCC (0,0), the sensor from (0,0) to (1,0), {@code fixed} ohms from (1,0) to (2,0), GND (2,0). */
    private static BoardDesign divider(Kind sensor, double value, double fixed) {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(sensor, 0, 0, 0, value));
        d.addPart(new Part(Kind.RESISTOR, 1, 0, 0, fixed));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        return d;
    }

    // ---- thermistor ----------------------------------------------------------------

    @Test
    void aThermistorDividerReadsTheAirThroughItsBLawAndLagsIt() {
        BoardDesign d = divider(Kind.THERMISTOR, 10_000, 10_000);
        Board b = board(d, 5);
        b.setSurroundings(air(25));
        run(b, 5);
        assertEquals(2.5, b.probe(1, 0), 0.1, "10 k at 25 C against 10 k");

        b.setSurroundings(air(85));
        run(b, 2);
        double early = b.probe(1, 0);
        run(b, 48);
        double late = b.probe(1, 0);
        double r85 = 10_000 * Math.exp(3950 * (1 / 358.15 - 1 / 298.15));
        double expected = 5 * 10_000 / (10_000 + r85);
        assertEquals(expected, late, 0.03 * expected, "the B law at 85 C");
        assertTrue(early < 0.8 * expected, "after 2 s the bead is still warming: " + early + " vs " + expected);
        assertTrue(early > 2.6, "but it has started: " + early);
    }

    @Test
    void aThermistorWarmsItselfWhenCurrentFlowsThroughIt() {
        // 10 V across a 100 ohm thermistor through 100 ohms: 0.25 W into a bead that sheds 1.5 mW/K
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 100));
        d.addPart(new Part(Kind.THERMISTOR, 1, 0, 0, 100));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        Board b = board(d, 10);
        b.setSurroundings(air(20));
        b.takeIndicators();
        run(b, 0.5);
        double bodyCelsius = 100 * b.takeIndicators()[2 * index(d, Kind.THERMISTOR)];
        assertTrue(bodyCelsius > 25, "self-heating lifted the bead to " + bodyCelsius + " C");
    }

    @Test
    void aThermistorInHotAirCracksOpen() {
        BoardDesign d = divider(Kind.THERMISTOR, 10_000, 10_000);
        Board b = board(d, 5);
        int th = index(d, Kind.THERMISTOR);
        b.setSurroundings(air(100));
        run(b, 1);
        assertFalse(b.partFailed(th), "100 C is within a glass bead's rating");
        b.setSurroundings(air(350));
        run(b, 60);
        assertTrue(b.partFailed(th), "a bead over 300 C fails");
        assertEquals(0, b.partCurrent(th), 1e-6, "open");
        assertEquals(0, b.probe(1, 0), 0.01);
    }

    // ---- photocell -----------------------------------------------------------------

    /** The photocell's resistance, from its own voltage and current. */
    private static double ohms(Board b, int ldr) {
        return (b.probe(0, 0) - b.probe(1, 0)) / b.partCurrent(ldr);
    }

    @Test
    void aPhotocellFollowsAPowerLawOverADarkResistance() {
        BoardDesign d = divider(Kind.PHOTOCELL, 20_000, 10_000);
        int ldr = index(d, Kind.PHOTOCELL);
        Board b = board(d, 5);
        b.setSurroundings(light(10));
        run(b, 1);
        assertEquals(20_000, ohms(b, ldr), 1000, "R10 at 10 lux");
        b.setSurroundings(light(1000));
        run(b, 2);
        assertEquals(20_000 * Math.pow(100, -0.7), ohms(b, ldr), 0.05 * 20_000 * Math.pow(100, -0.7));
        b.setSurroundings(light(0));
        run(b, 5);
        assertEquals(200 * 20_000, ohms(b, ldr), 0.1 * 200 * 20_000, "dark: 200 R10");
    }

    @Test
    void aPhotocellIsSlowerToDarkenThanToBrighten() {
        double up = settleTime(10, 1000);
        double down = settleTime(1000, 10);
        assertTrue(up > 0.005 && up < 0.2, "brightening takes tens of ms: " + up);
        assertTrue(down > 3 * up, "darkening " + down + " s against brightening " + up + " s");
    }

    /** Seconds for a photocell's resistance to cover half of the way (in logs) from one light to the other. */
    private static double settleTime(double from, double to) {
        BoardDesign d = divider(Kind.PHOTOCELL, 20_000, 10_000);
        int ldr = index(d, Kind.PHOTOCELL);
        Board b = board(d, 5);
        b.setSurroundings(light(from));
        run(b, 1);
        double r0 = Math.log(ohms(b, ldr));
        b.setSurroundings(light(to));
        double rEnd = Math.log(20_000 * Math.pow(to / 10, -0.7));
        double mid = 0.5 * (r0 + rEnd);
        for (int i = 1; i <= 3000; i++) {
            b.circuit().advance(0.001, FOREVER);
            double r = Math.log(ohms(b, ldr));
            if ((r0 - mid) * (r - mid) <= 0) {
                return i * 0.001;
            }
        }
        throw new AssertionError("never settled");
    }

    // ---- photodiode ----------------------------------------------------------------

    /** A photodiode of {@code area} mm2, anode (0,0), cathode (1,0) = GND; a {@code load} from the anode to GND. */
    private static BoardDesign photodiode(double area, double load) {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.PHOTODIODE, 0, 0, 0, area));
        d.addPart(new Part(Kind.WIRE, 0, 0, 1, 0));
        d.addPart(new Part(Kind.RESISTOR, 0, 1, 0, load));
        d.addPart(new Part(Kind.WIRE, 1, 1, 3, 0));
        d.addPin(new Pin(PinKind.GND, 0, 1, 0));
        d.addPin(new Pin(PinKind.IN, 1, 0, 0));
        return d;
    }

    @Test
    void aPhotodiodeIsASolarCellWhoseShortCircuitCurrentFollowsTheLight() {
        double area = 1000;
        BoardDesign open = photodiode(area, 10e6);
        Board b = board(open, 5);
        b.openAllPins();
        b.setSurroundings(light(100_000));
        run(b, 0.01);
        double voc = b.probe(0, 0);
        // Voc = n Vt ln(Iph / Is) = 26 mV x ln(0.67 A / 0.37 nA): an illuminated cell's anode is positive
        assertTrue(voc > 0.45 && voc < 0.65, "open circuit " + voc + " V, anode positive");
        assertEquals(0.0259 * Math.log(6.7e-9 * 1e5 * area / (2.8e-12 * area / 7.5)), voc, 0.02);

        BoardDesign shorted = photodiode(area, 1);
        Board s = board(shorted, 5);
        s.openAllPins();
        s.setSurroundings(light(1000));
        run(s, 0.01);
        double isc = s.partCurrent(index(shorted, Kind.RESISTOR));
        double expected = 6.7e-9 * 1000 * area;
        assertEquals(expected, isc, 0.1 * expected, "Isc = responsivity x light x area, out of the anode");

        s.setSurroundings(light(0));
        run(s, 0.01);
        assertEquals(0, s.partCurrent(index(shorted, Kind.RESISTOR)), 1e-8, "dark");
        s.setSurroundings(light(100));
        run(s, 0.01);
        assertEquals(6.7e-9 * 100 * area, s.partCurrent(index(shorted, Kind.RESISTOR)), 0.1 * 6.7e-9 * 100 * area);
    }

    // ---- microphone ----------------------------------------------------------------

    /** 6 V through 1 k into a microphone: VCC (0,0), 1 k to (1,0), the capsule (1,0)-(3,0), GND (3,0). */
    private static BoardDesign micCircuit() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 1000));
        d.addPart(new Part(Kind.MICROPHONE, 1, 0, 0, 100));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 3, 0));
        return d;
    }

    @Test
    void aMicrophoneModulatesItsCurrentWithSoundAndLetsTheBoardCoastWithout() {
        BoardDesign d = micCircuit();
        Board b = board(d, 6);
        assertTrue(b.hasSensors() && b.hasMicrophone());
        run(b, 0.2);
        double rest = b.probe(1, 0);
        assertEquals(6 * 100.0 / 1100, rest, 0.01, "at rest it is its resting resistance");

        List<Double> steps = new ArrayList<>();
        b.circuit().addStepListener((time, dt) -> steps.add(dt));
        b.circuit().advance(0.1, FOREVER);
        int quiet = steps.size();
        assertEquals(rest, b.probe(1, 0), 1e-4, "silent: steady");

        b.hearSound(1, 500);
        steps.clear();
        double dt = 50e-6;
        int n = (int) Math.round(0.1 / dt);
        double[] v = new double[n];
        for (int i = 0; i < n; i++) {
            b.circuit().advance(dt, FOREVER);
            v[i] = b.probe(1, 0);
        }
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (double x : v) {
            lo = Math.min(lo, x);
            hi = Math.max(hi, x);
        }
        assertTrue(hi - lo > 0.1, "the voltage swings with the sound: " + (hi - lo) + " V peak to peak");
        assertEquals(500, dominantHz(v, dt, 100, 2000), 25, "at the pitch it heard (period 2 ms)");
        assertTrue(steps.size() > 10 * quiet, "following the waveform takes " + steps.size() + " steps against " + quiet);

        run(b, 8); // the burst rings down below hearing and the board coasts again
        steps.clear();
        b.circuit().advance(0.1, FOREVER);
        assertTrue(steps.size() <= 3 * Math.max(quiet, 1), "silent again: " + steps.size());
    }

    /** A tick of a steady tone as a voice brings it, 8,000 samples a second from sample {@code first} on. */
    private static float[] voice(int first, int count, double pascals, double hertz) {
        float[] p = new float[count];
        for (int i = 0; i < count; i++) {
            p[i] = (float) (pascals * Math.sin(2 * Math.PI * hertz * (first + i) / 8000));
        }
        return p;
    }

    @Test
    void aMicrophoneHearsAVoiceTickAfterTickWithoutASeam() {
        Board b = board(micCircuit(), 6);
        run(b, 0.2);
        double rest = b.probe(1, 0);
        b.circuit().advance(0.05, FOREVER);
        List<double[]> heard = new ArrayList<>();
        b.circuit().addStepListener((time, dt) -> heard.add(new double[] {time, b.probe(1, 0) - rest}));
        for (int tick = 0; tick < 20; tick++) {
            b.hearSound(voice(400 * tick, 400, 0.5, 440));
            b.circuit().advance(0.05, FOREVER);
        }
        assertEquals(8000, heard.size(), 80, "a step to a sample");
        // what is left once a sine at its frequency, and twice and three times that, is taken out
        double peak = 0, off = 0;
        double[] re = new double[4], im = new double[4];
        List<double[]> steady = heard.subList(800, 7200);
        for (double[] s : steady) {
            for (int h = 0; h < 4; h++) {
                re[h] += s[1] * Math.cos(2 * Math.PI * 440 * h * s[0]) * (h == 0 ? 1 : 2) / steady.size();
                im[h] += s[1] * Math.sin(2 * Math.PI * 440 * h * s[0]) * 2 / steady.size();
            }
        }
        for (double[] s : steady) {
            double v = s[1];
            for (int h = 0; h < 4; h++) {
                v -= re[h] * Math.cos(2 * Math.PI * 440 * h * s[0]) + im[h] * Math.sin(2 * Math.PI * 440 * h * s[0]);
            }
            off = Math.max(off, Math.abs(v));
            peak = Math.max(peak, Math.abs(s[1]));
        }
        assertTrue(peak > 0.02, "it hears it: " + peak + " V");
        assertTrue(off < 0.02 * peak, "a clean tone, without a click at any tick: " + off + " V off of " + peak);
        heard.clear();
        run(b, 0.5);
        heard.clear();
        b.circuit().advance(0.1, FOREVER);
        assertTrue(heard.size() < 20, "and rests when nobody speaks: " + heard.size());
    }

    @Test
    void aBoardThatCannotKeepUpWithAVoiceSkipsAheadInIt() {
        Board b = board(micCircuit(), 6);
        for (int tick = 0; tick < 40; tick++) {
            b.hearSound(voice(400 * tick, 400, 0.5, 440)); // half the speed
            b.circuit().advance(0.025, FOREVER);
        }
        List<Double> steps = new ArrayList<>();
        b.circuit().addStepListener((time, dt) -> steps.add(dt));
        b.circuit().advance(0.5, FOREVER);
        assertTrue(steps.stream().filter(dt -> dt < 1.3e-4).count() < 0.32 * 8000, "no more than 0.3 s behind");
    }

    /** The frequency in {@code [lo, hi]} Hz where the samples (from the 20 ms mark) have the most energy. */
    private static double dominantHz(double[] v, double dt, double lo, double hi) {
        int from = (int) (0.02 / dt);
        double mean = 0;
        for (int i = from; i < v.length; i++) {
            mean += v[i];
        }
        mean /= v.length - from;
        double best = 0, bestHz = 0;
        for (double f = lo; f <= hi; f += 5) {
            double re = 0, im = 0;
            for (int i = from; i < v.length; i++) {
                double w = 2 * Math.PI * f * i * dt;
                re += (v[i] - mean) * Math.cos(w);
                im += (v[i] - mean) * Math.sin(w);
            }
            double p = re * re + im * im;
            if (p > best) {
                best = p;
                bestHz = f;
            }
        }
        return bestHz;
    }

    @Test
    void aBoardDeviceKnowsItsSensorsFromTheDesignAndTakesSurroundingsFromAnyThread() {
        BoardDesign d = micCircuit();
        BoardDevice dev = new BoardDevice(1, d, false);
        assertTrue(dev.hasSensors() && dev.hasMicrophone());
        assertFalse(new BoardDevice(2, divider(Kind.RESISTOR, 100, 100), false).hasSensors());
        for (int i = 0; i < 40; i++) {
            dev.hearSound(1, 500); // past 16 waiting for an exchange, the rest are dropped
        }
        dev.setSurroundings(air(30));
        assertEquals(Surroundings.DEFAULT, dev.board().surroundings(), "not applied before the next exchange");
    }

    // ---- search coil ---------------------------------------------------------------

    /** Ring period of a series tank of a 10 mH search coil and 100 nF, in seconds, by upward crossings of the step. */
    private static double ringPeriod(Board b, int in) {
        b.setInput(in, 0);
        b.circuit().advance(0.01, FOREVER);
        b.setInput(in, 5);
        double dt = 2e-6, prev = b.probe(2, 0), t = 0;
        List<Double> ups = new ArrayList<>();
        for (int i = 0; i < 1500 && ups.size() < 8; i++) {
            b.circuit().advance(dt, FOREVER);
            t += dt;
            double x = b.probe(2, 0);
            if (prev < 5 && x >= 5) {
                ups.add(t - dt + dt * (5 - prev) / (x - prev));
            }
            prev = x;
        }
        assertTrue(ups.size() >= 8, "it rings: " + ups.size());
        return (ups.get(7) - ups.get(0)) / 7;
    }

    @Test
    void aSearchCoilNearIronRingsLower() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.SEARCH_COIL, 0, 0, 0, 0.01));
        d.addPart(new Part(Kind.CAPACITOR, 2, 0, 0, 100e-9));
        d.addPin(new Pin(PinKind.GND, 0, 3, 0));
        d.addPin(new Pin(PinKind.IN, 1, 0, 0));
        Board b = board(d, 5);
        int in = pin(d, 0, 0);
        double free = ringPeriod(b, in);
        assertEquals(2 * Math.PI * Math.sqrt(0.01 * 100e-9), free, 0.03 * free, "L = 10 mH, C = 100 nF");
        run(b, 0.05);
        b.setSurroundings(new Surroundings(20, 300, 0.02));
        double near = ringPeriod(b, in);
        // f goes as 1 / sqrt(L): a 2 % rise in L lowers it by about half that
        assertEquals(0.01, near / free - 1, 0.002, "period up by half the inductance rise");
        assertEquals(0.02, b.surroundings().ferrous(), 0);
    }

    @Test
    void aTankOnABoardRingsDownByItsCoilsWireNotByTheSolversSteps() {
        // 1 H with 63 ohms of wire and 1 uF: 159 Hz, Q 16
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.SEARCH_COIL, 0, 0, 0, 1));
        d.addPart(new Part(Kind.CAPACITOR, 2, 0, 0, 1e-6));
        d.addPin(new Pin(PinKind.GND, 0, 3, 0));
        d.addPin(new Pin(PinKind.IN, 1, 0, 0));
        Board b = board(d, 5);
        run(b, 0.5);
        List<Double> peaks = new ArrayList<>();
        double[] last = {0, 0};
        int[] steps = {0};
        b.circuit().addStepListener((time, dt) -> {
            double x = b.probe(2, 0);
            if (last[1] > last[0] && last[1] >= x && last[1] > 5) {
                peaks.add(last[1] - 5);
            }
            last[0] = last[1];
            last[1] = x;
            steps[0]++;
        });
        b.setInput(pin(d, 0, 0), 5);
        run(b, 0.05); // as the game does it: a tick at a time, with steps as long as they like
        double wire = Board.COIL_OHMS_PER_ROOT_MILLIHENRY * Math.sqrt(1000) + Board.OUTPUT_RESISTANCE;
        double kept = Math.exp(-4 * 2 * Math.PI * Math.sqrt(1e-6) * wire / 2); // four periods of e^(-R t / 2L)
        System.out.printf("1 H, 1 uF: peaks %s, %d steps%n", peaks, steps[0]);
        assertTrue(peaks.size() > 5, "it rings: " + peaks);
        assertEquals(kept, peaks.get(4) / peaks.get(0), 0.05, "what is left of the swing after four cycles");
        assertTrue(steps[0] < 1000, "steps in 50 ms: " + steps[0]);
    }

    // ---- the op-amp ----------------------------------------------------------------

    /**
     * Op-amp at (2,2). Leads: VCC (2,2), 2OUT (3,2), 2IN- (4,2), 2IN+ (5,2) along the top; 1OUT (2,5),
     * 1IN- (3,5), 1IN+ (4,5), GND (5,5) along the bottom.
     */
    private static BoardDesign chip(double vcc) {
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(vcc);
        d.addPart(new Part(Kind.OPAMP, 2, 2, 0, 0));
        d.addPin(new Pin(PinKind.VCC, 0, 2, 2));
        d.addPin(new Pin(PinKind.GND, 0, 5, 5));
        return d;
    }

    private static final int OUT1_X = 2, IN1N_X = 3, IN1P_X = 4;

    /** A voltage follower on amplifier 1: input at 1IN+ (4,5), output at 1OUT (2,5) wired to 1IN-. */
    private static BoardDesign follower(double vcc) {
        BoardDesign d = chip(vcc);
        d.addPart(new Part(Kind.WIRE, 2, 5, 0, 0));
        d.addPin(new Pin(PinKind.IN, 1, 4, 5));
        d.addPin(new Pin(PinKind.OUT, 1, 2, 5));
        return d;
    }

    @Test
    void anOpampFollowerTracksFromGroundToWithinAVoltAndAHalfOfTheSupply() {
        BoardDesign d = follower(12);
        Board b = board(d, 12);
        int in = pin(d, 4, 5), out = pin(d, 2, 5);
        b.setPinDrive(out, 0, 10_000);
        for (double v : new double[] {1, 5, 9, 2}) {
            b.setInput(in, v);
            run(b, 0.1);
            assertEquals(v, b.pinVoltage(out), 0.01, "follower at " + v + " V");
        }
        b.setInput(in, 0.05); // the input range includes the negative rail
        run(b, 0.1);
        assertTrue(b.pinVoltage(out) < 0.1, "at the bottom rail: " + b.pinVoltage(out));
        assertEquals(0.05, b.pinVoltage(out), 0.02);
        assertFalse(b.partFailed(index(d, Kind.OPAMP)));
    }

    @Test
    void anInvertingAmplifierHasTheGainItsResistorsSet() {
        BoardDesign d = chip(12);
        d.addPart(new Part(Kind.RESISTOR, 3, 6, 3, 10_000));  // (3,6) up to 1IN-
        d.addPart(new Part(Kind.RESISTOR, 2, 5, 0, 100_000)); // 1OUT to 1IN-
        d.addPin(new Pin(PinKind.IN, 1, 4, 5));
        d.addPin(new Pin(PinKind.IN, 2, 3, 6));
        d.addPin(new Pin(PinKind.OUT, 1, 2, 5));
        Board b = board(d, 12);
        b.setInput(pin(d, 4, 5), 6);
        int in = pin(d, 3, 6), out = pin(d, 2, 5);
        b.setInput(in, 6);
        run(b, 0.1);
        assertEquals(6, b.pinVoltage(out), 0.02);
        b.setInput(in, 6.1);
        run(b, 0.1);
        assertEquals(-1.0, b.pinVoltage(out) - 6, 0.03, "gain -10: 0.1 V in, -1.0 V out");
        b.setInput(in, 5.9);
        run(b, 0.1);
        assertEquals(1.0, b.pinVoltage(out) - 6, 0.03);
    }

    @Test
    void anOpampWithoutFeedbackIsAComparatorThatSwingsNearlyRailToRail() {
        BoardDesign d = chip(12);
        d.addPin(new Pin(PinKind.IN, 1, 4, 5));
        d.addPin(new Pin(PinKind.IN, 2, 3, 5));
        d.addPin(new Pin(PinKind.OUT, 1, 2, 5));
        Board b = board(d, 12);
        int p = pin(d, 4, 5), n = pin(d, 3, 5), out = pin(d, 2, 5);
        b.setInput(n, 2.01);
        b.setInput(p, 2.00);
        run(b, 0.1);
        assertTrue(b.pinVoltage(out) < 1.5, "IN+ 10 mV below IN-: " + b.pinVoltage(out));
        b.setInput(p, 2.02);
        run(b, 0.1);
        assertTrue(b.pinVoltage(out) > 10, "IN+ 10 mV above IN-: " + b.pinVoltage(out));
        b.setInput(p, 2.00);
        run(b, 0.1);
        assertTrue(b.pinVoltage(out) < 1.5, "and back: " + b.pinVoltage(out));
    }

    @Test
    void anOpampLimitsItsOutputCurrentIntoAShort() {
        BoardDesign d = follower(12);
        Board b = board(d, 12);
        int in = pin(d, 4, 5), out = pin(d, 2, 5);
        b.setInput(in, 8);
        run(b, 0.05);
        b.setPinDrive(out, 0, Board.SHORT);
        run(b, 0.1);
        double i = b.pinCurrent(out);
        assertTrue(i > 0.02 && i < 0.08, "sourcing into a short: " + i + " A");
        assertFalse(b.partFailed(index(d, Kind.OPAMP)), "40 mA is within its rating");
        // and into a short to the supply while trying to go low
        b.setInput(in, 1);
        b.setPinDrive(out, 12, Board.SHORT);
        run(b, 0.1);
        double sink = -b.pinCurrent(out);
        assertTrue(sink > 0.02 && sink < 0.08, "sinking from the supply: " + sink + " A");
    }

    @Test
    void anOpampOnTooHighASupplyFailsShort() {
        BoardDesign d = follower(40);
        Board b = board(d, 40);
        int op = index(d, Kind.OPAMP);
        run(b, 0.2);
        assertTrue(b.partFailed(op), "40 V is past the junction breakdown");
        assertTrue(b.supplyCurrent() > 0.1 || b.probe(2, 2) < 39, "shorted across the supply");
        BoardDesign ok = follower(30);
        Board c = board(ok, 30);
        run(c, 0.2);
        assertFalse(c.partFailed(index(ok, Kind.OPAMP)));
    }

    @Test
    void bothAmplifiersOfAChipWorkOnTheirOwn() {
        BoardDesign d = chip(12);
        d.addPart(new Part(Kind.WIRE, 2, 5, 0, 0)); // amplifier 1 a follower
        d.addPart(new Part(Kind.WIRE, 3, 2, 0, 0)); // 2OUT to 2IN-: so is amplifier 2
        d.addPin(new Pin(PinKind.IN, 1, 4, 5));
        d.addPin(new Pin(PinKind.OUT, 1, 2, 5));
        d.addPin(new Pin(PinKind.IN, 2, 5, 2));
        d.addPin(new Pin(PinKind.OUT, 2, 3, 2));
        Board b = board(d, 12);
        int in1 = pin(d, 4, 5), out1 = pin(d, 2, 5), in2 = pin(d, 5, 2), out2 = pin(d, 3, 2);
        b.setInput(in1, 2);
        b.setInput(in2, 7);
        run(b, 0.1);
        assertEquals(2, b.pinVoltage(out1), 0.01);
        assertEquals(7, b.pinVoltage(out2), 0.01);
        b.setInput(in1, 8);
        run(b, 0.1);
        assertEquals(8, b.pinVoltage(out1), 0.01);
        assertEquals(7, b.pinVoltage(out2), 0.01, "the other is undisturbed");
        float[] shown = b.takeIndicators();
        int op = index(d, Kind.OPAMP);
        assertEquals(8, shown[2 * op], 0.1, "the chip shows output 1");
        assertEquals(7, shown[2 * op + 1], 0.1, "and output 2");
        assertFalse(Kind.OPAMP.isChip(), "it is not a logic chip");
    }

    @Test
    void anOpampFollowerHasAMegahertzBandwidthAndSlewsInTheVoltsPerMicrosecond() {
        BoardDesign d = follower(12);
        Board b = board(d, 12);
        int in = pin(d, 4, 5), out = pin(d, 2, 5);
        b.setInput(in, 1);
        run(b, 0.1);
        double v0 = b.pinVoltage(out), t63 = -1;
        b.setInput(in, 1.01);
        for (int i = 1; i <= 200 && t63 < 0; i++) {
            b.circuit().advance(2e-8, FOREVER);
            if (b.pinVoltage(out) - v0 > 0.63 * 0.01) {
                t63 = i * 2e-8;
            }
        }
        double gbw = 1 / (2 * Math.PI * t63);
        assertTrue(gbw > 0.3e6 && gbw < 3e6, "closed-loop time constant " + t63 + " s: GBW " + gbw + " Hz");
        run(b, 0.01);
        b.setInput(in, 8);
        double prev = b.pinVoltage(out), slew = 0;
        for (int i = 0; i < 200; i++) {
            b.circuit().advance(1e-7, FOREVER);
            double v = b.pinVoltage(out);
            slew = Math.max(slew, (v - prev) / 1e-7);
            prev = v;
        }
        assertTrue(slew > 0.1e6 && slew < 3e6, "slew rate " + slew / 1e6 + " V/us");
    }

    // ---- closed loops --------------------------------------------------------------

    /**
     * A comparator with hysteresis, its sensor at the bottom of a divider into IN+, a reference
     * into IN-, and an LED on the output. Pins: IN- (3,5) reference, IN+ (4,5) the divider's top
     * (the fixed resistor to the supply), (4,6) the sensor's bottom (ground).
     */
    private static BoardDesign sensorComparator(Kind sensor, double value, double hysteresisOhms) {
        BoardDesign d = chip(12);
        d.addPart(new Part(sensor, 4, 5, 1, value));              // (4,5)-(4,6)
        d.addPart(new Part(Kind.WIRE, 2, 5, 3, 0));                // 1OUT up to (2,4)
        d.addPart(new Part(Kind.RESISTOR, 2, 4, 0, hysteresisOhms)); // (2,4)-(3,4): output to IN+
        d.addPart(new Part(Kind.WIRE, 3, 4, 0, 0));                // (3,4)-(4,4)
        d.addPart(new Part(Kind.WIRE, 4, 4, 1, 0));                // (4,4)-(4,5)
        d.addPart(new Part(Kind.WIRE, 2, 5, 1, 0));                // 1OUT down
        d.addPart(new Part(Kind.RESISTOR, 2, 6, 1, 470));          // (2,6)-(2,7)
        d.addPart(new Part(Kind.LED, 2, 7, 1, 1));                 // (2,7) anode, (2,8) cathode
        for (int[] w : new int[][] {{2, 8, 0}, {3, 8, 0}, {4, 8, 0}, {5, 8, 3}, {5, 7, 3}, {5, 6, 3}}) {
            d.addPart(new Part(Kind.WIRE, w[0], w[1], w[2], 0)); // the LED's cathode back to GND (5,5)
        }
        d.addPin(new Pin(PinKind.IN, 1, 3, 5));
        d.addPin(new Pin(PinKind.IN, 2, 4, 5));
        d.addPin(new Pin(PinKind.IN, 3, 4, 6));
        return d;
    }

    private static Board comparatorBoard(BoardDesign d, double referenceVolts, double topOhms) {
        Board b = board(d, 12);
        b.setPinDrive(pin(d, 3, 5), referenceVolts, 5_000);
        b.setPinDrive(pin(d, 4, 5), 12, topOhms);
        b.setPinDrive(pin(d, 4, 6), 0, Board.SHORT);
        return b;
    }

    /**
     * The thermostat against a toy plant: every half second the air gains {@code heat} degrees a
     * second while the LED (the heater) is on, and loses {@code cool} while it is off, down to 20.
     * Returns the lowest, highest and mean air temperature over the last 40 s of two minutes,
     * and the fraction of those half seconds the heater was on.
     */
    private static double[] thermostat(double heat, double cool) {
        BoardDesign d = sensorComparator(Kind.THERMISTOR, 10_000, 1e6);
        // a 60 C setpoint: the divider's voltage with the bead at 60 C, from the B law
        double rth = 10_000 * Math.exp(3950 * (1 / 333.15 - 1 / 298.15));
        double setpoint = 12 * rth / (rth + 10_000);
        Board b = comparatorBoard(d, setpoint, 10_000);
        int led = index(d, Kind.LED);
        double plant = 20;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE, sum = 0;
        int on = 0, n = 0;
        for (int tick = 0; tick < 240; tick++) {
            b.setSurroundings(air(plant));
            run(b, 0.5);
            boolean heating = b.partCurrent(led) > 0.005;
            plant = Math.max(20, plant + (heating ? heat : -cool) * 0.5);
            if (tick >= 160) {
                lo = Math.min(lo, plant);
                hi = Math.max(hi, plant);
                sum += plant;
                on += heating ? 1 : 0;
                n++;
            }
        }
        assertFalse(b.partFailed(index(d, Kind.OPAMP)));
        return new double[] {lo, hi, sum / n, (double) on / n};
    }

    @Test
    void aThermostatHoldsATemperatureAgainstAToyHeater() {
        // a gentle heater: the loop (a bead that lags the air by 10 s, a comparator with hysteresis,
        // an LED) holds the air within a few degrees of the 60 C it was set for
        double[] gentle = thermostat(2, 1);
        assertTrue(gentle[0] > 54 && gentle[1] < 66, "held between " + gentle[0] + " and " + gentle[1] + " C");
        assertTrue(gentle[3] > 0.1 && gentle[3] < 0.9, "by switching the heater on and off: " + gentle[3]);
        // a fierce one (8 K/s on, 4 K/s off) overshoots while the bead catches up, but still averages the setpoint
        double[] fierce = thermostat(8, 4);
        assertEquals(60, fierce[2], 6, "mean " + fierce[2] + " C, swinging " + fierce[0] + " to " + fierce[1]);
        assertTrue(fierce[0] > 40 && fierce[1] < 80);
    }

    @Test
    void aDaylightSwitchLightsInTheDarkAndDoesNotChatterAtTheThreshold() {
        BoardDesign d = sensorComparator(Kind.PHOTOCELL, 20_000, 470_000);
        // switches near 100 lux: the cell is 4 k there, against 47 k to the supply
        double r100 = 20_000 * Math.pow(10, -0.7);
        double reference = 12 * r100 / (r100 + 47_000);
        Board b = comparatorBoard(d, reference, 47_000);
        int led = index(d, Kind.LED);
        b.setSurroundings(light(1));
        run(b, 1);
        assertTrue(b.partCurrent(led) > 0.005, "1 lux: the lamp is on, " + b.partCurrent(led));
        b.setSurroundings(light(2000));
        run(b, 2);
        assertTrue(b.partCurrent(led) < 1e-4, "2000 lux: off, " + b.partCurrent(led));

        // a slow ramp up through the threshold and back down: one change each way, no chatter
        int changes = 0;
        boolean on = b.partCurrent(led) > 0.005;
        for (int tick = 0; tick < 400; tick++) {
            // 2000 lux down to 2 over four seconds (a decade a second and a third), then back up
            double lux = tick < 200 ? 2000 * Math.pow(10, -3.0 * tick / 200) : 2 * Math.pow(10, 3.0 * (tick - 200) / 200);
            b.setSurroundings(light(lux));
            run(b, 0.02);
            boolean now = b.partCurrent(led) > 0.005;
            if (now != on) {
                changes++;
                on = now;
            }
        }
        assertEquals(2, changes, "on once as it darkens, off once as it brightens");
        // dithering the light a few percent either side of the threshold changes nothing more than once
        b.setSurroundings(light(100));
        run(b, 4);
        boolean state = b.partCurrent(led) > 0.005;
        int flips = 0;
        for (int tick = 0; tick < 100; tick++) {
            b.setSurroundings(light(tick / 25 % 2 == 0 ? 103 : 97));
            run(b, 0.04);
            boolean now = b.partCurrent(led) > 0.005;
            if (now != state) {
                flips++;
                state = now;
            }
        }
        assertTrue(flips <= 1, "no chatter: " + flips);
    }

    // ---- the design format ---------------------------------------------------------

    @Test
    void theNewPartsSurviveTheTripThroughText() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.THERMISTOR, 0, 0, 0, 4700));
        d.addPart(new Part(Kind.PHOTOCELL, 0, 2, 0, 50_000));
        d.addPart(new Part(Kind.PHOTODIODE, 0, 4, 0, 25));
        d.addPart(new Part(Kind.MICROPHONE, 0, 6, 0, 150));
        d.addPart(new Part(Kind.SEARCH_COIL, 0, 8, 0, 0.05));
        d.addPart(new Part(Kind.OPAMP, 6, 6, 0, 0));
        String text = d.encode();
        BoardDesign back = BoardDesign.decode(text);
        assertEquals(text, back.encode());
        assertEquals(d.parts(), back.parts());
        assertEquals(Kind.OPAMP, back.parts().get(5).kind());
        assertEquals(8, Kind.OPAMP.leads());
        assertEquals("VT358", Kind.OPAMP.marking());
        assertEquals("1OUT", Kind.OPAMP.leadNames()[0]);
        assertEquals("VCC", Kind.OPAMP.leadNames()[7]);
        assertTrue(back.hasSensors() && back.hasMicrophone());
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (Kind k : Kind.values()) {
            assertTrue(codes.add(k.code), "code " + k.code + " is used twice");
        }
        assertEquals(Kind.THERMISTOR, Kind.of("TH"));
        assertEquals(Kind.PHOTOCELL, Kind.of("LD"));
        assertEquals(Kind.PHOTODIODE, Kind.of("PD"));
        assertEquals(Kind.MICROPHONE, Kind.of("MI"));
        assertEquals(Kind.SEARCH_COIL, Kind.of("SC"));
        assertEquals(Kind.OPAMP, Kind.of("OA"));
    }
}
