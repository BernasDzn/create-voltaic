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
package io.github.bernasdzn.voltaic.content.solar;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Where the face of a panel is in its block, in the frame of its model: front to the north, tipped about the axis from side to
 * side. It is as wide as the block, so that the panels of a row have no gap.
 *
 * @param angle how far it is tipped towards its front, radians: 0 flat, a quarter turn upright
 * @param y     height of its middle, blocks
 * @param z     how far back its middle is, blocks
 * @param half  from its middle to its lower or upper edge, blocks
 */
public record SolarPlane(double angle, double y, double z, double half) {
    /** From the middle of the slab to its glass, blocks. */
    private static final double GLASS = 0.5 / 16;

    static SolarPlane px(double degrees, double y, double z, double half) {
        return new SolarPlane(Math.toRadians(degrees), y / 16, z / 16, half / 16);
    }

    /** Which way it looks in the world, for a block that faces {@code facing}. */
    public Vec3 normal(Direction facing) {
        double s = Math.sin(angle);
        return new Vec3(facing.getStepX() * s, Math.cos(angle), facing.getStepZ() * s);
    }

    /** A point of its glass, in the model: {@code x} from side to side, 0 to 1, {@code t} from its lower edge, -1, to its upper, 1. */
    Vec3 at(double x, double t) {
        double s = Math.sin(angle), c = Math.cos(angle);
        return new Vec3(x, y + t * half * s + GLASS * c, z + t * half * c - GLASS * s);
    }

    /** Whether a ray from {@code from} along {@code way} (both in the model) goes through it. */
    boolean stops(Vec3 from, Vec3 way) {
        double s = Math.sin(angle), c = Math.cos(angle);
        double towards = way.y * c - way.z * s;
        if (Math.abs(towards) < 1e-6) {
            return false;
        }
        double k = ((y - from.y) * c - (z - from.z) * s) / towards;
        if (k <= 0) {
            return false;
        }
        double x = from.x + k * way.x, dy = from.y + k * way.y - y, dz = from.z + k * way.z - z;
        return x >= 0 && x <= 1 && Math.abs(dy * s + dz * c) <= half;
    }
}
