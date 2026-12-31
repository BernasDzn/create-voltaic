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

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;

/** A reactor's fuel, molten together with its steel and what it ran over. It glows for days, and longer than one sees it. */
public class CoriumBlock extends Block {
    /** How far it has cooled down: 0 is white hot, 3 is dark. */
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 3);
    /** What a block of it gives at a metre, Sv/h. */
    private static final double[] RATE = {800, 200, 40, 8};
    private static final int EVERY = 20;
    /** From one age to the next, seconds, on the average: the first twenty minutes, then one, three and more days. */
    private static final int[] LASTS = {1200, 3600, 10_800};

    public CoriumBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    /** As fuel is that gives off {@code watts} in all. */
    BlockState hot(double watts) {
        return defaultBlockState().setValue(AGE, watts > 2e6 ? 0 : watts > 3e5 ? 1 : 2);
    }

    public static int light(BlockState s) {
        return new int[] {15, 10, 4, 0}[s.getValue(AGE)];
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!next.is(this)) {
            Radiation.stop(level, pos);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        Radiation.from(level, pos, Vec3.atCenterOf(pos), RATE[age]);
        level.scheduleTick(pos, this, EVERY);
        if (age < 3 && random.nextInt(LASTS[age] * 20 / EVERY) == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(AGE) < 3 && entity instanceof LivingEntity) {
            entity.hurt(level.damageSources().hotFloor(), 3 - state.getValue(AGE));
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(2 + 4 * state.getValue(AGE)) == 0 && level.getBlockState(pos.above()).isAir() && state.getValue(AGE) < 3) {
            level.addParticle(state.getValue(AGE) == 0 ? ParticleTypes.LAVA : ParticleTypes.SMOKE, pos.getX() + random.nextDouble(), pos.getY() + 1,
                pos.getZ() + random.nextDouble(), 0, 0.02, 0);
        }
    }
}
