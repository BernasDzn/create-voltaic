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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Carries a board's data through Create's processing. A Create recipe makes its outputs
 * from scratch, so a board coming out of a basin or from under a spout would lose its
 * design and fabrication record. Outputs in {@link #KEEPS} instead start as the input
 * board (every data component it had) turned into the output item, with the recipe
 * output's own components applied on top.
 */
public final class BoardData {
    /** Recipe outputs that take over the data of the board that went in. */
    public static final TagKey<Item> KEEPS = ItemTags.create(Voltaic.asResource("keeps_board_data"));

    private BoardData() {}

    /** Whether a stack is a board carrying a design. */
    public static boolean isBoard(ItemStack stack) {
        return !stack.isEmpty() && stack.has(VoltaicDataComponents.BOARD_DESIGN.get());
    }

    /** Whether a masked board has had its white legend printed on (it speeds up assembly). */
    public static boolean hasLegend(ItemStack s) {
        return Boolean.TRUE.equals(s.get(VoltaicDataComponents.LEGEND.get()));
    }

    /** {@code output} with {@code board}'s data, if it is a board-keeping output; else {@code output}. */
    public static ItemStack carry(ItemStack board, ItemStack output) {
        if (!isBoard(board) || output.isEmpty() || !output.is(KEEPS)) {
            return output;
        }
        ItemStack result = new ItemStack(output.getItemHolder(), output.getCount(), board.getComponentsPatch());
        result.applyComponents(output.getComponentsPatch());
        return result;
    }

    /** What a saw makes of {@code wafer}: as many dies as there are on it for each the recipe gives, with the wafer's circuit on them. */
    public static List<ItemStack> parted(ItemStack wafer, List<ItemStack> outputs) {
        if (!isBoard(wafer)) {
            return outputs;
        }
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack s : outputs) {
            ItemStack out = carry(wafer, s);
            if (s.is(io.github.bernasdzn.voltaic.VoltaicItems.CHIP_DIE.get())) {
                var chip = io.github.bernasdzn.voltaic.content.board.CustomChipItem.chip(wafer);
                for (int left = s.getCount() * (chip == null ? 1 : chip.diesPerWafer()); left > 0; left -= out.getMaxStackSize()) {
                    result.add(out.copyWithCount(Math.min(left, out.getMaxStackSize())));
                }
            } else {
                result.add(out);
            }
        }
        return result;
    }

    /** {@link #carry} over a list of outputs, in place order kept. */
    public static List<ItemStack> carryAll(ItemStack board, List<ItemStack> outputs) {
        if (!isBoard(board)) {
            return outputs;
        }
        List<ItemStack> result = new ArrayList<>(outputs.size());
        for (ItemStack s : outputs) {
            result.add(carry(board, s));
        }
        return result;
    }
}
