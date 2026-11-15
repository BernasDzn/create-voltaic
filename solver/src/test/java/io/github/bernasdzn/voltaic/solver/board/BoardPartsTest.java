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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Pentode;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import org.junit.jupiter.api.Test;

/** The parts beyond the basics: every one runs on its device physics, so these check behaviour, not tables. */
class BoardPartsTest {
    private static Board run(Board b, double seconds) {
        assertTrue(b.runnable(), b.problems().toString());
        double done = 0;
        while (done < seconds - 1e-9) {
            double dt = Math.min(0.05, seconds - done);
            b.circuit().advance(dt, System.nanoTime() + 5_000_000_000L);
            done += dt;
        }
        return b;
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

    /** VCC at (0,0), a resistor to (1,0), an LED from (1,0) to (2,0), GND at (2,0). */
    private static BoardDesign ledCircuit(double ohms, boolean reversed) {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, ohms));
        d.addPart(reversed ? new Part(Kind.LED, 2, 0, 2, 1) : new Part(Kind.LED, 1, 0, 0, 1));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        return d;
    }

    @Test
    void anLedLightsWithItsResistorAndBurnsWithout() {
        BoardDesign d = ledCircuit(470, false);
        Board b = run(board(d, 12), 0.2);
        int led = index(d, Kind.LED);
        b.takeIndicators();
        run(b, 0.2);
        float[] shown = b.takeIndicators();
        double i = b.partCurrent(led);
        assertEquals(0.0213, i, 0.002, "about (12 - 1.9) / 480 A");
        assertEquals(i / 0.02, shown[2 * led], 0.05, "brightness by current");
        double vf = b.probe(1, 0);
        assertTrue(vf > 1.8 && vf < 2.4, "red LED drop " + vf);
        assertFalse(b.partFailed(led));

        Board dark = run(board(ledCircuit(470, true), 12), 0.2);
        dark.takeIndicators();
        run(dark, 0.1);
        assertEquals(0, dark.takeIndicators()[2 * led], 1e-3, "reversed, it stays dark");

        Board hot = run(board(ledCircuit(10, false), 12), 2);
        assertTrue(hot.partFailed(led), "no current limiting: it burns out");
        assertEquals(0, hot.partCurrent(led), 1e-6, "and fails open");
    }

    @Test
    void ledColoursHaveTheirOwnForwardDrops() {
        double[] drops = new double[6];
        for (int colour = 1; colour <= 5; colour++) {
            BoardDesign d = ledCircuit(470, false);
            d.removePart(d.parts().get(1));
            d.addPart(new Part(Kind.LED, 1, 0, 0, colour));
            drops[colour] = run(board(d, 12), 0.2).probe(1, 0);
        }
        assertTrue(drops[1] < drops[2] && drops[2] < drops[3] && drops[3] < drops[4], java.util.Arrays.toString(drops));
        assertTrue(drops[4] > 2.8, "blue needs about 3 V");
    }

    /** An NPN with its base fed through {@code base} ohms from (0,2), collector load 1k from VCC. */
    private static BoardDesign npnStage(double base) {
        // NPN body (3,3): base (2,3), collector (3,2), emitter (3,4)
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.NPN, 3, 3, 0, 100));
        d.addPart(new Part(Kind.RESISTOR, 3, 1, 1, 1000)); // (3,1)-(3,2)
        d.addPart(new Part(Kind.RESISTOR, 1, 3, 0, base)); // (1,3)-(2,3)
        d.addPin(new Pin(PinKind.VCC, 0, 3, 1));
        d.addPin(new Pin(PinKind.GND, 0, 3, 4));
        d.addPin(new Pin(PinKind.IN, 0, 1, 3));
        d.addPin(new Pin(PinKind.OUT, 0, 3, 2));
        return d;
    }

    @Test
    void aBipolarTransistorAmplifiesAndSwitches() {
        BoardDesign d = npnStage(1e6);
        Board b = board(d, 12);
        b.setInput(pin(d, 1, 3), 12);
        run(b, 0.1);
        int q = index(d, Kind.NPN);
        double ib = (12 - b.probe(2, 3)) / 1e6;
        double ic = b.partCurrent(q);
        double gain = ic / ib;
        assertTrue(gain > 95 && gain < 120, "active region: Ic = hFE Ib (with the Early effect), got " + gain);
        assertEquals(0.65, b.probe(2, 3), 0.08, "Vbe");

        BoardDesign s = npnStage(10_000);
        Board sw = board(s, 12);
        sw.setInput(pin(s, 1, 3), 12);
        run(sw, 0.1);
        assertTrue(sw.probe(3, 2) < 0.3, "saturated: " + sw.probe(3, 2));
        sw.setInput(pin(s, 1, 3), 0);
        run(sw, 0.1);
        assertEquals(12, sw.probe(3, 2), 0.05, "cut off");
    }

    @Test
    void aPnpConductsWithItsBasePulledLow() {
        // PNP body (3,3): base (2,3), collector (3,2), emitter (3,4); emitter at VCC, collector load to GND
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.PNP, 3, 3, 0, 100));
        d.addPart(new Part(Kind.RESISTOR, 3, 1, 1, 1000)); // collector load (3,1)-(3,2)
        d.addPart(new Part(Kind.RESISTOR, 1, 3, 0, 10_000)); // base resistor
        d.addPin(new Pin(PinKind.VCC, 0, 3, 4));
        d.addPin(new Pin(PinKind.GND, 0, 3, 1));
        d.addPin(new Pin(PinKind.IN, 0, 1, 3));
        Board b = board(d, 12);
        b.setInput(pin(d, 1, 3), 0);
        run(b, 0.1);
        assertTrue(b.probe(3, 2) > 11.5, "on: " + b.probe(3, 2));
        b.setInput(pin(d, 1, 3), 12);
        run(b, 0.1);
        assertTrue(b.probe(3, 2) < 0.1, "off: " + b.probe(3, 2));
    }

    @Test
    void aVfetIsATriodeInSilicon() {
        // VFET body (3,3): gate (2,3), drain (3,2), source (3,4); drain load 100 ohms
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.VFET, 3, 3, 0, 10));
        d.addPart(new Part(Kind.RESISTOR, 3, 1, 1, 100));
        d.addPin(new Pin(PinKind.VCC, 0, 3, 1));
        d.addPin(new Pin(PinKind.GND, 0, 3, 4));
        d.addPin(new Pin(PinKind.IN, 0, 2, 3));
        Board b = board(d, 12);
        int f = index(d, Kind.VFET);
        b.setInput(pin(d, 2, 3), 0);
        run(b, 0.05);
        double on = b.partCurrent(f);
        assertTrue(on > 0.03, "a VFET conducts with its gate at the source: " + on);
        b.setInput(pin(d, 2, 3), -3);
        run(b, 0.05);
        assertTrue(b.partCurrent(f) < on / 10, "and pinches off with the gate negative: " + b.partCurrent(f));
    }

    /**
     * A 12 V triode stage: triode body (5,5), anode (5,4) through 4.7k to VCC at (5,3),
     * grid (4,5) tied to the cathode (5,6) at GND, heater (6,5)-(6,6) fed from a second
     * VCC at (8,5) through 19 ohms and returned to GND.
     */
    private static BoardDesign triodeStage() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.TRIODE, 5, 5, 0, 20));
        d.addPart(new Part(Kind.RESISTOR, 5, 3, 1, 4700)); // (5,3)-(5,4)
        d.addPart(new Part(Kind.WIRE, 4, 5, 1, 0));        // (4,5)-(4,6)
        d.addPart(new Part(Kind.WIRE, 4, 6, 0, 0));        // (4,6)-(5,6)
        d.addPart(new Part(Kind.WIRE, 5, 6, 0, 0));        // (5,6)-(6,6)
        d.addPart(new Part(Kind.RESISTOR, 6, 5, 0, 19));   // (6,5)-(7,5)
        d.addPart(new Part(Kind.WIRE, 7, 5, 0, 0));        // (7,5)-(8,5)
        d.addPin(new Pin(PinKind.VCC, 0, 5, 3));
        d.addPin(new Pin(PinKind.VCC, 0, 8, 5));
        d.addPin(new Pin(PinKind.GND, 0, 5, 6));
        return d;
    }

    @Test
    void aTubeConductsOnlyOnceItsHeaterHasWarmedIt() {
        BoardDesign d = triodeStage();
        int t = index(d, Kind.TRIODE);
        Board b = run(board(d, 12), 0.5);
        assertTrue(b.partCurrent(t) < 1e-5, "cold cathode: " + b.partCurrent(t));
        b.takeIndicators();
        run(b, 20);
        double ip = b.partCurrent(t);
        assertTrue(ip > 2e-4 && ip < 2.5e-3, "warm, it conducts a little at 12 V: " + ip);
        assertTrue(b.takeIndicators()[2 * t] > 0.5, "the heater glows");
        double heater = (12 - b.probe(6, 5)) / 19;
        assertEquals(0.3, heater, 0.06, "a 6.3 V 0.3 A heater");
    }

    @Test
    void aPentodesPlateCurrentHardlyDependsOnItsPlateVoltage() {
        double[] ip = new double[2];
        double[] plate = {100, 250};
        for (int k = 0; k < 2; k++) {
            Circuit c = new Circuit();
            int a = c.addNode(), s = c.addNode(), g = c.addNode(), h = c.addNode();
            c.add(new VoltageSource(Circuit.GROUND, a, plate[k]));
            c.add(new VoltageSource(Circuit.GROUND, s, 250));
            c.add(new VoltageSource(Circuit.GROUND, g, -10));
            c.add(new VoltageSource(Circuit.GROUND, h, 6.3));
            Pentode p = c.add(Pentode.power(a, s, g, Circuit.GROUND, h, Circuit.GROUND, 11));
            p.setHeat(1);
            c.advance(0.05, System.nanoTime() + 5_000_000_000L);
            ip[k] = p.current();
        }
        assertTrue(ip[0] > 0.02, "tens of mA: " + ip[0]);
        assertEquals(ip[1], ip[0], 0.2 * ip[1], "past the knee the screen sets the current");
    }

    @Test
    void aThyratronFiresOnItsGridAndLatches() {
        // body (5,5): anode (5,4) through 1k to VCC (5,3), grid (4,5) an input, cathode (5,6) GND,
        // heater (6,5) from its own input, (6,6) to the cathode
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.THYRATRON, 5, 5, 0, 20));
        d.addPart(new Part(Kind.RESISTOR, 5, 3, 1, 1000));
        d.addPart(new Part(Kind.WIRE, 5, 6, 0, 0));
        d.addPin(new Pin(PinKind.VCC, 0, 5, 3));
        d.addPin(new Pin(PinKind.GND, 0, 5, 6));
        d.addPin(new Pin(PinKind.IN, 1, 4, 5));
        d.addPin(new Pin(PinKind.IN, 2, 6, 5));
        Board b = board(d, 100);
        int ty = index(d, Kind.THYRATRON);
        b.setInput(pin(d, 4, 5), -10); // held off: critical grid voltage is -100 / 20 = -5 V
        b.setInput(pin(d, 6, 5), 6.3);
        run(b, 20);
        assertTrue(b.partCurrent(ty) < 1e-4, "held off by its grid");
        b.setInput(pin(d, 4, 5), 0);
        run(b, 0.1);
        assertEquals(15, b.probe(5, 4), 2, "fired: the arc drops about 15 V");
        b.setInput(pin(d, 4, 5), -10);
        run(b, 0.1);
        assertEquals(15, b.probe(5, 4), 2, "and the grid can't put it out");
        b.setSupplyVoltage(0);
        run(b, 0.1);
        b.setSupplyVoltage(100);
        run(b, 0.1);
        assertEquals(100, b.probe(5, 4), 1, "taking the anode supply away does");
    }

    @Test
    void aNeonLampAndCapacitorBlink() {
        // 3.3M from VCC (0,0) to (1,0), too much to keep it lit; 47n and the neon from (1,0) down to GND at (1,1)
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 3.3e6));
        d.addPart(new Part(Kind.CAPACITOR, 1, 0, 1, 4.7e-8));
        d.addPart(new Part(Kind.NEON, 2, 0, 1, 90));
        d.addPart(new Part(Kind.WIRE, 1, 0, 0, 0));
        d.addPart(new Part(Kind.WIRE, 1, 1, 0, 0));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 1, 1));
        Board b = run(board(d, 150), 0.3);
        double lo = 1e9, hi = -1e9;
        for (int k = 0; k < 600; k++) {
            b.circuit().advance(0.001, System.nanoTime() + 5_000_000_000L);
            lo = Math.min(lo, b.probe(1, 0));
            hi = Math.max(hi, b.probe(1, 0));
        }
        assertTrue(hi > 85 && hi < 93, "it strikes near 90 V: " + hi);
        assertTrue(lo > 55 && lo < 66, "and goes out near its maintaining voltage: " + lo);
    }

    @Test
    void aRegulatorTubeHoldsItsVoltage() {
        double[] held = new double[2];
        double[] ohms = {5000, 10_000};
        for (int k = 0; k < 2; k++) {
            BoardDesign d = new BoardDesign();
            d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, ohms[k]));
            d.addPart(new Part(Kind.REGULATOR, 1, 0, 0, 150));
            d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
            d.addPin(new Pin(PinKind.GND, 0, 2, 0));
            held[k] = run(board(d, 250), 0.5).probe(1, 0);
        }
        assertEquals(151, held[0], 2.5);
        assertEquals(held[0], held[1], 1.5, "from 10 to 20 mA it holds within a volt or so");
    }

    @Test
    void aBarretterHoldsItsCurrentOverAWideVoltageRange() {
        double[] amps = new double[2];
        double[] volts = {15, 35};
        for (int k = 0; k < 2; k++) {
            BoardDesign d = new BoardDesign();
            d.addPart(new Part(Kind.BARRETTER, 0, 0, 0, 0.3));
            d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
            d.addPin(new Pin(PinKind.GND, 0, 2, 0));
            Board b = run(board(d, volts[k]), 15);
            amps[k] = b.partCurrent(0);
            assertFalse(b.partFailed(0));
        }
        assertEquals(0.3, amps[1], 0.02);
        assertEquals(amps[1], amps[0], 0.03, "15 V or 35 V, near the same current");
    }

    @Test
    void aBulbGlowsAtItsRatingAndBurnsOutWellPastIt() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.BULB, 0, 0, 0, 12));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        Board b = run(board(d, 12), 1);
        b.takeIndicators();
        run(b, 0.5);
        assertEquals(1, b.takeIndicators()[0], 0.1);
        assertEquals(0.05, b.partCurrent(0), 0.005, "12 V 50 mA");
        Board over = run(board(d.copy(), 24), 1);
        assertTrue(over.partFailed(0), "twice its voltage burns the filament");
        assertEquals(0, over.partCurrent(0), 1e-6);
    }

    @Test
    void aFuseBlowsOnOverloadAndStaysBlown() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.FUSE, 0, 0, 0, 0.5));    // (0,0)-(2,0)
        d.addPart(new Part(Kind.RESISTOR, 2, 0, 0, 10)); // (2,0)-(3,0)
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 3, 0));
        Board ok = run(board(d, 4), 2);
        assertFalse(ok.partFailed(0), "0.4 A on a 0.5 A fuse");
        Board b = run(board(d.copy(), 12), 1);
        assertTrue(b.partFailed(0), "1.2 A blows it");
        assertEquals(1, b.takeIndicators()[0], 1e-6);
        Board again = board(d.copy(), 12);
        again.restorePart(0, true, 0);
        run(again, 0.1);
        assertEquals(12, again.probe(0, 0) - again.probe(2, 0), 0.01, "a saved blown fuse is still blown");
    }

    @Test
    void aVaristorClampsThenFailsShortWhenHeldThere() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RESISTOR, 0, 0, 0, 100));
        d.addPart(new Part(Kind.VARISTOR, 1, 0, 0, 33));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        Board b = run(board(d, 24), 0.2);
        assertTrue(b.probe(1, 0) > 23.5, "below its voltage it barely leaks");
        Board clamp = run(board(d.copy(), 50), 0.1);
        double v = clamp.probe(1, 0);
        assertTrue(v > 36 && v < 42, "clamped: " + v);
        run(clamp, 3);
        assertTrue(clamp.partFailed(1), "4 W on a quarter-watt part");
        assertTrue(clamp.probe(1, 0) < 1, "it fails short");
    }

    /** A relay: body (4,4), coil + (3,3) on an input, coil - (3,5) GND, COM (5,4) VCC, NO (5,5), NC (5,3). */
    private static BoardDesign relay() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.RELAY, 4, 4, 0, 12));
        d.addPart(new Part(Kind.RESISTOR, 5, 5, 1, 1000)); // NO load (5,5)-(5,6)
        d.addPart(new Part(Kind.RESISTOR, 5, 3, 3, 1000)); // NC load (5,3)-(5,2)
        d.addPin(new Pin(PinKind.IN, 0, 3, 3));
        d.addPin(new Pin(PinKind.GND, 0, 3, 5));
        d.addPin(new Pin(PinKind.IN, 0, 5, 6)); // the loads' returns, held at 0 V
        d.addPin(new Pin(PinKind.IN, 0, 5, 2));
        d.addPin(new Pin(PinKind.VCC, 0, 5, 4));
        return d;
    }

    @Test
    void aRelayPullsInAndDropsOut() {
        BoardDesign d = relay();
        assertArrayEquals(new int[] {5, 5}, d.parts().get(0).terminals()[3]);
        Board b = board(d, 12);
        b.setInput(pin(d, 5, 6), 0);
        b.setInput(pin(d, 5, 2), 0);
        run(b, 0.1);
        assertEquals(12, b.probe(5, 3), 0.01, "at rest: NC closed");
        assertEquals(0, b.probe(5, 5), 0.01);
        b.setInput(pin(d, 3, 3), 12);
        run(b, 0.05);
        assertEquals(12, b.probe(5, 5), 0.01, "energised: NO closed");
        assertEquals(0, b.probe(5, 3), 0.01);
        assertEquals(1, b.takeIndicators()[1 - 1], 1e-6);
        b.setInput(pin(d, 3, 3), 6);
        run(b, 0.1);
        assertEquals(12, b.probe(5, 5), 0.01, "half voltage holds it in");
        b.setInput(pin(d, 3, 3), 0);
        run(b, 0.1);
        assertEquals(12, b.probe(5, 3), 0.01, "released");
        assertEquals(0, b.takeIndicators()[0], 1e-6);
    }

    @Test
    void aVoltmeterNeedleSettlesOnTheReading() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.VOLTMETER, 0, 0, 0, 15));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        Board b = run(board(d, 12), 3);
        assertEquals(0.8, b.takeIndicators()[0], 0.02, "12 V on a 15 V meter");
        assertEquals(12e-3 / 15 * 15 / 15, b.partCurrent(0), 1e-5, "1 mA at full scale");
        Board over = run(board(d.copy(), 60), 5);
        assertTrue(over.partFailed(0), "four times full scale burns its coil");
    }

    @Test
    void aDisplayStepsOnPulsesAndResets() {
        // body (4,4): + (3,3) VCC, - (3,5) an input, RESET (3,4) another input
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.DISPLAY, 4, 4, 0, 12));
        d.addPin(new Pin(PinKind.VCC, 0, 3, 3));
        d.addPin(new Pin(PinKind.GND, 0, 0, 0));
        d.addPin(new Pin(PinKind.IN, 1, 3, 5));
        d.addPin(new Pin(PinKind.IN, 2, 3, 4));
        Board b = board(d, 12);
        b.setInput(pin(d, 3, 5), 12);
        b.setInput(pin(d, 3, 4), 12);
        run(b, 0.1);
        for (int k = 0; k < 3; k++) {
            b.setInput(pin(d, 3, 5), 0); // current through the step coil
            run(b, 0.1);
            b.setInput(pin(d, 3, 5), 12);
            run(b, 0.1);
        }
        assertEquals(3, b.partMemory(0), 1e-9);
        assertEquals(3, b.takeIndicators()[0], 1e-6);
        b.setInput(pin(d, 3, 4), 0); // the reset coil
        run(b, 0.1);
        assertEquals(0, b.partMemory(0), 1e-9);
    }

    @Test
    void aRedstoneRelayFollowsTheBoardsSignal() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.REDSTONE_RELAY, 0, 0, 0, 0));
        d.addPart(new Part(Kind.RESISTOR, 1, 0, 0, 100));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        Board b = run(board(d, 12), 0.05);
        assertEquals(0, b.probe(1, 0), 0.01);
        b.setRedstone(true);
        run(b, 0.05);
        assertEquals(12, b.probe(1, 0), 0.05);
    }

    @Test
    void newPartsAndLabelsSurviveTheTripThroughText() {
        BoardDesign d = relay();
        d.addPart(new Part(Kind.LABEL, 8, 8, 0, 0, 0, "AMP; stage|1, left"));
        d.addPart(new Part(Kind.PENTODE, 10, 10, 1, 11));
        d.addPart(new Part(Kind.LED, 0, 15, 0, 3));
        String text = d.encode();
        BoardDesign back = BoardDesign.decode(text);
        assertEquals(text, back.encode());
        assertEquals("AMP stage1 left", back.parts().get(3).text());
        Part relay = new Part(Kind.RELAY, 4, 4, 1, 12); // turned: along is down, across is left
        assertArrayEquals(new int[] {5, 3}, relay.terminals()[0], "coil + at along -1, across -1");
        assertArrayEquals(new int[] {4, 5}, relay.terminals()[2], "COM one step along");
        assertEquals(relay.turned().turned().turned().turned(), relay);
        assertTrue(Kind.TRIODE.hasBody() && !Kind.LED.hasBody() && Kind.NPN.isTransistor());
        assertEquals(3, Kind.LED.clampValue(2.6), 0);
    }

    /** A 12 V buzzer straight across the supply: (0,0)-(2,0), VCC at (0,0), GND at (2,0). */
    private static BoardDesign buzzerCircuit() {
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(Kind.BUZZER, 0, 0, 0, 12));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        return d;
    }

    @Test
    void aBuzzerBuzzesNearItsDiaphragmsNoteAndStaysQuietStarved() {
        BoardDesign d = buzzerCircuit();
        Board b = run(board(d, 12), 0.5);
        b.takeIndicators();
        run(b, 0.2);
        float[] shown = b.takeIndicators();
        double loud = shown[0], hz = shown[1] * 1000;
        assertTrue(loud > 0.3, "it sounds: " + loud);
        assertTrue(hz > 200 && hz < 900, "a buzz, set by the diaphragm and coil: " + hz + " Hz");
        assertTrue(b.partCurrent(0) > 0 && b.partCurrent(0) < 0.03, "pulses of coil current: " + b.partCurrent(0));
        // a quarter of its voltage can't pull the diaphragm to the contact's lift
        Board weak = run(board(d.copy(), 3), 0.5);
        weak.takeIndicators();
        run(weak, 0.2);
        assertEquals(0, weak.takeIndicators()[0], 1e-6, "too weak to buzz");
        // and a lower supply buzzes lower and softer than the full one
        Board low = run(board(d.copy(), 9), 0.5);
        low.takeIndicators();
        run(low, 0.2);
        float[] lowShown = low.takeIndicators();
        assertTrue(lowShown[0] < loud, "softer: " + lowShown[0] + " vs " + loud);
    }
}
