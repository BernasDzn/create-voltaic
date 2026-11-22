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

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.VoltaicFluids;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.fab.BoardQuality;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The steps that moved from Voltaic machines into Create's: boards keep their data through
 * basin and spout recipes, electrodes on a basin refine ore on grid current, and a removed
 * machine in an old world turns into its replacement. Waits on conditions, never on time.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreateRecipeGameTests {
    private CreateRecipeGameTests() {}

    private static final String DESIGN = "test-design";

    private static ItemStack board(net.minecraft.world.item.Item item) {
        ItemStack s = new ItemStack(item);
        s.set(VoltaicDataComponents.BOARD_DESIGN.get(), DESIGN);
        s.set(VoltaicDataComponents.QUALITY.get(), new BoardQuality(0, 0.25f, 0));
        return s;
    }

    private static void clear(GameTestHelper h) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
    }

    private static Recipe<?> recipe(GameTestHelper h, String id) {
        return h.getLevel().getRecipeManager().byKey(Voltaic.asResource(id)).orElseThrow().value();
    }

    /** Developing in a basin and printing the mask and legend from a spout keep the board's design and record. */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void boardsKeepTheirDataThroughCreate(GameTestHelper h) {
        if (RadioGameTests.skip(h, "boardsKeepTheirDataThroughCreate")) {
            return;
        }
        clear(h);
        BlockPos basinRel = new BlockPos(3, 2, 3);
        h.setBlock(basinRel, AllBlocks.BASIN.getDefaultState());
        BasinBlockEntity basin = (BasinBlockEntity) h.getBlockEntity(basinRel);
        basin.getInputInventory().insertItem(0, board(VoltaicItems.EXPOSED_BOARD.get()), false);
        basin.getTanks().getFirst().getPrimaryHandler()
            .fill(new FluidStack((Fluid) VoltaicFluids.DEVELOPER.getSource(), 100),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        Recipe<?> develop = recipe(h, "pcb/developing");
        h.assertTrue(BasinRecipe.match(basin, develop), "the developing recipe matches the basin");
        h.assertTrue(BasinRecipe.apply(basin, develop), "the developing recipe runs");
        ItemStack developed = ItemStack.EMPTY;
        for (int i = 0; i < basin.getOutputInventory().getSlots(); i++) {
            if (basin.getOutputInventory().getStackInSlot(i).is(VoltaicItems.DEVELOPED_BOARD.get())) {
                developed = basin.getOutputInventory().getStackInSlot(i);
            }
        }
        h.assertTrue(!developed.isEmpty(), "a developed board came out");
        h.assertTrue(DESIGN.equals(developed.get(VoltaicDataComponents.BOARD_DESIGN.get())), "it kept its design");
        h.assertTrue(developed.get(VoltaicDataComponents.QUALITY.get()) != null
            && developed.get(VoltaicDataComponents.QUALITY.get()).residue() == 0.25f, "it kept its record");

        FluidStack mask = new FluidStack((Fluid) VoltaicFluids.GREEN_MASK_INK.getSource(), 1000);
        ItemStack bare = board(VoltaicItems.BARE_BOARD.get());
        int needed = FillingBySpout.getRequiredAmountForItem(h.getLevel(), bare, mask);
        h.assertTrue(needed == 50, "the mask takes 50 mB, got " + needed);
        ItemStack masked = FillingBySpout.fillItem(h.getLevel(), needed, bare, mask);
        h.assertTrue(masked.is(VoltaicItems.MASKED_BOARD.get()), "the spout masks a bare board");
        h.assertTrue(DESIGN.equals(masked.get(VoltaicDataComponents.BOARD_DESIGN.get())), "the masked board kept its design");

        FluidStack legendInk = new FluidStack((Fluid) VoltaicFluids.WHITE_LEGEND_INK.getSource(), 1000);
        int legendNeeded = FillingBySpout.getRequiredAmountForItem(h.getLevel(), masked, legendInk);
        h.assertTrue(legendNeeded == 25, "the legend takes 25 mB, got " + legendNeeded);
        ItemStack legended = FillingBySpout.fillItem(h.getLevel(), legendNeeded, masked.copy(), legendInk);
        h.assertTrue(Boolean.TRUE.equals(legended.get(VoltaicDataComponents.LEGEND.get())), "the legend is printed");
        h.assertTrue(DESIGN.equals(legended.get(VoltaicDataComponents.BOARD_DESIGN.get())), "and the design kept");
        h.assertTrue(FillingBySpout.getRequiredAmountForItem(h.getLevel(), legended, legendInk) < 0,
            "a board with its legend isn't printed again");
        h.succeed();
    }

    /** The one output of {@code item} in a basin, or empty. */
    private static ItemStack output(BasinBlockEntity basin, net.minecraft.world.item.Item item) {
        for (int i = 0; i < basin.getOutputInventory().getSlots(); i++) {
            if (basin.getOutputInventory().getStackInSlot(i).is(item)) {
                return basin.getOutputInventory().getStackInSlot(i);
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * The layered-board steps that run in basins: an inner core develops on its own items,
     * bonds between two sheets on a heated press into a multilayer blank, and a drilled
     * panel plates through into an ordinary drilled board, each keeping the design.
     */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void layeredBoardStepsKeepTheirData(GameTestHelper h) {
        if (RadioGameTests.skip(h, "layeredBoardStepsKeepTheirData")) {
            return;
        }
        clear(h);
        BlockPos basinRel = new BlockPos(3, 3, 3);
        h.setBlock(basinRel.below(), AllBlocks.BLAZE_BURNER.getDefaultState().setValue(
            com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
            com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED));
        h.setBlock(basinRel, AllBlocks.BASIN.getDefaultState());
        BasinBlockEntity basin = (BasinBlockEntity) h.getBlockEntity(basinRel);
        var fluids = basin.getTanks().getFirst().getPrimaryHandler();
        var execute = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

        basin.getInputInventory().insertItem(0, board(VoltaicItems.EXPOSED_CORE.get()), false);
        fluids.fill(new FluidStack((Fluid) VoltaicFluids.DEVELOPER.getSource(), 100), execute);
        Recipe<?> develop = recipe(h, "pcb/core_developing");
        h.assertTrue(BasinRecipe.match(basin, develop) && BasinRecipe.apply(basin, develop), "an exposed core develops");
        ItemStack developed = output(basin, VoltaicItems.DEVELOPED_CORE.get());
        h.assertTrue(DESIGN.equals(developed.get(VoltaicDataComponents.BOARD_DESIGN.get())), "the developed core kept its design");
        h.assertFalse(BasinRecipe.match(basin, recipe(h, "pcb/developing")), "the board recipe doesn't take a core");
        clear(h);

        h.setBlock(basinRel.below(), AllBlocks.BLAZE_BURNER.getDefaultState().setValue(
            com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
            com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED));
        h.setBlock(basinRel, AllBlocks.BASIN.getDefaultState());
        basin = (BasinBlockEntity) h.getBlockEntity(basinRel);
        basin.getInputInventory().insertItem(0, board(VoltaicItems.INNER_CORE.get()), false);
        basin.getInputInventory().insertItem(1, new ItemStack(VoltaicItems.BONDING_SHEET.get(), 2), false);
        Recipe<?> bond = recipe(h, "pcb/bonding");
        h.assertTrue(BasinRecipe.match(basin, bond) && BasinRecipe.apply(basin, bond), "a heated press bonds the core");
        ItemStack blank = output(basin, VoltaicItems.MULTILAYER_BLANK.get());
        h.assertTrue(DESIGN.equals(blank.get(VoltaicDataComponents.BOARD_DESIGN.get())), "the multilayer blank kept the design");
        clear(h);

        h.setBlock(basinRel, AllBlocks.BASIN.getDefaultState());
        basin = (BasinBlockEntity) h.getBlockEntity(basinRel);
        basin.getInputInventory().insertItem(0, board(VoltaicItems.DRILLED_PANEL.get()), false);
        basin.getTanks().getFirst().getPrimaryHandler()
            .fill(new FluidStack((Fluid) VoltaicFluids.PLATING_BATH.getSource(), 1000), execute);
        Recipe<?> plate = recipe(h, "electrolysis/plating_through");
        h.assertTrue(BasinRecipe.match(basin, plate) && BasinRecipe.apply(basin, plate), "the panel plates through");
        ItemStack plated = output(basin, VoltaicItems.DRILLED_BOARD.get());
        h.assertTrue(DESIGN.equals(plated.get(VoltaicDataComponents.BOARD_DESIGN.get())), "the plated board kept its design");
        h.assertTrue(plated.get(VoltaicDataComponents.QUALITY.get()) != null
            && plated.get(VoltaicDataComponents.QUALITY.get()).residue() == 0.25f, "and its record");
        h.succeed();
    }

    /** Electrodes on a basin of crushed copper ore and water, on 24 V DC, refine it into an ingot and nuggets. */
    @GameTest(template = "bench", timeoutTicks = 2400)
    public static void electrodesRefineOreOnGridCurrent(GameTestHelper h) {
        if (RadioGameTests.skip(h, "electrodesRefineOreOnGridCurrent")) {
            return;
        }
        clear(h);
        BlockPos srcRel = new BlockPos(2, 2, 2);
        BlockPos basinRel = new BlockPos(5, 2, 2);
        BlockPos rackRel = basinRel.above();
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        h.setBlock(basinRel, AllBlocks.BASIN.getDefaultState());
        h.setBlock(rackRel, VoltaicBlocks.ELECTRODES.getDefaultState());
        BlockPos src = h.absolutePos(srcRel), rack = h.absolutePos(rackRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(rack, h.getLevel().getBlockState(rack));
        grid.connect(src, 0, rack, 0, Wire.Gauge.HEAVY, 4);
        grid.connect(src, 1, rack, 1, Wire.Gauge.HEAVY, 4);
        BasinBlockEntity basin = (BasinBlockEntity) h.getBlockEntity(basinRel);
        basin.getInputInventory().insertItem(0, new ItemStack(AllItems.CRUSHED_COPPER.get(), 1), false);
        basin.getTanks().getFirst().getPrimaryHandler().fill(new FluidStack(Fluids.WATER, 1000),
            net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(grid.device(rack) instanceof
                io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice r && Math.abs(r.current()) > 5,
                "the cell draws current once it has ore to work"))
            .thenExecute(() -> RadioGameTests.log(h, "cell current " + ((io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice) grid.device(rack)).current() + " A"))
            .thenWaitUntil(() -> {
                int ingots = 0, nuggets = 0;
                for (int i = 0; i < basin.getOutputInventory().getSlots(); i++) {
                    ItemStack s = basin.getOutputInventory().getStackInSlot(i);
                    if (s.is(Items.COPPER_INGOT)) {
                        ingots += s.getCount();
                    }
                    if (s.is(AllItems.COPPER_NUGGET.get())) {
                        nuggets += s.getCount();
                    }
                }
                h.assertTrue(ingots == 1 && nuggets == 3, "an ingot and three nuggets come out");
                RadioGameTests.log(h, "refined: " + ingots + " ingot, " + nuggets + " nuggets");
            })
            .thenWaitUntil(() -> h.assertTrue(grid.device(rack) instanceof
                io.github.bernasdzn.voltaic.solver.grid.device.ResistorDevice r && Math.abs(r.current()) < 0.1,
                "with the ore used up the cell goes idle"))
            .thenSucceed();
    }

    /** A process tank saved in an old world becomes a basin, keeps its bath, and drops its board. */
    @GameTest(template = "bench", timeoutTicks = 100)
    public static void oldProcessTankBecomesABasin(GameTestHelper h) {
        if (RadioGameTests.skip(h, "oldProcessTankBecomesABasin")) {
            return;
        }
        clear(h);
        BlockPos rel = new BlockPos(4, 2, 4);
        h.setBlock(rel, VoltaicBlocks.PROCESS_TANK.getDefaultState());
        BlockPos abs = h.absolutePos(rel);
        // what a process tank saved: its board slot and its bath
        CompoundTag tag = new CompoundTag();
        CompoundTag slots = new CompoundTag();
        ListTag items = new ListTag();
        CompoundTag item = (CompoundTag) board(VoltaicItems.EXPOSED_BOARD.get()).save(h.getLevel().registryAccess());
        item.putInt("Slot", 0);
        items.add(item);
        slots.put("Items", items);
        tag.put("Slots", slots);
        CompoundTag tank = new CompoundTag();
        tank.putString("id", "voltaic:developer");
        tank.putInt("amount", 600);
        tag.put("Tank", tank);
        h.getLevel().getBlockEntity(abs).loadWithComponents(tag, h.getLevel().registryAccess());
        h.startSequence()
            .thenWaitUntil(() -> h.assertBlockPresent(AllBlocks.BASIN.get(), rel))
            .thenExecute(() -> {
                BasinBlockEntity basin = (BasinBlockEntity) h.getBlockEntity(rel);
                FluidStack f = basin.getTanks().getFirst().getPrimaryHandler().getFluid();
                h.assertTrue(f.getAmount() == 600 && f.getFluid().isSame((Fluid) VoltaicFluids.DEVELOPER.getSource()),
                    "the bath is poured into the basin");
                boolean dropped = false;
                for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(abs).inflate(2))) {
                    if (e.getItem().is(VoltaicItems.EXPOSED_BOARD.get())
                        && DESIGN.equals(e.getItem().get(VoltaicDataComponents.BOARD_DESIGN.get()))) {
                        dropped = true;
                    }
                }
                h.assertTrue(dropped, "the board it held is dropped with its design");
            })
            .thenSucceed();
    }
}
