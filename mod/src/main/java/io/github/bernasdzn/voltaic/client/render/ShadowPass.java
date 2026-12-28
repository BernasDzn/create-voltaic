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
package io.github.bernasdzn.voltaic.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * The time in which a shader pack has the world drawn as the sun sees it, to know where shadows fall.
 * Block entities are drawn then as at any other time, but only their shapes matter.
 */
public final class ShadowPass {
    private ShadowPass() {}

    private static boolean now;

    /** Whether what is being drawn is a shadow: what shines, is seen through or lies flat on something needn't be. */
    public static boolean now() {
        return now;
    }

    public static void begin() {
        now = true;
    }

    /** All block entities are drawn: the wires follow, as in the world itself. */
    public static void end(MultiBufferSource buffers, PoseStack pose, Camera camera, boolean lightsOnly) {
        try {
            if (!lightsOnly) {
                CableRenderer.drawShadows(pose.last(), buffers, camera.getPosition());
            }
        } finally {
            now = false;
        }
    }
}
