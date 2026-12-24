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

import org.junit.jupiter.api.Test;

/**
 * An electrolytic running down through a resistor into a Schmitt inverter, on a board that
 * otherwise sits still: its voltage has to follow e^(-t/RC) all the way, however little it
 * moves in a step.
 */
class SlowTimerTest {
    @Test
    void anElectrolyticRunsDownAtItsOwnRateBesideRestingLogic() {
        Board b = new Board(BoardDesign.decode("VB2|5.0|Off delay|1|D,5,9,0,0.0;EL,7,8,0,9.999999999999999e-06;R,7,7,0,330000.0;U4014,12,6,2,0.0;W,4,9,0"
            + ",0.0;W,5,6,0,0.0;W,6,3,1,0.0;W,6,4,0,0.0;W,6,8,0,0.0;W,6,8,1,0.0;W,7,4,0,0.0;W,7,6,1,0.0;W,7,7,1,0.0;W,8"
            + ",3,1,0.0;W,8,4,0,0.0;W,8,7,0,0.0;W,8,7,1,0.0;W,9,4,0,0.0;W,9,4,1,0.0;W,9,5,1,0.0;W,9,6,1,0.0;W,9,7,0,0.0"
            + ";W,10,3,1,0.0;W,10,4,0,0.0;W,10,7,0,0.0;W,11,4,0,0.0;W,11,6,1,0.0;W,12,3,1,0.0;W,12,6,0,0.0|I,1,4,9,0.0,"
            + "IN;O,1,6,8,0.0,CAP;O,2,5,6,0.0,OUT;V,1,13,6,0.0,VCC;G,1,9,7,0.0,GND"));
        assertEquals("", String.join("; ", b.problems().stream().map(Object::toString).toList()));
        b.setInput(3, 5); // VCC
        b.setInput(0, 5);
        b.circuit().advance(0.5, Long.MAX_VALUE);
        b.setInput(0, 0);
        b.circuit().advance(0.05, Long.MAX_VALUE);
        double start = b.pinVoltage(1);
        for (int tick = 1; tick <= 120; tick++) {
            b.circuit().advance(0.05, Long.MAX_VALUE);
            assertEquals(start * Math.exp(-tick * 0.05 / 3.3), b.pinVoltage(1), 0.12, "after " + tick * 0.05 + " s");
        }
    }
}
