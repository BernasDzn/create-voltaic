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
package io.github.bernasdzn.voltaic.sound;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A block entity that hears what goes on around it: a board with a microphone, a telephone off its hook. */
public interface Microphone {
    // these three are a block entity's own
    boolean isRemoved();

    Level getLevel();

    BlockPos getBlockPos();

    /** Where in the world it listens. */
    default Vec3 diaphragm() {
        return Vec3.atCenterOf(getBlockPos());
    }

    /** The next tick of real sound, in pascals, {@link io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone#RATE} samples a second. */
    void hearSound(float[] pascals);

    /** A struck note, where no player's game can tell what the sound is really like. */
    void hearSound(double pascals, double hertz);
}
