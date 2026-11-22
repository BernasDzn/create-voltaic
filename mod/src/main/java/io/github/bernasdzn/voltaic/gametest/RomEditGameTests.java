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
package io.github.bernasdzn.voltaic.gametest;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RomEditGameTests {
    private RomEditGameTests() {}

    /**
     * The Voltaic-4 program memory board on 5 V with its address pins held at 0: it reads
     * word 0 of its program (0x60). The creative ROM editor writes A5 there; the board is
     * rebuilt from the new bytes and reads A5, its wires still on. Waits on conditions only.
     */
    @GameTest(template = "bench", timeoutTicks = 400)
    public static void romEditRebuildsTheBoard(GameTestHelper h) {
        if (RadioGameTests.skip(h, "romEditRebuildsTheBoard")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos rom = ComputerGameTests.board(h, new BlockPos(3, 1, 2), "program_memory.pcb");
        BlockPos supply = ComputerGameTests.source(h, grid, new BlockPos(1, 1, 5), false,
            s -> s.putDouble("voltage", 5));
        ComputerGameTests.Wiring w = new ComputerGameTests.Wiring(h, grid);
        w.wire(supply, 0, rom, BoardDesign.PinKind.VCC, 1);
        w.wire(supply, 1, rom, BoardDesign.PinKind.GND, 1);
        for (int i = 1; i <= 4; i++) {
            w.wire(supply, 1, rom, BoardDesign.PinKind.IN, i);
        }
        CircuitBoardBlockEntity be = (CircuitBoardBlockEntity) h.getLevel().getBlockEntity(rom);
        List<Integer> roms = be.romParts();
        h.assertTrue(roms.size() == 1, "one PROM on the board: " + roms);

        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(ComputerGameTests.word(grid, rom, 8) == 0x60,
                "reads word 0 as made: " + ComputerGameTests.pins(grid, rom)))
            .thenExecute(() -> {
                h.assertTrue(be.writeRoms(Map.of(roms.get(0), "A5 00 11")), "the write changes the program");
                h.assertTrue(!be.writeRoms(Map.of(roms.get(0), "a50011")), "the same bytes again change nothing");
                BoardDesign.Part p = be.design().parts().get(roms.get(0));
                h.assertTrue(p.text().equals("A5001100000000000000000000000000"), "card holds " + p.text());
                h.assertTrue(grid.device(rom) instanceof BoardDevice d
                    && d.design().parts().get(roms.get(0)).text().equals(p.text()), "device rebuilt from the card");
                h.assertTrue(grid.findCable(supply, 0, rom, ComputerGameTests.pin(be.design(),
                    BoardDesign.PinKind.VCC, 1)) != null, "the wires stay on");
            })
            .thenWaitUntil(() -> h.assertTrue(ComputerGameTests.word(grid, rom, 8) == 0xA5,
                "reads the new word 0: " + ComputerGameTests.pins(grid, rom)))
            .thenExecute(() -> RadioGameTests.log(h, "ROM edit: board reads A5 after the write"))
            .thenSucceed();
    }
}
