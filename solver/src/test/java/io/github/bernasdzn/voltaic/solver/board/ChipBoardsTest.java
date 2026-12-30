/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

/** The ready-made boards with a microcontroller, docs/layouts/chip (drawn by tools/pcb/chip_layouts.py): each does what it is for. */
class ChipBoardsTest {
    private static final Path DIR = Path.of("..", "docs", "layouts", "chip");
    private static final double TICK = 0.05, SIXTEENTH = 1 / 16.0;

    private Board b;
    private double loudest;

    private void load(String name) throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(DIR.resolve(name + ".pcb")).trim());
        b = new Board(d);
        assertTrue(b.runnable(), name + ": " + b.problems());
        BoardDesign.Part chip = d.parts().stream().filter(p -> p.kind() == Kind.MICROCONTROLLER).findFirst().orElseThrow();
        assertEquals(ChipProgram.example(name), ChipProgram.unpack(chip.text()), "run tools/pcb/chip_layouts.py again");
        b.setSupplyVoltage(12);
        run(0.2);
    }

    private void run(double seconds) {
        for (double t = 0; t < seconds - 1e-9; t += TICK) {
            b.circuit().advance(TICK, Long.MAX_VALUE);
            for (int i = 0; i < b.design().parts().size(); i++) {
                assertFalse(b.partFailed(i), "burnt out: " + b.design().parts().get(i));
                if (b.design().parts().get(i).kind() == Kind.SPEAKER) {
                    loudest = Math.max(loudest, Math.abs(b.partCurrent(i)));
                }
            }
        }
    }

    private void until(double most, String what, BooleanSupplier is) {
        for (double t = 0; t < most; t += TICK) {
            if (is.getAsBoolean()) {
                return;
            }
            run(TICK);
        }
        throw new AssertionError(what + ", but the lamps are " + lamps());
    }

    /** The board's parts of a kind, from the left, and from the top where two are one above the other. */
    private List<Integer> all(Kind kind) {
        List<Integer> of = new ArrayList<>();
        var parts = b.design().parts();
        for (int i = 0; i < parts.size(); i++) {
            if (parts.get(i).kind() == kind) {
                of.add(i);
            }
        }
        of.sort((p, q) -> parts.get(p).x() != parts.get(q).x() ? parts.get(p).x() - parts.get(q).x() : parts.get(p).y() - parts.get(q).y());
        return of;
    }

    /** A bit for each LED, the first one's lowest. */
    private int lamps() {
        int on = 0, i = 0;
        for (int p : all(Kind.LED)) {
            double amps = b.partCurrent(p);
            assertTrue(amps < 1e-4 || amps > 0.004 && amps < 0.02, "amps of an LED: " + amps);
            on |= (amps > 0.002 ? 1 : 0) << i++;
        }
        return on;
    }

    private void press(int button, boolean down) {
        b.setControl(all(Kind.BUTTON).get(button), down ? 1 : 0);
    }

    @Test
    void theLightBlinks() throws IOException {
        load("blink");
        int turned = 0;
        for (int i = 0, was = lamps(); i < 80; i++) {
            run(TICK);
            turned += was == lamps() ? 0 : 1;
            was = lamps();
        }
        assertTrue(turned >= 7 && turned <= 9, "twice a second, but it turned " + turned + " times in four");
    }

    @Test
    void theNightLightLightsAtNight() throws IOException {
        load("night_light");
        for (double[] lux : new double[][] {{300, 0}, {1, 1}, {10_000, 0}, {0.3, 1}, {300, 0}}) {
            b.setSurroundings(new Surroundings(20, lux[0], 0));
            until(8, lux[0] + " lux", () -> lamps() == (int) lux[1]);
            run(1);
            assertEquals((int) lux[1], lamps());
        }
    }

    @Test
    void theTrafficLightLetsPeopleCross() throws IOException {
        load("traffic_light");
        run(4);
        assertEquals(0b100, lamps(), "green");
        press(0, true);
        until(0.3, "amber", () -> lamps() == 0b010);
        press(0, false);
        run(0.8);
        assertEquals(0b010, lamps());
        until(0.4, "red", () -> lamps() == 0b001);
        run(4);
        assertEquals(0b001, lamps());
        assertTrue(loudest > 0.005);
        until(2, "red and amber", () -> lamps() == 0b011);
        until(1.3, "green", () -> lamps() == 0b100);
    }

    @Test
    void theDoorbellRings() throws IOException {
        load("doorbell");
        run(1);
        assertEquals(0, loudest, 1e-4, "quiet until somebody comes");
        press(0, true);
        run(0.2);
        press(0, false);
        assertTrue(loudest > 0.005, "A: " + loudest);
        run(40 * SIXTEENTH);
        loudest = 0;
        run(0.5);
        assertTrue(loudest < 0.001, "it comes to an end: " + loudest);
    }

    @Test
    void theDiceFallOnEverySide() throws IOException {
        load("dice");
        int seen = 0;
        // as they lie on the board: the left column from the top, the middle one, the right column
        List<Integer> faces = List.of(0, 0b0001000, 0b1000001, 0b1001001, 0b1010101, 0b1011101, 0b1110111);
        for (int i = 0; i < 40 && seen != 0b1111110; i++) {
            press(0, true);
            run(0.2);
            press(0, false);
            run(2.2);
            int face = faces.indexOf(lamps());
            assertTrue(face > 0, "no side of a die: " + Integer.toBinaryString(lamps()));
            seen |= 1 << face;
        }
        assertEquals(0b1111110, seen);
    }

    @Test
    void theLockOpensForTheRightKeys() throws IOException {
        load("lock");
        // (the keys stand on pins 2, 3 and 4 from the left)
        for (int[] keys : new int[][] {{0, 2, 2, 1}, {0, 2, 1, 1}, {0, 2, 2, 1}}) {
            for (int k : keys) {
                press(k, true);
                run(0.2);
                press(k, false);
                run(0.2);
            }
            boolean right = keys[2] == 2;
            assertEquals(right ? 1 : 0, lamps());
            run(4);
            assertEquals(right ? 1 : 0, lamps());
            run(1.5);
            assertEquals(0, lamps());
        }
    }
}
