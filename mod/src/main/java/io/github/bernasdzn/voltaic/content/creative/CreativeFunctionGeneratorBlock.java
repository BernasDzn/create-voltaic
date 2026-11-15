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
package io.github.bernasdzn.voltaic.content.creative;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** The function generator, whose screen shows the wave it is set to (blockstate {@code wave}). */
public class CreativeFunctionGeneratorBlock extends CreativeSourceBlock {
    /** 0 sine, 1 square, 2 triangle, 3 sawtooth, 4 pulse: the panel's "wave" choice. */
    public static final IntegerProperty WAVE = IntegerProperty.create("wave", 0, 4);

    public CreativeFunctionGeneratorBlock(Properties properties) {
        super(properties, CreativeKind.FUNCTION_GENERATOR);
        registerDefaultState(defaultBlockState().setValue(WAVE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WAVE);
    }
}
