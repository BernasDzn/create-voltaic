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

import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthElectrodeDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.JunctionDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** What a coil's winding works against: the stakes that a wire from its frame leads to. */
final class Earth {
    /** Posts that a wire to a stake may go over. */
    private static final int MOST_POSTS = 64;

    private Earth() {}

    /** Ohms from the frame of the block at {@code pos} to the earth; {@link TeslaCoilDevice#UNEARTHED_OHMS} with no stake. */
    static double ohms(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ElectricalBlock eb)) {
            return TeslaCoilDevice.UNEARTHED_OHMS;
        }
        LevelGrid grid = LevelGrid.get(level);
        double siemens = 1 / TeslaCoilDevice.UNEARTHED_OHMS;
        Set<Long> seen = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>();
        seen.add(pos.asLong());
        todo.add(pos);
        while (!todo.isEmpty() && seen.size() < MOST_POSTS) {
            BlockPos at = todo.poll();
            for (CableLink c : grid.cablesAt(at)) {
                if (at.equals(pos) && !c.endsAt(pos.asLong(), eb.frameTerminal(state))) {
                    continue;
                }
                BlockPos other = c.a() == at.asLong() ? c.posB() : c.posA();
                if (!seen.add(other.asLong())) {
                    continue;
                }
                Device d = grid.device(other);
                if (d instanceof EarthElectrodeDevice e) {
                    siemens += 1 / Math.max(1, e.networkResistance());
                } else if (d instanceof JunctionDevice) {
                    todo.add(other);
                }
            }
        }
        return 1 / siemens;
    }
}
