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

import com.simibubi.create.AllItems;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.battery.BatteryBlock;
import io.github.bernasdzn.voltaic.content.battery.BatteryBlockEntity;
import io.github.bernasdzn.voltaic.grid.DeviceCodecs;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Batteries in the world: water, new plates, what the item and a save keep, and who straps to whom. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BatteryGameTests {
    private BatteryGameTests() {}

    private static final BlockPos LEAD = new BlockPos(2, 2, 3), NICKEL = LEAD.north(), SECOND = LEAD.south();

    private static BatteryDevice device(GameTestHelper h, BlockPos at) {
        BatteryDevice d = (BatteryDevice) LevelGrid.get(h.getLevel()).device(h.absolutePos(at));
        h.assertTrue(d != null, "its device isn't there yet");
        return d;
    }

    /** Right-clicks it with {@code stack}, in survival; what is in the hand afterwards. */
    private static ItemStack use(GameTestHelper h, BlockPos at, ItemStack stack) {
        BlockPos pos = h.absolutePos(at);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.getLevel().getBlockState(pos).useItemOn(stack, h.getLevel(), player, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return player.getItemInHand(InteractionHand.MAIN_HAND);
    }

    @GameTest(template = "bench", timeoutTicks = 400)
    public static void batteriesAreLookedAfter(GameTestHelper h) {
        if (RadioGameTests.skip(h, "batteriesAreLookedAfter")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 6, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        h.setBlock(LEAD, VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        h.setBlock(SECOND, VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        h.setBlock(NICKEL, VoltaicBlocks.NICKEL_IRON_BATTERY.getDefaultState());
        BlockPos lead = h.absolutePos(LEAD), nickel = h.absolutePos(NICKEL);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        h.startSequence()
            .thenExecuteAfter(5, () -> {
                BatteryDevice d = device(h, LEAD);
                h.assertTrue(Math.abs(d.terminalVoltage() - 122) < 1.5, "half full: " + d.terminalVoltage());
                h.assertTrue(d.network() == device(h, SECOND).network() && d.network() != device(h, NICKEL).network(),
                    "lead straps to lead alone");
                d.state().setCondition(0.2, 0.25, 0.3);
                d.state().setCharge(0.7);
                d.stateChanged();
                device(h, NICKEL).state().setCondition(0, 0, 0.3);
            })
            .thenExecuteAfter(25, () -> {
                BatteryBlockEntity be = (BatteryBlockEntity) h.getLevel().getBlockEntity(lead);
                List<Component> goggles = new ArrayList<>();
                be.addToGoggleTooltip(goggles, true);
                h.assertTrue(goggles.toString().contains("voltaic.battery.sulphated"), "goggles " + goggles);

                // a save
                BatteryDevice was = device(h, LEAD);
                h.assertTrue(LevelGrid.reloaded(grid, h.getLevel().registryAccess()).device(lead) instanceof BatteryDevice d
                    && Math.abs(d.stateOfCharge() - was.stateOfCharge()) < 1e-6
                    && Math.abs(d.state().surfaceCharge() - was.state().surfaceCharge()) < 1e-6
                    && d.state().sulphate() == was.state().sulphate() && d.state().wear() == was.state().wear()
                    && d.state().water() == was.state().water() && d.rating().equals(was.rating())
                    && d.ambient() == was.ambient(), "a reload keeps its condition");
                CompoundTag old = DeviceCodecs.save(was);
                old.getAllKeys().removeIf(k -> List.of("Chemistry", "Cells", "WaterMl", "Surface", "Sulphate", "Wear",
                    "Water", "Temperature", "Ambient").contains(k));
                old.putDouble("Soc", 0.4);
                h.assertTrue(DeviceCodecs.load(old) instanceof BatteryDevice d && d.rating().equals(BatteryBlock.LEAD_ACID)
                    && Math.abs(d.stateOfCharge() - 0.4) < 1e-9 && d.state().health() == 1, "one from an older save");

                // the item, and placed again
                List<ItemStack> drops = Block.getDrops(h.getLevel().getBlockState(lead), h.getLevel(), lead, be);
                h.getLevel().setBlock(lead, Blocks.AIR.defaultBlockState(), 3);
                Player player = h.makeMockPlayer(GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, drops.get(0));
                drops.get(0).useOn(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, drops.get(0),
                    new BlockHitResult(Vec3.atCenterOf(lead.below()).add(0, 0.5, 0), Direction.UP, lead.below(), false)));
            })
            .thenExecuteAfter(5, () -> {
                BatteryDevice d = device(h, LEAD);
                h.assertTrue(Math.abs(d.state().wear() - 0.25) < 0.01 && Math.abs(d.state().sulphate() - 0.2) < 0.01
                    && Math.abs(d.state().water() - 0.3) < 0.01, "the item kept its condition");

                h.assertTrue(use(h, LEAD, new ItemStack(Items.WATER_BUCKET)).is(Items.BUCKET)
                    && Math.abs(d.state().water() - 0.8) < 0.01, "a bucket of water: " + d.state().water());
                h.assertTrue(use(h, LEAD, new ItemStack(Items.WATER_BUCKET)).is(Items.WATER_BUCKET), "no room for another");
                IFluidHandler pipe = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, nickel, Direction.UP);
                int took = pipe.fill(new FluidStack(Fluids.WATER, 5000), IFluidHandler.FluidAction.EXECUTE);
                h.assertTrue(Math.abs(took - 1400) < 10 && pipe.fill(new FluidStack(Fluids.LAVA, 100),
                    IFluidHandler.FluidAction.SIMULATE) == 0, "a pipe fills it: " + took);

                h.assertTrue(use(h, LEAD, new ItemStack(AllItems.ZINC_INGOT.get(), 1)).getCount() == 1, "one ingot is too few");
                h.assertTrue(use(h, LEAD, new ItemStack(AllItems.ZINC_INGOT.get(), 5)).getCount() == 3
                    && d.state().health() == 1 && d.stateOfCharge() < 0.01, "two are new plates, without charge");
                h.assertTrue(use(h, NICKEL, new ItemStack(AllItems.ZINC_INGOT.get(), 5)).getCount() == 5, "nickel wants none");
            })
            .thenSucceed();
    }
}
