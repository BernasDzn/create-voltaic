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

/**
 * Helpers for wall-mounted models authored facing north (back against the south side) that
 * can also sit on a floor or hang from a ceiling, like a lever. The blockstate applies
 * {@code x} first (270 on a floor, 90 on a ceiling), then {@link Facing#yRot}.
 */
public final class Mount {
    private Mount() {}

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
}
