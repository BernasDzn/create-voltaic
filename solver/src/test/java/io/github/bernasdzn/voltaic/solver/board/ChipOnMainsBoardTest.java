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

import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import org.junit.jupiter.api.Test;

/** A chip on a board drawn for the mains, on a low supply of its own. */
class ChipOnMainsBoardTest {
    /** A timer on 12 V that flashes a 120 V lamp through an IGBT. */
    private static final String FLASHER = "VB2|120.0|Beacon flasher|2|U555,10,3,1,0.0;R,12,4,3,10000.0;R,11,4,1,68000.0;EL,6,4,3,2.2e-05;C,10,7,2,1e-08;R,4,6,3,1000.0;TV,4,7,0,15.0;R,4,8,0,100000.0;IG,3,9,2,5.0;E,4,4,0,3.0;R,3,4,1,1000.0;LA,5,6,0,1.6,0,BEAT;W,2,3,0,0.0;W,2,3,1,0.0;W,2,4,1,0.0;W,2,5,1,0.0;W,2,6,0,0.0;W,3,3,0,0.0;W,3,4,0,0.0;W,3,5,0,0.0;W,3,6,1,0.0;W,3,7,1,0.0;W,3,10,1,0.0;W,4,3,0,0.0;W,4,5,0,0.0;W,4,6,1,0.0;W,4,7,1,0.0;W,4,8,1,0.0;W,5,3,0,0.0;W,5,3,1,0.0;W,5,5,0,0.0;W,5,7,0,0.0;W,5,7,1,0.0;W,6,3,0,0.0;W,6,4,0,0.0;W,6,5,0,0.0;W,6,7,0,0.0;W,7,4,0,0.0;W,7,7,0,0.0;W,8,4,0,0.0;W,8,7,0,0.0;W,9,4,1,0.0;W,9,5,0,0.0;W,10,3,0,0.0;W,10,4,0,0.0;W,10,5,0,0.0;W,10,6,1,0.0;W,11,3,0,0.0;W,11,4,0,0.0;W,5,4,1,0.0,1;W,5,5,1,0.0,1;W,5,6,1,0.0,1;W,7,6,0,0.0,1;W,8,3,0,0.0,1;W,8,3,1,0.0,1;W,8,4,1,0.0,1;W,8,5,1,0.0,1;W,9,3,0,0.0,1|O,1,3,11,0.0,LAMP;V,1,11,3,12.0,VCC;G,1,8,7,0.0,GND";

    @Test
    void aBoardWithNothingWiredToItStaysWhole() {
        ElectricalGrid grid = new ElectricalGrid();
        BoardHost host = new BoardHost(grid);
        BoardDevice board = new BoardDevice(1, BoardDesign.decode(FLASHER), false);
        grid.addDevice(board);
        for (int tick = 0; tick < 5; tick++) {
            host.tick(0.05);
            for (int i = 0; i < board.design().parts().size(); i++) {
                assertFalse(board.partFailed(i), board.design().parts().get(i).kind() + " failed in tick " + tick);
            }
        }
    }
}
