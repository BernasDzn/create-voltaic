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

import static io.github.bernasdzn.voltaic.solver.board.SparkLinkTest.trace;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.VacuumTube;
import io.github.bernasdzn.voltaic.solver.rf.Aerial;
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
import io.github.bernasdzn.voltaic.solver.rf.LoopFrame;
import io.github.bernasdzn.voltaic.solver.rf.RadioField;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The ready-made radio layouts shipped as .pcb files: each built here, run against its
 * partner across the radio field as they would stand in the world, and written out to
 * {@code build/radio-layouts} when they work.
 */
class RadioLayoutsTest {
    private static final double TICK = 0.05;
    private static final Path OUT = Path.of("build", "radio-layouts");

    // ---- the layouts ----------------------------------------------------------------

    /*
     * The layouts are drawn for the placed board as much as for the circuit: every part has
     * clear board round it, the posts sit at the edges where wires reach them, and the
     * stages read left to right as the signal goes. All five share one band: about 620 kHz
     * with every knob at half (the receivers count the aerial's own capacitance in), so a
     * receiver set to the middle of its dial is near any of the transmitters.
     */

    /** The jar and the coupler's windings in the spark transmitter: the spark rings at about 620 kHz. */
    static final double SPARK_JAR = 470e-12, SPARK_COUPLER = 140e-6;

    /**
     * Spark transmitter: the key and a 10 megohm charging resistor fill a 470 pF jar from
     * the supply until the 600 V gap fires, about 200 times a second. The spark rings the
     * jar through the coupler's primary (620 kHz); the secondary drives the aerial through
     * a loading coil, turned until the aerial circuit rings at the jar's frequency too (the
     * RF ammeter peaks), and the ammeter (20 mA full scale). Heard as a buzz on a crystal
     * set; it makes a coherer tap. Supply 900 V on VCC 1; earth post beside the ground.
     */
    static BoardDesign sparkTransmitter() {
        BoardDesign d = new BoardDesign();
        // the key and the charging resistor, down the left edge
        d.addPin(new Pin(PinKind.VCC, 1, 2, 1));
        trace(d, 2, 1, 2, 2);
        d.addPart(new Part(Kind.KEY, 2, 2, 1, 0));                 // (2,2)-(2,4)
        trace(d, 2, 4, 2, 5);
        d.addPart(new Part(Kind.RESISTOR, 2, 5, 1, 10e6));         // (2,5)-(2,6)
        trace(d, 2, 6, 2, 8);
        // the jar, from there to the ground rail
        trace(d, 2, 8, 2, 10);
        d.addPart(new Part(Kind.CAPACITOR, 2, 10, 1, SPARK_JAR)); // (2,10)-(2,11)
        trace(d, 2, 11, 2, 14);
        // the gap into the coupler's primary
        trace(d, 2, 8, 3, 8);
        d.addPart(new Part(Kind.SPARK_GAP, 3, 8, 0, 600));         // (3,8)-(5,8)
        trace(d, 5, 8, 7, 8);
        d.addPart(new Part(Kind.COUPLER, 7, 10, 3, SPARK_COUPLER)); // primary (7,10)-(7,8), secondary (8,10)-(8,8)
        trace(d, 7, 10, 7, 14);
        trace(d, 8, 10, 8, 11);
        trace(d, 8, 11, 7, 11);
        // the secondary through the loading coil and the ammeter to the aerial
        trace(d, 8, 8, 10, 8);
        d.addPart(new Part(Kind.COIL, 10, 8, 0, 1.5e-3));          // loading coil, (10,8)-(12,8)
        trace(d, 12, 8, 13, 8);
        trace(d, 13, 8, 13, 6);
        d.addPart(new Part(Kind.RF_AMMETER, 13, 6, 3, 0.02));      // (13,6)-(13,4)
        trace(d, 13, 4, 13, 1);
        d.addPin(new Pin(PinKind.AERIAL, 1, 13, 1));
        // the ground rail, with the earth post at its far end
        trace(d, 1, 14, 13, 14);
        d.addPin(new Pin(PinKind.GND, 1, 1, 14));
        d.addPin(new Pin(PinKind.EARTH, 1, 13, 14));
        d.setSupplyVoltage(900);
        d.setName("Spark Transmitter");
        return d;
    }

    /** The loading coil's setting that brings the aerial circuit onto the jar's ring. */
    private static double syntonize(BoardDesign d, AerialGeometry g) {
        double w2 = 1 / (SPARK_COUPLER * SPARK_JAR);
        double needed = 1 / (w2 * g.capacitance()) - SPARK_COUPLER - g.inductance();
        double coil = d.parts().get(index(d, Kind.COIL)).value();
        return Math.max(0, Math.min(1, (needed / coil - 0.05) / 0.95));
    }

    /** The receivers' tuning coil: with the dial at half and an aerial on, about 620 kHz. */
    static final double RECEIVER_COIL = 350e-6;

    /**
     * The tuned aerial circuit both untuned-detector sets start from: the aerial post on a
     * top rail, the tuning coil and the variable capacitor down from it to the ground rail,
     * the earth post at the rail's left end.
     */
    private static BoardDesign tunedAerial() {
        BoardDesign d = new BoardDesign();
        d.addPin(new Pin(PinKind.AERIAL, 1, 2, 1));
        trace(d, 2, 1, 2, 3);
        trace(d, 2, 3, 6, 3);
        trace(d, 2, 3, 2, 6);
        d.addPart(new Part(Kind.COIL, 2, 6, 1, RECEIVER_COIL));     // (2,6)-(2,8)
        trace(d, 2, 8, 2, 12);
        trace(d, 6, 3, 6, 6);
        d.addPart(new Part(Kind.VARCAP, 6, 6, 1, 500e-12));         // (6,6)-(6,8)
        trace(d, 6, 8, 6, 12);
        trace(d, 2, 12, 14, 12);
        trace(d, 2, 12, 2, 14);
        d.addPin(new Pin(PinKind.EARTH, 1, 2, 14));
        return d;
    }

    /**
     * Coherer receiver: a tuned aerial circuit, the coherer across it in series with its own
     * tapper coil and a 6 V battery on VCC 1. A signal coheres the filings, the battery's
     * current pulls the tapper in, and the tapper knocks them loose again, over and over
     * while the station sends.
     */
    static BoardDesign cohererReceiver() {
        BoardDesign d = tunedAerial();
        trace(d, 6, 3, 8, 3);
        d.addPart(new Part(Kind.COHERER, 8, 3, 0, 6));               // 1 (8,3), 2 (10,3), T+ (8,4), T- (10,4)
        trace(d, 8, 4, 8, 7);
        d.addPin(new Pin(PinKind.VCC, 1, 8, 7));
        trace(d, 10, 3, 12, 3);
        trace(d, 10, 4, 11, 4);
        trace(d, 11, 4, 11, 3);
        trace(d, 12, 3, 12, 7);
        d.addPart(new Part(Kind.CAPACITOR, 12, 7, 1, 10e-9));        // (12,7)-(12,8)
        trace(d, 12, 8, 12, 12);
        d.addPin(new Pin(PinKind.GND, 1, 14, 12));
        d.setSupplyVoltage(6);
        d.setName("Coherer Receiver");
        return d;
    }

    /** Crystal set: tuning coil and variable capacitor on the aerial, a crystal into the headphones. No supply. */
    static BoardDesign crystalSet() {
        BoardDesign d = tunedAerial();
        trace(d, 6, 3, 8, 3);
        d.addPart(new Part(Kind.CRYSTAL, 8, 3, 0, 0));               // (8,3)-(10,3)
        trace(d, 10, 3, 14, 3);
        trace(d, 12, 3, 12, 6);
        d.addPart(new Part(Kind.HEADPHONES, 12, 6, 1, 2000));        // (12,6)-(12,8)
        trace(d, 12, 8, 12, 12);
        trace(d, 14, 3, 14, 7);
        d.addPart(new Part(Kind.CAPACITOR, 14, 7, 1, 2e-9));         // across the phones, (14,7)-(14,8)
        trace(d, 14, 8, 14, 12);
        d.addPin(new Pin(PinKind.GND, 1, 14, 14));
        trace(d, 14, 12, 14, 14);
        d.setName("Crystal Set");
        d.setSupplyVoltage(6);
        return d;
    }

    /**
     * The Armstrong valve circuit both valve sets are built on: the tuned anode (the
     * coupler's primary under the variable capacitor), its plate lead over the top to the
     * triode, the coupler's second winding feeding the grid through 100 pF with a grid leak
     * to ground, B+ on VCC 1 bypassed by 100 nF, the heater on VCC 2 at 6.3 V, and the
     * anode coupled to the aerial through 47 pF.
     */
    private static BoardDesign armstrong(double leak) {
        return armstrong(leak, 47e-12);
    }

    private static BoardDesign armstrong(double leak, double aerialCoupling) {
        BoardDesign d = new BoardDesign();
        // the tank: coupler primary 1 (3,6) plate, 2 (5,6) B+; secondary 3 (3,7) ground, 4 (5,7) grid
        d.addPart(new Part(Kind.COUPLER, 3, 6, 0, 250e-6));
        d.addPart(new Part(Kind.VARCAP, 3, 3, 0, 500e-12));          // (3,3)-(5,3)
        trace(d, 3, 3, 3, 6);
        trace(d, 5, 3, 5, 6);
        // the plate lead over the top to the anode, and on to the aerial
        trace(d, 3, 3, 3, 1);
        trace(d, 3, 1, 13, 1);
        trace(d, 12, 1, 12, 5);
        d.addPart(new Part(Kind.TRIODE, 12, 6, 0, 20));             // anode (12,5), grid (11,6), cathode (12,7), heater (13,6),(13,7)
        d.addPart(new Part(Kind.CAPACITOR, 13, 1, 0, aerialCoupling)); // (13,1)-(14,1)
        d.addPin(new Pin(PinKind.AERIAL, 1, 14, 1));
        // B+ off the tank's top, bypassed to ground
        trace(d, 5, 3, 7, 3);
        d.addPart(new Part(Kind.CAPACITOR, 7, 3, 1, 100e-9));        // (7,3)-(7,4)
        trace(d, 7, 4, 7, 13);
        // the grid: capacitor, then a jumper over the bypass's ground lead, the leak to ground
        trace(d, 5, 7, 5, 9);
        d.addPart(new Part(Kind.CAPACITOR, 5, 9, 1, 100e-12));       // (5,9)-(5,10)
        trace(d, 5, 10, 6, 10);
        d.addPart(new Part(Kind.JUMPER, 6, 10, 0, 2));               // (6,10)-(8,10)
        trace(d, 8, 10, 9, 10);
        trace(d, 9, 10, 9, 6);
        trace(d, 9, 6, 11, 6);
        trace(d, 9, 10, 9, 11);
        d.addPart(new Part(Kind.RESISTOR, 9, 11, 1, leak));         // (9,11)-(9,12)
        trace(d, 9, 12, 9, 13);
        // the heater on its own 6.3 V
        trace(d, 13, 6, 15, 6);
        d.addPin(new Pin(PinKind.VCC, 2, 15, 6, 6.3));
        trace(d, 13, 7, 14, 7);
        trace(d, 14, 7, 14, 13);
        // the ground rail
        trace(d, 3, 7, 3, 13);
        trace(d, 1, 13, 14, 13);
        d.addPin(new Pin(PinKind.GND, 1, 1, 13));
        d.addPin(new Pin(PinKind.EARTH, 1, 1, 15));
        trace(d, 1, 13, 1, 15);
        return d;
    }

    /**
     * Valve Morse transmitter: a keyed Armstrong oscillator (tuned anode, grid fed back from
     * the coupler's second coil), the key in the cathode. An unmodulated carrier: a
     * one-valve receiver set to oscillate hears it as a whistle. B+ 90 V on VCC 1, heater
     * 6.3 V on VCC 2.
     */
    static BoardDesign valveTransmitter() {
        BoardDesign d = armstrong(1e6);
        d.addPin(new Pin(PinKind.VCC, 1, 7, 3));
        trace(d, 12, 7, 12, 9);
        d.addPart(new Part(Kind.KEY, 12, 9, 1, 0));                 // (12,9)-(12,11)
        trace(d, 12, 11, 12, 13);
        d.setSupplyVoltage(90);
        d.setName("Valve Morse Transmitter");
        return d;
    }

    /**
     * One-valve receiver: the same Armstrong circuit, run as a regenerative detector. The
     * aerial couples to the tuned anode; the grid capacitor and leak detect; the headphones
     * sit in the B+ lead above the tank's bypass. The coupler's knob is the reaction: turned
     * up until it just oscillates, a carrier near its tune beats with it into a whistle.
     * OUT 1 is a line out for an amplifier: the same audio, off the tank's B+ end through
     * 100 nF. B+ 22.5 V on VCC 1 (more makes it break into oscillation too hard to hear a weak
     * station), heater 6.3 V on VCC 2.
     */
    static BoardDesign oneValveReceiver() {
        return oneValveReceiver(22.5, 1e6);
    }

    static BoardDesign oneValveReceiver(double bPlus, double leak) {
        BoardDesign d = regenerative(bPlus, leak, 47e-12);
        d.setName("One-Valve Receiver");
        return d;
    }

    /**
     * Loop receiver: the one-valve set with the loop aerial's own tuning capacitor (VC 2,
     * up to 5 nF) across the loop's posts, AERIAL 1 and EARTH 1. The loop and that capacitor
     * make a tuned circuit of their own that picks the station out and multiplies what the
     * loop hears by its Q (about a hundred), and only 10 pF couple it to the set, so the two
     * tunings barely pull each other. Tune the loop for the loudest signal, then the set's
     * reaction and dial as on the one-valve set; turn the frame for the loudest (or, to find
     * the station's bearing, the quietest). B+ 22.5 V on VCC 1, heater 6.3 V on VCC 2, line
     * out on OUT 1.
     */
    static BoardDesign loopReceiver() {
        BoardDesign d = regenerative(22.5, 1e6, 10e-12);
        // the loop's tuning capacitor from the aerial post down to the heater's return, which
        // is ground, jumping the heater's feed
        d.addPart(new Part(Kind.VARCAP, 14, 1, 1, 5e-9));           // (14,1)-(14,3)
        trace(d, 14, 3, 14, 5);
        d.addPart(new Part(Kind.JUMPER, 14, 5, 1, 2));              // over the heater feed, (14,5)-(14,7)
        d.setName("Loop Receiver");
        return d;
    }

    private static BoardDesign regenerative(double bPlus, double leak, double aerialCoupling) {
        BoardDesign d = armstrong(leak, aerialCoupling);
        d.addPart(new Part(Kind.HEADPHONES, 7, 3, 0, 2000));        // (7,3)-(9,3)
        trace(d, 9, 3, 10, 3);
        d.addPin(new Pin(PinKind.VCC, 1, 10, 3));
        // the line out: the phones' audio stands on the tank's B+ end (B+ itself is ground to
        // audio); taken off through 100 nF, with 100k to ground so it sits at 0 V
        d.addPart(new Part(Kind.CAPACITOR, 5, 4, 0, 100e-9));       // (5,4)-(6,4)
        d.addPin(new Pin(PinKind.OUT, 1, 6, 4));
        d.addPart(new Part(Kind.RESISTOR, 6, 4, 0, 100_000));       // (6,4)-(7,4)
        trace(d, 12, 7, 12, 13);
        d.setSupplyVoltage(bPlus);
        return d;
    }

    // ---- running them -----------------------------------------------------------------

    private static int index(BoardDesign d, Kind kind) {
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static int pin(BoardDesign d, PinKind kind, int number) {
        for (int i = 0; i < d.pins().size(); i++) {
            Pin p = d.pins().get(i);
            if (p.kind() == kind && (number < 0 || p.index() == number)) {
                return i;
            }
        }
        throw new AssertionError("no " + kind + " " + number);
    }

    /** A plain vertical mast at x, 12 m, on an earth stake. */
    private static AerialGeometry mast(double x) {
        return AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 13, 0).build();
    }

    /** An inverted L: up 12 m at x, then 20 m along z. */
    private static AerialGeometry invertedL(double x) {
        return AerialGeometry.fedAt(x, 1, 0, 0, 1e-3).wire(x, 1, 0, x, 12, 0).wire(x, 12, 0, x, 12, 20).build();
    }

    private static Board start(BoardDesign d) {
        Board b = new Board(d);
        assertTrue(b.runnable(), d.name() + ": " + b.problems());
        for (int i = 0; i < d.pins().size(); i++) {
            Pin p = d.pins().get(i);
            if (p.kind() == PinKind.VCC) {
                b.setPinDrive(i, d.supplyOf(p), p.volts() > 0 ? 0.1 : 1);
            }
        }
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == Kind.TRIODE) {
                ((VacuumTube) b.element(i)).setHeat(1);
            }
        }
        return b;
    }

    private static final class Link {
        final RadioField field = new RadioField();
        final List<Board> boards = new ArrayList<>();
        double time;

        RadioField.Station add(Board b, BoardDesign d, AerialGeometry g, long seed) {
            return add(b, d, g, seed, 25, 1e-6);
        }

        RadioField.Station add(Board b, BoardDesign d, AerialGeometry g, long seed, double earthOhms, double earthFarads) {
            boards.add(b);
            RadioField.Station s = field.add(b.circuit(), b.carrierBand(), b.aerial(pin(d, PinKind.AERIAL, -1)), seed,
                b::naturalFrequency, b::largestCarrier);
            s.setGeometry(g, earthOhms, earthFarads);
            return s;
        }

        void tick() {
            for (Board b : boards) {
                b.circuit().advance(TICK, System.nanoTime() + 20_000_000_000L);
                b.tickRadio();
                b.takeIndicators();
            }
            time += TICK;
            field.exchange(time, TICK);
        }
    }

    /** RMS of the samples, and the frequency of their strongest line between 100 Hz and 3 kHz. */
    private static double[] listen(float[] s) {
        // what the ear hears: the swing about the mean, not a steady offset
        double mean = 0;
        for (float x : s) {
            mean += x;
        }
        mean /= Math.max(1, s.length);
        float[] c = new float[s.length];
        for (int k = 0; k < s.length; k++) {
            c[k] = (float) (s[k] - mean);
        }
        s = c;
        double sum = 0;
        for (float x : s) {
            sum += x * x;
        }
        double bestF = 0, best = 0;
        for (int f = 100; f <= 3000; f += 10) {
            double re = 0, im = 0;
            for (int k = 0; k < s.length; k++) {
                double w = 2 * Math.PI * f * k / Audio.RATE;
                re += s[k] * Math.cos(w);
                im += s[k] * Math.sin(w);
            }
            double a = Math.hypot(re, im);
            if (a > best) {
                best = a;
                bestF = f;
            }
        }
        return new double[] {Math.sqrt(sum / Math.max(1, s.length)), bestF};
    }

    private static long sparks(Board b) {
        for (var e : b.circuit().elements()) {
            if (e instanceof io.github.bernasdzn.voltaic.solver.rf.SparkGap g) {
                return g.sparks();
            }
        }
        return -1;
    }

    private static void tuneTo(Board b, int varcap, double frequency) {
        double best = 0, miss = Double.MAX_VALUE;
        for (int k = 0; k <= 1000; k++) {
            b.setControl(varcap, k / 1000.0);
            double m = Math.abs(b.naturalFrequency() - frequency);
            if (m < miss) {
                miss = m;
                best = k / 1000.0;
            }
        }
        b.setControl(varcap, best);
    }

    private static void write(BoardDesign d, String file) {
        try {
            Files.createDirectories(OUT);
            Files.writeString(OUT.resolve(file), d.encode());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // ---- the tests ----------------------------------------------------------------------

    @Test
    void theSparkBuzzesInACrystalSet() {
        BoardDesign td = sparkTransmitter(), rd = crystalSet();
        Board tx = start(td), rx = start(rd);
        Link link = new Link();
        link.add(tx, td, invertedL(0), 1);
        link.add(rx, rd, invertedL(80), 2);
        tx.setControl(index(td, Kind.COIL), syntonize(td, invertedL(0)));
        int phones = index(rd, Kind.HEADPHONES);
        rx.setControl(index(rd, Kind.COIL), 0.8);
        for (int k = 0; k < 3; k++) {
            link.tick();
        }
        rx.takeAudio(phones);
        link.tick();
        double[] quiet = listen(rx.takeAudio(phones));
        tx.setControl(index(td, Kind.KEY), 1);
        // the operator tunes the set for the loudest buzz
        link.tick();
        link.tick();
        tuneTo(rx, index(rd, Kind.VARCAP), tx.carrierBand().frequency());
        double[] heard = {0, 0};
        long worst = 0;
        for (int k = 0; k < 8; k++) {
            long t0 = System.nanoTime();
            link.tick();
            worst = Math.max(worst, System.nanoTime() - t0);
            double[] h = listen(rx.takeAudio(phones));
            if (k >= 3 && h[0] > heard[0]) {
                heard = h;
            }
        }
        System.out.printf("spark -> crystal set: quiet %.3g, key down %.3g rms, strongest line %.0f Hz; worst tick %.1f ms; "
            + "tx %.6g Hz, rx tuned %.6g Hz, %d sparks, aerial meter %.3g%n", quiet[0], heard[0], heard[1], worst / 1e6,
            tx.carrierBand().frequency(), rx.naturalFrequency(), sparks(tx), tx.lastIndicator(index(td, Kind.RF_AMMETER), 0));
        assertTrue(heard[0] > 10 * Math.max(quiet[0], 1e-6), "the spark buzzes in the phones");
        // the gap fires about 160 times a second (80 sparks in half a second), and a tick's
        // audio (50 ms) resolves lines to 20 Hz: 150 and 160 are the same line
        assertTrue(heard[1] >= 140 && heard[1] < 1000, "at the spark rate or a harmonic: " + heard[1]);
        write(td, "spark_transmitter.pcb");
        write(rd, "crystal_set.pcb");
    }

    @Test
    void theSparkMakesTheCohererTap() {
        BoardDesign td = sparkTransmitter(), rd = cohererReceiver();
        Board tx = start(td), rx = start(rd);
        Link link = new Link();
        link.add(tx, td, invertedL(0), 1);
        link.add(rx, rd, invertedL(50), 2);
        tx.setControl(index(td, Kind.COIL), syntonize(td, invertedL(0)));
        int coherer = index(rd, Kind.COHERER);
        rx.setControl(index(rd, Kind.COIL), 0.8);
        // the tapper's pulls: each time its current rises through 20 mA (not counting the
        // ringing of its coil in the bypass capacitor when the filings let go)
        double[] tapper = {0};
        int[] pulls = {0};
        double[] lastPull = {-1};
        rx.circuit().addStepListener((t, dt) -> {
            double i = Math.abs(rx.partCurrent(coherer));
            tapper[0] = Math.max(tapper[0], i);
            if (i > 0.02 && t - lastPull[0] > 0.005) {
                pulls[0]++;
            }
            if (i > 0.02) {
                lastPull[0] = t;
            }
        });
        link.tick();
        tapper[0] = 0; // after the bypass capacitor's first charge
        pulls[0] = 0;
        // key up for longer than the jar would take to creep up to its gap through a leaky key
        for (int k = 0; k < 12; k++) {
            link.tick();
        }
        double quiet = tapper[0];
        int quietPulls = pulls[0];
        tx.setControl(index(td, Kind.KEY), 1);
        link.tick();
        link.tick();
        tuneTo(rx, index(rd, Kind.VARCAP), tx.carrierBand().frequency());
        tapper[0] = 0;
        pulls[0] = 0;
        for (int k = 0; k < 8; k++) {
            link.tick();
        }
        int downPulls = pulls[0];
        tx.setControl(index(td, Kind.KEY), 0);
        // the jar, nearly charged, may still fire once more, and the field brings that to the
        // receiver a tick later
        for (int k = 0; k < 3; k++) {
            link.tick();
        }
        pulls[0] = 0;
        for (int k = 0; k < 4; k++) {
            link.tick();
        }
        System.out.printf("spark -> coherer: tapper quiet %.3g A (%d pulls), key down %.3g A, %d pulls in 0.4 s, "
                + "%d after key up; tx %.6g Hz, rx tuned %.6g Hz, %d sparks, cohered %.0f%n",
            quiet, quietPulls, tapper[0], downPulls, pulls[0], tx.carrierBand().frequency(), rx.naturalFrequency(),
            sparks(tx), rx.lastIndicator(coherer, 1));
        assertTrue(quiet < 1e-3 && quietPulls == 0, "nothing taps with the key up");
        assertTrue(downPulls >= 4, "the tapper keeps knocking while the spark sends: " + downPulls);
        assertTrue(pulls[0] == 0 && rx.lastIndicator(coherer, 1) == 0, "it falls quiet, decohered, after key up");
        write(rd, "coherer_receiver.pcb");
    }

    @Test
    void theOneValveReceiverBreaksIntoOscillationFromCold() {
        // in the world the valve warms up over seconds while the board already runs: the
        // set must still break into oscillation with the reaction up, whatever its noise
        for (long seed = 1; seed <= 6; seed++) {
            BoardDesign rd = oneValveReceiver();
            Board rx = new Board(rd);
            for (int i = 0; i < rd.pins().size(); i++) {
                Pin p = rd.pins().get(i);
                if (p.kind() == PinKind.VCC) {
                    rx.setPinDrive(i, rd.supplyOf(p), 0.1);
                }
            }
            Link link = new Link();
            link.add(rx, rd, mast(seed * 37), seed);
            double at = Double.NaN;
            for (int k = 0; k < 400 && Double.isNaN(at); k++) {
                link.tick();
                if (rx.largestCarrier() > 0.2) {
                    at = k * TICK;
                }
            }
            System.out.printf("one-valve from cold, seed %d: oscillating after %.2f s%n", seed, at);
            assertTrue(!Double.isNaN(at), "seed " + seed + ": never broke into oscillation");
        }
    }

    @Test
    void theValveTransmitterWhistlesInTheOneValveReceiver() {
        whistle(oneValveReceiver());
    }

    private void whistle(BoardDesign rd) {
        BoardDesign td = valveTransmitter();
        Board tx = start(td), rx = start(rd);
        Link link = new Link();
        link.add(tx, td, mast(0), 1);
        link.add(rx, rd, mast(200), 2);
        int phones = index(rd, Kind.HEADPHONES), key = index(td, Kind.KEY), reaction = index(rd, Kind.COUPLER);
        int dial = index(rd, Kind.VARCAP);
        tx.setControl(key, 1);
        for (int k = 0; k < 6; k++) {
            link.tick();
        }
        double fTx = tx.carrierBand().frequency();
        // the operator brings the reaction up until the set just breaks into oscillation (a
        // soft plop in the phones), then tunes for a whistle of about 800 Hz
        rx.setControl(dial, 0.5);
        double reactionAt = Double.NaN;
        for (double c = 0; c <= 1.0001; c += 0.01) {
            rx.setControl(reaction, c);
            for (int k = 0; k < 3; k++) {
                link.tick();
            }
            if (rx.largestCarrier() > 0.2) {
                reactionAt = c;
                break;
            }
        }
        System.out.printf("one-valve: oscillates from reaction %.2f (%.3g V on its tank)%n", reactionAt,
            rx.largestCarrier());
        double fRx = Double.NaN;
        for (int k = 0; k < 40; k++) {
            link.tick();
            fRx = rx.carrierBand().frequency();
            double miss = fRx - (fTx + 800);
            if (rx.largestCarrier() > 0.5 && Math.abs(miss) < 200) {
                break;
            }
            if (k % 2 == 1) {
                double c = rx.control(dial);
                rx.setControl(dial, Math.max(0, Math.min(1, c + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fRx))));
            }
        }
        System.out.printf("one-valve: tx %.6g Hz, rx oscillating at %.6g Hz (%.3g V on its tank)%n", fTx, fRx,
            rx.largestCarrier());
        rx.takeAudio(phones);
        link.tick();
        float[] raw = rx.takeAudio(phones);
        double[] down = listen(raw);
        if (Boolean.getBoolean("rf.debug")) {
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k < raw.length; k += 4) {
                sb.append(String.format(java.util.Locale.ROOT, "%.3f ", raw[k]));
            }
            System.out.println("audio: " + sb);
        }
        tx.setControl(key, 0);
        link.tick();
        link.tick();
        rx.takeAudio(phones);
        link.tick();
        double[] up = listen(rx.takeAudio(phones));
        System.out.printf("valve -> one-valve: key down %.3g rms at %.0f Hz, key up %.3g rms%n", down[0], down[1], up[0]);
        assertTrue(down[0] > 5 * up[0], "the whistle comes and goes with the key");
        write(td, "valve_morse_transmitter.pcb");
        write(rd, "one_valve_receiver.pcb");
    }

    /** The loop aerial block at (x, z), its frame turned so its null points along {@code bearingDeg}. */
    private static AerialGeometry loopAt(double x, double z, double bearingDeg) {
        double[] plus = {x - 0.5 + 5 / 16.0, 3 / 16.0, z - 0.5 + 3 / 16.0};
        double[] minus = {x - 0.5 + 11 / 16.0, 3 / 16.0, z - 0.5 + 3 / 16.0};
        return AerialGeometry.loop(LoopFrame.path(plus, minus, x - 0.5, 0, z - 0.5, Math.toRadians(bearingDeg)), 0,
            LoopFrame.WIRE_RADIUS);
    }

    @Test
    void theValveTransmitterWhistlesInTheLoopReceiver() {
        // the loop aerial block 40 blocks from the transmitter's mast, side on to it
        BoardDesign td = valveTransmitter(), rd = loopReceiver();
        Board tx = start(td), rx = start(rd);
        assertTrue(rx.problems().isEmpty(), "rx: " + rx.problems());
        Link link = new Link();
        link.add(tx, td, mast(0), 1);
        RadioField.Station loop = link.add(rx, rd, loopAt(40, 0, 0), 2, 0.05, Aerial.LOOP_FARADS);
        int phones = index(rd, Kind.HEADPHONES), key = index(td, Kind.KEY), reaction = index(rd, Kind.COUPLER);
        int dial = index(rd, Kind.VARCAP), loopTune = -1;
        for (int i = 0; i < rd.parts().size(); i++) {
            if (rd.parts().get(i).kind() == Kind.VARCAP) {
                loopTune = i;
            }
        }
        tx.setControl(key, 1);
        for (int k = 0; k < 6; k++) {
            link.tick();
        }
        double fTx = tx.carrierBand().frequency();
        // the reaction up until the set oscillates, its dial onto a whistle, then the loop's
        // own capacitor turned for the loudest whistle, then the dial again
        rx.setControl(dial, 0.5);
        double reactionAt = Double.NaN;
        for (double c = 0; c <= 1.0001; c += 0.01) {
            rx.setControl(reaction, c);
            for (int k = 0; k < 3; k++) {
                link.tick();
            }
            if (rx.largestCarrier() > 0.2) {
                reactionAt = c;
                break;
            }
        }
        tuneWhistle(link, rx, dial, fTx);
        double loudest = 0, bestLoop = 0.5;
        for (double c = 0.3; c <= 1.0001; c += 0.01) {
            rx.setControl(loopTune, c);
            link.tick();
            rx.takeAudio(phones);
            link.tick();
            double[] heard = listen(rx.takeAudio(phones));
            if (Boolean.getBoolean("rf.debug")) {
                System.out.printf("  loop %.2f: %.3g rms at %.0f Hz, rx %.6g Hz, carrier %.3g, aerial post %.3g, emf %.3g%n", c, heard[0], heard[1],
                    rx.carrierBand().frequency(), rx.largestCarrier(), rx.carrierAt(14, 1), loop.lastEmf());
            }
            if (heard[0] > loudest) {
                loudest = heard[0];
                bestLoop = c;
            }
        }
        rx.setControl(loopTune, bestLoop);
        double fRx = tuneWhistle(link, rx, dial, fTx);
        System.out.printf("loop: oscillates from reaction %.2f; loop tuned at %.2f; tx %.6g Hz, rx %.6g Hz; loop emf %.3g V%n",
            reactionAt, bestLoop, fTx, fRx, loop.lastEmf());
        rx.takeAudio(phones);
        link.tick();
        double[] down = listen(rx.takeAudio(phones));
        tx.setControl(key, 0);
        link.tick();
        link.tick();
        rx.takeAudio(phones);
        link.tick();
        double[] up = listen(rx.takeAudio(phones));
        // key down again, and the frame turned a quarter round puts the transmitter in its null
        tx.setControl(key, 1);
        loop.setGeometry(loopAt(40, 0, 90), 0.05, Aerial.LOOP_FARADS);
        for (int k = 0; k < 4; k++) {
            link.tick();
        }
        rx.takeAudio(phones);
        link.tick();
        double[] nulled = listen(rx.takeAudio(phones));
        System.out.printf("valve -> loop at 40 blocks: key down %.3g rms at %.0f Hz, frame turned into the null %.3g rms,"
            + " key up %.3g rms%n", down[0], down[1], nulled[0], up[0]);
        assertTrue(down[0] > 5 * up[0], "the whistle comes and goes with the key");
        assertTrue(down[0] > 5 * nulled[0], "and fades with the frame turned edge on to the transmitter");
        write(rd, "loop_receiver.pcb");
    }

    /** Turns the set's dial until it whistles about 800 Hz above the transmitter; its frequency. */
    private static double tuneWhistle(Link link, Board rx, int dial, double fTx) {
        double fRx = Double.NaN;
        for (int k = 0; k < 40; k++) {
            link.tick();
            fRx = rx.carrierBand().frequency();
            double miss = fRx - (fTx + 800);
            if (rx.largestCarrier() > 0.5 && Math.abs(miss) < 200) {
                break;
            }
            if (k % 2 == 1) {
                double c = rx.control(dial);
                rx.setControl(dial, Math.max(0, Math.min(1, c + Math.signum(miss) * Math.min(0.05, Math.abs(miss) / fRx))));
            }
        }
        return fRx;
    }

    @Test
    void aRedstoneSignalKeysTheValveTransmitter() {
        // the key's keying relay: a lever far off keys the station as a hand on the key does
        BoardDesign td = valveTransmitter();
        Board tx = start(td);
        Link link = new Link();
        link.add(tx, td, mast(0), 1);
        for (int k = 0; k < 6; k++) {
            link.tick();
        }
        double up = tx.largestCarrier();
        tx.setRedstone(true);
        for (int k = 0; k < 6; k++) {
            link.tick();
        }
        double down = tx.largestCarrier();
        tx.setRedstone(false);
        for (int k = 0; k < 6; k++) {
            link.tick();
        }
        double after = tx.largestCarrier();
        System.out.printf("valve tx by redstone: %.3g V off, %.3g V on, %.3g V off again%n", up, down, after);
        assertTrue(down > 10 && up < 0.05 * down && after < 0.05 * down, "redstone keys it: " + up + ", " + down + ", " + after);
    }

    /**
     * However often it is keyed, a transmitter comes back on the same frequency. It came to rest up to 23 Hz apart from one
     * press to the next, which a set that whistles beside it turns into another note each time.
     */
    @Test
    void everyKeyPressIsOnTheSameFrequency() {
        BoardDesign td = valveTransmitter();
        Board tx = start(td);
        Link link = new Link();
        link.add(tx, td, mast(0), 1);
        tx.setControl(index(td, Kind.VARCAP), 0.5);
        double least = Double.POSITIVE_INFINITY, most = 0;
        for (int press = 0; press < 12; press++) {
            tx.setControl(index(td, Kind.KEY), 1);
            for (int k = 0; k < 10; k++) {
                link.tick();
            }
            double f = tx.carrierBand().frequency();
            least = Math.min(least, f);
            most = Math.max(most, f);
            tx.setControl(index(td, Kind.KEY), 0);
            for (int k = 0; k < 10 + press % 5; k++) {
                link.tick();
            }
        }
        System.out.printf("valve tx, twelve presses: %.1f to %.1f Hz%n", least, most);
        assertTrue(most - least < 4, "one note: " + least + " to " + most);
    }

    /**
     * Ten blocks from the transmitter, both dials at half: the station's carrier on the
     * receiver's tank must not stop the set breaking into oscillation; a tap either side of
     * zero beat whistles loud but clean (not a saturated roar); and off the station an
     * oscillating set is quiet, without the phones clicking as they wake.
     */
    @Test
    void aCloseStationWhistlesCleanlyEitherSideOfZeroBeat() {
        BoardDesign td = valveTransmitter(), rd = oneValveReceiver();
        Board tx = start(td), rx = start(rd);
        Link link = new Link();
        link.add(tx, td, mast(0), 1);
        link.add(rx, rd, mast(10), 2);
        int phones = index(rd, Kind.HEADPHONES), reaction = index(rd, Kind.COUPLER), dial = index(rd, Kind.VARCAP);
        tx.setControl(index(td, Kind.VARCAP), 0.5);
        tx.setControl(index(td, Kind.KEY), 1);
        rx.setControl(dial, 0.45);
        for (int k = 0; k < 6; k++) {
            link.tick();
        }
        for (double c = 0; c <= 1.0001 && rx.largestCarrier() < 5; c += 0.01) {
            rx.setControl(reaction, c);
            for (int k = 0; k < 3; k++) {
                link.tick();
            }
        }
        assertTrue(rx.largestCarrier() > 5, "the set oscillates beside the station: " + rx.largestCarrier() + " V");
        for (double d : new double[] {0.499, 0.501}) {
            rx.setControl(dial, d);
            for (int k = 0; k < 6; k++) {
                link.tick();
            }
            rx.takeAudio(phones);
            link.tick();
            float[] a = rx.takeAudio(phones);
            double[] heard = listen(a);
            double peak = 0;
            for (float x : a) {
                peak = Math.max(peak, Math.abs(x));
            }
            double beat = rx.carrierBand().frequency() - tx.carrierBand().frequency();
            System.out.printf("close station, dial %.3f: beat %.0f Hz, %.3f rms, peak %.3f, at %.0f Hz%n", d, beat,
                heard[0], peak, heard[1]);
            assertTrue(heard[0] > 0.1, "a loud whistle");
            assertTrue(peak < 0.9, "not saturated");
            assertTrue(Math.abs(heard[1] - Math.abs(beat)) < 100, "at the beat note");
        }
        rx.setControl(dial, 0.45);
        for (int k = 0; k < 6; k++) {
            link.tick();
        }
        rx.takeAudio(phones); // turning the dial clicks
        double worst = 0;
        for (int k = 0; k < 30; k++) {
            link.tick();
            double w = 0;
            for (float x : rx.takeAudio(phones)) {
                w = Math.max(w, Math.abs(x));
            }
            worst = Math.max(worst, w);
        }
        System.out.printf("close station, off tune: loudest sample %.3f%n", worst);
        assertTrue(worst < 0.3, "no clicks off the station: " + worst);
    }

    /** One transmitter and five one-valve sets, a player by the first: what each costs a tick (-Pvoltaic.bench=true). */
    @Test
    void fiveReceiversCost() {
        org.junit.jupiter.api.Assumptions.assumeTrue(Boolean.getBoolean("voltaic.bench"));
        BoardDesign td = valveTransmitter();
        Board tx = start(td);
        Link link = new Link();
        link.add(tx, td, mast(0), 1);
        tx.setControl(index(td, Kind.VARCAP), 0.5);
        tx.setControl(index(td, Kind.KEY), 1);
        List<Board> rxs = new ArrayList<>();
        BoardDesign rd = oneValveReceiver();
        double[] dials = {0.499, 0.501, 0.505, 0.45, 0.5};
        for (int i = 0; i < 5; i++) {
            Board rx = start(rd);
            link.add(rx, rd, mast(10 + 15 * i), 10 + i);
            rx.setControl(index(rd, Kind.VARCAP), dials[i]);
            rx.setControl(index(rd, Kind.COUPLER), 0.08);
            rx.setListening(i == 0); // a player stands by the first
            rxs.add(rx);
        }
        for (int k = 0; k < 40; k++) {
            link.tick();
        }
        int phones = index(rd, Kind.HEADPHONES);
        long[] nanos = new long[6];
        long[] steps = new long[6];
        long[] iters = new long[6];
        for (int k = 0; k < 40; k++) {
            for (int i = 0; i < link.boards.size(); i++) {
                Board b = link.boards.get(i);
                long t0 = System.nanoTime();
                var r = b.circuit().advance(TICK, System.nanoTime() + 20_000_000_000L);
                nanos[i] += System.nanoTime() - t0;
                steps[i] += r.steps();
                iters[i] += r.iterations();
                b.tickRadio();
                b.takeIndicators();
            }
            link.time += TICK;
            link.field.exchange(link.time, TICK);
            for (Board rx : rxs) {
                rx.takeAudio(phones);
            }
        }
        for (int i = 0; i < 6; i++) {
            Board b = link.boards.get(i);
            System.out.printf("BENCH board %d (%d it/tick, %d nodes): %.2f ms/tick, %d steps/tick, carrier %.3g V, band %.1f%n", i, iters[i] / 40, b.circuit().nodeCount(), nanos[i] / 40 / 1e6,
                steps[i] / 40, b.largestCarrier(), b.carrierBand().frequency());
        }
    }
}
