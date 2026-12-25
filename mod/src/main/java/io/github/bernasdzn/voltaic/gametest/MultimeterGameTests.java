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

import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.tools.MeterReader;
import io.github.bernasdzn.voltaic.content.tools.MultimeterItem;
import io.github.bernasdzn.voltaic.network.MeterReadingPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What the multimeter reads off a block, and between its two leads. */
@GameTestHolder("voltaic")
@PrefixGameTestTemplate(false)
public final class MultimeterGameTests {
    private MultimeterGameTests() {}

    @GameTest(template = "bench", timeoutTicks = 100)
    public static void multimeterReadsBetweenItsLeads(GameTestHelper h) {
        if (RadioGameTests.skip(h, "multimeterReadsBetweenItsLeads")) {
            return;
        }
        h.setBlock(new BlockPos(2, 2, 3), VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        h.setBlock(new BlockPos(5, 2, 3), VoltaicBlocks.LEAD_ACID_BATTERY.getDefaultState());
        ServerLevel level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(2, 2, 3)), b = h.absolutePos(new BlockPos(5, 2, 3));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(Vec3.atCenterOf(a.north(2)));
        ItemStack stack = new ItemStack(VoltaicItems.MULTIMETER.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        MultimeterItem meter = VoltaicItems.MULTIMETER.get();
        h.runAfterDelay(10, () -> {
            MeterReadingPayload block = MeterReader.read(level, p, stack, a, 0, false);
            h.assertTrue(block.volts() > 90 && block.volts() < 140, "a battery reads its voltage: " + block.volts());
            h.assertTrue(!block.rows().isEmpty(), "and its charge");

            meter.useOnTerminal(level, p, stack, a, 0);
            MeterReadingPayload pointed = MeterReader.read(level, p, stack, a, 1, true);
            h.assertTrue(Math.abs(pointed.volts() + block.volts()) < 0.1, "black on +, the red one held on -: " + pointed.volts());
            meter.useOnTerminal(level, p, stack, a, 1);
            MeterReadingPayload clipped = MeterReader.read(level, p, stack, null, 0, false);
            h.assertTrue(clipped.volts() == pointed.volts(), "clipped on, it reads the same: " + clipped.volts());

            meter.useOnTerminal(level, p, stack, b, 0);
            MeterReadingPayload apart = MeterReader.read(level, p, stack, null, 0, false);
            h.assertTrue(Double.isNaN(apart.volts()) && apart.rows().size() == 1, "nothing between two circuits");

            meter.useOnTerminal(level, p, stack, b, 0);
            h.assertTrue(MultimeterItem.leads(level, stack).red() == null, "a click on its own terminal takes a lead off");
            p.setPos(Vec3.atCenterOf(a.north((int) MultimeterItem.REACH + 2)));
            MeterReader.read(level, p, stack, null, 0, false);
            h.assertTrue(!MultimeterItem.leads(level, stack).any(), "out of reach, the other comes off too");
            h.succeed();
        });
    }
}
