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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.VacuumTube;
import io.github.bernasdzn.voltaic.solver.rf.Aerial;
import io.github.bernasdzn.voltaic.solver.rf.Band;
import org.junit.jupiter.api.Test;

/** Boards with radio parts: a crystal set that hears a station, and a valve transmitter that radiates. */
class BoardRadioTest {
    private static final boolean DEBUG = Boolean.getBoolean("rf.debug");
    private static final java.util.List<Double> TIMES = new java.util.ArrayList<>();
    /** Advances in game ticks, retuning the band between them as the placed board does. */
    private static double run(Board b, double seconds) {
        assertTrue(b.runnable(), b.problems().toString());
        double done = 0;
        long worst = 0;
        while (done < seconds - 1e-9) {
            double dt = Math.min(0.05, seconds - done);
            long t0 = System.nanoTime();
            var r = b.circuit().advance(dt, t0 + 20_000_000_000L);
            if (DEBUG) {
                System.out.printf("  tick %.2f: %d steps, %d iterations, %d failures, %.2f ms, watching %s%n", b.circuit().time(),
                    r.steps(), r.iterations(), r.failures(), (System.nanoTime() - t0) / 1e6, b.plane().watch.watching());
            }
            worst = Math.max(worst, System.nanoTime() - t0);
            b.tickRadio();
            done += dt;
        }
        return worst / 1e6;
    }

    /** One-step traces from (x0, y0) to (x1, y1) along a row or a column. */
    private static void trace(BoardDesign d, int x0, int y0, int x1, int y1) {
        int dir = x1 > x0 ? 0 : y1 > y0 ? 1 : x1 < x0 ? 2 : 3;
        int x = x0, y = y0;
        while (x != x1 || y != y1) {
            d.addPart(new Part(Kind.WIRE, x, y, dir, 0));
            x += BoardDesign.DX[dir];
            y += BoardDesign.DY[dir];
        }
    }

    private static int index(BoardDesign d, Kind kind) {
        for (int i = 0; i < d.parts().size(); i++) {
            if (d.parts().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    private static int pin(BoardDesign d, PinKind kind) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == kind) {
                return i;
            }
        }
        throw new AssertionError("no " + kind);
    }

    /**
     * A crystal set: aerial post on a tuning coil and a variable capacitor to ground, the
     * crystal from the top of the tank to the headphones, a bypass capacitor across them.
     */
    static BoardDesign crystalSet() {
        BoardDesign d = new BoardDesign();
        d.addPin(new Pin(PinKind.AERIAL, 0, 0, 0));
        d.addPart(new Part(Kind.COIL, 0, 0, 1, 250e-6));      // (0,0)-(0,2)
        d.addPart(new Part(Kind.VARCAP, 2, 0, 1, 500e-12));   // (2,0)-(2,2)
        trace(d, 0, 0, 2, 0);
        trace(d, 0, 2, 5, 2);
        d.addPart(new Part(Kind.CRYSTAL, 2, 0, 0, 0));        // (2,0)-(4,0)
        d.addPart(new Part(Kind.HEADPHONES, 4, 0, 1, 2000));  // (4,0)-(4,2)
        trace(d, 4, 0, 5, 0);
        d.addPart(new Part(Kind.CAPACITOR, 5, 0, 1, 2e-9));   // (5,0)-(5,1)
        trace(d, 5, 1, 5, 2);
        d.addPin(new Pin(PinKind.GND, 0, 0, 2));
        return d;
    }

    /** A long-wire aerial's own impedance, as the world's aerials give it. */
    private static void longWire(Aerial a) {
        a.setImpedance(20e-6, 30e-12, 3, 20, 1e-9);
    }

    /** Signal strength in {@code samples} at {@code hz}, as an amplitude. */
    private static double tone(float[] samples, double hz) {
        double re = 0, im = 0;
        for (int k = 0; k < samples.length; k++) {
            double w = 2 * Math.PI * hz * k / Audio.RATE;
            re += samples[k] * Math.cos(w);
            im += samples[k] * Math.sin(w);
        }
        return 2 * Math.hypot(re, im) / Math.max(1, samples.length);
    }

    private static double rms(float[] samples) {
        double s = 0;
        for (float x : samples) {
            s += x * x;
        }
        return Math.sqrt(s / Math.max(1, samples.length));
    }

    /** Plays a station into the set, tuned to {@code control}; returns the headphones' 1 kHz tone (full scale 1). */
    private static double listen(double control, double[] worstMs) {
        BoardDesign d = crystalSet();
        Board b = new Board(d);
        assertTrue(b.hasCarrierBand(), "radio parts give the board a carrier band");
        b.setControl(index(d, Kind.VARCAP), control);
        Aerial a = b.aerial(pin(d, PinKind.AERIAL));
        assertNotNull(a, "the aerial post holds an aerial");
        longWire(a);
        // a fair station on the band's own frequency, 30 % modulated with a 1 kHz tone
        a.setDrive((t, out) -> {
            out[0] = 0.03 * (1 + 0.3 * Math.sin(2 * Math.PI * 1000 * t));
            out[1] = 0;
        });
        a.followWithin(1.0 / Audio.RATE); // it carries sound, as the radio field says of one
        Band band = b.carrierBand();
        double f = band.frequency();
        // the receiver's band stays put while it is driven: the tracker follows a carrier, not a station's envelope
        for (int k = 0; k < 6; k++) {
            long t0 = System.nanoTime();
            var r = b.circuit().advance(0.05, t0 + 20_000_000_000L);
            if (DEBUG) {
                System.out.printf("  set tick: %d steps, %d iterations, %d failures, %.2f ms%n", r.steps(), r.iterations(),
                    r.failures(), (System.nanoTime() - t0) / 1e6);
            }
            if (k > 0) { // the first tick settles the set from cold
                TIMES.add((System.nanoTime() - t0) / 1e6);
            }
        }
        assertEquals(f, band.frequency(), 1e-9, "nothing retuned it");
        b.takeAudio(index(d, Kind.HEADPHONES));
        b.circuit().advance(0.05, System.nanoTime() + 20_000_000_000L);
        float[] heard = b.takeAudio(index(d, Kind.HEADPHONES));
        assertNotNull(heard);
        assertEquals(400, heard.length, 2, "8 kHz audio, a tick's worth");
        return tone(heard, 1000);
    }

    @Test
    void aCrystalSetPlaysAStationsToneAndTunesThroughIt() {
        double[] worst = new double[1];
        double[] controls = {0, 0.25, 0.5, 0.75, 1};
        double[] heard = new double[controls.length];
        int best = 0;
        for (int k = 0; k < controls.length; k++) {
            heard[k] = listen(controls[k], worst);
            if (heard[k] > heard[best]) {
                best = k;
            }
        }
        String sweep = java.util.Arrays.toString(heard);
        assertTrue(heard[best] > 0.02, "audible on tune: " + sweep);
        assertTrue(best > 0 && best < controls.length - 1, "the station peaks inside the dial: " + sweep);
        assertTrue(heard[0] < 0.5 * heard[best] && heard[4] < 0.5 * heard[best], "off tune it fades: " + sweep);
        java.util.Collections.sort(TIMES);
        double median = TIMES.get(TIMES.size() / 2);
        System.out.println("crystal set: median tick " + median + " ms; tone by dial " + sweep);
        // wall time only under -Pvoltaic.bench=true: shared CI machines are too noisy to judge it
        if (Boolean.getBoolean("voltaic.bench")) {
            assertTrue(median < 25, "a crystal set keeps up: " + median + " ms a tick");
        }
    }

    @Test
    void aSilentAerialGivesOnlyAHiss() {
        BoardDesign d = crystalSet();
        Board b = new Board(d);
        longWire(b.aerial(pin(d, PinKind.AERIAL)));
        run(b, 0.3);
        b.takeAudio(index(d, Kind.HEADPHONES));
        run(b, 0.05);
        float[] heard = b.takeAudio(index(d, Kind.HEADPHONES));
        assertTrue(rms(heard) < 1e-3, "no station, nothing to hear: " + rms(heard));
    }

    @Test
    void anOrdinaryBoardHasNoCarrierBand() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 1000));
        d.addPart(new Part(Kind.CAPACITOR, 1, 0, 0, 1e-6));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        assertFalse(Board.wantsCarrierBand(d));
        assertFalse(new Board(d).hasCarrierBand());
    }

    /**
     * A keyed Armstrong transmitter: a triode with a tuned anode (the coupler's first coil
     * and a variable capacitor) and its grid fed back from the coupler's second coil
     * through a grid capacitor and leak. B+ is bypassed at the coupler; the key is in the
     * cathode; a small capacitor takes the carrier from the anode to the aerial post.
     */
    static BoardDesign transmitter() {
        BoardDesign d = new BoardDesign();
        // coupler: plate (3,3), B+ (5,3), ground (3,4), grid side (5,4)
        d.addPart(new Part(Kind.COUPLER, 3, 3, 0, 250e-6));
        d.addPart(new Part(Kind.VARCAP, 3, 2, 0, 500e-12));   // (3,2)-(5,2)
        trace(d, 3, 2, 3, 3);
        trace(d, 5, 2, 5, 3);
        // plate lead over the top to the anode
        trace(d, 3, 2, 3, 1);
        trace(d, 3, 1, 8, 1);
        trace(d, 8, 1, 8, 7);
        d.addPart(new Part(Kind.TRIODE, 8, 8, 0, 20));        // anode (8,7), grid (7,8), cathode (8,9), heater (9,8),(9,9)
        // grid: capacitor and leak, then a jumper over the ground lead to the grid
        trace(d, 5, 4, 5, 5);
        d.addPart(new Part(Kind.CAPACITOR, 5, 5, 1, 100e-12)); // (5,5)-(5,6)
        trace(d, 5, 6, 5, 8);
        d.addPart(new Part(Kind.RESISTOR, 5, 8, 2, 1e6));     // (5,8)-(4,8)
        trace(d, 4, 8, 3, 8);
        d.addPart(new Part(Kind.JUMPER, 5, 8, 0, 2));         // (5,8)-(7,8)
        // ground
        trace(d, 3, 4, 3, 12);
        trace(d, 3, 12, 10, 12);
        d.addPin(new Pin(PinKind.GND, 0, 3, 12));
        // B+ with its bypass
        trace(d, 5, 3, 6, 3);
        d.addPin(new Pin(PinKind.VCC, 1, 6, 3));
        d.addPart(new Part(Kind.CAPACITOR, 6, 3, 1, 100e-9)); // (6,3)-(6,4)
        trace(d, 6, 4, 6, 12);
        // key in the cathode, heater on its own supply
        d.addPart(new Part(Kind.KEY, 8, 9, 1, 0));            // (8,9)-(8,11)
        trace(d, 8, 11, 8, 12);
        d.addPin(new Pin(PinKind.VCC, 2, 9, 8, 6.3)); // the heater, on its own 6.3 V
        trace(d, 9, 9, 9, 12);
        // aerial coupling
        trace(d, 8, 1, 9, 1);
        d.addPart(new Part(Kind.CAPACITOR, 9, 1, 0, 47e-12)); // (9,1)-(10,1)
        d.addPin(new Pin(PinKind.AERIAL, 0, 10, 1));
        return d;
    }

    @Test
    void aKeyedValveTransmitterOscillatesAndRadiates() {
        BoardDesign d = transmitter();
        d.setSupplyVoltage(90);
        Board b = new Board(d);
        assertTrue(b.runnable(), b.problems().toString());
        assertTrue(b.hasCarrierBand());
        int bPlus = d.pins().indexOf(d.pinAt(6, 3)), heater = d.pins().indexOf(d.pinAt(9, 8));
        b.setPinDrive(bPlus, 90, 1);
        b.setPinDrive(heater, 6.3, 0.1);
        ((VacuumTube) b.element(index(d, Kind.TRIODE))).setHeat(1);
        Aerial a = b.aerial(pin(d, PinKind.AERIAL));
        a.setImpedance(20e-6, 150e-12, 2, 15, 1e-9);
        int key = index(d, Kind.KEY);

        run(b, 0.3);
        double idle = Math.hypot(a.currentI(), a.currentQ());
        assertTrue(idle < 1e-4, "key up: no carrier (" + idle + " A)");

        b.setControl(key, 1);
        double worst = run(b, 1.0);
        double steady = run(b, 0.5);
        double amps = Math.hypot(a.currentI(), a.currentQ());
        double f = b.carrierBand().frequency();
        assertTrue(amps > 1e-3, "key down: aerial current " + amps + " A at " + f + " Hz");
        assertTrue(a.radiatedPower() > 1e-6, "it radiates: " + a.radiatedPower() + " W");
        assertTrue(f > 300e3 && f < 1.5e6, "a medium-wave carrier: " + f + " Hz");
        assertTrue(b.carrierAt(8, 1) > 10, "volts of carrier on the plate: " + b.carrierAt(8, 1));
        if (Boolean.getBoolean("voltaic.bench")) {
            assertTrue(steady < 25, "steady keyed transmitter " + steady + " ms a tick (start-up worst " + worst + ")");
        }

        System.out.printf("transmitter: %.3g A in the aerial, %.3g W, %.6g Hz, plate %.3g V; start-up worst %.3g ms, steady %.3g ms a tick%n",
            amps, a.radiatedPower(), f, b.carrierAt(8, 1), worst, steady);
        b.setControl(key, 0);
        run(b, 0.3);
        double after = Math.hypot(a.currentI(), a.currentQ());
        assertTrue(after < 0.01 * amps, "key up again: the carrier dies (" + after + " A)");
    }
}
