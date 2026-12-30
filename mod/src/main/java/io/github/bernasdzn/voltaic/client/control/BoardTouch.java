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
package io.github.bernasdzn.voltaic.client.control;

import io.github.bernasdzn.voltaic.content.control.MimicBoardBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The game repeats a click for as long as the button is held. On a mimic board one press is one touch: the second, which works a
 * breaker, has to be meant.
 */
public final class BoardTouch {
    private BoardTouch() {}

    /** The button has not been let go since it touched a board. */
    private static boolean touched;

    public static void init() {
        NeoForge.EVENT_BUS.addListener(BoardTouch::onUse);
        NeoForge.EVENT_BUS.addListener(BoardTouch::onTick);
    }

    private static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || event.isCanceled() || mc.level == null || !(mc.hitResult instanceof BlockHitResult hit)
            || !(mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof MimicBoardBlock)) {
            return;
        }
        if (touched) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
        touched = true;
    }

    private static void onTick(ClientTickEvent.Post event) {
        if (!Minecraft.getInstance().options.keyUse.isDown()) {
            touched = false;
        }
    }
}
