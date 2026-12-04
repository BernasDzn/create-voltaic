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
package io.github.bernasdzn.voltaic.content.lamp;

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A light bulb for a {@link LampBlock lamp socket}. Right-click a socket to screw it in (any
 * bulb already there comes out into your hand). A bulb taken out keeps the wear on its filament,
 * shown as a durability bar.
 */
public class LampBulbItem extends Item {
    private final LampBulb bulb;

    public LampBulbItem(Properties properties, LampBulb bulb) {
        super(properties);
        this.bulb = bulb;
    }

    public LampBulb bulb() {
        return bulb;
    }

    /** Fraction of the filament's life used. */
    public static float wear(ItemStack stack) {
        Float w = stack.get(VoltaicDataComponents.FILAMENT_WEAR.get());
        return w == null ? 0 : w;
    }

    /** A bulb of this kind with {@code wear} of its life used. */
    public ItemStack stack(double wear) {
        ItemStack stack = new ItemStack(this);
        if (wear > 0) {
            stack.set(VoltaicDataComponents.FILAMENT_WEAR.get(), (float) Math.min(wear, 0.9999));
        }
        return stack;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return wear(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13 * (1 - wear(stack)));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(Math.max(0, 1 - wear(stack)) / 3f, 1, 1);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("voltaic.bulb.rating", fmt(bulb.volts()), fmt(bulb.watts()))
            .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("voltaic.bulb.output", fmt(bulb.lumens()),
            LampBulb.lightLevel(bulb.lumens()), fmt(bulb.lifeHours())).withStyle(ChatFormatting.GRAY));
        float wear = wear(stack);
        if (wear > 0) {
            tooltip.add(Component.translatable("voltaic.bulb.used", String.format(Locale.ROOT, "%.0f", 100 * wear))
                .withStyle(ChatFormatting.GRAY));
        }
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.0f", v);
    }
}
