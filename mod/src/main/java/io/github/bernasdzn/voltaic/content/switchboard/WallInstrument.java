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
package io.github.bernasdzn.voltaic.content.switchboard;

import io.github.bernasdzn.voltaic.util.Facing;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Placement and shape helpers for switchboard instruments, which hang on a wall like the meters. */
final class WallInstrument {
    private WallInstrument() {}

    /** Hang on the clicked wall, front facing out; on floors and ceilings, face the player. */
    static Direction facingFor(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
    }

    /** Shapes for a box given in model pixels (facing north), for every horizontal facing. */
    static Map<Direction, VoxelShape> shapes(double x0, double y0, double z0, double x1, double y1, double z1) {
        Map<Direction, VoxelShape> out = new EnumMap<>(Direction.class);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Vec3 a = Facing.pixel(x0, y0, z0, d);
            Vec3 b = Facing.pixel(x1, y1, z1, d);
            out.put(d, Shapes.box(Math.min(a.x, b.x), a.y, Math.min(a.z, b.z), Math.max(a.x, b.x), b.y,
                Math.max(a.z, b.z)));
        }
        return out;
    }

    /** Port 1 on the right as you face the instrument, port 0 on the left. */
    static int sidePort(Direction facing, BlockPos pos, Vec3 hit) {
        Direction east = facing.getClockWise();
        Vec3 local = hit.subtract(Vec3.atCenterOf(pos));
        return local.x * east.getStepX() + local.z * east.getStepZ() > 0 ? 1 : 0;
    }
}
