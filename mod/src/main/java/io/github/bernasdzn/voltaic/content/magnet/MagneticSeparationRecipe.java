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
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.bernasdzn.voltaic.VoltaicRecipeTypes;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

/**
 * Magnetic separation of an ore on a belt or depot under a magnet: the {@link #ingredient()} is
 * the ore, and each of the {@link #outputs()} is a magnetic mineral mixed into it. How much of it
 * the field takes depends on the mineral's volume susceptibility and density (see
 * {@link io.github.bernasdzn.voltaic.solver.grid.device.ElectromagnetDevice#weakLiftRatio}) and on
 * the {@link Output#chance()} that an item of the ore carries it at all.
 */
public class MagneticSeparationRecipe implements Recipe<SingleRecipeInput> {
    /**
     * One mineral: the item it comes out as, the chance per ore item that there is some, the
     * mineral's volume susceptibility (SI, dimensionless) and its density in kg/m&sup3;.
     */
    public record Output(ItemStack item, float chance, double susceptibility, double density) {
        public static final Codec<Output> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Output::item),
            Codec.floatRange(0, 1).fieldOf("chance").forGetter(Output::chance),
            Codec.doubleRange(0, 1e6).fieldOf("susceptibility").forGetter(Output::susceptibility),
            Codec.doubleRange(1, 1e5).fieldOf("density").forGetter(Output::density)
        ).apply(i, Output::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Output> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, Output::item,
            ByteBufCodecs.FLOAT, Output::chance,
            ByteBufCodecs.DOUBLE, Output::susceptibility,
            ByteBufCodecs.DOUBLE, Output::density,
            Output::new);
    }

    private final Ingredient ingredient;
    private final List<Output> outputs;

    public MagneticSeparationRecipe(Ingredient ingredient, List<Output> outputs) {
        this.ingredient = ingredient;
        this.outputs = List.copyOf(outputs);
    }

    public Ingredient ingredient() {
        return ingredient;
    }

    public List<Output> outputs() {
        return outputs;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return ingredient.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        return outputs.isEmpty() ? ItemStack.EMPTY : outputs.get(0).item().copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return outputs.isEmpty() ? ItemStack.EMPTY : outputs.get(0).item();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Serializer.INSTANCE;
    }

    @Override
    public RecipeType<?> getType() {
        return VoltaicRecipeTypes.MAGNETIC_SEPARATION.getType();
    }

    public static final class Serializer implements RecipeSerializer<MagneticSeparationRecipe> {
        public static final Serializer INSTANCE = new Serializer();

        private static final MapCodec<MagneticSeparationRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(MagneticSeparationRecipe::ingredient),
            Output.CODEC.listOf().fieldOf("outputs").forGetter(MagneticSeparationRecipe::outputs)
        ).apply(i, MagneticSeparationRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, MagneticSeparationRecipe> STREAM_CODEC =
            StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, MagneticSeparationRecipe::ingredient,
                Output.STREAM_CODEC.apply(ByteBufCodecs.list()), MagneticSeparationRecipe::outputs,
                MagneticSeparationRecipe::new);

        @Override
        public MapCodec<MagneticSeparationRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MagneticSeparationRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
