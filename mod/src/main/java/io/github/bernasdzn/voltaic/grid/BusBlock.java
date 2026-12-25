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
package io.github.bernasdzn.voltaic.grid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * A block that carries a bus or works on one (see {@link Buses}). Two of them that stand side by side are joined
 * when both have their bus at the sides that touch.
 */
public interface BusBlock {
    /** Whether the bus comes to the block's {@code side}. */
    boolean busAt(BlockState state, Direction side);

    /** Whether it passes the bus on to the blocks round it; else a bus ends there. */
    default boolean carriesBus() {
        return false;
    }

    /** What works on the bus here besides a board, and the block that stands for it; null for nothing. */
    @Nullable
    default Fitted fitted(Level level, BlockPos pos, BlockState state) {
        return null;
    }

    /** A machine on a bus: of several blocks that make one, {@code home} is always the same. */
    record Fitted(BlockPos home, BusFitting kind) {}

    static boolean joined(BlockState a, Direction side, BlockState b) {
        return a.getBlock() instanceof BusBlock one && b.getBlock() instanceof BusBlock other
            && (one.carriesBus() || other.carriesBus()) && one.busAt(a, side) && other.busAt(b, side.getOpposite());
    }

    /** Has the buses round {@code pos} looked over again: call when such a block comes, goes or turns. */
    static void changed(Level level, BlockPos pos) {
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            LevelGrid.get(server).buses().touch(pos);
        }
    }
}
