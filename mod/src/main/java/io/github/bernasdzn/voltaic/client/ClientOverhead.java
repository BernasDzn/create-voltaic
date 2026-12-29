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
package io.github.bernasdzn.voltaic.client;

import io.github.bernasdzn.voltaic.content.railway.OverheadLine;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The contact wires as far as this client sees the brackets they hang from. */
public final class ClientOverhead {
    private ClientOverhead() {}

    /** Ticks until brackets that weren't loaded are looked for again. */
    private static final int AGAIN = 10;
    private static final OverheadLine<CableSyncPayload.Entry> LINE = new OverheadLine<>();
    private static List<CableSyncPayload.Entry> of = List.of();
    private static long looked;

    /** What a pantograph with its foot at {@code foot} touches, or null. */
    @Nullable
    public static OverheadLine.Touch<CableSyncPayload.Entry> above(Level level, Vec3 foot) {
        List<CableSyncPayload.Entry> now = ClientCables.get();
        long time = level.getGameTime();
        if (now != of || time - looked >= AGAIN || time < looked) {
            of = now;
            looked = time;
            LINE.clear();
            for (CableSyncPayload.Entry e : now) {
                if (e.gauge() != Wire.Gauge.CONTACT.ordinal()) {
                    continue;
                }
                BlockPos a = BlockPos.of(e.a()), b = BlockPos.of(e.b());
                if (level.getBlockState(a).getBlock() instanceof ElectricalBlock && level.getBlockState(b).getBlock() instanceof ElectricalBlock) {
                    LINE.add(e, WireGeometry.anchor(level, a, e.termA()), WireGeometry.anchor(level, b, e.termB()));
                }
            }
        }
        return LINE.above(foot);
    }
}
