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
import io.github.bernasdzn.voltaic.solver.rf.AerialGeometry;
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

    /**
     * Spark transmitter: the key and a 10 megohm charging resistor fill a 470 pF jar from
     * the supply until the 600 V gap fires, about 200 times a second. The spark rings the
     * jar through the coupler's primary (464 kHz); the secondary drives the aerial through
     * a loading coil, turned until the aerial circuit rings at the jar's frequency too (the
     * aerial ammeter peaks), and an RF ammeter. Heard as a 200 Hz buzz on a crystal set; it
     * makes a coherer tap. Supply 900 V.
     */
    static BoardDesign sparkTransmitter() {
        BoardDesign d = new BoardDesign();
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPart(new Part(Kind.KEY, 0, 0, 0, 0));               // (0,0)-(2,0)
        d.addPart(new Part(Kind.RESISTOR, 2, 0, 0, 10e6));       // (2,0)-(3,0)
        d.addPart(new Part(Kind.CAPACITOR, 3, 0, 1, 470e-12));   // the jar, (3,0)-(3,1)
        d.addPart(new Part(Kind.SPARK_GAP, 3, 0, 0, 600));       // (3,0)-(5,0)
        d.addPart(new Part(Kind.COUPLER, 5, 0, 0, 250e-6));      // primary (5,0)-(7,0), secondary (5,1)-(7,1)
        trace(d, 7, 0, 7, 3);
        trace(d, 3, 1, 3, 3);
        trace(d, 3, 3, 7, 3);
        d.addPin(new Pin(PinKind.GND, 0, 7, 3));
        trace(d, 5, 1, 5, 2);
        d.addPart(new Part(Kind.JUMPER, 5, 2, 1, 2));            // over the earth rail, (5,2)-(5,4)
        d.addPart(new Part(Kind.COIL, 5, 4, 1, 1e-3));           // loading coil, (5,4)-(5,6)
        d.addPart(new Part(Kind.RF_AMMETER, 5, 6, 1, 1));        // (5,6)-(5,8)
        d.addPin(new Pin(PinKind.AERIAL, 0, 5, 8));
        d.setSupplyVoltage(900);
        d.setName("Spark Transmitter");
        return d;
    }

    /** The loading coil's setting that brings the aerial circuit onto the jar's ring. */
    private static double syntonize(BoardDesign d, AerialGeometry g) {
        double jar = 470e-12, primary = 250e-6;
        double w2 = 1 / (primary * jar);
        double needed = 1 / (w2 * g.capacitance()) - primary - g.inductance();
        double coil = d.parts().get(index(d, Kind.COIL)).value();
        return Math.max(0, Math.min(1, (needed / coil - 0.05) / 0.95));
    }

    /** Coherer receiver: a tuned aerial tank, the coherer and its tapper on a 6 V battery. */
    static BoardDesign cohererReceiver() {
        BoardDesign d = SparkLinkTest.cohererReceiver();
        d.setName("Coherer Receiver");
        return d;
    }

    /** Crystal set: tuning coil and variable capacitor on the aerial, a crystal into the headphones. No supply. */
    static BoardDesign crystalSet() {
        BoardDesign d = BoardRadioTest.crystalSet();
        d.setName("Crystal Set");
        d.setSupplyVoltage(6);
        return d;
    }

    /**
     * Valve Morse transmitter: a keyed Armstrong oscillator (tuned anode, grid fed back from
     * the coupler's second coil). An unmodulated carrier: a one-valve receiver set to
     * oscillate hears it as a whistle. B+ 90 V on VCC 1, heater 6.3 V on VCC 2.
     */
    static BoardDesign valveTransmitter() {
        BoardDesign d = BoardRadioTest.transmitter();
        d.setSupplyVoltage(90);
        d.setName("Valve Morse Transmitter");
        return d;
    }

    /**
     * One-valve receiver: the same Armstrong circuit, run as a regenerative detector. The
     * aerial couples to the tuned anode; the grid capacitor and leak detect; the headphones
     * sit in the B+ lead below the tank's bypass. The coupler's knob is the reaction: turned
     * up until it just oscillates, a carrier near its tune beats with it into a whistle.
     * B+ 22.5 V on VCC 1 (more makes it break into oscillation too hard to hear a weak
     * station), heater 6.3 V on VCC 2.
     */
    static BoardDesign oneValveReceiver() {
        return oneValveReceiver(22.5, 1e6);
    }

    static BoardDesign oneValveReceiver(double bPlus, double leak) {
        BoardDesign src = BoardRadioTest.transmitter();
        BoardDesign d = new BoardDesign();
        for (Part p : src.parts()) {
            if (p.kind() == Kind.KEY) {
                continue; // the cathode goes straight to ground
            }
            if (p.kind() == Kind.RESISTOR) {
                p = new Part(Kind.RESISTOR, p.x(), p.y(), p.dir(), leak);
            }
            d.addPart(p);
        }
        trace(d, 8, 9, 8, 11);
        for (Pin pin : src.pins()) {
            if (pin.kind() == PinKind.VCC && pin.index() == 1) {
                continue; // B+ moves below the phones
            }
            d.addPin(pin);
        }
        trace(d, 6, 3, 7, 3);
        d.addPart(new Part(Kind.HEADPHONES, 7, 3, 1, 2000)); // (7,3)-(7,5)
        d.addPin(new Pin(PinKind.VCC, 1, 7, 5));
        d.setSupplyVoltage(bPlus);
        d.setName("One-Valve Receiver");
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
                b.setPinDrive(i, p.index() == 2 ? 6.3 : d.supplyVoltage(), p.index() == 2 ? 0.1 : 1);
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
            boards.add(b);
            RadioField.Station s = field.add(b.circuit(), b.carrierBand(), b.aerial(pin(d, PinKind.AERIAL, -1)), seed,
                b::naturalFrequency, b::largestCarrier);
            s.setGeometry(g, 25, 1e-6);
            return s;
        }

        void tick() {
            for (Board b : boards) {
                b.circuit().advance(TICK, System.nanoTime() + 20_000_000_000L);
                b.tickRadio();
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
        assertTrue(heard[1] > 150 && heard[1] < 1000, "at the spark rate or a harmonic: " + heard[1]);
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
        double[] tapper = {0};
        rx.circuit().addStepListener((t, dt) -> tapper[0] = Math.max(tapper[0], Math.abs(rx.partCurrent(coherer))));
        link.tick();
        tapper[0] = 0; // after the bypass capacitor's first charge
        for (int k = 0; k < 3; k++) {
            link.tick();
        }
        double quiet = tapper[0];
        tx.setControl(index(td, Kind.KEY), 1);
        link.tick();
        link.tick();
        tuneTo(rx, index(rd, Kind.VARCAP), tx.carrierBand().frequency());
        tapper[0] = 0;
        for (int k = 0; k < 8; k++) {
            link.tick();
        }
        System.out.printf("spark -> coherer: tapper quiet %.3g A, key down %.3g A; tx %.6g Hz, rx tuned %.6g Hz, %d sparks%n",
            quiet, tapper[0], tx.carrierBand().frequency(), rx.naturalFrequency(), sparks(tx));
        assertTrue(tapper[0] > 0.05 && quiet < 1e-3, "it coheres and taps only with the key down");
        write(rd, "coherer_receiver.pcb");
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
}
