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

import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** Shared device lifecycle for electrical block entities. */
public final class GridBlockEntityHelper {
    private GridBlockEntityHelper() {}

    /** Creates the block's grid device if it doesn't exist yet (server only). */
    @Nullable
    public static Device ensureDevice(BlockEntity be) {
        if (be.getLevel() instanceof ServerLevel level) {
            return LevelGrid.get(level).ensureDevice(be.getBlockPos(), be.getBlockState());
        }
        return null;
    }

    /**
     * Like {@link #ensureDevice(BlockEntity)}, but a device of another class (one saved before
     * the block's device changed, such as a dynamo from before field windings) is replaced
     * by a fresh one. Wires on terminals the new device still has stay on.
     */
    @Nullable
    public static Device ensureDevice(BlockEntity be, Class<? extends Device> type) {
        Device d = ensureDevice(be);
        if (d != null && !type.isInstance(d) && be.getLevel() instanceof ServerLevel level
            && be.getBlockState().getBlock() instanceof ElectricalBlock eb) {
            d = eb.createDevice(be.getBlockPos().asLong(), be.getBlockState());
            dropCables(be, LevelGrid.get(level).replaceDevice(d));
        }
        return d;
    }

    /** Removes the block's device and drops the wire of every cable attached to it (server only). */
    public static void removeDevice(BlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level)) {
            return;
        }
        dropCables(be, LevelGrid.get(level).removeDevice(be.getBlockPos()));
    }

    /**
     * Removes the block's device and its cables without dropping any wire (server only): for a
     * block a contraption carries off, whose wires are written into its data first and strung
     * again where it is put down (see {@link WireMemory}).
     */
    public static void removeDeviceKeepingWires(BlockEntity be) {
        if (be.getLevel() instanceof ServerLevel level) {
            LevelGrid.get(level).removeDevice(be.getBlockPos());
        }
    }

    /** Drops the wire of cables that came off the block (busbars are part of the structure). */
    public static void dropCables(BlockEntity be, Iterable<CableLink> cables) {
        if (!(be.getLevel() instanceof ServerLevel level)) {
            return;
        }
        for (CableLink cable : cables) {
            if (cable.busbar()) {
                continue;
            }
            int count = VoltaicItems.spoolsFor(cable.length());
            Block.popResource(level, be.getBlockPos(), new ItemStack(VoltaicItems.spool(cable.gauge()), count));
        }
    }

    /** The block's device (server only), or null. */
    @Nullable
    public static Device device(BlockEntity be) {
        if (be.getLevel() instanceof ServerLevel level) {
            return LevelGrid.get(level).device(be.getBlockPos());
        }
        return null;
    }
}
