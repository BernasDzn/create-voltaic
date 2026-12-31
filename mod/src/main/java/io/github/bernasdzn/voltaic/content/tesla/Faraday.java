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
package io.github.bernasdzn.voltaic.content.tesla;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/** Metal all round a body carries a spark past it: a full suit of chain mail is what coil builders wear to be struck for show. */
public final class Faraday {
    public static final TagKey<Item> CONDUCTS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("voltaic", "conductive_armor"));
    public static final TagKey<EntityType<?>> METAL = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("voltaic", "spark_proof"));

    private Faraday() {}

    public static boolean protects(LivingEntity e) {
        if (e.getType().is(METAL)) {
            return true;
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && !e.getItemBySlot(slot).is(CONDUCTS)) {
                return false;
            }
        }
        return true;
    }
}
