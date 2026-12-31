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

import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.saw.SawBlock;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicFluids;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.CustomChipItem;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.content.board.DraftingTableBlockEntity;
import io.github.bernasdzn.voltaic.content.board.fab.AssemblyBenchBlockEntity;
import io.github.bernasdzn.voltaic.content.board.fab.BoardSlots;
import io.github.bernasdzn.voltaic.content.board.fab.CncRouterBlockEntity;
import io.github.bernasdzn.voltaic.content.board.fab.UvExposureBlockEntity;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A chip of the player's own, from the drafting table through every machine of the line onto a board. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OwnChipGameTests {
    private OwnChipGameTests() {}

    private static BoardDesign sheet(String name) {
        Path file = Path.of(System.getProperty("voltaic.layouts", "docs/layouts/radio")).resolveSibling("dies").resolve(name + ".pcb");
        try {
            return BoardDesign.decode(Files.readString(file).trim());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void clear(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 5, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
    }

    /** What comes out of a basin, over a blaze burner that is alight, by the recipe {@code id}. */
    private static ItemStack basin(GameTestHelper h, String id, Item out, List<ItemStack> in, Fluid... fluids) {
        BlockPos at = new BlockPos(3, 3, 6);
        h.setBlock(at, Blocks.AIR.defaultBlockState());
        h.setBlock(at.below(), AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.KINDLED));
        h.setBlock(at, AllBlocks.BASIN.getDefaultState());
        BasinBlockEntity basin = h.getBlockEntity(at);
        for (int i = 0; i < in.size(); i++) {
            basin.getInputInventory().insertItem(i, in.get(i).copy(), false);
        }
        for (Fluid f : fluids) {
            basin.getTanks().getFirst().getCapability().fill(new FluidStack(f, 50), FluidAction.EXECUTE);
        }
        Recipe<?> recipe = h.getLevel().getRecipeManager().byKey(Voltaic.asResource(id)).orElseThrow().value();
        h.assertTrue(BasinRecipe.match(basin, recipe) && BasinRecipe.apply(basin, recipe), id + " runs");
        for (int i = 0; i < basin.getOutputInventory().getSlots(); i++) {
            if (basin.getOutputInventory().getStackInSlot(i).is(out)) {
                return basin.getOutputInventory().getStackInSlot(i).copy();
            }
        }
        h.fail(id + " gave nothing");
        return ItemStack.EMPTY;
    }

    private static BlockPos volts(GameTestHelper h, BlockPos rel, double volts) {
        h.setBlock(rel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        CreativeSourceBlockEntity be = h.getBlockEntity(rel);
        CompoundTag s = be.settings();
        s.putDouble("voltage", volts);
        be.applySettings(s);
        return h.absolutePos(rel);
    }

    /** The table keeps a sheet of each sort, and plots a mask of the chip for one film. */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void theDraftingTableHasASheetForAChip(GameTestHelper h) {
        if (RadioGameTests.skip(h, "theDraftingTableHasASheetForAChip")) {
            return;
        }
        clear(h);
        BlockPos at = new BlockPos(3, 2, 3);
        h.setBlock(at, VoltaicBlocks.DRAFTING_TABLE.getDefaultState());
        DraftingTableBlockEntity table = h.getBlockEntity(at);
        BoardDesign board = new BoardDesign();
        board.addPart(new BoardDesign.Part(BoardDesign.Kind.RESISTOR, 3, 3, 0, 330));
        BoardDesign die = sheet("counter");
        table.setDesign(board.encode());
        table.setDesign(die.encode());
        h.assertTrue(table.design().equals(die.encode()) && table.other().equals(board.encode()), "the board lies under the chip");
        FakePlayer player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "drafter"));
        player.getInventory().add(new ItemStack(VoltaicItems.ACETATE_FILM.get(), die.layers()));
        player.getInventory().add(new ItemStack(Items.INK_SAC));
        table.print(player);
        ItemStack mask = ItemStack.EMPTY;
        for (ItemStack s : player.getInventory().items) {
            mask = s.is(VoltaicItems.PHOTOMASK.get()) ? s : mask;
        }
        h.assertTrue(!mask.isEmpty() && die.encode().equals(DesignItem.design(mask).encode()), "a mask of the chip");
        h.assertTrue(player.getInventory().countItem(VoltaicItems.ACETATE_FILM.get()) == 0, "for its films");
        table.setDesign(board.encode());
        h.assertTrue(table.design().equals(board.encode()) && table.other().equals(die.encode()), "and the chip under the board");
        h.succeed();
    }

    /** Sand to silicon to wafers, a wafer through the light, the baths and the saw, and its chip onto a board. */
    @GameTest(template = "bench", timeoutTicks = 4000)
    public static void aChipOfOnesOwnIsMade(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aChipOfOnesOwnIsMade")) {
            return;
        }
        clear(h);
        BoardDesign die = sheet("counter");
        ChipDesign chip = ChipDesign.sheet(die);
        ItemStack boule = basin(h, "chip/silicon_boule", VoltaicItems.SILICON_BOULE.get(),
            List.of(new ItemStack(VoltaicItems.RAW_SILICON.get(), 4), new ItemStack(Items.REDSTONE)));
        h.assertTrue(boule.getCount() == 1, "a boule");
        ItemStack coated = basin(h, "chip/coating", VoltaicItems.COATED_WAFER.get(),
            List.of(new ItemStack(VoltaicItems.SILICON_WAFER.get()), new ItemStack(VoltaicItems.PHOTORESIST_ROLL.get())));

        BlockPos uvRel = new BlockPos(5, 2, 2), sawRel = new BlockPos(2, 3, 4), routerRel = new BlockPos(6, 2, 6);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos src = volts(h, new BlockPos(2, 2, 2), 120), uvAt = h.absolutePos(uvRel);
        h.setBlock(uvRel, VoltaicBlocks.UV_EXPOSURE_UNIT.getDefaultState());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(uvAt, h.getLevel().getBlockState(uvAt));
        grid.connect(src, 0, uvAt, 0, Wire.Gauge.HEAVY, 4);
        grid.connect(src, 1, uvAt, 1, Wire.Gauge.HEAVY, 4);
        BoardSlots uv = ((UvExposureBlockEntity) h.getBlockEntity(uvRel)).slots();
        uv.setStackInSlot(BoardSlots.AUX, DesignItem.withDesign(new ItemStack(VoltaicItems.PHOTOMASK.get()), die));
        h.assertTrue(uv.isItemValid(BoardSlots.BOARD, coated), "the light takes a coated wafer");
        uv.setStackInSlot(BoardSlots.BOARD, coated);

        h.setBlock(routerRel, VoltaicBlocks.CNC_ROUTER.getDefaultState());
        CncRouterBlockEntity router = h.getBlockEntity(routerRel);
        router.slots().setStackInSlot(BoardSlots.AUX, uv.aux().copy());
        router.slots().setStackInSlot(BoardSlots.BOARD, new ItemStack(VoltaicItems.BLANK_CIRCUIT_CARD.get()));
        h.assertFalse(router.working(), "a router drills no board by a chip's mask");

        BlockPos benchRel = new BlockPos(5, 2, 4);
        BoardDesign board = new BoardDesign();
        BoardDesign.Part part = new BoardDesign.Part(chip.kind(), 2, 5, 0, 0, 0, ChipDesign.pack(die));
        board.addPart(part);
        board.addPart(new BoardDesign.Part(BoardDesign.Kind.RESISTOR, 8, 8, 0, 330));
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(uv.board().is(VoltaicItems.EXPOSED_WAFER.get()), "the wafer is exposed"))
            .thenExecute(() -> {
                ItemStack etched = basin(h, "chip/etching", VoltaicItems.ETCHED_WAFER.get(), List.of(uv.board()),
                    (Fluid) VoltaicFluids.DEVELOPER.getSource(), (Fluid) VoltaicFluids.ETCHANT.getSource());
                ItemStack doped = basin(h, "chip/doping", VoltaicItems.DOPED_WAFER.get(),
                    List.of(etched, new ItemStack(Items.BONE_MEAL), new ItemStack(Items.REDSTONE)));
                ItemStack wafer = basin(h, "chip/metal", VoltaicItems.CHIP_WAFER.get(), List.of(doped),
                    (Fluid) VoltaicFluids.PLATING_BATH.getSource());
                h.assertTrue(die.encode().equals(DesignItem.design(wafer).encode()), "the finished wafer has the circuit on it");
                h.setBlock(sawRel, AllBlocks.MECHANICAL_SAW.getDefaultState().setValue(SawBlock.FACING, Direction.UP));
                h.setBlock(sawRel.west(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.EAST));
                h.setBlock(sawRel.north(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, Direction.SOUTH));
                BlockPos at = h.absolutePos(sawRel);
                ((SawBlockEntity) h.getBlockEntity(sawRel)).insertItem(new ItemEntity(h.getLevel(), at.getX(), at.getY(), at.getZ(), wafer));
            })
            .thenWaitUntil(() -> h.assertTrue(dies(h, sawRel).stream().mapToInt(ItemStack::getCount).sum() == chip.diesPerWafer(),
                "the saw makes " + chip.diesPerWafer() + " dies of it, not " + dies(h, sawRel)))
            .thenExecute(() -> {
                ItemStack made = basin(h, "chip/packaging", VoltaicItems.CUSTOM_CHIP.get(), List.of(dies(h, sawRel).get(0).copyWithCount(1),
                    new ItemStack(VoltaicItems.PHENOLIC_RESIN.get()), new ItemStack(AllItems.COPPER_NUGGET.get()), new ItemStack(Items.GOLD_NUGGET)));
                h.assertTrue(CustomChipItem.is(made, part), "it is the chip that was drawn");
                ItemStack other = CustomChipItem.make(sheet("inverter"), 1);
                h.assertFalse(CustomChipItem.is(other, part), "and another one is not");

                h.setBlock(benchRel, VoltaicBlocks.ASSEMBLY_BENCH.getDefaultState());
                BlockPos at = h.absolutePos(benchRel);
                grid.ensureDevice(at, h.getLevel().getBlockState(at));
                grid.connect(src, 0, at, 0, Wire.Gauge.HEAVY, 4);
                grid.connect(src, 1, at, 1, Wire.Gauge.HEAVY, 4);
                AssemblyBenchBlockEntity bench = h.getBlockEntity(benchRel);
                bench.slots().setStackInSlot(BoardSlots.BOARD, DesignItem.withDesign(new ItemStack(VoltaicItems.MASKED_BOARD.get()), board));
                h.assertTrue(bench.addParts(new ItemStack(VoltaicItems.component(BoardDesign.Kind.RESISTOR))).isEmpty()
                    && bench.addParts(other).isEmpty(), "the tray takes parts");
                h.assertFalse(bench.missingNothing(), "the wrong chip does not do");
                h.assertTrue(bench.addParts(made).isEmpty() && bench.missingNothing(), "the right one does");
            })
            .thenWaitUntil(() -> {
                AssemblyBenchBlockEntity bench = h.getBlockEntity(benchRel);
                h.assertTrue(bench.slots().board().is(VoltaicItems.ASSEMBLED_CARD.get()), "the board is put together");
                ItemStack left = bench.takeParts();
                h.assertTrue(left.is(VoltaicItems.CUSTOM_CHIP.get()) && !CustomChipItem.is(left, part) && bench.takeParts().isEmpty(),
                    "and the chip that has nothing to do with it is left");
            })
            .thenSucceed();
    }

    private static List<ItemStack> dies(GameTestHelper h, BlockPos saw) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(saw)).inflate(3))) {
            if (e.getItem().is(VoltaicItems.CHIP_DIE.get())) {
                out.add(e.getItem());
            }
        }
        return out;
    }
}
