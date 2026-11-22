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
package io.github.bernasdzn.voltaic.content.electrolysis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import io.github.bernasdzn.voltaic.VoltaicRecipeTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * A basin recipe driven by electrodes hanging in the basin instead of a mixer or press:
 * refining ore, plating copper. It needs {@link #charge()} coulombs to pass through the
 * bath (Faraday's law: the metal moved is proportional to the charge), so the current the
 * grid pushes through the electrodes sets how fast it goes. Heat works like any basin
 * recipe's ({@code heat_requirement}).
 */
public class ElectrolysisRecipe extends BasinRecipe {
    private final double charge;

    public ElectrolysisRecipe(ProcessingRecipeParams params, double charge) {
        super(VoltaicRecipeTypes.ELECTROLYSIS, params);
        this.charge = charge;
    }

    /** Charge to pass for one batch, coulombs. */
    public double charge() {
        return charge;
    }

    @Override
    protected boolean canSpecifyDuration() {
        return false;
    }

    public static final class Serializer implements RecipeSerializer<ElectrolysisRecipe> {
        public static final Serializer INSTANCE = new Serializer();

        private static final MapCodec<ElectrolysisRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            ProcessingRecipeParams.CODEC.forGetter(ElectrolysisRecipe::getParams),
            Codec.doubleRange(0.001, 1e9).fieldOf("charge").forGetter(ElectrolysisRecipe::charge)
        ).apply(i, ElectrolysisRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, ElectrolysisRecipe> STREAM_CODEC =
            StreamCodec.composite(
                ProcessingRecipeParams.STREAM_CODEC, ElectrolysisRecipe::getParams,
                ByteBufCodecs.DOUBLE, ElectrolysisRecipe::charge,
                ElectrolysisRecipe::new);

        @Override
        public MapCodec<ElectrolysisRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ElectrolysisRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
