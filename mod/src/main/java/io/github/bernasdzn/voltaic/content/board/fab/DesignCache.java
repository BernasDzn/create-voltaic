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

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The design read off the board in a machine, kept while that board stays: machines ask every tick. */
final class DesignCache {
    private String text;
    @Nullable
    private BoardDesign design;
    @Nullable
    private Boolean sound;

    /** The design on {@code stack}, or null. Not to be changed: it is shared. */
    @Nullable
    BoardDesign of(ItemStack stack) {
        String now = stack.get(VoltaicDataComponents.BOARD_DESIGN.get());
        if (now == null) {
            return null;
        }
        if (!now.equals(text)) {
            text = now;
            design = DesignItem.design(stack);
            sound = null;
        }
        return design;
    }

    /** The design on {@code stack} if a board can be made to it, or null. */
    @Nullable
    BoardDesign soundOf(ItemStack stack) {
        BoardDesign d = of(stack);
        if (d == null) {
            return null;
        }
        if (sound == null) {
            sound = new Board(d).problems().isEmpty();
        }
        return sound ? d : null;
    }
}
