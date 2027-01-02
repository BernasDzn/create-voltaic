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
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.scope.ScopeColors;
import io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlock;
import io.github.bernasdzn.voltaic.content.scope.OscilloscopeBlockEntity;
import io.github.bernasdzn.voltaic.content.scope.ScopeMath;
import io.github.bernasdzn.voltaic.content.scope.ScopeSettings;
import io.github.bernasdzn.voltaic.util.Facing;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;

/**
 * Draws the scope's own screen on the block: graticule and the live traces, full bright
 * like a phosphor tube. The traces are the coarse copy the server sends with the block.
 */
public class OscilloscopeRenderer extends SafeBlockEntityRenderer<OscilloscopeBlockEntity> {
    // screen area of the north-facing model, in pixels; the viewer's left is +x
    private static final float X_LEFT = 14f / 16, X_RIGHT = 5f / 16;
    private static final float Y_BOTTOM = 3f / 16, Y_TOP = 10f / 16;
    private static final float Z = 2.87f / 16;
    private static final float LINE = 0.06f / 16;

    public OscilloscopeRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(OscilloscopeBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        Direction facing = be.getBlockState().getValue(OscilloscopeBlock.FACING);
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotation(Facing.yRotRadians(facing)));
        ms.translate(-0.5, 0, -0.5);
        Matrix4f m = ms.last().pose();
        VertexConsumer vc = buffer.getBuffer(RenderType.debugQuads());

        // graticule: dim lines every division, brighter centre cross
        boolean pack = SeeThrough.waiting();
        int grid = pack ? solid(ScopeColors.GRID) : ScopeColors.GRID, major = pack ? solid(ScopeColors.GRID_MAJOR) : ScopeColors.GRID_MAJOR;
        int divsX = ScopeSettings.DIVS_X, divsY = ScopeSettings.DIVS_Y;
        for (int i = 1; i < divsX; i++) {
            float x = u(i / (float) divsX);
            quad(vc, m, x - LINE / 2, Y_BOTTOM, x + LINE / 2, Y_TOP, Z + 0.0005f,
                i == divsX / 2 ? major : grid);
        }
        for (int j = 1; j < divsY; j++) {
            float y = v(j / (float) divsY);
            quad(vc, m, X_RIGHT, y - LINE / 2, X_LEFT, y + LINE / 2, Z + 0.0005f,
                j == divsY / 2 ? major : grid);
        }

        float half = divsY / 2f;
        for (int src = 0; src <= ScopeMath.MATH; src++) {
            byte[] tr = be.face(src);
            if (tr == null) {
                continue;
            }
            int cols = tr.length / 2;
            int color = ScopeColors.trace(src);
            float colW = 1f / cols;
            for (int c = 0; c < cols; c++) {
                if (tr[c * 2] == Byte.MIN_VALUE) {
                    continue;
                }
                float lo = tr[c * 2] / 4f, hi = tr[c * 2 + 1] / 4f;
                if ((lo > half && hi > half) || (lo < -half && hi < -half)) {
                    continue;
                }
                lo = Math.max(-half, Math.min(half, lo));
                hi = Math.max(-half, Math.min(half, hi));
                float y0 = v((lo + half) / divsY), y1 = v((hi + half) / divsY);
                if (y1 - y0 < LINE * 2) {
                    float mid = (y0 + y1) / 2;
                    y0 = mid - LINE;
                    y1 = mid + LINE;
                }
                float xa = u(c * colW), xb = u((c + 1) * colW);
                quad(vc, m, Math.min(xa, xb), y0, Math.max(xa, xb), y1, Z - 0.0005f * (src + 1), color);
            }
        }
        ms.popPose();
    }

    /** As it looks on the dark glass, for shader packs: some draw these lines at full strength whatever they are to be. */
    private static int solid(int argb) {
        int a = argb >>> 24;
        return 0xFF000000 | (argb >> 16 & 255) * a / 255 << 16 | (argb >> 8 & 255) * a / 255 << 8 | (argb & 255) * a / 255;
    }

    private static float u(float frac) {
        return X_LEFT + (X_RIGHT - X_LEFT) * frac;
    }

    private static float v(float frac) {
        return Y_BOTTOM + (Y_TOP - Y_BOTTOM) * frac;
    }

    /** A flat quad facing north (towards -z), wound for that side. */
    private static void quad(VertexConsumer vc, Matrix4f m, float x0, float y0, float x1, float y1, float z, int argb) {
        int a = argb >>> 24, r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        vc.addVertex(m, x0, y0, z).setColor(r, g, b, a);
        vc.addVertex(m, x0, y1, z).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, z).setColor(r, g, b, a);
        vc.addVertex(m, x1, y0, z).setColor(r, g, b, a);
    }
}
