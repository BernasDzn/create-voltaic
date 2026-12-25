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
package io.github.bernasdzn.voltaic.client.bus;

import io.github.bernasdzn.voltaic.content.bus.LedScreenBlockEntity;
import io.github.bernasdzn.voltaic.network.LedScreenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/** The client's end of screens and keyboards on a bus. */
public final class ClientBuses {
    private ClientBuses() {}

    public static void receive(LedScreenPayload news) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(news.pos()) instanceof LedScreenBlockEntity be) {
            be.receive(news);
        }
    }

    public static void sitDown(BlockPos keyboard) {
        Minecraft.getInstance().setScreen(new KeyboardScreen(keyboard));
    }
}
