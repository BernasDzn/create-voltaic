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

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Helpers for models authored facing north and rotated by blockstate. */
public final class Facing {
    private Facing() {}

    /** Blockstate Y rotation (clockwise from above, in degrees) for a north-facing model. */
    public static int yRot(Direction facing) {
        return switch (facing) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    /** The same rotation as a right-handed angle about +Y, in radians, for render transforms. */
    public static float yRotRadians(Direction facing) {
        return (float) Math.toRadians(-yRot(facing));
    }

    /** Rotates a point given in a north-facing block (0..1 units) to the actual facing. */
    public static Vec3 rotate(Vec3 p, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(1 - p.z, p.y, p.x);
            case SOUTH -> new Vec3(1 - p.x, p.y, 1 - p.z);
            case WEST -> new Vec3(p.z, p.y, 1 - p.x);
            default -> p;
        };
    }

    /** Inverse of {@link #rotate}: a point in the actual facing back to the north-facing model frame. */
    public static Vec3 unrotate(Vec3 p, Direction facing) {
        return switch (facing) {
            case EAST -> new Vec3(p.z, p.y, 1 - p.x);
            case SOUTH -> new Vec3(1 - p.x, p.y, 1 - p.z);
            case WEST -> new Vec3(1 - p.z, p.y, p.x);
            default -> p;
        };
    }

    /** Rotates a north-facing point in model pixels (0..16) to the actual facing, in block units. */
    public static Vec3 pixel(double x, double y, double z, Direction facing) {
        return rotate(new Vec3(x / 16, y / 16, z / 16), facing);
    }
}
