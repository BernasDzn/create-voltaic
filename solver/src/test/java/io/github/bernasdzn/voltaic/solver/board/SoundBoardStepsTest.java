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
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** How boards with a loudspeaker or a buzzer are stepped. */
class SoundBoardStepsTest {
    /** An intercom's amplifier at full gain behind too weak a supply, as while a battery is being wired up, takes no more than sound does. */
    @Test
    void anAmplifierOnAWeakSupplyDoesNotCrawl() throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("src/test/resources/loud_station.pcb")).trim());
        Board b = new Board(d);
        b.openAllPins();
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == BoardDesign.PinKind.VCC) {
                b.setPinDrive(i, 5, 900);
            }
        }
        int steps = 0;
        for (int i = 0; i < 20; i++) {
            steps += b.circuit().advance(0.05, Long.MAX_VALUE).steps();
        }
        assertTrue(steps < 20 * 800, steps + " steps for a second");
    }

    /** A part between a supply and ground, and nothing else. */
    private static Board alone(Kind kind, double value, double volts) {
        BoardDesign d = new BoardDesign();
        d.setSupplyVoltage(Math.max(volts, 1));
        d.addPart(new Part(kind, 0, 0, 0, value));
        d.addPin(new Pin(PinKind.VCC, 0, 0, 0));
        d.addPin(new Pin(PinKind.GND, 0, 2, 0));
        Board b = new Board(d);
        b.setSupplyVoltage(volts);
        return b;
    }

    /** A buzzer's note is that of its diaphragm and coil: it doesn't waver with where the steps happen to end. */
    @Test
    void aBuzzerKeepsAnEvenNote() {
        for (double volts : new double[] {5, 12}) {
            Board b = alone(Kind.BUZZER, volts, volts);
            double least = Double.POSITIVE_INFINITY, most = 0;
            int steps = 0;
            for (int i = 0; i < 40; i++) {
                int took = b.circuit().advance(0.05, Long.MAX_VALUE).steps();
                double pitch = b.takeIndicators()[1];
                if (i >= 20) { // once it has settled
                    least = Math.min(least, pitch);
                    most = Math.max(most, pitch);
                    steps += took;
                }
            }
            // (a simulation in steps of a microsecond gives 472 Hz at 12 V)
            assertEquals(0.472, (least + most) / 2, 0.005, volts + " V: from " + least + " to " + most + " kHz");
            assertTrue(most - least < 5e-4, volts + " V: from " + least + " to " + most + " kHz");
            assertTrue(steps < 20 * 700, steps + " steps for a second");
        }
    }

    /** One with too little to lift its contact just draws its current, and costs what a resistor does. */
    @Test
    void aBuzzerThatHoldsStillIsNotStepped() {
        Board b = alone(Kind.BUZZER, 12, 5);
        for (int i = 0; i < 20; i++) {
            b.circuit().advance(0.05, Long.MAX_VALUE);
        }
        int steps = 0;
        for (int i = 0; i < 20; i++) {
            steps += b.circuit().advance(0.05, Long.MAX_VALUE).steps();
        }
        assertEquals(0, b.takeIndicators()[0], 0.01);
        assertTrue(Math.abs(b.partCurrent(0)) > 0.005, "draws " + b.partCurrent(0) + " A");
        assertTrue(steps <= 60, steps + " steps for a second");
    }

    /** A sounding loudspeaker takes one step to each sample it plays. */
    @Test
    void aLoudspeakerIsSteppedFromSampleToSample() {
        Board b = alone(Kind.SPEAKER, 8, 0);
        int steps = 0, samples = 0;
        for (int i = 0; i < 40; i++) {
            b.setSupplyVoltage(i % 2 == 0 ? 1 : 0);
            int took = b.circuit().advance(0.05, Long.MAX_VALUE).steps();
            float[] played = b.takeAudio(0);
            if (i >= 20) {
                steps += took;
                samples += played.length;
            }
        }
        assertEquals(20 * 0.05 * Audio.RATE, samples, 1);
        assertTrue(steps < 1.25 * samples, steps + " steps for " + samples + " samples");
    }

    /** A sound three times as loud leaves the shipped intercom's speaker three times as loud: a footstep doesn't drive its amplifier into its supply. */
    @Test
    void theIntercomDoesNotClip() throws IOException {
        double quiet = loudest(0.03), loud = loudest(0.09);
        assertTrue(quiet > 0.01, "plays " + quiet);
        assertEquals(3, loud / quiet, 0.4); // (the output pair passes a little less of what is small)
    }

    /** The peak of what the intercom plays of a tone of {@code volts} on its wire. */
    private static double loudest(double volts) throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/intercom_station.pcb")).trim());
        Board b = new Board(d);
        b.setSupplyVoltage(12);
        int hear = pin(d, "HEAR"), speaker = 0;
        while (d.parts().get(speaker).kind() != Kind.SPEAKER) {
            speaker++;
        }
        for (int i = 0; i < 40; i++) {
            b.circuit().advance(0.05, Long.MAX_VALUE);
        }
        b.takeAudio(speaker);
        double most = 0;
        for (int i = 0; i < 800; i++) {
            b.setPinDrive(hear, volts * Math.sin(2 * Math.PI * 400 * i / Audio.RATE), 100);
            b.circuit().advance(1.0 / Audio.RATE, Long.MAX_VALUE);
        }
        for (float x : b.takeAudio(speaker)) {
            most = Math.max(most, Math.abs(x));
        }
        return most;
    }

    /** Someone talking into the intercom, and it playing what comes in: less than a step to a sample. */
    @Test
    void anAmplifierFollowsSpeechInFewSteps() throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/intercom_station.pcb")).trim());
        Board b = new Board(d);
        b.setSupplyVoltage(12);
        for (int i = 0; i < 40; i++) {
            b.circuit().advance(0.05, Long.MAX_VALUE);
        }
        int steps = 0;
        double loudest = 0;
        for (int i = 0; i < 20; i++) {
            b.hearSound(0.3 * Math.pow(0.7, i % 5), 440);
            steps += b.circuit().advance(0.05, Long.MAX_VALUE).steps();
            loudest = Math.max(loudest, Math.abs(b.pinVoltage(pin(d, "SAY"))));
        }
        assertTrue(loudest > 0.05, "says " + loudest + " V");
        assertTrue(steps < 20 * 400, steps + " steps for a second");
    }

    /** The colour organ's filters pick a low note out as strongly as their parts do, not weaker for the length of the steps. */
    @Test
    void aFilterRingsAsItsPartsLetIt() throws IOException {
        double coarse = lowLamp(0.05), fine = lowLamp(1e-5);
        assertTrue(fine > 5, "a lamp at " + fine + " V");
        assertEquals(fine, coarse, 0.05 * fine);
    }

    /** What the organ's low lamp gets at most from two low notes, solved {@code stretch} seconds at a time. */
    private static double lowLamp(double stretch) throws IOException {
        Board b = organ(0.01);
        int low = pin(b.design(), "LOW");
        b.setPinDrive(low, 0, 14.4);
        b.circuit().advance(2, Long.MAX_VALUE);
        b.hearSound(0.095, 200);
        b.hearSound(0.111, 224.5);
        double[] most = {0};
        b.circuit().addStepListener((t, dt) -> most[0] = Math.max(most[0], b.pinVoltage(low)));
        for (int i = 0; i < Math.round(0.2 / stretch); i++) {
            b.circuit().advance(stretch, Long.MAX_VALUE);
        }
        return most[0];
    }

    /** Nor does it take more steps than sound does behind too weak a supply. */
    @Test
    void theOrganOnAWeakSupplyDoesNotCrawl() throws IOException {
        Board b = organ(900);
        int steps = 0;
        for (int i = 0; i < 20; i++) {
            b.hearSound(0.3, 370);
            steps += b.circuit().advance(0.05, Long.MAX_VALUE).steps();
        }
        assertTrue(steps < 20 * 800, steps + " steps for a second");
    }

    /** The organ's ear on 15 V behind {@code ohms}. */
    private static Board organ(double ohms) throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/organ_ear.pcb")).trim());
        Board b = new Board(d);
        b.openAllPins();
        b.setPinDrive(pin(d, "VCC"), 15, ohms);
        return b;
    }

    private static int pin(BoardDesign d, String label) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (label.equals(d.pins().get(i).name())) {
                return i;
            }
        }
        throw new AssertionError("no pin " + label);
    }

    /** A loudspeaker coil switched on and off, its steps judged by nothing but its current: that is as it should be. */
    @Test
    void aCoilIsFollowedByItsCurrent() {
        assertEquals(0, worst(1e-3), 0.02);
    }

    /** The largest error of the current, amps, over a few milliseconds of 5 V on and off across 8 ohms and 0.4 mH. */
    private static double worst(double tolerance) {
        double ohms = 8, henries = 4e-4, volts = 5, stretch = 5e-4;
        Circuit c = new Circuit();
        int a = c.addNode(), b = c.addNode();
        VoltageSource s = c.add(new VoltageSource(Circuit.GROUND, a, 0));
        c.add(new Resistor(a, b, ohms));
        Inductor coil = c.add(new Inductor(b, Circuit.GROUND, henries));
        c.setCoilTolerance(tolerance);
        double exact = 0, worst = 0;
        for (int i = 0; i < 20; i++) {
            double on = i % 2 == 0 ? volts : 0;
            s.setVoltage(on);
            for (int k = 0; k < 5; k++) {
                c.advance(stretch / 5, Long.MAX_VALUE);
                exact = on / ohms + (exact - on / ohms) * Math.exp(-ohms / henries * stretch / 5);
                worst = Math.max(worst, Math.abs(coil.current() - exact));
            }
        }
        return worst;
    }
}
