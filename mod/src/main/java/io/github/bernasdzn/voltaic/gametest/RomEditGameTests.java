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
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.board.ChipProgram;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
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

    /**
     * A blinking light's board on 12 V. Another program goes into its chip, the board starts again with it, and it is there
     * still when the board is loaded again. Its numbers can be read meanwhile.
     */
    @GameTest(template = "bench", timeoutTicks = 600)
    public static void aChipTakesAnotherProgram(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aChipTakesAnotherProgram")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos pos = ComputerGameTests.board(h, new BlockPos(3, 1, 2), "../chip/blink.pcb");
        BlockPos supply = ComputerGameTests.source(h, grid, new BlockPos(1, 1, 5), false, s -> s.putDouble("voltage", 12));
        ComputerGameTests.Wiring w = new ComputerGameTests.Wiring(h, grid);
        w.wire(supply, 0, pos, BoardDesign.PinKind.VCC, 1);
        w.wire(supply, 1, pos, BoardDesign.PinKind.GND, 1);
        CircuitBoardBlockEntity be = (CircuitBoardBlockEntity) h.getLevel().getBlockEntity(pos);
        int chip = 0;
        while (be.design().parts().get(chip).kind() != BoardDesign.Kind.MICROCONTROLLER) {
            chip++;
        }
        int at = chip;
        int out = ComputerGameTests.pin(be.design(), BoardDesign.PinKind.OUT, 1);
        String source = "N = 5\nDO\n  N = N + 1\n  PIN(7) = N > 20\n  WAIT 1\nLOOP";
        int n = ChipProgram.of(source).names().get(0).at();
        boolean[] seen = new boolean[2];
        h.startSequence()
            .thenWaitUntil(() -> {
                double v = grid.device(pos) instanceof BoardDevice d ? d.board().pinVoltage(out) : -1;
                seen[0] |= v > 10;
                seen[1] |= seen[0] && v < 1;
                h.assertTrue(seen[1], "it blinks: " + v);
            })
            .thenExecute(() -> {
                h.assertTrue(!be.burnChip(at + 1, "") && be.chipState(at + 1) == null, "only a microcontroller takes a program");
                h.assertTrue(be.burnChip(at, ChipProgram.pack(source)), "the chip takes it");
                h.assertTrue(!be.burnChip(at, ChipProgram.pack(source)), "the same again changes nothing");
                h.assertTrue(grid.findCable(supply, 0, pos, ComputerGameTests.pin(be.design(),
                    BoardDesign.PinKind.VCC, 1)) != null, "the wires stay on");
            })
            .thenWaitUntil(() -> {
                Board.ChipState state = be.chipState(at);
                h.assertTrue(state != null && state.at() >= 0 && state.memory()[n] > 20, "it counts: " + (state == null ? null : state.memory()[n]));
                h.assertTrue(grid.device(pos) instanceof BoardDevice d && d.board().pinVoltage(out) > 10, "and lights up at 20");
            })
            .thenExecute(() -> {
                CompoundTag tag = be.saveWithFullMetadata(h.getLevel().registryAccess());
                be.loadWithComponents(tag, h.getLevel().registryAccess());
                h.assertTrue(ChipProgram.unpack(be.design().parts().get(at).text()).equals(source), "the program is saved with the board");
            })
            .thenSucceed();
    }
}
