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
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The ready-made sensor layouts in docs/layouts/sensors (drawn by tools/pcb/sensor_layouts.py),
 * each loaded from its file and run against a world made up in the test: a thermostat that
 * trips at 60 C and holds a few degrees of hysteresis, a daylight switch, a speed governor
 * closing a loop round a toy motor, a sound trigger, a metal detector.
 */
class SensorLayoutsTest {
    private static final Path DIR = Path.of("..", "docs", "layouts", "sensors");
    private static final double SUPPLY = 12;
    private static final long FOREVER = Long.MAX_VALUE;

    private static Board load(String file, String name) throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(DIR.resolve(file)).trim());
        assertEquals(SUPPLY, d.supplyVoltage(), file);
        assertEquals(name, d.name(), file);
        assertEquals(1, d.layers(), file);
        assertTrue(d.parts().stream().anyMatch(p -> p.kind() == Kind.LABEL && !p.text().isEmpty()), file + " has a label");
        for (Pin p : d.pins()) {
            assertFalse(p.name().isEmpty(), file + ": every pin is named: " + p);
            assertTrue(p.name().length() <= Pin.MAX_NAME, file + ": " + p.name());
        }
        Board b = new Board(d);
        assertTrue(b.runnable(), file + ": " + b.problems());
        b.setSupplyVoltage(SUPPLY);
        return b;
    }

    private static int pin(Board b, String name) {
        for (int i = 0; i < b.design().pins().size(); i++) {
            if (b.design().pins().get(i).name().equals(name)) {
                return i;
            }
        }
        throw new AssertionError("no pin " + name + " in " + b.design().pins());
    }

    private static int part(Board b, Kind kind) {
        int found = -1;
        for (int i = 0; i < b.design().parts().size(); i++) {
            if (b.design().parts().get(i).kind() == kind) {
                assertEquals(-1, found, "one " + kind + " expected");
                found = i;
            }
        }
        assertTrue(found >= 0, "no " + kind);
        return found;
    }

    private static void run(Board b, double seconds) {
        double done = 0;
        while (done < seconds - 1e-9) {
            double dt = Math.min(0.05, seconds - done);
            b.circuit().advance(dt, FOREVER);
            done += dt;
        }
    }

    private static boolean high(Board b, int out) {
        return high(b, out, SUPPLY);
    }

    private static boolean high(Board b, int out, double supply) {
        double v = b.pinVoltage(out);
        assertTrue(v > 0.8 * supply || v < 0.1 * supply, "OUT undecided at " + v);
        return v > supply / 2;
    }

    private static boolean lit(Board b, int led) {
        return b.partCurrent(led) > 0.005;
    }

    private static Surroundings air(double celsius) {
        return new Surroundings(celsius, 300, 0);
    }

    private static Surroundings light(double lux) {
        return new Surroundings(20, lux, 0);
    }

    // ---- thermostat ------------------------------------------------------------------

    @Test
    void theThermostatTripsNearSixtyDegreesWithAFewDegreesOfHysteresis() throws IOException {
        Board b = load("thermostat.pcb", "Thermostat");
        int out = pin(b, "OUT");
        int led = part(b, Kind.LED);
        b.setSurroundings(air(20));
        run(b, 40);
        assertTrue(high(b, out), "cold: heater on");
        assertTrue(lit(b, led), "and the LED shows it");

        // warm it a degree at a time, long enough for the bead to catch up with the air
        double off = Double.NaN;
        for (double c = 40; c <= 80 && Double.isNaN(off); c += 0.5) {
            b.setSurroundings(air(c));
            run(b, 40);
            if (!high(b, out)) {
                off = c;
            }
        }
        assertFalse(lit(b, led), "hot: LED off");
        double on = Double.NaN;
        for (double c = off + 8; c >= 40 && Double.isNaN(on); c -= 0.5) {
            b.setSurroundings(air(c));
            run(b, 40);
            if (high(b, out)) {
                on = c;
            }
        }
        assertTrue(lit(b, led), "cooled again: LED on");
        System.out.println("thermostat: off above " + off + " C, back on below " + on + " C");
        assertEquals(60, 0.5 * (on + off), 1.5, "centred on 60 C");
        assertTrue(off - on >= 2 && off - on <= 5, "a few degrees of hysteresis: " + (off - on));
        assertEquals(SUPPLY, b.supplyVoltage(), 0);
        assertFalse(b.partFailed(part(b, Kind.OPAMP)));
    }

    @Test
    void theThermostatSetpointFollowsItsPot() throws IOException {
        Board b = load("thermostat.pcb", "Thermostat");
        int out = pin(b, "OUT");
        int pot = part(b, Kind.POT);
        double[] trips = new double[2];
        double[] knob = {0.2, 0.8};
        for (int k = 0; k < 2; k++) {
            b.setControl(pot, knob[k]);
            b.setSurroundings(air(30));
            run(b, 40);
            for (double c = 30; c <= 90; c += 1) {
                b.setSurroundings(air(c));
                run(b, 30);
                if (!high(b, out)) {
                    trips[k] = c;
                    break;
                }
            }
        }
        System.out.println("thermostat pot 0.2 -> " + trips[0] + " C, 0.8 -> " + trips[1] + " C");
        assertTrue(trips[0] > 0 && trips[1] > trips[0] + 10, "turning the pot (from its VCC end towards ground) raises the trip point");
    }

    // ---- daylight switch -----------------------------------------------------------------

    @Test
    void theDaylightSwitchComesOnInTheDarkAndGoesOffInDaylightWithoutChattering() throws IOException {
        Board b = load("daylight_switch.pcb", "Daylight Switch");
        int out = pin(b, "OUT");
        int led = part(b, Kind.LED);
        b.setSurroundings(light(1));
        run(b, 10);
        assertTrue(high(b, out) && lit(b, led), "1 lux: on, LED lit");
        b.setSurroundings(light(2000));
        run(b, 3);
        assertFalse(high(b, out), "2000 lux: off");
        assertFalse(lit(b, led));

        // brighten a step at a time to find where it goes off, then darken to find where it comes on
        double off = Double.NaN;
        for (double lux = 5; lux <= 300 && Double.isNaN(off); lux *= 1.05) {
            b.setSurroundings(light(lux));
            run(b, 1.5);
            if (!high(b, out)) {
                off = lux;
            }
        }
        // the cell is slow to darken: give it its seconds
        double on = Double.NaN;
        for (double lux = off * 1.5; lux >= 1 && Double.isNaN(on); lux /= 1.05) {
            b.setSurroundings(light(lux));
            run(b, 8);
            if (high(b, out)) {
                on = lux;
            }
        }
        System.out.println("daylight: on below " + on + " lux, off above " + off + " lux");
        assertTrue(on > 10 && on < 30, "comes on in the dark, below about 20 lux: " + on);
        assertTrue(off > 1.3 * on && off < 80, "goes off in the light with a margin: " + off);

        // a slow wobble about the lower threshold does not chatter
        b.setSurroundings(light(2000));
        run(b, 3);
        int changes = 0;
        boolean was = high(b, out);
        for (int tick = 0; tick < 400; tick++) {
            double lux = tick < 200 ? 2000 * Math.pow(10, -3.5 * tick / 200) : 0.6 * Math.pow(10, 3.5 * (tick - 200) / 200);
            b.setSurroundings(light(lux));
            run(b, 0.05);
            boolean now = high(b, out);
            if (now != was) {
                changes++;
                was = now;
            }
        }
        assertEquals(2, changes, "on once as it darkens, off once as it brightens");
    }

    // ---- speed governor ------------------------------------------------------------------

    /** What the board's comparator output gives the field controller: 0 to 15 from OUT over the supply. */
    private static int level(double out) {
        return (int) Math.round(Math.max(0, Math.min(1, out / SUPPLY)) * 15);
    }

    /**
     * Closes the governor's loop round a toy Ward Leonard drive: the field controller's redstone
     * level winds the speed target back, (1 - level / 15) of full speed, the shaft follows it
     * with a time constant, and the tacho dynamo gives 24 V at full speed. Returns the speeds
     * (fraction of full) each 50 ms.
     */
    private static double[] governed(Board b, double timeConstant, double seconds, double fullSpeedScale) {
        int out = pin(b, "OUT");
        int tacho = pin(b, "TACHO");
        b.setPinDrive(out, 0, 1e4);
        double speed = 0;
        int ticks = (int) Math.round(seconds / 0.05);
        double[] trace = new double[ticks];
        for (int i = 0; i < ticks; i++) {
            double target = fullSpeedScale * (1 - level(b.pinVoltage(out)) / 15.0);
            speed += (target - speed) * (1 - Math.exp(-0.05 / timeConstant));
            b.setInput(tacho, 24 * speed);
            run(b, 0.05);
            trace[i] = speed;
        }
        return trace;
    }

    private static double setpointSpeed(double knob) {
        // 12 V - 13k - pot 10k (wiper from the 12 V end by knob) - 1k - GND, the tacho's 30k/10k divider is 1/4
        double volts = SUPPLY * (1e3 + (1 - knob) * 10e3) / (13e3 + 10e3 + 1e3);
        return 4 * volts / 24;
    }

    private static double[] range(double[] a, int from, int to) {
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = from; i < to; i++) {
            lo = Math.min(lo, a[i]);
            hi = Math.max(hi, a[i]);
        }
        return new double[] {lo, hi};
    }

    @Test
    void theGovernorHoldsTheSetSpeedAndRaisesItsOutputWhenTheShaftIsTooFast() throws IOException {
        Board b = load("speed_governor.pcb", "Speed Governor");
        int out = pin(b, "OUT");
        int tacho = pin(b, "TACHO");
        // open loop: too fast raises OUT (more redstone, the controller winds back), too slow drops it
        b.setPinDrive(out, 0, 1e4);
        b.setInput(tacho, 20);
        run(b, 2);
        assertTrue(b.pinVoltage(out) > 0.7 * SUPPLY, "20 V on the tacho: OUT " + b.pinVoltage(out));
        b.setInput(tacho, 4);
        run(b, 3);
        assertTrue(b.pinVoltage(out) < 0.1 * SUPPLY, "4 V on the tacho: OUT " + b.pinVoltage(out));

        // the loop, at the pot's middle: half speed
        for (double tau : new double[] {0.3, 1.0, 3.0}) {
            Board loop = load("speed_governor.pcb", "Speed Governor");
            double[] speed = governed(loop, tau, 40, 1);
            double want = setpointSpeed(0.5);
            assertEquals(0.5, want, 0.01);
            double[] last = range(speed, speed.length - 200, speed.length);
            assertEquals(want, 0.5 * (last[0] + last[1]), 0.1 * want, "tau " + tau + ": settles near the set speed");
            assertTrue(last[1] - last[0] < 0.06, "tau " + tau + ": and holds it, within " + (last[1] - last[0]));
            double[] early = range(speed, 100, 200); // 5 to 10 s
            assertTrue(early[0] > 0.3 && early[1] < 0.7, "tau " + tau + ": no wild swings on the way: " + early[0] + ".." + early[1]);
        }
    }

    /** The handbook gives TACHO 0 to 24 V, twice the board's supply: its divider takes it. */
    @Test
    void theGovernorTakesItsTachosFullVoltage() throws IOException {
        ElectricalGrid g = new ElectricalGrid();
        BatteryDevice supply = new BatteryDevice(1, SUPPLY, 10, 0.01, 1);
        BatteryDevice tacho = new BatteryDevice(2, 24, 10, 0.01, 1);
        BoardDevice card = new BoardDevice(3, load("speed_governor.pcb", "Speed Governor").design(), false);
        g.addDevice(supply);
        g.addDevice(tacho);
        g.addDevice(card);
        g.connect(supply.terminal(1), card.terminal(0), Wire.Gauge.LIGHT, 2);
        g.connect(supply.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 2);
        g.connect(tacho.terminal(1), card.terminal(2), Wire.Gauge.LIGHT, 2);
        g.connect(tacho.terminal(0), card.terminal(1), Wire.Gauge.LIGHT, 2);
        BoardHost host = new BoardHost(g);
        for (int k = 0; k < 40; k++) {
            host.tick(0.05);
        }
        assertFalse(card.burnt(), card.burnCause());
        assertTrue(card.pinVoltage(3) > 9, "OUT at full speed " + card.pinVoltage(3));
    }

    @Test
    void theGovernorFollowsTheSetPointPotAndHoldsAgainstALoad() throws IOException {
        Board b = load("speed_governor.pcb", "Speed Governor");
        int pot = part(b, Kind.POT);
        for (double knob : new double[] {0.8, 0.2}) {
            b.setControl(pot, knob);
            double[] speed = governed(b, 1.0, 30, 1);
            double want = setpointSpeed(knob);
            double[] last = range(speed, speed.length - 200, speed.length);
            assertEquals(want, 0.5 * (last[0] + last[1]), 0.1 * want, "knob " + knob + " wants " + want);
            assertTrue(last[1] - last[0] < 0.07, "steady: " + (last[1] - last[0]));
        }
        // a load comes on: the same field winds up less speed (80 % of it), the governor makes it up
        b.setControl(pot, 0.5);
        double[] speed = governed(b, 1.0, 40, 0.8);
        double want = setpointSpeed(0.5);
        double[] last = range(speed, speed.length - 200, speed.length);
        assertEquals(want, 0.5 * (last[0] + last[1]), 0.1 * want, "under load, near " + want);
    }

    // ---- sound trigger -------------------------------------------------------------------

    /** Seconds from the sound until OUT drops again (up to {@code limit}), or -1 if it never rose. */
    private static double[] ring(Board b, int out, double pascals, double hz, double limit) {
        b.hearSound(pascals, hz);
        double rose = -1, fell = -1;
        for (int i = 1; i <= (int) (limit / 0.05); i++) {
            run(b, 0.05);
            boolean on = high(b, out);
            if (on && rose < 0) {
                rose = i * 0.05;
            }
            if (!on && rose >= 0 && fell < 0) {
                fell = i * 0.05;
            }
        }
        return new double[] {rose, fell};
    }

    @Test
    void theSoundTriggerFiresOnANearbySoundAndHoldsForAFewSeconds() throws IOException {
        Board b = load("sound_trigger.pcb", "Sound Trigger");
        int out = pin(b, "OUT");
        int led = part(b, Kind.LED);
        assertTrue(b.hasMicrophone());
        run(b, 10); // the mid-rail settles after power-on
        assertFalse(high(b, out), "quiet: low");
        run(b, 5);
        assertFalse(high(b, out), "still quiet");
        assertFalse(lit(b, led));

        double[] r = ring(b, out, 0.1, 400, 10);
        System.out.println("sound 0.1 Pa: OUT rose after " + r[0] + " s, fell after " + r[1] + " s");
        assertTrue(r[0] > 0 && r[0] <= 0.2, "high within 0.2 s: " + r[0]);
        assertTrue(r[1] - r[0] > 1.5 && r[1] - r[0] < 6, "held a few seconds: " + (r[1] - r[0]));
        assertFalse(high(b, out));

        // louder holds a little longer, very faint does nothing, and the LED follows OUT
        double[] loud = ring(b, out, 1.0, 600, 12);
        assertTrue(loud[0] > 0 && loud[0] <= 0.2);
        assertTrue(loud[1] - loud[0] >= r[1] - r[0] - 0.05, "louder holds at least as long");
        run(b, 3);
        double[] faint = ring(b, out, 0.003, 400, 3);
        assertTrue(faint[0] < 0, "a whisper (3 mPa) does not trigger it");
        b.hearSound(0.1, 400);
        run(b, 0.3);
        assertTrue(lit(b, led), "LED on while OUT is");
    }

    @Test
    void theSoundTriggerSensitivityPotMovesTheThreshold() throws IOException {
        Board b = load("sound_trigger.pcb", "Sound Trigger");
        int out = pin(b, "OUT");
        int pot = part(b, Kind.POT);
        run(b, 10);
        double[] fired = new double[2];
        double[] knob = {0.0, 1.0};
        for (int k = 0; k < 2; k++) {
            b.setControl(pot, knob[k]);
            run(b, 6);
            for (double pa : new double[] {0.005, 0.01, 0.02, 0.04, 0.08, 0.16, 0.32, 0.64, 1.28}) {
                double[] r = ring(b, out, pa, 400, 6);
                if (r[0] >= 0) {
                    fired[k] = pa;
                    break;
                }
            }
        }
        System.out.println("sound pot: fires from " + fired[0] + " Pa (knob 0), " + fired[1] + " Pa (knob 1)");
        assertTrue(fired[0] > 0 && fired[1] > 0, "fires at both ends");
        assertTrue(fired[1] < fired[0], "knob 1 (the ground end) is the more sensitive end");
    }

    // ---- metal detector ------------------------------------------------------------------

    @Test
    void theMetalDetectorFindsIronNextToItAndIgnoresCopper() throws IOException {
        Board b = load("metal_detector.pcb", "Metal Detector");
        int out = pin(b, "OUT");
        int led = part(b, Kind.LED);
        List<Double> dts = new ArrayList<>();
        b.circuit().addStepListener((time, dt) -> dts.add(dt));
        long t0 = System.nanoTime();
        b.setSurroundings(new Surroundings(20, 300, 0));
        run(b, 3);
        assertFalse(high(b, out), "nothing near: low");
        assertFalse(lit(b, led));
        b.setSurroundings(new Surroundings(20, 300, 0.025));
        run(b, 2.5);
        assertTrue(high(b, out), "an iron block beside it: high");
        assertTrue(lit(b, led), "LED lit");
        b.setSurroundings(new Surroundings(20, 300, 0));
        run(b, 2.5);
        assertFalse(high(b, out), "iron taken away: low again");
        b.setSurroundings(new Surroundings(20, 300, -0.02));
        run(b, 2.5);
        assertFalse(high(b, out), "copper beside it (inductance down 2 %): still low");
        b.setSurroundings(new Surroundings(20, 300, 0.0125));
        run(b, 2.5);
        System.out.println("metal detector: half an iron block gives OUT " + b.pinVoltage(out));
        double simulated = 13.0;
        double cpu = (System.nanoTime() - t0) / 1e9;
        System.out.printf("metal detector: %d solver steps for %.0f s of board time, %.1f s of CPU%n", dts.size(), simulated, cpu);
        assertTrue(dts.size() / simulated < 8_000, "solver steps per board second: " + dts.size() / simulated);
        assertFalse(b.partFailed(part(b, Kind.OPAMP)));
    }

    @Test
    void theMetalDetectorKeepsItsNullOnAFlatOrAFullBattery() throws IOException {
        // coil and reference are rectified from the same oscillator, so a supply that sags moves both
        for (double supply : new double[] {11, 13}) {
            Board b = load("metal_detector.pcb", "Metal Detector");
            int out = pin(b, "OUT");
            b.setSupplyVoltage(supply);
            b.setSurroundings(new Surroundings(20, 300, 0));
            run(b, 3);
            assertFalse(high(b, out, supply), "nothing near, on " + supply + " V: low");
            b.setSurroundings(new Surroundings(20, 300, 0.025));
            run(b, 2);
            assertTrue(high(b, out, supply), "an iron block beside it, on " + supply + " V: high");
        }
    }
}
