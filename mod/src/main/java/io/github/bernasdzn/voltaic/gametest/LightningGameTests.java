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
import io.github.bernasdzn.voltaic.content.creative.CreativeSourceBlockEntity;
import io.github.bernasdzn.voltaic.content.earthing.EarthStakeBlockEntity;
import io.github.bernasdzn.voltaic.content.surge.Lightning;
import io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlock;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Frame;
import io.github.bernasdzn.voltaic.solver.grid.device.ArresterDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.LampDevice;
import io.github.bernasdzn.voltaic.solver.surge.Stroke;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Lightning in a server world: what it does to a line with and without an arrester, and the game's own rod with a wire on it.
 * One after another and apart from the rest, since a stroke is felt in every open wire for two hundred blocks around.
 */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LightningGameTests {
    private LightningGameTests() {}

    private static BlockPos put(GameTestHelper h, int x, int y, int z, BlockState state) {
        h.setBlock(new BlockPos(x, y, z), state);
        BlockPos at = h.absolutePos(new BlockPos(x, y, z));
        LevelGrid.get(h.getLevel()).ensureDevice(at, h.getLevel().getBlockState(at));
        return at;
    }

    private static void column(GameTestHelper h, int x, int z, int top, Block block) {
        for (int y = 1; y <= top; y++) {
            h.setBlock(new BlockPos(x, y, z), block);
        }
    }

    private static BlockPos stake(GameTestHelper h, int x, int z) {
        column(h, x, z, 3, Blocks.CLAY);
        BlockPos at = put(h, x, 4, z, VoltaicBlocks.EARTH_STAKE.getDefaultState());
        ((EarthStakeBlockEntity) h.getLevel().getBlockEntity(at)).resurvey();
        return at;
    }

    private static BlockPos connector(GameTestHelper h, int x, int y, int z) {
        column(h, x, z, y - 1, Blocks.OAK_PLANKS);
        return put(h, x, y, z, VoltaicBlocks.WIRE_CONNECTOR.getDefaultState());
    }

    private static void both(LevelGrid grid, BlockPos a, BlockPos b, double metres) {
        for (int t = 0; t < 2; t++) {
            grid.connect(a, t, b, t, Wire.Gauge.MEDIUM, metres);
        }
    }

    /** A line of 120 V over two poles to a heater and a lamp; a stroke hits it half way. */
    private static void struck(GameTestHelper h, boolean arrested) {
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos src = put(h, 3, 2, 1, VoltaicBlocks.CREATIVE_AC_SOURCE.getDefaultState());
        CreativeSourceBlockEntity s = (CreativeSourceBlockEntity) h.getLevel().getBlockEntity(src);
        CompoundTag st = s.settings().copy();
        st.putDouble("voltage_rms", 120);
        s.applySettings(st);
        BlockPos near = connector(h, 1, 5, 1), far = connector(h, 1, 5, 7);
        BlockPos heater = put(h, 4, 2, 7, VoltaicBlocks.ELECTRIC_HEATER.getDefaultState());
        BlockPos lamp = put(h, 4, 2, 5, VoltaicBlocks.INCANDESCENT_LAMP.getDefaultState());
        BlockPos stake = stake(h, 7, 7);
        both(grid, src, near, 4);
        both(grid, near, far, 6);
        both(grid, far, heater, 4);
        both(grid, heater, lamp, 2);
        BlockState hs = h.getLevel().getBlockState(heater);
        grid.connect(heater, ((ElectricalBlock) hs.getBlock()).frameTerminal(hs), stake, 0, Wire.Gauge.MEDIUM, 3);
        BlockPos arrester = put(h, 5, 2, 6, VoltaicBlocks.SURGE_ARRESTER.getDefaultState());
        if (arrested) {
            both(grid, heater, arrester, 1);
            grid.connect(arrester, ArresterDevice.EARTH, stake, 0, Wire.Gauge.MEDIUM, 2);
        }
        Frame frame = grid.device(heater).frame();
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(((LampDevice) grid.device(lamp)).brightness() > 0.3, "the lamp is lit"))
            .thenExecute(() -> {
                Vec3 a = WireGeometry.anchor(h.getLevel(), near, 0), b = WireGeometry.anchor(h.getLevel(), far, 0);
                Lightning.strike(h.getLevel(), WireGeometry.pointAt(a, b, 0.5, WireGeometry.sag(a.distanceTo(b))), Stroke.TYPICAL);
            })
            .thenWaitUntil(() -> h.assertTrue(!Lightning.pending(h.getLevel()), "the surge is worked out"))
            .thenIdle(20)
            .thenExecute(() -> {
                LampDevice l = (LampDevice) grid.device(lamp);
                ArresterDevice a = (ArresterDevice) grid.device(arrester);
                RadioGameTests.log(h, "arrested " + arrested + ": heater faulted " + frame.isFaulted() + " damage " + frame.damageFraction()
                    + ", lamp burnt " + l.isBurnt() + ", arrester counted " + a.surges() + ", last " + a.lastSurge() + " A, wear " + a.wear());
                h.assertTrue(arrested != (frame.isFaulted() || l.isBurnt()), "only a line with an arrester gets away with it");
                h.assertTrue(a.surges() == (arrested ? 1 : 0), "the arrester counts it: " + a.surges());
                if (arrested) {
                    h.assertTrue(a.lastSurge() > 1000, "most of it went through it: " + a.lastSurge());
                    ArresterDevice back = (ArresterDevice) LevelGrid.reloaded(grid, h.getLevel().registryAccess()).device(arrester);
                    h.assertTrue(back.surges() == 1 && back.wear() == a.wear() && back.lastSurge() == a.lastSurge() && back.rating() == a.rating(),
                        "its counter and its wear survive a reload");
                }
            })
            .thenSucceed();
    }

    @GameTest(template = "bench", batch = "lightning1", timeoutTicks = 600, skyAccess = true)
    public static void lightningBurnsAnOpenLine(GameTestHelper h) {
        if (RadioGameTests.skip(h, "lightningBurnsAnOpenLine")) {
            return;
        }
        struck(h, false);
    }

    @GameTest(template = "bench", batch = "lightning2", timeoutTicks = 600, skyAccess = true)
    public static void anArresterTakesTheLightning(GameTestHelper h) {
        if (RadioGameTests.skip(h, "anArresterTakesTheLightning")) {
            return;
        }
        struck(h, true);
    }

    /**
     * A rod whose wire was copied with a schematic gets it strung without having a block entity, a real bolt goes down that wire,
     * and breaking the rod gives the wire back.
     */
    @GameTest(template = "bench", batch = "lightning3", timeoutTicks = 600, skyAccess = true)
    public static void aLightningRodTakesAWire(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aLightningRodTakesAWire")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        column(h, 4, 4, 5, Blocks.OAK_PLANKS);
        BlockPos rodAt = new BlockPos(4, 6, 4), rod = h.absolutePos(rodAt);
        h.setBlock(rodAt, Blocks.LIGHTNING_ROD.defaultBlockState());
        BlockPos stake = stake(h, 6, 4);
        grid.restoreWire(rod, 0, stake, 0, Wire.Gauge.MEDIUM, 4, false);
        double[] warm = {0};
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(grid.findCable(rod, 0, stake, 0) != null, "the rod has its wire"))
            .thenExecute(() -> {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(h.getLevel());
                bolt.moveTo(Vec3.atBottomCenterOf(rod.above()));
                h.getLevel().addFreshEntity(bolt);
            })
            .thenWaitUntil(() -> {
                grid.device(rod);
                warm[0] = grid.findCable(rod, 0, stake, 0) == null ? 1000 : grid.findCable(rod, 0, stake, 0).wire().temperatureC();
                h.assertTrue(warm[0] > 20.02, "the lightning went down its wire: " + warm[0]);
            })
            .thenExecute(() -> {
                RadioGameTests.log(h, "the rod's wire got " + warm[0] + " deg warm");
                h.setBlock(rodAt, Blocks.AIR);
                h.assertTrue(grid.cablesAt(stake).isEmpty() && grid.device(rod) == null, "its wire goes with the rod");
                h.assertItemEntityPresent(io.github.bernasdzn.voltaic.VoltaicItems.spool(Wire.Gauge.MEDIUM).asItem(), rodAt, 3);
            })
            .thenSucceed();
    }

    /** A bolt that would come down beside a line on poles hits the line; one well clear of it hits the ground. */
    @GameTest(template = "bench", batch = "lightning4", timeoutTicks = 200, skyAccess = true)
    public static void aTallLineDrawsLightning(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aTallLineDrawsLightning")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos a = connector(h, 1, 5, 1), b = connector(h, 1, 5, 7);
        both(grid, a, b, 6);
        double[][] cases = {{2.5, 1}, {7.5, 0}};
        for (double[] c : cases) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(h.getLevel());
            Vec3 foot = h.absoluteVec(new Vec3(c[0], 2, 4.5));
            bolt.moveTo(foot);
            h.getLevel().addFreshEntity(bolt);
            RadioGameTests.log(h, "aimed at " + foot + ", came down at " + bolt.position());
            h.assertTrue(c[1] == 1 == (bolt.getY() > foot.y + 2), "came down at " + bolt.position() + " instead of " + foot);
            bolt.discard();
        }
        h.succeedWhen(() -> h.assertTrue(!Lightning.pending(h.getLevel()), "worked out"));
    }

    /** New discs make a spent arrester as good as new; turning its dial doesn't. */
    @GameTest(template = "bench", timeoutTicks = 200)
    public static void anArresterGetsNewDiscs(GameTestHelper h) {
        if (RadioGameTests.skip(h, "anArresterGetsNewDiscs")) {
            return;
        }
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos rel = new BlockPos(3, 2, 3), at = put(h, 3, 2, 3, VoltaicBlocks.SURGE_ARRESTER.getDefaultState());
        ((ArresterDevice) grid.device(at)).tookSurge(0, 70e3, 1000);
        SurgeArresterBlock block = VoltaicBlocks.SURGE_ARRESTER.get();
        h.startSequence()
            .thenWaitUntil(() -> h.assertBlockProperty(rel, SurgeArresterBlock.SPENT, true))
            .thenExecute(() -> {
                block.tune(h.getLevel().getBlockState(at), h.getLevel(), at, 0, 2);
                ArresterDevice a = (ArresterDevice) grid.device(at);
                h.assertTrue(a.rating() == ArresterDevice.RATINGS[2] && a.isSpent(), "set anew, but still spent");
                var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                ItemStack discs = new ItemStack(io.github.bernasdzn.voltaic.VoltaicItems.VARISTOR.get(), 6);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, discs);
                h.getLevel().getBlockState(at).useItemOn(discs, h.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
                h.assertTrue(!((ArresterDevice) grid.device(at)).isSpent() && discs.getCount() == 2, "new discs: " + discs.getCount() + " left over");
            })
            .thenWaitUntil(() -> h.assertBlockProperty(rel, SurgeArresterBlock.SPENT, false))
            .thenSucceed();
    }
}
