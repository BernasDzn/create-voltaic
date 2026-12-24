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
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** The everyday components (see {@link Components}): each behaves as its own physics, limits included. */
class ComponentsTest {

    @Test
    void anElectrolyticStoresChargeAndVentsBackwards() {
        Bench b = new Bench(Kind.ELECTROLYTIC, 1e-3);
        b.ground("2").hold("in", 12);
        b.resistor("in", "1", 100);
        b.run(0.1);
        assertEquals(12 * (1 - Math.exp(-1)), b.volts("1"), 0.35, "one time constant");
        b.run(1);
        assertEquals(12, b.volts("1"), 0.05);
        assertFalse(b.failed());

        Bench r = new Bench(Kind.ELECTROLYTIC, 1e-3);
        r.ground("1").hold("in", 12);
        r.resistor("in", "2", 10);
        r.run(20);
        assertTrue(r.failed(), "backwards it leaks, boils and vents");
    }

    @Test
    void anElectrolyticPastItsRatingFails() {
        Bench b = new Bench(Kind.ELECTROLYTIC, 1e-4);
        b.ground("2").hold("in", 100);
        b.resistor("in", "1", 100);
        b.run(20);
        assertTrue(b.failed());
        Bench ok = new Bench(Kind.ELECTROLYTIC, 1e-4);
        ok.ground("2").hold("in", 60);
        ok.resistor("in", "1", 100);
        ok.run(20);
        assertFalse(ok.failed(), "but stands its rating");
    }

    @Test
    void aResistorNetworkPullsEveryLeadToItsCommon() {
        Bench b = new Bench(Kind.RESISTOR_NETWORK, 10_000);
        b.hold("COM", 5);
        for (int i = 1; i <= 8; i++) {
            b.resistor("" + i, "gnd", 10_000);
        }
        b.run(0.1);
        for (int i = 1; i <= 8; i++) {
            assertEquals(2.5, b.volts("" + i), 0.01, "lead " + i);
        }
    }

    @Test
    void aFerriteBeadPassesDirectCurrent() {
        Bench b = new Bench(Kind.FERRITE);
        b.hold("1", 5);
        b.resistor("2", "gnd", 50);
        b.run(0.1);
        assertEquals(5, b.volts("2"), 0.05);
    }

    @Test
    void aTransformerStepsDownAndBurnsOnDirectCurrent() {
        Bench b = new Bench(Kind.TRANSFORMER, 10);
        b.ground("P2", "S2").sine("P1", 120, 50);
        b.resistor("S1", "gnd", 100);
        double[] sum = {0, 0};
        b.run(1, 1e-3, t -> {});
        b.run(0.2, 1e-4, t -> {
            sum[0] += b.volts("S1") * b.volts("S1");
            sum[1]++;
        });
        double rms = Math.sqrt(sum[0] / sum[1]);
        assertTrue(rms > 10.5 && rms < 12.2, "12 V less its windings' drop: " + rms);
        b.run(20, 1e-3, t -> {});
        assertFalse(b.failed());

        Bench dc = new Bench(Kind.TRANSFORMER, 10);
        dc.ground("P2", "S2").hold("P1", 60);
        dc.resistor("S1", "gnd", 100);
        dc.run(1);
        assertEquals(0, dc.volts("S1"), 0.05, "no direct current gets through");
        dc.run(60);
        assertTrue(dc.failed(), "and it cooks the primary");
    }

    @Test
    void aSchottkyDropsLessThanSilicon() {
        Bench b = new Bench(Kind.SCHOTTKY, 40);
        b.hold("in", 5);
        b.resistor("in", "A", 47);
        b.ground("K").run(0.1);
        double drop = b.volts("A");
        assertTrue(drop > 0.2 && drop < 0.35, "0.1 A: " + drop);
        b.hold("in", -5);
        b.run(0.1);
        assertEquals(-5, b.volts("A"), 0.01, "blocks");
        b.hold("in", -50);
        b.run(0.1);
        assertEquals(-40, b.volts("A"), 2, "breaks down past its rating");
    }

    @Test
    void aBridgeRectifiesBothHalves() {
        Bench b = new Bench(Kind.BRIDGE);
        b.ground("3"); // one side of the source; the output floats round it
        b.sine("2", 12, 50);
        b.resistor("1", "4", 100);
        double[] seen = {9, 0, 0, 0};
        b.run(0.04);
        b.run(0.04, 5e-5, t -> {
            double v = b.volts("1") - b.volts("4");
            seen[0] = Math.min(seen[0], v);
            seen[1] = Math.max(seen[1], v);
            seen[2] += v;
            seen[3]++;
        });
        assertEquals(12 * Math.sqrt(2) - 1.35, seen[1], 0.25, "the peak, two diodes down");
        assertTrue(seen[0] > -0.1, "never negative");
        assertTrue(seen[2] / seen[3] > 9, "both halves: mean " + seen[2] / seen[3]);
    }

    @Test
    void aJfetConductsAtZeroAndPinchesOff() {
        Bench b = new Bench(Kind.JFET, 2);
        b.hold("D", 10);
        b.ground("S").hold("G", 0);
        b.run(0.05);
        assertEquals(10e-3, b.amps(), 1.5e-3, "Idss");
        b.hold("G", -1);
        b.run(0.05);
        assertEquals(2.5e-3, b.amps(), 5e-4, "a quarter at half its pinch-off");
        b.hold("G", -2.5);
        b.run(0.05);
        assertEquals(0, b.amps(), 1e-6);
    }

    @Test
    void aDarlingtonSwitchesAnAmpFromAMilliamp() {
        Bench b = new Bench(Kind.DARLINGTON, 2000);
        b.hold("vcc", 12);
        b.resistor("vcc", "C", 12);
        b.resistor("in", "B", 3300);
        b.hold("in", 5);
        b.ground("E").run(0.2);
        double sat = b.volts("C");
        assertTrue(sat > 0.6 && sat < 1.3, "saturates a junction above ground: " + sat);
        b.hold("in", 0);
        b.run(0.2);
        assertEquals(12, b.volts("C"), 0.05);
        b.run(20);
        assertFalse(b.failed());
        // held half on, it drops watts it can't shed
        Bench hot = new Bench(Kind.DARLINGTON, 2000);
        hot.hold("vcc", 24);
        hot.resistor("vcc", "C", 6);
        hot.resistor("in", "B", 5100);
        hot.hold("in", 5);
        hot.ground("E").run(30);
        assertTrue(hot.failed(), "24 V, 2 A and no heatsink");
    }

    @Test
    void anIgbtNeedsVoltsOnItsGateAndDropsAJunction() {
        Bench b = new Bench(Kind.IGBT, 5);
        b.hold("vcc", 100);
        b.resistor("vcc", "C", 50);
        b.ground("E").hold("G", 0);
        b.run(0.1);
        assertEquals(100, b.volts("C"), 0.1);
        b.hold("G", 12);
        b.run(0.1);
        double on = b.volts("C");
        assertTrue(on > 0.6 && on < 2.5, "on at 2 A: " + on);
    }

    @Test
    void anScrLatchesUntilItsCurrentStops() {
        Bench b = new Bench(Kind.SCR, 5e-3);
        b.hold("vcc", 12);
        b.resistor("vcc", "A", 24);
        b.ground("K").hold("trig", 0);
        b.resistor("trig", "G", 330);
        b.run(0.1);
        assertEquals(12, b.volts("A"), 0.05, "blocks");
        b.hold("trig", 5);
        b.run(0.05);
        b.hold("trig", 0);
        b.run(1);
        double on = b.volts("A");
        assertTrue(on > 0.6 && on < 1.6, "still on after the pulse: " + on);
        b.hold("vcc", 0);
        b.run(0.05);
        b.hold("vcc", 12);
        b.run(0.1);
        assertEquals(12, b.volts("A"), 0.05, "off once its current stopped");
    }

    @Test
    void aTriacConductsBothHalvesAndDropsOutBetween() {
        Bench b = new Bench(Kind.TRIAC, 10e-3);
        b.sine("line", 120, 50);
        b.resistor("line", "MT2", 100);
        b.ground("MT1").hold("trig", 0);
        b.resistor("trig", "G", 100);
        double[] most = {0, 0};
        b.run(0.04, 1e-4, t -> most[0] = Math.max(most[0], Math.abs(b.amps())));
        assertTrue(most[0] < 1e-3, "off without a gate");
        b.hold("trig", 5);
        most[0] = 0;
        b.run(0.02);
        b.run(0.04, 1e-4, t -> {
            most[0] = Math.max(most[0], b.amps());
            most[1] = Math.min(most[1], b.amps());
        });
        assertEquals(1.68, most[0], 0.08);
        assertEquals(-1.68, most[1], 0.08);
        b.hold("trig", 0);
        b.run(0.02);
        most[0] = 0;
        b.run(0.04, 1e-4, t -> most[0] = Math.max(most[0], Math.abs(b.amps())));
        assertTrue(most[0] < 1e-3, "off at the next zero");
    }

    @Test
    void aTvsClampsBothWays() {
        for (int sign = -1; sign <= 1; sign += 2) {
            Bench b = new Bench(Kind.TVS, 15);
            b.ground("2").hold("in", sign * 12);
            b.resistor("in", "1", 1000);
            b.run(0.05);
            assertEquals(sign * 12, b.volts("1"), 0.01, "out of the way below it");
            b.hold("in", sign * 100);
            b.run(0.05);
            assertEquals(sign * 15, b.volts("1"), 1, "holds a spike down");
        }
    }

    @Test
    void aPolyfuseTripsAndHeals() {
        Bench b = new Bench(Kind.POLYFUSE, 0.5);
        b.hold("1", 12);
        Resistor load = b.resistor("2", "gnd", 30);
        b.run(30);
        assertEquals(0.4, b.amps(), 0.03, "holds under its rating");
        b.shows();
        load.setResistance(2);
        b.run(20);
        assertTrue(b.amps() < 0.2, "tripped: " + b.amps());
        assertEquals(1, b.shows(), 0);
        assertFalse(b.failed());
        load.setResistance(1e6);
        b.run(120);
        load.setResistance(30);
        b.run(2);
        assertTrue(b.amps() > 0.3, "healed: " + b.amps());
    }

    @Test
    void anOptocouplerIsolates() {
        Bench b = new Bench(Kind.OPTOCOUPLER, 100);
        // the output side floats 200 V above the input's
        b.hold("far", 200);
        b.hold("top", 205);
        b.resistor("top", "C", 1000);
        b.resistor("E", "far", 1e-3);
        b.ground("K").hold("in", 0);
        b.resistor("in", "A", 380);
        b.run(0.1);
        assertEquals(205, b.volts("C"), 0.05);
        b.hold("in", 5);
        b.run(0.1);
        assertTrue(b.volts("C") - 200 < 0.4, "10 mA in saturates 5 mA out: " + (b.volts("C") - 200));
        Bench ctr = new Bench(Kind.OPTOCOUPLER, 100);
        ctr.hold("C", 5);
        ctr.ground("E", "K").hold("in", 5);
        ctr.resistor("in", "A", 760);
        ctr.run(0.1);
        double in = (5 - ctr.volts("A")) / 760;
        assertEquals(1, ctr.amps() / in, 0.25, "its transfer ratio");
    }

    @Test
    void aPhototransistorFollowsLight() {
        Bench b = new Bench(Kind.PHOTOTRANSISTOR);
        b.hold("vcc", 5);
        b.resistor("vcc", "C", 1000);
        b.ground("E");
        double[] at = new double[3];
        double[] lux = {0, 100, 1000};
        for (int i = 0; i < 3; i++) {
            b.board.setSurroundings(new Surroundings(20, lux[i], 0));
            b.run(0.2);
            at[i] = (5 - b.volts("C")) / 1000;
        }
        assertEquals(0, at[0], 2e-6, "dark");
        assertTrue(at[1] > 1e-4 && at[2] > 5 * at[1], Arrays.toString(at));
    }

    @Test
    void anRgbLedMixesItsThree() {
        Bench b = new Bench(Kind.RGB_LED);
        b.ground("K");
        b.hold("vcc", 5);
        b.resistor("vcc", "R", 150);
        b.resistor("vcc", "B", 1000);
        b.run(0.2);
        b.shows();
        b.run(0.05);
        int rgb = (int) b.shows();
        int r = rgb & 255, g = rgb >> 8 & 255, bl = rgb >> 16 & 255;
        assertTrue(r > 220 && g == 0 && bl > 40 && bl < 150, r + " " + g + " " + bl);
        assertFalse(b.failed());
    }

    @Test
    void aSevenSegmentDisplayShowsWhatIsDriven() {
        Bench b = new Bench(Kind.SEVEN_SEGMENT, 1);
        b.ground("3").hold("vcc", 5);
        for (String s : new String[] {"b", "c", "DP"}) {
            b.resistor("vcc", s, 330);
        }
        b.run(0.3);
        b.shows();
        b.run(0.05);
        int packed = (int) b.shows();
        String lit = "";
        for (int i = 0; i < 8; i++) {
            lit += (packed >> 3 * i & 7) > 0 ? "1" : "0";
        }
        assertEquals("01100001", lit, "a 1 and its point");
        // with no resistor a segment burns out
        b.resistor("vcc", "a", 0.1);
        b.run(3);
        assertTrue(b.failed());
    }

    @Test
    void aSlideSwitchThrowsBetweenItsLeads() {
        Bench b = new Bench(Kind.SLIDE_SWITCH);
        b.hold("COM", 5);
        b.resistor("1", "gnd", 1000);
        b.resistor("2", "gnd", 1000);
        b.run(0.05);
        assertEquals(5, b.volts("1"), 0.05);
        assertEquals(0, b.volts("2"), 0.05);
        b.board.setControl(0, 1);
        b.run(0.05);
        assertEquals(0, b.volts("1"), 0.05);
        assertEquals(5, b.volts("2"), 0.05);
    }

    @Test
    void aCoinCellRunsDown() {
        Bench b = new Bench(Kind.COIN_CELL);
        b.ground("-");
        b.resistor("+", "gnd", 1000);
        b.run(1);
        assertEquals(3 * 1000 / 1012.0, b.volts("+"), 0.03);
        double before = b.board.partMemory(0);
        b.run(60);
        assertEquals(before + 60 * 2.96e-3 / 3600 / 0.225, b.board.partMemory(0), 1e-5, "it counts its charge");
        assertFalse(b.failed());

        Bench old = new Bench(Kind.COIN_CELL);
        old.board.restorePart(0, false, 0.99999);
        old.ground("-");
        old.resistor("+", "gnd", 100);
        old.run(3);
        assertTrue(old.volts("+") < 1.5, "nearly flat, it sags: " + old.volts("+"));
        old.run(60);
        assertTrue(old.failed(), "and then it is empty");
        assertEquals(0, old.volts("+"), 0.01);
    }

    @Test
    void anElectrolyticSmoothsAHalfWave() {
        Bench b = new Bench(Kind.ELECTROLYTIC, 1e-3);
        b.ground("2").sine("line", 9, 50);
        b.add(new Diode(b.node("line"), b.node("1"), 1e-12, 1, 0));
        b.resistor("1", "gnd", 200);
        b.run(0.5, 1e-3, t -> {});
        double[] w = b.watch("1", 0.1, 1e-3);
        assertTrue(w[0] > 10 && w[2] < 12.3, Arrays.toString(w));
        assertEquals(1.0, w[2] - w[0], 0.4, "a volt of ripple");
    }

    private static void trace(BoardDesign d, int x0, int y0, int x1, int y1) {
        int dir = x1 > x0 ? 0 : y1 > y0 ? 1 : x1 < x0 ? 2 : 3;
        for (int x = x0, y = y0; x != x1 || y != y1; x += BoardDesign.DX[dir], y += BoardDesign.DY[dir]) {
            d.addPart(new Part(Kind.WIRE, x, y, dir, 0));
        }
    }

    @Test
    void aQuartzCrystalHoldsAnOscillatorToItsFrequency() {
        // a Pierce oscillator: the crystal from a JFET's drain to its gate, 22 pF from each to ground
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(9);
        d.addPart(new Part(Kind.JFET, 5, 5, 0, 2));
        d.addPart(new Part(Kind.RESISTOR, 5, 3, 1, 470));
        d.addPart(new Part(Kind.QUARTZ, 3, 4, 0, 1e6));
        trace(d, 3, 4, 3, 5);
        trace(d, 2, 5, 4, 5);
        d.addPart(new Part(Kind.CAPACITOR, 3, 5, 1, 22e-12));
        d.addPart(new Part(Kind.RESISTOR, 2, 5, 1, 1e6));
        trace(d, 2, 6, 6, 6);
        trace(d, 5, 4, 6, 4);
        d.addPart(new Part(Kind.CAPACITOR, 6, 4, 1, 22e-12));
        trace(d, 6, 5, 6, 6);
        d.addPin(new Pin(PinKind.VCC, 0, 5, 3));
        d.addPin(new Pin(PinKind.GND, 0, 4, 6));
        Board b = new Board(d);
        b.setSupplyVoltage(9);
        for (int i = 0; i < 20; i++) {
            b.circuit().advance(0.05, Long.MAX_VALUE);
            b.tickRadio();
        }
        assertTrue(b.carrierAt(4, 5) > 2, "it started: " + b.carrierAt(4, 5));
        double f = b.carrierBand().frequency();
        assertTrue(f > 1e6 && f < 1.0012e6, "between its series and parallel resonance: " + f);
    }
}
