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
package io.github.bernasdzn.voltaic.content.refinery;

import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * What the electrolytic refinery makes. Electrorefining recovers more metal than smelting
 * (an ingot and a third per crushed ore, against one), and the anode slime at the bottom
 * of a copper cell yields a little gold, as it does in real copper refineries.
 */
public final class RefineryRecipes {
    /** One output with a chance in [0, 1]. */
    public record Output(ResourceLocation item, int count, float chance) {}

    public record Recipe(List<Output> outputs) {}

    private static final Map<ResourceLocation, Recipe> RECIPES = Map.of(
        create("crushed_raw_copper"), new Recipe(List.of(
            new Output(mc("copper_ingot"), 1, 1), new Output(create("copper_nugget"), 3, 1),
            new Output(mc("gold_nugget"), 1, 0.1f))),
        create("crushed_raw_iron"), new Recipe(List.of(
            new Output(mc("iron_ingot"), 1, 1), new Output(mc("iron_nugget"), 3, 1))),
        create("crushed_raw_gold"), new Recipe(List.of(
            new Output(mc("gold_ingot"), 1, 1), new Output(mc("gold_nugget"), 3, 1))),
        create("crushed_raw_zinc"), new Recipe(List.of(
            new Output(create("zinc_ingot"), 1, 1), new Output(create("zinc_nugget"), 3, 1)))
    );

    private RefineryRecipes() {}

    private static ResourceLocation create(String path) {
        return ResourceLocation.fromNamespaceAndPath("create", path);
    }

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    @Nullable
    public static Recipe find(ItemStack input) {
        if (input.isEmpty()) {
            return null;
        }
        return RECIPES.get(BuiltInRegistries.ITEM.getKey(input.getItem()));
    }

    /** Rolls a recipe's outputs. */
    public static List<ItemStack> roll(Recipe recipe, RandomSource random) {
        return recipe.outputs().stream()
            .filter(o -> o.chance() >= 1 || random.nextFloat() < o.chance())
            .map(o -> {
                Item item = BuiltInRegistries.ITEM.get(o.item());
                return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, o.count());
            })
            .filter(s -> !s.isEmpty())
            .toList();
    }
}
