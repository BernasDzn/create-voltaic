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

import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What stands on the foot of a coil: blocks of winding one on the other, a toroid on top, and whether its point is up. */
public record Tower(int blocks, boolean toroid, boolean point) {
    public static final Tower NONE = new Tower(0, false, false);

    /** The tower on the foot at {@code foot}. */
    public static Tower on(BlockGetter level, BlockPos foot) {
        return on(level::getBlockState, foot);
    }

    public static Tower on(Function<BlockPos, BlockState> level, BlockPos foot) {
        BlockPos.MutableBlockPos p = foot.mutable().move(0, 1, 0);
        int n = 0;
        while (n < CoilShape.MOST_BLOCKS && level.apply(p).getBlock() instanceof SecondaryWindingBlock) {
            n++;
            p.move(0, 1, 0);
        }
        BlockState top = level.apply(p);
        boolean toroid = top.getBlock() instanceof ToroidBlock;
        return new Tower(n, toroid, toroid && top.getValue(ToroidBlock.POINT));
    }

    /** Where its toroid is, or would be. */
    public BlockPos toroidPos(BlockPos foot) {
        return foot.above(blocks + 1);
    }

    /** The middle of its top. */
    public Vec3 top(BlockPos foot) {
        return Vec3.atCenterOf(toroidPos(foot));
    }

    /** Where its sparks leave it: the ball of the point, or the middle. */
    public Vec3 tip(BlockPos foot) {
        return top(foot).add(0, point ? 0.8 : toroid ? 0 : -0.4, 0);
    }

    /** Just past the toroid's edge on the way from {@code tip} to {@code to}. */
    public static Vec3 edge(Vec3 tip, Vec3 to) {
        double x = to.x - tip.x, z = to.z - tip.z, r = Math.hypot(x, z);
        return r < 1e-3 ? tip.add(1.15, -0.2, 0) : tip.add(1.15 * x / r, -0.2, 1.15 * z / r);
    }

    public double height() {
        return CoilShape.topHeight(blocks);
    }
}
