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
package io.github.bernasdzn.voltaic.content.telegraph;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A length of Morse tape to read: punched by a perforator, or inked by a register. Use it to look along it. */
public class TapeItem extends Item {
    private final boolean inked;

    public TapeItem(Properties properties, boolean inked) {
        super(properties.stacksTo(1));
        this.inked = inked;
    }

    public static TapeItem punched(Properties properties) {
        return new TapeItem(properties, false);
    }

    public static TapeItem inked(Properties properties) {
        return new TapeItem(properties, true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            ItemStack stack = player.getItemInHand(hand);
            io.github.bernasdzn.voltaic.client.telegraph.TapeScreen.view(stack.getHoverName(),
                inked ? MorseTape.ink(stack) : MorseTape.holes(stack), inked);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (inked) {
            tooltip.add(Component.translatable("item.voltaic.inked_tape.length",
                String.format(java.util.Locale.ROOT, "%.1f", MorseTape.ink(stack).length() / 20.0))
                .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("item.voltaic.punched_tape.length", MorseTape.holes(stack).length())
                .withStyle(ChatFormatting.GRAY));
        }
    }
}
