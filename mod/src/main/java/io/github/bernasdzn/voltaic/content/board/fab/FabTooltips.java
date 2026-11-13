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
package io.github.bernasdzn.voltaic.content.board.fab;

import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Goggle lines shared by the fabrication machines. */
public final class FabTooltips {
    private FabTooltips() {}

    public static Component line(Component c) {
        return Component.literal("     ").append(c);
    }

    /** What's in the machine and, if it's stuck, why ({@code blocker} is a lang key or null). */
    public static void status(List<Component> tooltip, BoardSlots slots, @Nullable String blocker) {
        if (slots.board().isEmpty()) {
            tooltip.add(line(Component.translatable("voltaic.fab.empty").withStyle(ChatFormatting.DARK_GRAY)));
        } else {
            BoardDesign d = DesignItem.design(slots.board());
            Component name = slots.board().getHoverName().copy();
            if (d != null && !d.name().isBlank()) {
                name = Component.translatable("item.voltaic.card.named", name, d.name());
            }
            tooltip.add(line(name.copy().withStyle(slots.hasInput() ? ChatFormatting.WHITE : ChatFormatting.GREEN)));
        }
        if (blocker != null && slots.hasInput()) {
            tooltip.add(line(Component.translatable(blocker).withStyle(ChatFormatting.GOLD)));
        }
    }
}
