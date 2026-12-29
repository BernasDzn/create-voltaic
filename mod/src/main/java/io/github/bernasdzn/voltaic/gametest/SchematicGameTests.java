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

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.content.board.fab.BoardQuality;
import io.github.bernasdzn.voltaic.content.board.fab.TestReport;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import java.util.List;
import java.util.Locale;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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
        TestCleanup.removeOnFinish(h, board);
        ((CircuitBoardBlockEntity) h.getLevel().getBlockEntity(board)).setCard(CircuitCardItem.make(design));
        // the cannon takes a card that came out of the line, whatever it is called, but no burnt one and no other board
        ItemRequirement.StackRequirement wanted = ItemRequirement.of(h.getLevel().getBlockState(board),
            h.getLevel().getBlockEntity(board)).getRequiredItems().get(0);
        BoardDesign renamed = design.copy();
        renamed.setName("From the line");
        ItemStack made = CircuitCardItem.make(renamed);
        made.set(VoltaicDataComponents.QUALITY.get(), BoardQuality.PERFECT);
        made.set(VoltaicDataComponents.TEST_REPORT.get(), new TestReport(0, 0, 0));
        h.assertTrue(wanted.matches(made), "the cannon takes a card from the line");
        ItemStack burnt = made.copy(), faulty = made.copy();
        burnt.set(VoltaicDataComponents.BURNT.get(), true);
        faulty.set(VoltaicDataComponents.TEST_REPORT.get(), new TestReport(1, 0, 0));
        h.assertTrue(!wanted.matches(burnt) && !wanted.matches(faulty), "but no broken one");
        h.assertTrue(!wanted.matches(CircuitCardItem.make(logicLayout("and_gate.pcb"))), "and no other board");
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
        // settings only their devices know: a breaker's rating, a dynamo's rheostat
        BlockPos cbRel = new BlockPos(3, 1, 2), dynRel = new BlockPos(3, 1, 4);
        h.setBlock(cbRel, VoltaicBlocks.CIRCUIT_BREAKER.getDefaultState());
        h.setBlock(dynRel, VoltaicBlocks.DYNAMO.getDefaultState());
        BlockPos cb = h.absolutePos(cbRel), dyn = h.absolutePos(dynRel);
        grid.ensureDevice(cb, h.getLevel().getBlockState(cb));
        grid.ensureDevice(dyn, h.getLevel().getBlockState(dyn));
        grid.replaceDevice(new BreakerDevice(cb.asLong(), 20, false));
        ((WoundDcMachineDevice) grid.device(dyn)).setRheostat(0.8);
        Vec3i shift = new Vec3i(4, 0, 0);
        h.runAfterDelay(20, () -> {
            // the schematic and quill: capture the blocks with their data
            StructureTemplate t = new StructureTemplate();
            BlockPos from = h.absolutePos(new BlockPos(1, 1, 1));
            t.fillFromWorld(h.getLevel(), from, new Vec3i(3, 1, 4), false, Blocks.STRUCTURE_VOID);
            // print it as Create does (schematicannon and creative print alike): the template
            // goes into a schematic level, and each block is placed with what Create lets
            // through of its data (prepareBlockEntityData), only if it has an item to cost
            SchematicLevel schem = new SchematicLevel(from.offset(shift), h.getLevel());
            t.placeInWorld(schem, from.offset(shift), from.offset(shift), new StructurePlaceSettings(), schem.getRandom(), 2);
            for (BlockPos at : BlockPos.betweenClosed(from.offset(shift), from.offset(shift).offset(2, 0, 3))) {
                BlockState state = schem.getBlockState(at);
                if (state.isAir() || state.is(Blocks.STRUCTURE_VOID)) {
                    continue;
                }
                BlockEntity be = schem.getBlockEntity(at);
                ItemRequirement req = ItemRequirement.of(state, be);
                h.assertTrue(!req.isInvalid(), "the cannon can print " + state.getBlock());
                CompoundTag data = BlockHelper.prepareBlockEntityData(h.getLevel(), state, be);
                BlockHelper.placeSchematicBlock(h.getLevel(), state, at.immutable(), ItemStack.EMPTY, data);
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
            var s2 = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(src2);
            h.assertTrue(s2 != null && Math.abs(s2.settings().getDouble("voltage") - 5) < 1e-9,
                "the copied supply keeps its voltage: " + (s2 == null ? null : s2.settings()));
            h.assertTrue(grid.device(cb.offset(shift)) instanceof BreakerDevice b && b.rating() == 20,
                "the copied breaker keeps its rating");
            h.assertTrue(grid.device(dyn.offset(shift)) instanceof WoundDcMachineDevice m && m.rheostat() == 0.8,
                "the copied dynamo keeps its rheostat");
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
