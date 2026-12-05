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
package io.github.bernasdzn.voltaic;

import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import io.github.bernasdzn.voltaic.content.electrolysis.ElectrolysisRecipe;
import io.github.bernasdzn.voltaic.content.magnet.MagneticSeparationRecipe;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Voltaic's own Create processing recipe types. */
public enum VoltaicRecipeTypes implements IRecipeTypeInfo {
    /** Basin recipes run by electrodes over the basin: they finish once enough charge has passed. */
    ELECTROLYSIS("electrolysis", () -> ElectrolysisRecipe.Serializer.INSTANCE),
    /** Ore on a belt or depot under a magnet: the magnetic mineral is pulled out as items. */
    MAGNETIC_SEPARATION("magnetic_separation", () -> MagneticSeparationRecipe.Serializer.INSTANCE);

    private static final class Registers {
        static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Voltaic.MOD_ID);
        static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, Voltaic.MOD_ID);
    }

    private final ResourceLocation id;
    private final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<?>> serializer;
    private final DeferredHolder<RecipeType<?>, RecipeType<?>> type;

    VoltaicRecipeTypes(String name, Supplier<RecipeSerializer<?>> serializer) {
        this.id = Voltaic.asResource(name);
        this.serializer = Registers.SERIALIZERS.register(name, serializer);
        this.type = Registers.TYPES.register(name, () -> RecipeType.simple(id));
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends RecipeSerializer<?>> T getSerializer() {
        return (T) serializer.get();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
        return (RecipeType<R>) type.get();
    }

    static void register(IEventBus modEventBus) {
        Registers.SERIALIZERS.register(modEventBus);
        Registers.TYPES.register(modEventBus);
    }
}
