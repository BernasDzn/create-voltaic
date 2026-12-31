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

import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.VoltaicConfig;
import io.github.bernasdzn.voltaic.solver.reactor.Vessel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What is left when a reactor's vessel gives way: a blast, and its fuel, molten with the steel, on and in the floor. */
final class Meltdown {
    /** Rock and concrete under the vessel that it eats into, blocks deep in the middle. */
    private static final int EATS = 3;

    private Meltdown() {}

    static void bang(ServerLevel level, Vec3 at, float power) {
        level.explode(null, at.x, at.y, at.z, power, VoltaicConfig.REACTOR_BLASTS.get() ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
        level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, at.x, at.y + 1, at.z, 60, 1.5, 1, 1.5, 0.03);
    }

    static void happen(ServerLevel level, BlockPos vessel, Vessel was, double hydrogen) {
        double glow = was.core().afterglow();
        int loaded = was.core().loaded();
        level.setBlock(vessel, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        float power = was.isBurst() ? 9 : (float) Math.min(9, 3.5 + (hydrogen + was.hydrogen()) / 10);
        bang(level, Vec3.atCenterOf(vessel).add(0, 1, 0), power);
        int left = 2 + loaded / 3;
        BlockState melt = VoltaicBlocks.CORIUM.get().hot(glow);
        BlockPos floor = vessel.below();
        // first where it stood, then down into the floor, the middle deepest
        for (int d = 0; d <= EATS && left > 0; d++) {
            for (int r = 0; r <= 2 && left > 0; r++) {
                for (BlockPos p : BlockPos.betweenClosed(floor.offset(-1, -d, -1), floor.offset(1, -d, 1))) {
                    int far = Math.abs(p.getX() - floor.getX()) + Math.abs(p.getZ() - floor.getZ());
                    if (far != r || left <= 0 || d > 0 && (far > EATS - d || !VoltaicConfig.REACTOR_BLASTS.get())) {
                        continue;
                    }
                    BlockState there = level.getBlockState(p);
                    if (there.getDestroySpeed(level, p) < 0 || d > 0 && there.getBlock().getExplosionResistance() > 100) {
                        continue;
                    }
                    level.setBlockAndUpdate(p, melt);
                    left--;
                }
            }
        }
    }
}
