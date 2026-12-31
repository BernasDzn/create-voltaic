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

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

/** A chip of a player's own in its package. It carries the sheet that was etched on it, and goes on boards that ask for that chip. */
public class CustomChipItem extends DesignItem {
    public CustomChipItem(Properties properties) {
        super(properties);
    }

    /** {@code count} finished chips of {@code sheet}. */
    public static ItemStack make(BoardDesign sheet, int count) {
        return withDesign(new ItemStack(VoltaicItems.CUSTOM_CHIP.get(), count), sheet);
    }

    private static final Map<String, String> PACKED = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > 256;
        }
    });

    /** The chip on a stack (a finished one, a die, or a wafer of them), as a board's part has it, or null if there is none that works. */
    @Nullable
    public static String text(ItemStack stack) {
        String sheet = stack.get(io.github.bernasdzn.voltaic.VoltaicDataComponents.BOARD_DESIGN.get());
        if (sheet == null || !BoardDesign.isDie(sheet)) {
            return null;
        }
        String text = PACKED.computeIfAbsent(sheet, s -> {
            BoardDesign d = design(stack);
            return d == null ? "" : ChipDesign.pack(d);
        });
        ChipDesign chip = ChipDesign.of(text);
        return chip == null || !chip.isSound() ? null : text;
    }

    /** The chip on a stack, or null. */
    @Nullable
    public static ChipDesign chip(ItemStack stack) {
        String text = text(stack);
        return text == null ? null : ChipDesign.of(text);
    }

    /** Whether a stack is of the very chip that {@code part} of a board is: the same circuit on the same pads, whatever it is called. */
    public static boolean is(ItemStack stack, BoardDesign.Part part) {
        if (!stack.is(VoltaicItems.CUSTOM_CHIP.get())) {
            return false;
        }
        String text = text(stack);
        if (text == null) {
            return false;
        }
        return same(text, part.text());
    }

    private static boolean same(@Nullable String a, @Nullable String b) {
        if (a == null || b == null || a.equals(b)) {
            return a != null && a.equals(b);
        }
        ChipDesign one = ChipDesign.of(a), other = ChipDesign.of(b);
        return one != null && other != null && one.design().sameLayout(other.design());
    }

    /** Whether one item does for both. */
    private static boolean same(BoardDesign.Part a, BoardDesign.Part b) {
        return a.kind() == b.kind() && (!a.kind().isCustom() || same(a.text(), b.text()));
    }

    private static final Map<String, ItemStack> STACKS = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ItemStack> eldest) {
            return size() > 128;
        }
    });

    /** The finished chip that a board's part is made of, by the part's text. */
    public static ItemStack of(String text) {
        return STACKS.computeIfAbsent(text, t -> {
            ChipDesign chip = ChipDesign.of(t);
            return chip == null ? new ItemStack(VoltaicItems.CUSTOM_CHIP.get()) : make(chip.design(), 1);
        }).copy();
    }

    /**
     * One line of a board's list of parts.
     *
     * @param part one of them
     */
    public record Need(BoardDesign.Part part, int count) {
        public boolean isMetBy(ItemStack stack) {
            return part.kind().isCustom() ? is(stack, part) : stack.is(VoltaicItems.component(part.kind()));
        }

        public Component description() {
            return part.kind().isCustom() ? Component.literal(part.marking()).append(" (")
                .append(VoltaicItems.CUSTOM_CHIP.get().getDescription()).append(")")
                : VoltaicItems.component(part.kind()).getDescription();
        }

        /** The item, with what is on it for a player's own chip. */
        public ItemStack stack() {
            return part.kind().isCustom() ? of(part.text()) : new ItemStack(VoltaicItems.component(part.kind()));
        }
    }

    /** The parts a design needs, item by item: chips of a player's own each by what is on them (traces and vias are copper, not parts). */
    public static List<Need> needs(BoardDesign d) {
        List<Need> needs = new ArrayList<>();
        d.parts().stream().filter(p -> VoltaicItems.component(p.kind()) != null).sorted(java.util.Comparator.comparing(BoardDesign.Part::kind))
            .forEach(p -> {
                for (int i = 0; i < needs.size(); i++) {
                    if (same(needs.get(i).part, p)) {
                        needs.set(i, new Need(needs.get(i).part, needs.get(i).count + 1));
                        return;
                    }
                }
                needs.add(new Need(p, 1));
            });
        return needs;
    }

    @Override
    public Component getName(ItemStack stack) {
        BoardDesign d = design(stack);
        return d == null || d.name().isBlank() ? super.getName(stack)
            : Component.translatable("item.voltaic.card.named", super.getName(stack), d.name());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ChipDesign chip = chip(stack);
        if (chip == null) {
            tooltip.add(Component.translatable("voltaic.chip_item.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        describe(chip, tooltip);
        StringBuilder leads = new StringBuilder();
        String[] names = chip.leadNames();
        for (int i = 0; i < names.length; i++) {
            if (names[i] != null) {
                leads.append(leads.isEmpty() ? "" : "  ").append(i + 1).append(' ').append(names[i]);
            }
        }
        tooltip.add(Component.literal(leads.toString()).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("voltaic.chip_item.use").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** How big a chip is, in a line. */
    static void describe(ChipDesign chip, List<Component> tooltip) {
        tooltip.add(Component.translatable("voltaic.chip_item.size", chip.transistors(), chip.kind().leads()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("voltaic.card.tooltip.supply", BoardDesign.formatValue(chip.design().supplyVoltage()))
            .withStyle(ChatFormatting.GOLD));
    }
}
