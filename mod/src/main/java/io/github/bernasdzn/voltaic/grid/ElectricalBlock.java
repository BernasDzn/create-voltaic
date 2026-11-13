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

import io.github.bernasdzn.voltaic.solver.grid.Device;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A block that is part of the electrical grid. */
public interface ElectricalBlock {
    /** Creates the grid device for a freshly placed block. {@code id} is {@code pos.asLong()}. */
    Device createDevice(long id, BlockState state);

    /**
     * For a block that joins two networks, such as a rectifier: ports from this
     * index on belong to a second (auxiliary) device, numbered from 0 there.
     * -1 (the default) means the block has one device.
     */
    default int auxPortStart(BlockState state) {
        return -1;
    }

    /**
     * Creates the main and the auxiliary device of a two-device block. Only
     * called when {@link #auxPortStart} is not -1.
     */
    default Device[] createDevices(long id, long auxId, BlockState state) {
        throw new UnsupportedOperationException();
    }

    /** Which port a cable attaches to when the player clicks {@code hit} (in world coordinates). */
    default int portAt(BlockState state, BlockPos pos, Vec3 hit) {
        return 0;
    }

    /** Where cables for {@code port} attach, relative to the block's origin corner. */
    default Vec3 portAnchor(BlockState state, int port) {
        return new Vec3(0.5, 0.5, 0.5);
    }
}
