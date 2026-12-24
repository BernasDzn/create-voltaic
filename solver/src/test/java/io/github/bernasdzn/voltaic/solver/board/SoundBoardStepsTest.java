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
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** How boards with a loudspeaker are stepped. */
class SoundBoardStepsTest {
    /** The intercom's amplifier behind too weak a supply, as while a battery is being wired up, takes no more than sound does. */
    @Test
    void anAmplifierOnAWeakSupplyDoesNotCrawl() throws IOException {
        BoardDesign d = BoardDesign.decode(Files.readString(Path.of("../docs/layouts/machines/intercom_station.pcb")).trim());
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
