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

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * A board part-way through fabrication, or a photomask: it carries the design it is
 * being made to, and shows its name.
 */
public class DesignItem extends Item {
    public DesignItem(Properties properties) {
        super(properties);
    }

    /** {@code stack} with {@code design} written on it. */
    public static ItemStack withDesign(ItemStack stack, BoardDesign design) {
        stack.set(VoltaicDataComponents.BOARD_DESIGN.get(), design.encode());
        return stack;
    }

    /** The design on a stack, or null if it has none (or it's unreadable). */
    @Nullable
    public static BoardDesign design(ItemStack stack) {
        String text = stack.get(VoltaicDataComponents.BOARD_DESIGN.get());
        if (text == null) {
            return null;
        }
        try {
            return BoardDesign.decode(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BoardDesign d = design(stack);
        boolean core = io.github.bernasdzn.voltaic.content.board.fab.Layering.isCore(stack);
        if (d != null) {
            tooltip.add(Component.translatable("voltaic.card.tooltip.design",
                d.name().isBlank() ? Component.translatable("voltaic.card.tooltip.unnamed") : Component.literal(d.name()))
                .withStyle(ChatFormatting.GRAY));
        }
        if (d != null && d.isDie()) {
            io.github.bernasdzn.voltaic.solver.board.ChipDesign chip = CustomChipItem.chip(stack);
            if (chip != null) {
                CustomChipItem.describe(chip, tooltip);
                if (!stack.is(io.github.bernasdzn.voltaic.VoltaicItems.CHIP_DIE.get())) {
                    tooltip.add(Component.translatable("voltaic.chip_item.per_wafer", chip.diesPerWafer()).withStyle(ChatFormatting.GRAY));
                }
            }
        } else if (core) {
            tooltip.add(Component.translatable("voltaic.fab.tooltip.core").withStyle(ChatFormatting.GOLD));
        } else if (d != null && d.layers() > 1) {
            boolean unplated = stack.is(io.github.bernasdzn.voltaic.VoltaicItems.DRILLED_PANEL.get())
                || stack.is(io.github.bernasdzn.voltaic.VoltaicItems.MULTILAYER_BLANK.get());
            tooltip.add(Component.translatable(unplated ? "voltaic.fab.tooltip.layers" : "voltaic.fab.tooltip.layers_plated",
                d.layers()).withStyle(ChatFormatting.GRAY));
        }
    }
}
