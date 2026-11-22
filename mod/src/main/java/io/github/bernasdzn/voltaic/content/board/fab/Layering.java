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

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.board.DesignItem;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import net.minecraft.world.item.ItemStack;

/**
 * Layered boards on the fab line. A double-sided board is drilled from double-sided
 * laminate into a drilled panel, which is plated through in a basin under electrodes
 * and comes out an ordinary drilled board (from there on it takes the single-sided
 * steps). A 4-layer board starts as an inner core: double-sided laminate taken through
 * resist, UV, develop, etch and strip as its own items (it is never drilled), then
 * bonded between two bonding sheets into a multilayer blank, drilled into a panel and
 * plated like a double-sided board.
 */
public final class Layering {
    /**
     * Charge that plates a board through, coulombs: 25 \u00b5m of copper over both faces of a
     * 41 mm board (0.0034 m\u00b2, holes included) is 0.76 g, at two electrons an atom.
     */
    public static final double PLATING_CHARGE = 2300;
    /** Plated holes wick the solder through: this much of a cold pot's bad joints happen. */
    public static final float PLATED_COLD_JOINTS = 0.5f;

    private Layering() {}

    /** Copper layers of the design on a board or mask; 1 if it has none. */
    public static int layers(ItemStack s) {
        BoardDesign d = DesignItem.design(s);
        return d == null ? 1 : d.layers();
    }

    /** One of an inner core's stages. */
    public static boolean isCore(ItemStack s) {
        return s.is(VoltaicItems.LAMINATED_CORE.get()) || s.is(VoltaicItems.EXPOSED_CORE.get())
            || s.is(VoltaicItems.DEVELOPED_CORE.get()) || s.is(VoltaicItems.ETCHED_CORE.get())
            || s.is(VoltaicItems.INNER_CORE.get());
    }

    /** The stock a design is drilled from: single-sided, double-sided, or a bonded multilayer blank of that design. */
    public static boolean stockFor(ItemStack stock, BoardDesign mask) {
        return switch (mask.layers()) {
            case 1 -> stock.is(VoltaicItems.BLANK_CIRCUIT_CARD.get());
            case 2 -> stock.is(VoltaicItems.DOUBLE_SIDED_LAMINATE.get());
            default -> stock.is(VoltaicItems.MULTILAYER_BLANK.get()) && sameArtwork(DesignItem.design(stock), mask);
        };
    }

    /** Whether two designs make the same copper and holes (names and supplies aside). */
    public static boolean sameArtwork(BoardDesign a, BoardDesign b) {
        return a != null && b != null && a.layers() == b.layers() && a.planeMask() == b.planeMask()
            && a.parts().equals(b.parts()) && a.pins().equals(b.pins());
    }
}
