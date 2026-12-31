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
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The analog and power chips (see {@link AnalogDies}, {@link PowerDies}) against their data sheets. */
class AnalogDiesTest {

    /** Every kind of part goes on a board, runs, and comes back from its saved text. */
    @ParameterizedTest
    @EnumSource(Kind.class)
    void everyKindRunsOnABoard(Kind kind) {
        if (kind == Kind.TIE) {
            return; // joins two layers, and this board has one
        }
        if (kind.isCell()) {
            return; // only on a chip (see CustomChipTest)
        }
        BoardDesign d = new BoardDesign();
        d.addPart(new Part(kind, kind.category.equals("computer") || kind.isCustom() ? 0 : 6, 6, 0, kind.defaultValue));
        d.addPin(new Pin(PinKind.VCC, 1, 1, 1));
        d.addPin(new Pin(PinKind.GND, 1, 1, 2));
        d.setSupplyVoltage(5);
        assertEquals(d.encode(), BoardDesign.decode(d.encode()).encode());
        Board b = new Board(d);
        assertTrue(b.runnable(), b.problems().toString());
        b.setSupplyVoltage(5);
        for (int i = 0; i < 4; i++) {
            var r = b.circuit().advance(0.05, Long.MAX_VALUE);
            assertTrue(r.ok() || i == 0, "solved: " + r);
        }
        assertFalse(b.partFailed(0), "a part nothing is wired to must not burn");
    }

    // ---- timers -----------------------------------------------------------------------------

    /** Times OUT goes high to low and back over {@code seconds}: {mean high time, mean low time, cycles}. */
    private static double[] timing(Bench b, String out, double middle, double seconds) {
        double[] at = {Double.NaN, 0, 0, 0, 0}; // last edge, sum high, sum low, highs, lows
        boolean[] was = {b.volts(out) > middle};
        b.run(seconds, 2e-4, t -> {
            boolean now = b.volts(out) > middle;
            if (now != was[0]) {
                if (!Double.isNaN(at[0])) {
                    at[now ? 2 : 1] += t - at[0];
                    at[now ? 4 : 3]++;
                }
                at[0] = t;
                was[0] = now;
            }
        });
        return new double[] {at[1] / at[3], at[2] / at[4], at[3]};
    }

    @ParameterizedTest
    @ValueSource(doubles = {5, 12})
    void theTimerOscillatesAtItsFormula(double vcc) {
        Bench b = new Bench(Kind.TIMER);
        b.ground("GND").hold("VCC", vcc);
        b.resistor("/RST", "VCC", 1);
        b.resistor("VCC", "DIS", 10e3);
        b.resistor("DIS", "THR", 47e3);
        b.resistor("THR", "TRIG", 1);
        b.capacitor("THR", "gnd", 1e-6);
        b.capacitor("CTRL", "gnd", 1e-8);
        b.run(0.1);
        double[] t = timing(b, "OUT", vcc / 2, 0.8);
        assertEquals(0.693 * 57e3 * 1e-6, t[0], 0.002, "high for 0.693 (Ra + Rb) C");
        assertEquals(0.693 * 47e3 * 1e-6, t[1], 0.002, "low for 0.693 Rb C");
        assertFalse(b.failed());
    }

    @Test
    void theTimerMakesOnePulsePerTrigger() {
        Bench b = new Bench(Kind.TIMER);
        b.ground("GND").hold("VCC", 9);
        b.hold("/RST", 9);
        b.hold("TRIG", 9);
        b.resistor("VCC", "THR", 100e3);
        b.resistor("THR", "DIS", 1);
        b.capacitor("THR", "gnd", 2e-6);
        b.run(0.5);
        assertEquals(0, b.volts("OUT"), 0.1, "waits");
        b.hold("TRIG", 0);
        b.run(0.01);
        b.hold("TRIG", 9);
        b.run(0.1);
        assertEquals(9, b.volts("OUT"), 0.1, "still timing");
        double[] end = {0};
        b.run(0.3, 1e-3, t -> end[0] = b.volts("OUT") > 4.5 ? t : end[0]);
        assertEquals(0.5 + 1.1 * 100e3 * 2e-6, end[0], 0.01, "1.1 R C");
        b.hold("TRIG", 0);
        b.run(0.01);
        assertEquals(9, b.volts("OUT"), 0.1);
        b.hold("/RST", 0);
        b.run(0.01);
        assertEquals(0, b.volts("OUT"), 0.1, "/RST ends it early");
    }

    @Test
    void theTimerDrivesARealLoad() {
        Bench b = new Bench(Kind.TIMER);
        b.ground("GND", "TRIG", "THR").hold("VCC", 9);
        b.hold("/RST", 9);
        b.resistor("OUT", "gnd", 90);
        b.run(2);
        assertTrue(b.volts("OUT") > 8, "0.1 A: " + b.volts("OUT"));
        assertFalse(b.failed());
    }

    @Test
    void bothHalvesOfTheDualTimerRun() {
        Bench b = new Bench(Kind.DUAL_TIMER);
        b.ground("GND").hold("VCC", 5);
        for (int i = 1; i <= 2; i++) {
            b.resistor(i + "/RST", "VCC", 1);
            b.resistor("VCC", i + "DIS", 10e3);
            b.resistor(i + "DIS", i + "THR", i * 22e3);
            b.resistor(i + "THR", i + "TRIG", 1);
            b.capacitor(i + "THR", "gnd", 1e-6);
        }
        b.run(0.1);
        assertEquals(0.693 * 22e3 * 1e-6, timing(b, "1OUT", 2.5, 0.4)[1], 0.0015);
        assertEquals(0.693 * 44e3 * 1e-6, timing(b, "2OUT", 2.5, 0.4)[1], 0.002);
    }

    /**
     * A timer clocking a decade counter on one board: the logic chips turn latency on (quiet
     * nodes are held), and the timer's slow ramp has to keep its pace through it.
     */
    @Test
    void aTimerClocksACounterOnOneBoard() {
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(9);
        d.addPart(new Part(Kind.TIMER, 1, 1, 0, 0));
        d.addPart(new Part(Kind.JOHNSON_COUNTER, 1, 8, 0, 0));
        d.addPin(new Pin(PinKind.GND, 1, 15, 15));
        Board b = new Board(d);
        assertTrue(b.runnable() && b.hasChips());
        var c = b.circuit();
        java.util.function.BiFunction<Integer, String, Integer> lead = (part, name) -> {
            Part p = d.parts().get(part);
            int i = List.of(p.kind().leadNames()).indexOf(name);
            return b.nodeAt(p.terminals()[i][0], p.terminals()[i][1]);
        };
        int vcc = c.addNode();
        c.add(new VoltageSource(0, vcc, 9));
        for (int[] tie : new int[][] {{lead.apply(0, "VCC"), vcc}, {lead.apply(0, "/RST"), vcc}, {lead.apply(1, "VCC"), vcc},
            {lead.apply(0, "GND"), 0}, {lead.apply(1, "GND"), 0}, {lead.apply(1, "/CE"), 0}, {lead.apply(1, "RST"), 0},
            {lead.apply(0, "OUT"), lead.apply(1, "CLK")}, {lead.apply(0, "THR"), lead.apply(0, "TRIG")}}) {
            c.add(new Resistor(tie[0], tie[1], 0.01));
        }
        c.add(new Resistor(vcc, lead.apply(0, "DIS"), 10e3));
        c.add(new Resistor(lead.apply(0, "DIS"), lead.apply(0, "THR"), 100e3));
        c.add(new io.github.bernasdzn.voltaic.solver.element.Capacitor(lead.apply(0, "THR"), 0, 0.33e-6));
        List<Integer> seen = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            c.advance(1e-3, Long.MAX_VALUE);
            int high = -1;
            for (int q = 0; q < 10; q++) {
                if (c.nodeVoltage(lead.apply(1, "Q" + q)) > 4.5) {
                    high = q;
                }
            }
            if (seen.isEmpty() || seen.get(seen.size() - 1) != high) {
                seen.add(high);
            }
        }
        for (int i = 1; i < seen.size(); i++) {
            assertEquals((seen.get(i - 1) + 1) % 10, seen.get(i), "in order: " + seen);
        }
        // 1.44 / ((Ra + 2 Rb) C) = 20.8 Hz
        assertEquals(20.8, seen.size(), 2.5);
    }

    // ---- op-amps ----------------------------------------------------------------------------------

    private static Bench follower(Kind kind, String half, double volts) {
        Bench b = new Bench(kind);
        b.hold(kind == Kind.OPAMP_QUAD ? "VCC" : "V+", volts);
        b.hold(kind == Kind.OPAMP_QUAD ? "GND" : "V-", -volts);
        b.resistor(half + "OUT", half + "IN-", 0.01);
        return b;
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"OPAMP_SINGLE", "OPAMP_QUAD", "OPAMP_JFET"})
    void opAmpsFollowAmplifyAndLimitTheirCurrent(Kind kind) {
        String h = kind == Kind.OPAMP_SINGLE ? "" : "1";
        Bench b = follower(kind, h, 12);
        b.resistor(h + "OUT", "gnd", 2000);
        for (double v : new double[] {-9, -3, 0, 4, 9}) {
            b.hold(h + "IN+", v);
            b.run(0.01);
            assertEquals(v, b.volts(h + "OUT"), 0.02, kind + " following " + v);
        }
        b.resistor(h + "OUT", "gnd", 1);
        b.run(0.01);
        assertTrue(b.volts(h + "OUT") > 0.015 && b.volts(h + "OUT") < 0.05, "short circuit: " + b.volts(h + "OUT") + " A");

        Bench g = new Bench(kind);
        g.hold(kind == Kind.OPAMP_QUAD ? "VCC" : "V+", 12);
        g.hold(kind == Kind.OPAMP_QUAD ? "GND" : "V-", -12);
        g.resistor(h + "OUT", h + "IN-", 100e3);
        g.resistor(h + "IN-", "gnd", 10e3);
        g.hold(h + "IN+", 0.3);
        g.run(0.01);
        double up = g.volts(h + "OUT");
        g.hold(h + "IN+", -0.3);
        g.run(0.01);
        assertEquals(6.6, up - g.volts(h + "OUT"), 0.03, "a gain of 11");
    }

    @Test
    void theJfetOpAmpIsTheFastOne() {
        double[] slew = new double[2];
        Kind[] kinds = {Kind.OPAMP_SINGLE, Kind.OPAMP_JFET};
        for (int k = 0; k < 2; k++) {
            String h = k == 0 ? "" : "1";
            Bench b = follower(kinds[k], h, 12);
            b.hold(h + "IN+", -5);
            b.run(0.01);
            b.hold(h + "IN+", 5);
            double[] at = {0, 0};
            b.run(60e-6, 2e-7, t -> {
                double v = b.volts(h + "OUT");
                at[0] = at[0] == 0 && v > -3 ? t : at[0];
                at[1] = at[1] == 0 && v > 3 ? t : at[1];
            });
            slew[k] = 6 / (at[1] - at[0]) / 1e6;
        }
        assertTrue(slew[0] > 0.3 && slew[0] < 1.2, "a 741's half volt a microsecond: " + slew[0]);
        assertTrue(slew[1] > 5, "a 072's many: " + slew[1]);
    }

    @Test
    void the741sNullLeadsMoveItsOffset() {
        double[] out = new double[2];
        for (int side = 0; side < 2; side++) {
            Bench b = follower(Kind.OPAMP_SINGLE, "", 12);
            b.hold("IN+", 0);
            b.resistor(side == 0 ? "NUL1" : "NUL2", "V-", 2e3);
            b.run(0.01);
            out[side] = b.volts("OUT");
        }
        assertTrue(Math.abs(out[1] - out[0]) > 0.005, out[0] + " and " + out[1]);
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"COMPARATOR_DUAL", "COMPARATOR_QUAD"})
    void comparatorsOnlyPullDown(Kind kind) {
        Bench b = new Bench(kind);
        b.ground("GND").hold("VCC", 5);
        int n = kind == Kind.COMPARATOR_DUAL ? 2 : 4;
        b.hold("up", 12); // a pull-up to another supply
        for (int i = 1; i <= n; i++) {
            b.resistor(i + "OUT", "up", 4700);
        }
        for (double at : new double[] {0.1, 1.5, 3}) {
            for (int i = 1; i <= n; i++) {
                b.hold(i + "IN-", at);
                b.hold(i + "IN+", at + (i % 2 == 0 ? 0.01 : -0.01));
            }
            b.run(0.01);
            for (int i = 1; i <= n; i++) {
                assertEquals(i % 2 == 0 ? 12 : 0.1, b.volts(i + "OUT"), 0.1, kind + " " + i + " at " + at);
            }
        }
    }

    // ---- audio, temperature, levels -------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theAudioAmplifierHasItsTwoGains(boolean bypassed) {
        Bench b = new Bench(Kind.AUDIO_AMP);
        VoltageSource supply = b.ground("GND", "IN-").hold("VS", 9);
        b.capacitor("BYP", "gnd", 10e-6);
        b.capacitor("OUT", "speaker", 470e-6);
        b.resistor("speaker", "gnd", 8);
        if (bypassed) {
            b.capacitor("GAIN1", "GAIN2", 10e-6);
        }
        VoltageSource in = b.hold("IN+", 0);
        b.run(1.5);
        assertEquals(4.5, b.volts("OUT"), 0.9, "rests at half its supply");
        assertTrue(Math.abs(supply.current()) < 0.02, "and idles cool: " + supply.current());
        double amplitude = bypassed ? 0.004 : 0.04;
        double[] peak = {0, 0};
        double begin = b.time;
        for (int i = 0; i < 1200; i++) {
            in.setVoltage(amplitude * Math.sin(2 * Math.PI * 500 * i * 2.5e-5));
            b.circuit.advance(2.5e-5, Long.MAX_VALUE);
            if (i > 800) {
                peak[0] = Math.max(peak[0], b.volts("speaker"));
                peak[1] = Math.min(peak[1], b.volts("speaker"));
            }
        }
        double gain = (peak[0] - peak[1]) / 2 / amplitude;
        assertEquals(bypassed ? 200 : 20, gain, bypassed ? 45 : 1.5);
        assertFalse(b.failed());
        assertTrue(begin > 0);
    }

    /**
     * Driven far past what it can put out, into a real speaker. When the output has to turn round,
     * the coil's current pushes it past the supply for a moment and it snaps from one state into
     * another: there the solver found no way on, and the board stood still from then on.
     */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void anOverdrivenAudioAmplifierClipsAndPlaysOn(boolean besideLogic) {
        for (double[] sound : new double[][] {{0.5, 3000}, {1, 1000}, {2, 500}}) {
            Bench.besideLogic = besideLogic;
            Bench b;
            try {
                b = new Bench(Kind.AUDIO_AMP);
            } finally {
                Bench.besideLogic = false;
            }
            b.ground("GND", "IN-").hold("VS", 12);
            b.capacitor("BYP", "gnd", 10e-6);
            b.capacitor("OUT", "speaker", 220e-6);
            b.resistor("speaker", "coil", 8);
            b.add(new Inductor(b.node("coil"), b.node("gnd"), 0.4e-3));
            b.sine("IN+", sound[0], sound[1]);
            String what = sound[0] + " V at " + sound[1] + " Hz";
            double[] out = {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY};
            for (int i = 0; i < 800; i++) {
                var r = b.circuit.advance(1e-4, Long.MAX_VALUE);
                assertTrue(r.ok() && r.covered() > 0.999e-4, what + " stopped after " + i / 10.0 + " ms: " + r);
                if (i >= 400) {
                    out[0] = Math.min(out[0], b.volts("OUT"));
                    out[1] = Math.max(out[1], b.volts("OUT"));
                }
            }
            assertTrue(out[1] - out[0] > 7, what + " swings from " + out[0] + " to " + out[1]);
            assertTrue(out[0] > -1 && out[1] < 13, what + " stays by its supply: " + out[0] + " to " + out[1]);
        }
    }

    @Test
    void theThermometerReadsTenMillivoltsADegree() {
        for (double supply : new double[] {5, 9}) {
            Bench b = new Bench(Kind.TEMP_SENSOR);
            b.ground("GND").hold("VS", supply);
            b.resistor("OUT", "gnd", 100e3);
            for (double celsius : new double[] {12, 25, 60, 100}) {
                b.board.setSurroundings(new Surroundings(celsius, 0, 0));
                b.run(0.2);
                assertEquals(celsius, b.volts("OUT") * 100, 1.2, "at " + supply + " V");
            }
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theLevelMeterLightsABarOrADot(boolean bar) {
        Bench b = new Bench(Kind.BAR_DRIVER);
        b.hold("V+", 9);
        b.ground("V-", "ADJ", "RLO");
        b.resistor("REF", "RHI", 0.01);
        b.resistor("REF", "gnd", 1200);
        if (bar) {
            b.resistor("MODE", "V+", 0.01);
        }
        for (int i = 1; i <= 10; i++) {
            b.resistor("V+", "d" + i, 10);
            b.add(new Diode(b.node("d" + i), b.node("L" + i), 1e-18, 2, 0));
        }
        for (int level = 0; level <= 10; level++) {
            b.hold("SIG", 0.125 * level + 0.06);
            b.run(0.05);
            for (int i = 1; i <= 10; i++) {
                double ma = (9 - b.volts("d" + i)) * 100;
                boolean lit = bar ? i <= level : i == level;
                assertEquals(lit ? 11 : 0, ma, 1.5, "LED " + i + " at level " + level);
            }
        }
    }

    // ---- switches ---------------------------------------------------------------------------------------

    @Test
    void analogSwitchesPassWhatLiesBetweenTheirRails() {
        Bench b = new Bench(Kind.ANALOG_SWITCH);
        b.ground("GND").hold("VCC", 9);
        for (int i = 1; i <= 4; i++) {
            b.hold(i + "C", i % 2 == 0 ? 9 : 0);
            b.hold(i + "A", 2 * i);
            b.resistor(i + "B", "gnd", 10e3);
        }
        b.run(0.01);
        for (int i = 1; i <= 4; i++) {
            assertEquals(i % 2 == 0 ? 2 * i : 0, b.volts(i + "B"), 0.05, "switch " + i);
        }
    }

    @Test
    void theAnalogSelectorTakesSignalsBelowGround() {
        Bench b = new Bench(Kind.ANALOG_MUX);
        b.ground("GND").hold("VCC", 5);
        b.hold("VEE", -5);
        for (int y = 0; y < 8; y++) {
            b.hold("Y" + y, y - 4);
        }
        b.resistor("COM", "gnd", 100e3);
        for (int k = 0; k <= 8; k++) {
            b.hold("A", (k & 1) * 5);
            b.hold("B", (k >> 1 & 1) * 5);
            b.hold("C", (k >> 2 & 1) * 5);
            b.hold("INH", k == 8 ? 5 : 0);
            b.run(0.01);
            assertEquals(k == 8 ? 0 : k - 4, b.volts("COM"), 0.01);
        }
    }

    // ---- power ---------------------------------------------------------------------------------------------

    private static Bench regulator(Kind kind, double in, double load) {
        Bench b = new Bench(kind);
        b.ground("GND").hold("IN", in);
        b.capacitor("OUT", "gnd", 1e-6);
        b.resistor("OUT", "gnd", load);
        return b;
    }

    @Test
    void fixedRegulatorsHoldTheirVoltage() {
        Object[][] cases = {{Kind.REGULATOR_5V, 5.0, 7.5, 24.0}, {Kind.REGULATOR_12V, 12.0, 14.5, 30.0},
            {Kind.REGULATOR_3V3, 3.3, 4.7, 12.0}, {Kind.REGULATOR_NEG5V, -5.0, -7.5, -24.0}};
        for (Object[] c : cases) {
            double volts = (double) c[1];
            for (double in : new double[] {(double) c[2], (double) c[3]}) {
                for (double amps : new double[] {0.005, 0.1, 0.5}) {
                    Bench b = regulator((Kind) c[0], in, Math.abs(volts) / amps);
                    b.run(0.5);
                    assertEquals(volts, b.volts("OUT"), Math.abs(volts) * 0.03, c[0] + " from " + in + " V at " + amps + " A");
                }
            }
        }
        Bench low = regulator(Kind.REGULATOR_5V, 5, 50);
        low.run(0.5);
        assertTrue(low.volts("OUT") < 3.6, "it needs two volts to work with: " + low.volts("OUT"));
    }

    @Test
    void aRegulatorLimitsItsCurrentAndItsTemperature() {
        Bench s = regulator(Kind.REGULATOR_5V, 9, 0.1);
        s.run(1);
        double amps = s.volts("OUT") / 0.1;
        assertTrue(amps > 1.5 && amps < 2.6, "short circuit: " + amps);
        assertFalse(s.failed());

        Bench hot = regulator(Kind.REGULATOR_5V, 24, 5);
        hot.run(20);
        double[] out = hot.watch("OUT", 20, 0.05);
        assertTrue(out[0] < 1 && out[2] > 4.8, "asked for 19 W, it cuts out and comes back: " + out[0] + " to " + out[2]);
        double celsius = hot.shows() * 100;
        assertTrue(celsius > 135 && celsius < 175, "at " + celsius + " C");
        assertFalse(hot.failed());

        Bench over = regulator(Kind.REGULATOR_5V, 60, 50);
        over.run(1);
        assertTrue(over.failed(), "60 V is more than its junctions stand");
    }

    @Test
    void theAdjustableRegulatorFollowsItsDivider() {
        for (double r2 : new double[] {1, 720, 1500}) {
            Bench b = new Bench(Kind.REGULATOR_ADJ);
            b.hold("IN", 15);
            b.resistor("OUT", "ADJ", 240);
            b.resistor("ADJ", "gnd", r2);
            b.capacitor("OUT", "gnd", 1e-6);
            b.resistor("OUT", "gnd", 100);
            b.run(0.3);
            assertEquals(1.25 * (1 + r2 / 240) + r2 * 1e-4, b.volts("OUT"), 0.1);
        }
    }

    @Test
    void theAdjustableRegulatorLetsGoOfAChargedOutput() {
        for (double in : new double[] {10, 15, 30}) {
            Bench b = new Bench(Kind.REGULATOR_ADJ);
            b.hold("IN", in);
            b.hold("knob", 5);
            b.resistor("knob", "ADJ", 1);
            b.resistor("OUT", "ADJ", 240);
            b.resistor("OUT", "gnd", 100);
            b.capacitor("OUT", "gnd", 47e-6);
            b.run(0.2);
            assertEquals(6.25, b.volts("OUT"), 0.1);
            // turned down faster than the capacitor empties
            b.hold("knob", 0);
            b.run(0.2);
            assertEquals(1.25, b.volts("OUT"), 0.1, "from " + in + " V");
            assertFalse(b.failed());
        }
    }

    @Test
    void theShuntReferenceHoldsTwoAndAHalfVolts() {
        Bench b = new Bench(Kind.SHUNT_REFERENCE);
        b.ground("A").hold("in", 9);
        b.resistor("in", "K", 470);
        b.resistor("K", "REF", 0.01);
        b.run(0.1);
        assertEquals(2.5, b.volts("K"), 0.03);
        // and twice that through a divider
        Bench d = new Bench(Kind.SHUNT_REFERENCE);
        d.ground("A").hold("in", 12);
        d.resistor("in", "K", 470);
        d.resistor("K", "REF", 10e3);
        d.resistor("REF", "gnd", 10e3);
        d.run(0.1);
        assertEquals(5, d.volts("K"), 0.08);
    }

    @Test
    void theDarlingtonArraySwitchesCoils() {
        Bench b = new Bench(Kind.DARLINGTON_ARRAY);
        b.ground("GND").hold("COM", 12);
        for (int i = 1; i <= 7; i++) {
            b.resistor("COM", i + "C", 60);
            b.hold(i + "B", i % 2 == 0 ? 5 : 0);
        }
        b.run(1);
        for (int i = 1; i <= 7; i++) {
            assertEquals(i % 2 == 0 ? 0.75 : 12, b.volts(i + "C"), 0.3, "switch " + i);
        }
        assertFalse(b.failed());
    }

    @Test
    void theMotorDriverTurnsAMotorBothWays() {
        Bench b = new Bench(Kind.MOTOR_DRIVER);
        b.ground("GND").hold("VCC1", 5);
        b.hold("VCC2", 12);
        b.resistor("1Y", "2Y", 30);
        for (String s : new String[] {"EN12", "EN34", "1A", "2A", "3A", "4A"}) {
            b.hold(s, 0);
        }
        b.run(0.05);
        assertEquals(0, b.volts("1Y") - b.volts("2Y"), 0.01, "disabled");
        b.hold("EN12", 5);
        b.hold("1A", 5);
        b.run(0.05);
        double forward = b.volts("1Y") - b.volts("2Y");
        assertTrue(forward > 9 && forward < 11, "12 V less its two Darlingtons: " + forward);
        b.hold("1A", 0);
        b.hold("2A", 5);
        b.run(5);
        assertEquals(-forward, b.volts("1Y") - b.volts("2Y"), 0.05);
        assertFalse(b.failed());
    }
}
