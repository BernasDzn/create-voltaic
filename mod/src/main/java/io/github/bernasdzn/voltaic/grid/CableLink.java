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

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import net.minecraft.core.BlockPos;

/**
 * A single-conductor wire between two block terminals (see {@link ElectricalBlock}: terminal
 * t is the + (even) or - (odd) pole of port t / 2). A {@code busbar} is a short internal strap
 * that joins the blocks of a multiblock (e.g. batteries in a bank): it is not drawn as a
 * hanging wire, can't be cut with a spool, and drops nothing.
 */
public record CableLink(long a, int termA, long b, int termB, Wire.Gauge gauge, double length, Connection wire,
                        boolean busbar) {
    public BlockPos posA() {
        return BlockPos.of(a);
    }

    public BlockPos posB() {
        return BlockPos.of(b);
    }

    public boolean touches(long device) {
        return a == device || b == device;
    }

    /** Whether this wire ends on terminal {@code term} of the block at {@code device}. */
    public boolean endsAt(long device, int term) {
        return (a == device && termA == term) || (b == device && termB == term);
    }

    public boolean joins(long x, int termX, long y, int termY) {
        return (a == x && termA == termX && b == y && termB == termY)
            || (a == y && termA == termY && b == x && termB == termX);
    }
}
