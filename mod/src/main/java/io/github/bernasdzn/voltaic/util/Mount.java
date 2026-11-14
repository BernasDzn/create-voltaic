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
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Helpers for wall-mounted models authored facing north (back against the south side) that
 * can also sit on a floor or hang from a ceiling, like a lever. The blockstate applies
 * {@link #xRot} first, then {@link Facing#yRot}.
 */
public final class Mount {
    private Mount() {}

    /** Blockstate X rotation: the back plate goes down on a floor (270), up on a ceiling (90). */
    public static int xRot(AttachFace face) {
        return switch (face) {
            case FLOOR -> 270;
            case CEILING -> 90;
            case WALL -> 0;
        };
    }

    /** The X rotation as a right-handed angle about +X, in radians, for render transforms. */
    public static float xRotRadians(AttachFace face) {
        return (float) Math.toRadians(-xRot(face));
    }

    /** Rotates a point of the north-facing wall model (block units) to {@code face} and {@code facing}. */
    public static Vec3 rotate(Vec3 p, AttachFace face, Direction facing) {
        double y = p.y - 0.5, z = p.z - 0.5;
        Vec3 q = switch (face) {
            case FLOOR -> new Vec3(p.x, -z + 0.5, y + 0.5);
            case CEILING -> new Vec3(p.x, z + 0.5, -y + 0.5);
            case WALL -> p;
        };
        return Facing.rotate(q, facing);
    }

    /** {@link #rotate} for a point in model pixels (0..16), in block units. */
    public static Vec3 pixel(double x, double y, double z, AttachFace face, Direction facing) {
        return rotate(new Vec3(x / 16, y / 16, z / 16), face, facing);
    }

    /** A box of the wall model, in pixels, rotated to {@code face} and {@code facing}. */
    public static VoxelShape box(double x1, double y1, double z1, double x2, double y2, double z2, AttachFace face,
                                 Direction facing) {
        Vec3 a = pixel(x1, y1, z1, face, facing);
        Vec3 b = pixel(x2, y2, z2, face, facing);
        return Shapes.box(Math.min(a.x, b.x), Math.min(a.y, b.y), Math.min(a.z, b.z),
            Math.max(a.x, b.x), Math.max(a.y, b.y), Math.max(a.z, b.z));
    }
}
