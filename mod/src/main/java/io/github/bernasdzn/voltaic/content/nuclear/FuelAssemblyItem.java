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
package io.github.bernasdzn.voltaic.content.nuclear;

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import io.github.bernasdzn.voltaic.solver.reactor.Fuel;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A bundle of 640 steel tubes full of uranium dioxide. Fresh it can be carried about; once used, better not. */
public class FuelAssemblyItem extends Item {
    public FuelAssemblyItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Fuelled f = stack.get(VoltaicDataComponents.FUELLED.get());
        Level level = context.level();
        if (f == null || level == null) {
            lines.add(Component.translatable("voltaic.fuel.fresh", percent(Fuel.ENRICHMENT)).withStyle(ChatFormatting.GRAY));
            return;
        }
        Fuel fuel = Fuelled.of(stack, level);
        lines.add(Component.translatable("voltaic.fuel.used", percent(fuel.fissile())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("voltaic.fuel.glow", io.github.bernasdzn.voltaic.util.Units.si(fuel.glow() / 1000, "W"),
            Radiation.text(Radiation.ofFuel(fuel))).withStyle(ChatFormatting.GOLD));
        if (fuel.broken() > 0.02) {
            lines.add(Component.translatable("voltaic.fuel.broken").withStyle(ChatFormatting.RED));
        }
    }

    static String percent(double share) {
        return String.format(Locale.ROOT, "%.1f", share * 100);
    }

    /** What of its fuel is left, as a bar. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return stack.has(VoltaicDataComponents.FUELLED.get());
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13 * (float) left(stack));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return net.minecraft.util.Mth.hsvToRgb((float) left(stack) * 0.33f, 0.9f, 0.9f);
    }

    private static double left(ItemStack stack) {
        Fuelled f = stack.get(VoltaicDataComponents.FUELLED.get());
        return f == null || f.state().size() <= Fuel.BURNUP ? 1 : Fuel.left(f.state().get(Fuel.BURNUP));
    }
}
