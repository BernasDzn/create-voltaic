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

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;

/**
 * Light that fades out to its edges. Without a shader pack each corner has its own strength. Packs take no notice of
 * that in what is seen through, only of the texture, so there the corners point at a texture that holds every
 * strength: how far from the edge across, how strong in the middle down. Its weak light is dark too, because packs
 * leave out what is weaker than a tenth, and would show a rim there; the rest is a little stronger for it.
 */
public record Glow(VertexConsumer out, boolean painted) {
    /** Size of that texture (textures/effect/glow.png), and the curve of its fading is in it. */
    private static final float SIZE = 32;

    /** A corner: {@code strength} is that of the middle, {@code mid} 1 there and 0 at the edge. */
    public void corner(Matrix4f m, double x, double y, double z, float r, float g, float b, float strength, float mid) {
        out.addVertex(m, (float) x, (float) y, (float) z);
        if (painted) {
            out.setColor(r, g, b, 1).setUv(at(mid), at(Math.min(1, 1.4f * strength))).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
        } else {
            out.setColor(r, g, b, strength * mid);
        }
    }

    private static float at(float part) {
        return (0.5f + part * (SIZE - 1)) / SIZE;
    }
}
