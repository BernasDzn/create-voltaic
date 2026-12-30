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
import io.github.bernasdzn.voltaic.content.solar.SolarBlock;
import io.github.bernasdzn.voltaic.content.solar.SolarPanelBlock;
import io.github.bernasdzn.voltaic.content.solar.SolarPanelBlockEntity;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarChargerLink;
import io.github.bernasdzn.voltaic.solver.grid.device.SolarPanelDevice;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Solar panels under the game's own sun: rows, shadows, a tracker, a charger. They set the clock, so each has a batch of its own. */
@GameTestHolder(Voltaic.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SolarGameTests {
    private SolarGameTests() {}

    private static final int NOON = 6000, MIDNIGHT = 18000;

    private static void prepare(GameTestHelper h, long time) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 6, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        h.getLevel().setDayTime(time);
        h.getLevel().setWeatherParameters(100_000, 0, false, false);
        h.getLevel().setRainLevel(0);
        h.getLevel().setThunderLevel(0);
    }

    /** Puts {@code block} down on the floor at {@code rel} as a player does who looks south. */
    private static void put(GameTestHelper h, Player player, Block block, BlockPos rel) {
        BlockPos at = h.absolutePos(rel);
        ItemStack stack = new ItemStack(block);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack,
            new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false)));
        h.assertTrue(h.getLevel().getBlockState(at).is(block), "it is put down at " + rel);
    }

    private static SolarPanelDevice panel(GameTestHelper h, BlockPos rel) {
        var device = LevelGrid.get(h.getLevel()).device(h.absolutePos(rel));
        h.assertTrue(device instanceof SolarPanelDevice, "a panel on the grid at " + rel);
        return (SolarPanelDevice) device;
    }

    private static int row(GameTestHelper h, BlockPos rel) {
        return SolarBlock.row(h.getLevel(), h.absolutePos(rel)).size();
    }

    private static long straps(GameTestHelper h, BlockPos rel) {
        return LevelGrid.get(h.getLevel()).cablesAt(h.absolutePos(rel)).stream().filter(CableLink::busbar).count();
    }

    private static List<BlockPos> layRow(GameTestHelper h, int n) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        List<BlockPos> out = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            out.add(new BlockPos(1 + k, 2, 5));
            put(h, player, VoltaicBlocks.SOLAR_PANEL.get(), out.get(k));
        }
        return out;
    }

    /** Panels put down side by side are one string, whatever the order; shadows, tilts and a break in it. */
    @GameTest(template = "bench", batch = "solar1", timeoutTicks = 600, skyAccess = true)
    public static void solarPanelsJoinInARow(GameTestHelper h) {
        if (RadioGameTests.skip(h, "solarPanelsJoinInARow")) {
            return;
        }
        prepare(h, NOON);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos a = new BlockPos(2, 2, 5), b = a.east(), c = b.east(), d = c.east();
        for (BlockPos p : List.of(a, b, d, c)) {
            put(h, player, VoltaicBlocks.SOLAR_PANEL.get(), p);
        }
        player.setShiftKeyDown(true);
        put(h, player, VoltaicBlocks.SOLAR_PANEL.get(), d.east());
        LevelGrid grid = LevelGrid.get(h.getLevel());
        h.assertTrue(row(h, b) == 4 && row(h, d.east()) == 1, "a row of four and one alone: " + row(h, b) + ", " + row(h, d.east()));
        BlockState mirrored = h.getBlockState(a).mirror(Mirror.LEFT_RIGHT);
        h.assertTrue(mirrored.getValue(SolarBlock.PLUS) == h.getBlockState(a).getValue(SolarBlock.MINUS), "a mirror turns the row round");
        h.startSequence()
            .thenIdle(45)
            .thenExecute(() -> {
                h.assertTrue(straps(h, a) == 1 && straps(h, b) == 2 && straps(h, c) == 2 && straps(h, d) == 1, "straps between them");
                double volts = 0;
                for (BlockPos p : List.of(a, b, c, d)) {
                    h.assertTrue(panel(h, p).light() > 950, "noon at " + p + ": " + panel(h, p).light());
                    volts += panel(h, p).voltage();
                }
                h.assertTrue(volts > 160, "their volts add up: " + volts);
                grid.connect(h.absolutePos(a), 0, h.absolutePos(d), 1, Wire.Gauge.MEDIUM, 4);
                // a stone, some leaves, a pane of glass, each two blocks over its own panel
                h.setBlock(a.above(2), Blocks.STONE);
                h.setBlock(b.above(2), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                h.setBlock(c.above(2), Blocks.GLASS);
            })
            .thenIdle(45)
            .thenExecute(() -> {
                h.assertTrue(panel(h, a).light() < 150, "under a stone: " + panel(h, a).light());
                h.assertTrue(panel(h, b).light() > 200 && panel(h, b).light() < 500, "under leaves: " + panel(h, b).light());
                h.assertTrue(panel(h, c).light() > 800 && panel(h, c).light() < 950, "under glass: " + panel(h, c).light());
                h.assertTrue(panel(h, d).light() > 950, "in the open: " + panel(h, d).light());
                h.assertTrue(-panel(h, d).current() > 5, "a short round the row draws " + -panel(h, d).current() + " A past the dark one");
                SolarPanelBlockEntity be = h.getBlockEntity(a);
                List<Component> goggles = new ArrayList<>();
                h.assertTrue(be.addToGoggleTooltip(goggles, false) && goggles.size() >= 5, "goggles: " + goggles);
                h.setBlock(a.above(2), Blocks.AIR);
                BlockState s = h.getBlockState(b);
                ((SolarPanelBlock) s.getBlock()).tune(s, h.getLevel(), h.absolutePos(b), 0, 2);
            })
            .thenIdle(25)
            .thenExecute(() -> {
                h.assertTrue(h.getBlockState(d).getValue(SolarPanelBlock.TILT) == 2 && row(h, a) == 4 && straps(h, b) == 2, "the whole row tilts, joined");
                h.assertTrue(panel(h, d).light() > 600 && panel(h, d).light() < 780, "half way over at noon: " + panel(h, d).light());
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                h.assertTrue(back.device(h.absolutePos(d)) instanceof SolarPanelDevice p && Math.abs(p.temperature() - panel(h, d).temperature()) < 1e-6
                    && back.findCable(h.absolutePos(c), 1, h.absolutePos(d), 0) != null, "a reload keeps panels and straps");
                h.setBlock(b, Blocks.AIR);
            })
            .thenIdle(25)
            .thenExecute(() -> {
                h.assertTrue(row(h, a) == 1 && row(h, d) == 2 && straps(h, a) == 0 && straps(h, c) == 1, "a gap parts the row");
                h.getLevel().setDayTime(MIDNIGHT);
            })
            .thenIdle(25)
            .thenExecute(() -> h.assertTrue(panel(h, d).light() < 1, "no light at midnight: " + panel(h, d).light()))
            .thenExecute(() -> prepare(h, NOON))
            .thenSucceed();
    }

    /** A morning sun: a wall to the east throws its shadow on a panel, and a tracker turns to it. */
    @GameTest(template = "bench", batch = "solar2", timeoutTicks = 900, skyAccess = true)
    public static void aTrackerTurnsToTheSun(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aTrackerTurnsToTheSun")) {
            return;
        }
        prepare(h, 1000);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos tracker = new BlockPos(5, 2, 5), open = new BlockPos(5, 2, 2), shaded = new BlockPos(2, 2, 2);
        put(h, player, VoltaicBlocks.SUN_TRACKER.get(), tracker);
        put(h, player, VoltaicBlocks.SOLAR_PANEL.get(), open);
        put(h, player, VoltaicBlocks.SOLAR_PANEL.get(), shaded);
        h.setBlock(shaded.east(), Blocks.STONE);
        h.setBlock(shaded.east().above(), Blocks.STONE);
        h.assertTrue(h.getBlockState(tracker).getValue(SolarBlock.FACING).getAxis() == Direction.Axis.X, "its axle runs from north to south");
        h.startSequence()
            .thenIdle(25)
            .thenExecute(() -> h.assertTrue(panel(h, shaded).light() < 0.4 * panel(h, open).light(),
                "in the wall's shadow: " + panel(h, shaded).light() + " of " + panel(h, open).light()))
            .thenWaitUntil(() -> {
                double[] n = panel(h, tracker).aspect();
                var sky = panel(h, tracker).sky();
                h.assertTrue(n[0] * sky.x() + n[1] * sky.y() > 0.99 && n[0] > 0.5, "it looks at the sun: " + n[0] + " to " + sky);
                h.assertTrue(panel(h, tracker).light() > 1.2 * panel(h, open).light(), "and gets more: " + panel(h, tracker).light() + " to "
                    + panel(h, open).light());
            })
            .thenExecute(() -> {
                h.assertTrue(row(h, tracker) == 1, "a tracker doesn't join a panel");
                h.getLevel().setRainLevel(1);
                h.getLevel().setWeatherParameters(0, 100_000, true, false);
            })
            .thenWaitUntil(() -> h.assertTrue(panel(h, tracker).aspect()[1] > 0.97, "flat under clouds: " + panel(h, tracker).aspect()[1]))
            .thenExecute(() -> prepare(h, NOON))
            .thenSucceed();
    }

    /** Six panels, a charger and a battery; redstone, and a new start of the world. */
    @GameTest(template = "bench", batch = "solar3", timeoutTicks = 900, skyAccess = true)
    public static void aSolarChargerFillsABattery(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aSolarChargerFillsABattery")) {
            return;
        }
        prepare(h, NOON);
        List<BlockPos> row = layRow(h, 6);
        BlockPos chargerRel = new BlockPos(3, 2, 3), batteryRel = new BlockPos(5, 2, 3);
        h.setBlock(chargerRel, VoltaicBlocks.SOLAR_CHARGER.getDefaultState());
        h.setBlock(batteryRel, VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos charger = h.absolutePos(chargerRel), battery = h.absolutePos(batteryRel);
        for (BlockPos p : List.of(charger, battery, h.absolutePos(row.get(0)), h.absolutePos(row.get(5)))) {
            grid.ensureDevice(p, h.getLevel().getBlockState(p));
        }
        grid.connect(h.absolutePos(row.get(0)), 0, charger, 0, Wire.Gauge.MEDIUM, 3);
        grid.connect(h.absolutePos(row.get(5)), 1, charger, 1, Wire.Gauge.MEDIUM, 3);
        grid.connect(charger, 2, battery, 0, Wire.Gauge.MEDIUM, 2);
        grid.connect(charger, 3, battery, 1, Wire.Gauge.MEDIUM, 2);
        SolarChargerLink link = ((SolarChargerLink.PanelSide) grid.device(charger)).link();
        h.startSequence()
            .thenWaitUntil(() -> {
                double could = row.stream().mapToDouble(p -> panel(h, p).peakPower()).sum();
                h.assertTrue(link.status() == SolarChargerLink.Status.CHARGING && link.panelSide().watts() > 0.95 * could && could > 900,
                    link.status() + ": " + link.panelSide().watts() + " W of " + could);
                h.assertTrue(((BatteryDevice) grid.device(battery)).current() < -6, "into the battery");
                h.assertTrue(h.getBlockState(chargerRel).getAnalogOutputSignal(h.getLevel(), charger) >= 2, "its comparator");
            })
            .thenExecute(() -> {
                LevelGrid back = LevelGrid.reloaded(grid, h.getLevel().registryAccess());
                h.assertTrue(back.device(charger) instanceof SolarChargerLink.PanelSide p && Math.abs(p.link().batterySide().joules()
                    - link.batterySide().joules()) < 1e-6 && back.findCable(charger, 3, battery, 1) != null, "it is saved with its wires");
                h.setBlock(chargerRel.above(), Blocks.REDSTONE_BLOCK);
            })
            .thenIdle(5)
            .thenExecute(() -> h.assertTrue(link.status() == SolarChargerLink.Status.OFF && link.batterySide().amps() == 0, "redstone: " + link.status()))
            .thenExecute(() -> prepare(h, NOON))
            .thenSucceed();
    }

    /** A battery the wrong way round burns a panel's bypass diodes, and a new one mends it. */
    @GameTest(template = "bench", batch = "solar4", timeoutTicks = 400, skyAccess = true)
    public static void aWrongBatteryBurnsAPanel(GameTestHelper h) {
        if (RadioGameTests.skip(h, "aWrongBatteryBurnsAPanel")) {
            return;
        }
        prepare(h, NOON);
        BlockPos rel = layRow(h, 1).get(0), batteryRel = new BlockPos(5, 2, 3);
        h.setBlock(batteryRel, VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        LevelGrid grid = LevelGrid.get(h.getLevel());
        BlockPos at = h.absolutePos(rel), battery = h.absolutePos(batteryRel);
        grid.ensureDevice(at, h.getLevel().getBlockState(at));
        grid.ensureDevice(battery, h.getLevel().getBlockState(battery));
        CableLink wire = grid.connect(at, 0, battery, 1, Wire.Gauge.HEAVY, 3);
        grid.connect(at, 1, battery, 0, Wire.Gauge.HEAVY, 3);
        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(h.getBlockState(rel).getValue(SolarBlock.BURNT), "burnt"))
            .thenExecute(() -> {
                grid.disconnect(wire);
                Player player = h.makeMockPlayer(GameType.SURVIVAL);
                ItemStack diodes = new ItemStack(VoltaicItems.component(BoardDesign.Kind.SCHOTTKY), 2);
                h.getBlockState(rel).useItemOn(diodes, h.getLevel(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
                h.assertTrue(diodes.getCount() == 1 && !h.getBlockState(rel).getValue(SolarBlock.BURNT), "a new diode mends it");
            })
            .thenWaitUntil(() -> h.assertTrue(panel(h, rel).voltage() > 35, "it works again: " + panel(h, rel).voltage()))
            .thenExecute(() -> prepare(h, NOON))
            .thenSucceed();
    }
}
