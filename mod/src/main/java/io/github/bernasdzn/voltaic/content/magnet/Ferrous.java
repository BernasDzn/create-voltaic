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
package io.github.bernasdzn.voltaic.content.magnet;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bernasdzn.voltaic.Voltaic;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * How much of an item or block is soft iron or steel, as the volume fraction an electromagnet
 * pulls on. It is read from the {@code voltaic:ferrous} data maps (one for items, one for
 * blocks), so a pack can add its own iron things; anything not listed is not magnetic.
 */
public final class Ferrous {
    /** The data map value: {@code fraction} of the thing's volume that is soft iron, 0 to 1. */
    public record Fraction(float fraction) {
        public static final Codec<Fraction> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.floatRange(0, 1).fieldOf("fraction").forGetter(Fraction::fraction)).apply(i, Fraction::new));
    }

    public static final DataMapType<net.minecraft.world.item.Item, Fraction> ITEM = DataMapType.builder(
        ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "ferrous"), Registries.ITEM, Fraction.CODEC).build();
    public static final DataMapType<net.minecraft.world.level.block.Block, Fraction> BLOCK = DataMapType.builder(
        ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "ferrous"), Registries.BLOCK, Fraction.CODEC).build();

    /** Entities that are iron through and through: iron golems and every kind of minecart. */
    public static final TagKey<EntityType<?>> ENTITIES = TagKey.create(Registries.ENTITY_TYPE,
        ResourceLocation.fromNamespaceAndPath(Voltaic.MOD_ID, "ferrous_entities"));

    private Ferrous() {}

    /** Share of the stack's item that is soft iron, 0 when it is not magnetic or empty. */
    @SuppressWarnings("deprecation")
    public static double fraction(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        Fraction f = stack.getItem().builtInRegistryHolder().getData(ITEM);
        return f == null ? 0 : f.fraction();
    }

    /** Share of the block that is soft iron, 0 when it is not magnetic. */
    @SuppressWarnings("deprecation")
    public static double fraction(BlockState state) {
        Fraction f = state.getBlock().builtInRegistryHolder().getData(BLOCK);
        return f == null ? 0 : f.fraction();
    }

    @EventBusSubscriber(modid = Voltaic.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Register {
        private Register() {}

        @SubscribeEvent
        public static void onRegister(RegisterDataMapTypesEvent event) {
            event.register(ITEM);
            event.register(BLOCK);
        }
    }
}
