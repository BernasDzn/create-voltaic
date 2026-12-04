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
import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.content.lamp.Filament;
import io.github.bernasdzn.voltaic.content.lamp.LampBlock;
import io.github.bernasdzn.voltaic.content.lamp.LampBulb;
import io.github.bernasdzn.voltaic.content.lamp.LampBulbItem;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LampGameTests {
    private LampGameTests() {}

    /**
     * An empty socket on a 120 V supply stays dark; a 120 V 60 W bulb screwed in lights it to
     * level 14; unscrewed after a while it keeps its wear; the supply raised to 240 V burns it out
     * (dark, open, a burnt-out bulb comes out); a 240 V 100 W bulb then lights at 15 on the same
     * wires, and survives a save and reload with its rating and life. Waits on conditions, never
     * on a number of ticks.
     */
    @GameTest(template = "bench", timeoutTicks = 1200)
    public static void bulbsLightWearAndBurnOut(GameTestHelper h) {
        if (RadioGameTests.skip(h, "bulbsLightWearAndBurnOut")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        BlockPos srcRel = new BlockPos(2, 2, 2);
        BlockPos lampRel = new BlockPos(5, 2, 2);
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        // standing on the floor, empty, as a socket comes when placed
        h.setBlock(lampRel, VoltaicBlocks.INCANDESCENT_LAMP.getDefaultState().setValue(LampBlock.FACING, Direction.UP)
            .setValue(LampBlock.BULB, LampBulb.NONE));
        BlockPos src = h.absolutePos(srcRel), lamp = h.absolutePos(lampRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(lamp, h.getLevel().getBlockState(lamp));
        setVolts(h, src, 120);
        grid.connect(src, 0, lamp, 0, Wire.Gauge.LIGHT, 3.5);
        grid.connect(src, 1, lamp, 1, Wire.Gauge.LIGHT, 3.5);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(lamp), Direction.UP, lamp, false);
        float[] wearOut = new float[1];

        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(grid.device(lamp) instanceof LampDevice d && d.isBurnt()
                && Math.abs(d.voltage()) > 100, "an empty socket is open: the full supply across it"))
            .thenExecute(() -> {
                h.assertTrue(light(h, lamp) == 0, "an empty socket gives no light");
                use(h, p, lamp, hit, VoltaicItems.bulb(LampBulb.V120_60W).stack(0));
                h.assertTrue(p.getMainHandItem().isEmpty(), "the bulb is used up");
                h.assertTrue(state(h, lamp).getValue(LampBlock.BULB) == LampBulb.V120_60W, "the bulb is in");
            })
            .thenWaitUntil(() -> h.assertTrue(state(h, lamp).getValue(LampBlock.FILAMENT) == Filament.LIT
                && light(h, lamp) == 14, "a 60 W bulb at its voltage gives light 14, got " + light(h, lamp)))
            .thenWaitUntil(() -> h.assertTrue(grid.device(lamp) instanceof LampDevice d && d.wear() > 1e-5,
                "it wears as it burns"))
            .thenExecute(() -> {
                // unscrew it: it comes out carrying its wear, then goes back in with it
                h.getLevel().getBlockState(lamp).useWithoutItem(h.getLevel(), p, hit);
                ItemStack out = findBulb(p);
                h.assertTrue(out.getItem() instanceof LampBulbItem && LampBulbItem.wear(out) > 0,
                    "the bulb comes out with its wear");
                wearOut[0] = LampBulbItem.wear(out);
                h.assertTrue(state(h, lamp).getValue(LampBlock.BULB) == LampBulb.NONE, "the socket is empty");
                use(h, p, lamp, hit, out);
                h.assertTrue(grid.device(lamp) instanceof LampDevice d && Math.abs(d.wear() - wearOut[0]) < 1e-6,
                    "and goes back in with it");
            })
            .thenWaitUntil(() -> h.assertTrue(light(h, lamp) == 14, "lit again"))
            .thenExecute(() -> setVolts(h, src, 240))
            .thenWaitUntil(() -> h.assertTrue(state(h, lamp).getValue(LampBlock.FILAMENT) == Filament.BURNT
                && light(h, lamp) == 0, "a 120 V bulb on 240 V burns out within seconds, and goes dark"))
            .thenExecute(() -> {
                h.getLevel().getBlockState(lamp).useWithoutItem(h.getLevel(), p, hit);
                h.assertTrue(p.getInventory().contains(VoltaicItems.BURNT_OUT_BULB.asStack()),
                    "a burnt-out bulb comes out");
                use(h, p, lamp, hit, VoltaicItems.bulb(LampBulb.V240_100W).stack(0));
                h.assertTrue(state(h, lamp).getValue(LampBlock.BULB) == LampBulb.V240_100W, "the new bulb is in");
                h.assertTrue(grid.device(lamp) instanceof LampDevice d && d.ratedVoltage() == 240 && !d.isBurnt(),
                    "with a fresh 240 V filament: " + grid.device(lamp));
                h.assertTrue(grid.findCable(src, 0, lamp, 0) != null && grid.findCable(src, 1, lamp, 1) != null,
                    "the wires stay on through the bulb changes");
            })
            .thenWaitUntil(() -> h.assertTrue(light(h, lamp) == 15, "a 240 V 100 W bulb on 240 V gives light 15"))
            .thenExecute(() -> {
                LampDevice before = (LampDevice) grid.device(lamp);
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                h.assertTrue(back.device(lamp) instanceof LampDevice, "the bulb is saved");
                LampDevice d = (LampDevice) back.device(lamp);
                h.assertTrue(d.ratedVoltage() == 240 && d.ratedPower() == 100, "it keeps its rating: "
                    + d.ratedVoltage() + " V " + d.ratedPower() + " W");
                h.assertTrue(d.ratedLife() == LampBulb.V240_100W.lifeSeconds(), "and its life: " + d.ratedLife());
                h.assertTrue(Math.abs(d.wear() - before.wear()) < 1e-6, "and its wear: " + d.wear() + " vs "
                    + before.wear());
                h.assertTrue(!d.isBurnt(), "and it is not burnt");
                h.assertTrue(back.findCable(src, 0, lamp, 0) != null, "and its wires");
            })
            .thenSucceed();
    }

    /** A lamp placed before bulbs were items (the default state) holds a 120 V 60 W bulb and lights. */
    @GameTest(template = "bench", timeoutTicks = 400)
    public static void oldLampsKeepTheirBulb(GameTestHelper h) {
        if (RadioGameTests.skip(h, "oldLampsKeepTheirBulb")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        BlockPos srcRel = new BlockPos(2, 2, 4);
        BlockPos lampRel = new BlockPos(5, 2, 4);
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        h.setBlock(lampRel.above(), Blocks.STONE.defaultBlockState());
        h.setBlock(lampRel, VoltaicBlocks.INCANDESCENT_LAMP.getDefaultState());
        BlockPos src = h.absolutePos(srcRel), lamp = h.absolutePos(lampRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(lamp, h.getLevel().getBlockState(lamp));
        setVolts(h, src, 120);
        grid.connect(src, 0, lamp, 0, Wire.Gauge.LIGHT, 3.5);
        grid.connect(src, 1, lamp, 1, Wire.Gauge.LIGHT, 3.5);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(light(h, lamp) == 14, "an old lamp lights as before"))
            .thenExecute(() -> h.assertTrue(grid.device(lamp) instanceof LampDevice d
                && d.ratedLife() == LampBulb.V120_60W.lifeSeconds(), "with a 120 V 60 W bulb's life"))
            .thenSucceed();
    }

    private static void setVolts(GameTestHelper h, BlockPos src, double volts) {
        if (h.getLevel().getBlockEntity(src) instanceof CreativeSourceBlockEntity be) {
            CompoundTag s = be.settings();
            s.putDouble("voltage", volts);
            be.applySettings(s);
        } else {
            h.fail("no creative supply at " + src);
        }
    }

    private static void use(GameTestHelper h, Player p, BlockPos at, BlockHitResult hit, ItemStack stack) {
        p.getInventory().removeItem(stack);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockState s = h.getLevel().getBlockState(at);
        s.useItemOn(stack, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
    }

    private static ItemStack findBulb(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.getItem() instanceof LampBulbItem) {
                p.getInventory().setItem(i, ItemStack.EMPTY);
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    private static BlockState state(GameTestHelper h, BlockPos abs) {
        return h.getLevel().getBlockState(abs);
    }

    private static int light(GameTestHelper h, BlockPos abs) {
        return h.getLevel().getBlockState(abs).getValue(LampBlock.LIGHT);
    }
}
