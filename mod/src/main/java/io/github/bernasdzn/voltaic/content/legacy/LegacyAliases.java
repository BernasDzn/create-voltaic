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
package io.github.bernasdzn.voltaic.content.legacy;

import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Items of removed machines and supplies, pointed at what replaced them so stacks in old
 * worlds' chests and inventories become the replacement instead of vanishing.
 */
@EventBusSubscriber(modid = Voltaic.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class LegacyAliases {
    private LegacyAliases() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        if (!event.getRegistryKey().equals(Registries.ITEM)) {
            return;
        }
        var items = event.getRegistry(Registries.ITEM);
        alias(items, "process_tank", "create", "basin");
        alias(items, "laminator", "create", "mechanical_press");
        alias(items, "screen_printer", "create", "spout");
        alias(items, "electrolytic_refinery", Voltaic.MOD_ID, "electrodes");
        alias(items, "green_mask_ink", Voltaic.MOD_ID, "green_mask_ink_bucket");
        alias(items, "white_legend_ink", Voltaic.MOD_ID, "white_legend_ink_bucket");
        alias(items, "engineers_handbook", "minecraft", "book"); // the guide opens with a key now
    }

    private static void alias(net.minecraft.core.Registry<?> registry, String from, String ns, String to) {
        registry.addAlias(Voltaic.asResource(from), ResourceLocation.fromNamespaceAndPath(ns, to));
    }
}
