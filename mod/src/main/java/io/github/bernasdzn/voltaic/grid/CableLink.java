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
import io.github.bernasdzn.voltaic.solver.grid.Cable;
import net.minecraft.core.BlockPos;

/** A cable as the world sees it: which ports of which blocks it joins. */
public record CableLink(long a, int portA, long b, int portB, Wire.Gauge gauge, double length, Cable cable) {
    public BlockPos posA() {
        return BlockPos.of(a);
    }

    public BlockPos posB() {
        return BlockPos.of(b);
    }

    public boolean touches(long device) {
        return a == device || b == device;
    }

    public boolean joins(long x, int portX, long y, int portY) {
        return (a == x && portA == portX && b == y && portB == portY)
            || (a == y && portA == portY && b == x && portB == portX);
    }
}
