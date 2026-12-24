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
package io.github.bernasdzn.voltaic.content.board;

import com.simibubi.create.AllBlocks;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

/**
 * The casing over a placed board: a plate that hides its copper and chips and lets the parts
 * a hand or an eye needs through it (see {@link PanelLayout}). A click with one of Create's
 * casings puts it on, the wrench takes it off; the casing isn't used up, as on a shaft.
 */
public enum BoardCover implements StringRepresentable {
    NONE, ANDESITE, BRASS, COPPER, RAILWAY;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The cover {@code stack} makes, or {@link #NONE}. */
    public static BoardCover of(ItemStack stack) {
        if (AllBlocks.ANDESITE_CASING.isIn(stack)) {
            return ANDESITE;
        }
        if (AllBlocks.BRASS_CASING.isIn(stack)) {
            return BRASS;
        }
        if (AllBlocks.COPPER_CASING.isIn(stack)) {
            return COPPER;
        }
        return AllBlocks.RAILWAY_CASING.isIn(stack) ? RAILWAY : NONE;
    }
}
