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

import net.minecraft.core.Direction;

/**
 * A magnet block entity with a pole face: what {@link MagnetHold} asks to know whether a block
 * is hung on it. Block entities that implement it also have their wires follow them when a
 * Create contraption carries the block away (see {@code WireMemory}), since a magnet on a
 * gantry or a rope is meant to keep its cable.
 */
public interface MagnetFace {
    /** The way the pole face points. */
    Direction facing();

    /** Whether the magnet is holding the block in front of its face against that block's weight. */
    boolean holdsBlockInFront();
}
