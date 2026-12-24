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
package io.github.bernasdzn.voltaic.content.thermopile;

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** The thermopile in the hand: what its cells have suffered stays with it, shown as a durability bar. */
public class ThermopileItem extends BlockItem {
    public ThermopileItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** How much of the cells is gone, 0 to 1 (molten). */
    public static float wear(ItemStack stack) {
        Float w = stack.get(VoltaicDataComponents.THERMOPILE_WEAR.get());
        return w == null ? 0 : w;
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
        tooltip.add(Component.translatable("voltaic.thermopile.tooltip").withStyle(ChatFormatting.GRAY));
        float wear = wear(stack);
        if (wear > 0) {
            tooltip.add((wear >= 1 ? Component.translatable("voltaic.thermopile.molten", ThermopileBlock.REPAIR_ZINC)
                : Component.translatable("voltaic.thermopile.worn", String.format(Locale.ROOT, "%.0f", Math.max(1, 100 * wear))))
                .withStyle(ChatFormatting.RED));
        }
    }
}
