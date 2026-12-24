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
package io.github.bernasdzn.voltaic.util;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A block with settings a hand turns: the player holds right-click on it and drags, and a
 * slider shows the setting (client/TuningHandler). A tap without dragging is an ordinary
 * right-click.
 */
public interface Tunable {
    /** The dial numbered {@code part} as it stands now, or null if there is none to turn. Asked on both sides. */
    @Nullable
    Dial dial(BlockState state, Level level, BlockPos pos, int part);

    /** The dial under {@code hit} (world coordinates), or null. */
    @Nullable
    default Dial dialAt(BlockState state, Level level, BlockPos pos, Vec3 hit) {
        return dial(state, level, pos, 0);
    }

    /** Sets dial {@code part} to {@code step}, which is one of its positions. */
    void tune(BlockState state, ServerLevel level, BlockPos pos, int part, int step);

    /** Client: shows a dial that follows the hand at {@code step} before the server has said so. */
    default void preview(BlockState state, Level level, BlockPos pos, int part, int step) {}

    /** The name of a setting. */
    static Component title(String key) {
        return Component.translatable("voltaic.tuning." + key);
    }
}
