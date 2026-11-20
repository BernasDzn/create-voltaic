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

import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.createmod.catnip.nbt.NBTProcessors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Copying wired blocks the way a Create schematic does: a board with its card, a supply
 * and the wires between them are captured into a structure template and printed again
 * elsewhere block by block through Create's own schematic placement, as the creative
 * schematic "Print" does. The copy must run on its own: same card, same wires.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SchematicGameTests {
    private SchematicGameTests() {}

    @GameTest(template = "bench", timeoutTicks = 200)
    public static void schematicCopiesBoardsAndWires(GameTestHelper h) {
        if (RadioGameTests.skip(h, "schematicCopiesBoardsAndWires")) {
            return;
        }
        BoardDesign design = logicLayout("not_gate.pcb");
        BlockPos boardRel = new BlockPos(1, 1, 2), srcRel = new BlockPos(2, 1, 4);
        h.setBlock(boardRel, VoltaicBlocks.CIRCUIT_BOARD.getDefaultState());
        BlockPos board = h.absolutePos(boardRel), src = h.absolutePos(srcRel);
        ((CircuitBoardBlockEntity) h.getLevel().getBlockEntity(board)).setCard(CircuitCardItem.make(design));
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(src);
        CompoundTag st = s.settings().copy();
        st.putDouble("voltage", 5);
        s.applySettings(st);
        int vcc = pin(design, BoardDesign.PinKind.VCC), gnd = pin(design, BoardDesign.PinKind.GND);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.connect(src, 0, board, vcc, Wire.Gauge.LIGHT, 3);
        grid.connect(src, 1, board, gnd, Wire.Gauge.LIGHT, 3);
        Vec3i shift = new Vec3i(4, 0, 0);
        h.runAfterDelay(20, () -> {
            // the schematic and quill: capture the blocks with their data
            StructureTemplate t = new StructureTemplate();
            BlockPos from = h.absolutePos(new BlockPos(1, 1, 1));
            t.fillFromWorld(h.getLevel(), from, new Vec3i(3, 1, 4), false, Blocks.STRUCTURE_VOID);
            // print it: each block placed with its processed data, as Create's printer does
            List<StructureTemplate.StructureBlockInfo> infos = new ArrayList<>();
            infos.addAll(t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), VoltaicBlocks.CIRCUIT_BOARD.get()));
            infos.addAll(t.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), VoltaicBlocks.CREATIVE_DC_SOURCE.get()));
            for (var info : infos) {
                if (info.state().isAir() || info.nbt() == null) {
                    continue;
                }
                BlockPos at = from.offset(shift).offset(info.pos());
                CompoundTag data = info.nbt();
                if (info.state().getBlock() instanceof EntityBlock eb) {
                    BlockEntity fresh = eb.newBlockEntity(at, info.state());
                    data = NBTProcessors.process(info.state(), fresh, data, false);
                }
                BlockHelper.placeSchematicBlock(h.getLevel(), info.state(), at, ItemStack.EMPTY, data);
            }
        });
        h.runAfterDelay(80, () -> {
            BlockPos board2 = board.offset(shift), src2 = src.offset(shift);
            var be = (CircuitBoardBlockEntity) h.getLevel().getBlockEntity(board2);
            h.assertTrue(be != null && be.design() != null && be.design().encode().equals(design.encode()),
                "the copied board carries the card");
            List<CableLink> wires = grid.cablesAt(board2);
            System.out.println("[schematic-test] copied board wires: " + wires.size() + ", original "
                + grid.cablesAt(board).size());
            h.assertTrue(wires.size() == 2, "both wires copied, got " + wires.size());
            h.assertTrue(grid.findCable(src2, 0, board2, vcc) != null, "+ to VCC");
            h.assertTrue(grid.findCable(src2, 1, board2, gnd) != null, "- to GND");
            h.assertTrue(grid.cablesAt(board).size() == 2, "the original keeps its wires");
            BoardDevice d = grid.device(board2) instanceof BoardDevice bd ? bd : null;
            h.assertTrue(d != null, "copied board has its device");
            double v = d.pinVoltage(vcc) - d.pinVoltage(gnd);
            System.out.println(String.format(Locale.ROOT, "[schematic-test] copied board VCC %.3f V", v));
            h.assertTrue(v > 4.5 && v < 5.5, "copied board is powered: " + v);
            h.succeed();
        });
    }

    /** A layout from docs/layouts/logic (beside the radio layouts the tests are pointed at). */
    static BoardDesign logicLayout(String file) {
        java.nio.file.Path dir = java.nio.file.Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio"))
            .resolveSibling("logic");
        try {
            return BoardDesign.decode(java.nio.file.Files.readString(dir.resolve(file)).trim());
        } catch (java.io.IOException e) {
            throw new IllegalStateException("can't read layout " + file + " in " + dir, e);
        }
    }

    static int pin(BoardDesign d, BoardDesign.PinKind kind) {
        for (int i = 0; i < d.pins().size(); i++) {
            if (d.pins().get(i).kind() == kind) {
                return i;
            }
        }
        return -1;
    }
}
