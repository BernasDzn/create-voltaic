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
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/**
 * A printed circuit card: a board design etched onto a blank card at the drafting
 * table. Slot it into a card frame to run it.
 */
public class CircuitCardItem extends Item {
    public CircuitCardItem(Properties properties) {
        super(properties);
    }

    /** A fresh card carrying {@code design}. */
    public static ItemStack make(BoardDesign design) {
        ItemStack stack = new ItemStack(VoltaicItems.CIRCUIT_CARD.get());
        stack.set(VoltaicDataComponents.BOARD_DESIGN.get(), design.encode());
        return stack;
    }

    /** The design on a card, or null if it has none (or it's unreadable). */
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

    public static boolean isBurnt(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(VoltaicDataComponents.BURNT.get()));
    }

    @Override
    public Component getName(ItemStack stack) {
        BoardDesign d = design(stack);
        String key = isBurnt(stack) ? "item.voltaic.circuit_card.burnt" : "item.voltaic.circuit_card.named";
        if (d != null && !d.name().isBlank()) {
            return Component.translatable(key, d.name());
        }
        return isBurnt(stack) ? Component.translatable("item.voltaic.circuit_card.burnt_plain") : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BoardDesign d = design(stack);
        if (d == null) {
            tooltip.add(Component.translatable("voltaic.card.tooltip.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (isBurnt(stack)) {
            tooltip.add(Component.translatable("voltaic.card.tooltip.burnt").withStyle(ChatFormatting.RED));
        }
        tooltip.add(Component.translatable("voltaic.card.tooltip.supply",
            String.format(Locale.ROOT, "%s", BoardDesign.formatValue(d.supplyVoltage()))).withStyle(ChatFormatting.GOLD));
        int semis = d.partCount(BoardDesign.Kind.NMOS) + d.partCount(BoardDesign.Kind.PMOS)
            + d.partCount(BoardDesign.Kind.DIODE);
        int passives = d.parts().size() - semis - d.partCount(BoardDesign.Kind.WIRE);
        tooltip.add(Component.translatable("voltaic.card.tooltip.parts", passives, semis).withStyle(ChatFormatting.GRAY));
        MutableComponent pins = Component.translatable("voltaic.card.tooltip.pins");
        for (int k = 1; k <= BoardDesign.SIGNAL_PORTS; k++) {
            BoardDesign.PinKind kind = d.portKind(k);
            pins.append(" " + k + ":").append(Component.translatable(kind == BoardDesign.PinKind.IN ? "voltaic.card.pin.in"
                : kind == BoardDesign.PinKind.OUT ? "voltaic.card.pin.out" : "voltaic.card.pin.none"));
        }
        tooltip.add(pins.withStyle(ChatFormatting.DARK_AQUA));
    }

    /** What printing a design costs, besides the blank card. */
    public record Cost(int copperNuggets, int redstone) {
        public static Cost of(BoardDesign d) {
            int semis = d.partCount(BoardDesign.Kind.NMOS) + d.partCount(BoardDesign.Kind.PMOS)
                + d.partCount(BoardDesign.Kind.DIODE);
            int passives = d.parts().size() - semis - d.partCount(BoardDesign.Kind.WIRE);
            return new Cost(passives, (semis + 1) / 2);
        }
    }
}
