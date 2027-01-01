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
package io.github.bernasdzn.voltaic.client.guide;

import io.github.bernasdzn.voltaic.client.ClientChallenges;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.Stage;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.stats.Stats;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * How far this player has come on the way through the mod. Nothing of its own is kept: the game's statistics know what they
 * have made, picked up and put down in this world, and the challenges what they have got working.
 */
final class Progress {
    /** Milliseconds between two times that the server is asked for the statistics. */
    private static final long ASK = 2000;
    private static long asked;

    private Progress() {}

    /** Called while progress is on show: has the server send what has changed in the statistics. */
    static void refresh() {
        long now = System.currentTimeMillis();
        if (now - asked > ASK && Minecraft.getInstance().getConnection() != null) {
            asked = now;
            Minecraft.getInstance().getConnection().send(
                new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.REQUEST_STATS));
        }
    }

    private static boolean had(Item item) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        StatsCounter stats = player.getStats();
        return stats.getValue(Stats.ITEM_CRAFTED, item) > 0 || stats.getValue(Stats.ITEM_USED, item) > 0
            || stats.getValue(Stats.ITEM_PICKED_UP, item) > 0 || player.getInventory().contains(new ItemStack(item));
    }

    private static boolean met(Stage.Step step) {
        return step.item() != null ? had(BuiltInRegistries.ITEM.get(step.item())) : ClientChallenges.isDone(step.challenge());
    }

    /** A stage is done with its challenges, however its parts were come by; one without any, with everything made. */
    static boolean done(Stage stage) {
        boolean proof = stage.steps().stream().anyMatch(s -> s.challenge() != null);
        return stage.steps().stream().filter(s -> !proof || s.challenge() != null).allMatch(Progress::met);
    }

    static boolean done(Stage stage, Stage.Step step) {
        return met(step) || done(stage);
    }

    /** The first stage to do, those of the main way before the branches; null with all of them done. */
    @Nullable
    static Stage current(GuideBook book) {
        List<Stage> all = book.stages();
        return all.stream().filter(s -> s.main() && !done(s)).findFirst()
            .orElseGet(() -> all.stream().filter(s -> !done(s)).findFirst().orElse(null));
    }

    /** Whether nothing at all has been done yet. */
    static boolean fresh(GuideBook book) {
        return book.stages().stream().flatMap(s -> s.steps().stream()).noneMatch(Progress::met);
    }

    /** The first step of a stage that is still to do, or null. */
    @Nullable
    static Stage.Step next(Stage stage) {
        return done(stage) ? null : stage.steps().stream().filter(s -> !met(s)).findFirst().orElse(null);
    }
}
