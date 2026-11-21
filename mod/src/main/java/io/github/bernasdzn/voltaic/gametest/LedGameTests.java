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
import io.github.bernasdzn.voltaic.content.lamp.LedPilotLightBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
public final class LedGameTests {
    private LedGameTests() {}

    /**
     * A 24 V supply wired to a pilot light rated 24 V: it lights; cut a wire and it goes dark;
     * rerated to 6 V on 24 V it burns out; rerated back and given a fresh insert, it lights again
     * with its wires still on. Waits on conditions, never on a number of ticks.
     */
    @GameTest(template = "bench", timeoutTicks = 400)
    public static void pilotLightFollowsItsCircuit(GameTestHelper h) {
        if (RadioGameTests.skip(h, "pilotLightFollowsItsCircuit")) {
            return;
        }
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(1, 2, 1), new BlockPos(7, 4, 7))) {
            h.setBlock(at, Blocks.AIR.defaultBlockState());
        }
        BlockPos srcRel = new BlockPos(2, 2, 2);
        BlockPos ledRel = new BlockPos(5, 2, 2);
        h.setBlock(srcRel, VoltaicBlocks.CREATIVE_DC_SOURCE.getDefaultState());
        h.setBlock(ledRel, VoltaicBlocks.LED_PILOT_LIGHT.getDefaultState()
            .setValue(LedPilotLightBlock.RATING, 2).setValue(LedPilotLightBlock.COLOR,
                io.github.bernasdzn.voltaic.content.lamp.LedColour.GREEN));
        BlockPos src = h.absolutePos(srcRel), led = h.absolutePos(ledRel);
        LevelGrid grid = LevelGrid.get(h.getLevel());
        grid.ensureDevice(src, h.getLevel().getBlockState(src));
        grid.ensureDevice(led, h.getLevel().getBlockState(led));
        grid.connect(src, 0, led, 0, Wire.Gauge.LIGHT, 3.5);
        grid.connect(src, 1, led, 1, Wire.Gauge.LIGHT, 3.5);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(led), Direction.NORTH, led, false);

        h.startSequence()
            .thenWaitUntil(() -> h.assertTrue(lit(h, led), "lights on its rated supply"))
            .thenExecute(() -> {
                h.assertTrue(grid.device(led) instanceof LedDevice d && d.brightness() > 0.8,
                    "full output at 24 V");
                grid.disconnect(grid.findCable(src, 0, led, 0));
            })
            .thenWaitUntil(() -> h.assertTrue(!lit(h, led) && light(h, led) == 0, "dark with a wire cut"))
            .thenExecute(() -> {
                grid.connect(src, 0, led, 0, Wire.Gauge.LIGHT, 3.5);
                // two steps back from 24 V: 12 V, then 6 V
                p.setShiftKeyDown(true);
                h.getLevel().getBlockState(led).useWithoutItem(h.getLevel(), p, hit);
                h.getLevel().getBlockState(led).useWithoutItem(h.getLevel(), p, hit);
                p.setShiftKeyDown(false);
                h.assertTrue(LedPilotLightBlock.ratedVoltage(h.getLevel().getBlockState(led)) == 6, "rerated to 6 V");
            })
            .thenWaitUntil(() -> h.assertTrue(h.getLevel().getBlockState(led).getValue(LedPilotLightBlock.BURNT),
                "a 6 V light on 24 V burns out"))
            .thenExecute(() -> {
                h.assertTrue(!lit(h, led), "a burnt light is dark");
                h.getLevel().getBlockState(led).useWithoutItem(h.getLevel(), p, hit);
                h.getLevel().getBlockState(led).useWithoutItem(h.getLevel(), p, hit);
                ItemStack fresh = VoltaicBlocks.LED_PILOT_LIGHT.asStack();
                p.setItemInHand(InteractionHand.MAIN_HAND, fresh);
                BlockState s = h.getLevel().getBlockState(led);
                s.useItemOn(fresh, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(fresh.isEmpty(), "the fresh insert is used up");
                h.assertTrue(!h.getLevel().getBlockState(led).getValue(LedPilotLightBlock.BURNT), "insert swapped");
                h.assertTrue(grid.findCable(src, 1, led, 1) != null, "the wires stay on");
            })
            .thenWaitUntil(() -> h.assertTrue(lit(h, led), "lights again"))
            .thenSucceed();
    }

    private static boolean lit(GameTestHelper h, BlockPos abs) {
        return h.getLevel().getBlockState(abs).getValue(LedPilotLightBlock.LIT);
    }

    private static int light(GameTestHelper h, BlockPos abs) {
        return h.getLevel().getBlockState(abs).getValue(LedPilotLightBlock.LIGHT);
    }
}
