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
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.content.telegraph.MorseRegisterBlockEntity;
import io.github.bernasdzn.voltaic.content.telegraph.TapeTransmitterBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The moving parts of the telegraph instruments: the punched tape running through the
 * tape transmitter's reader (and the half shaft that drives it), and the paper running
 * under the Morse register's inking wheel with the marks it has inked.
 */
public class TelegraphRenderer<T extends SmartBlockEntity> extends SafeBlockEntityRenderer<T> {
    private static final float[] PAPER = {0.94f, 0.91f, 0.82f}, HOLE = {0.16f, 0.14f, 0.12f}, INK = {0.11f, 0.16f, 0.29f},
        WHEEL = {0.55f, 0.42f, 0.3f};

    // Referenced as method references so a dedicated server never loads this class.
    public static TelegraphRenderer<TapeTransmitterBlockEntity> tapeTransmitter(BlockEntityRendererProvider.Context ctx) {
        return new TelegraphRenderer<>();
    }

    public static TelegraphRenderer<MorseRegisterBlockEntity> morseRegister(BlockEntityRendererProvider.Context ctx) {
        return new TelegraphRenderer<>();
    }

    @Override
    protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (be instanceof TapeTransmitterBlockEntity tx) {
            KineticBlockEntityRenderer.standardKineticRotationTransform(
                    CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, facing.getOpposite()), tx, light)
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
        }
        TextureAtlasSprite paper = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
            .apply(Voltaic.asResource("block/style/telegraph_paper"));
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotation(Facing.yRotRadians(facing)));
        ms.translate(-0.5, 0, -0.5);
        if (be instanceof TapeTransmitterBlockEntity tx && tx.hasTape()) {
            drawPunched(tx, partialTicks, ms.last(), vc, paper, light);
        } else if (be instanceof MorseRegisterBlockEntity reg) {
            drawInked(reg, ms.last(), vc, paper, light);
        }
        ms.popPose();
    }

    /**
     * The tape lies across the reader's bed (model y 10, z 4 to 7) and runs from right to
     * left past the pins at x 8: a unit of Morse is a pixel of tape.
     */
    private static void drawPunched(TapeTransmitterBlockEntity tx, float pt, PoseStack.Pose pose, VertexConsumer vc,
                                    TextureAtlasSprite s, int light) {
        float y = 10.02f, z0 = 4, z1 = 7;
        quad(pose, vc, s, light, PAPER, 1, z0, 15, z1, y);
        double p = tx.position(pt);
        String holes = tx.holes();
        double u = 0;
        float hy = y + 0.01f;
        for (int i = 0; i < holes.length(); i++) {
            char c = holes.charAt(i);
            double x = 8 + (u - p);
            if (x > 0.5 && x < 15) {
                if (c == '.') {
                    hole(pose, vc, s, light, x, z0 + 0.4, hy);
                    hole(pose, vc, s, light, x, z1 - 1.0, hy);
                } else if (c == '-') {
                    hole(pose, vc, s, light, x, z0 + 0.4, hy);
                    hole(pose, vc, s, light, x + 1.5, z1 - 1.0, hy);
                }
            }
            u += c == '-' ? 4 : 2;
        }
        // the feed holes, a punch apart, moving with the tape
        double first = Math.ceil((p - 7) / 2) * 2;
        for (double f = first; 8 + (f - p) < 15; f += 2) {
            double x = 8 + (f - p);
            if (x > 1) {
                float[] c = HOLE;
                quadXZ(pose, vc, s, light, c, (float) x, z0 + 1.25f, (float) x + 0.4f, z0 + 1.65f, hy);
            }
        }
    }

    private static void hole(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s, int light, double x, double z, float y) {
        if (x < 1 || x > 14.4) {
            return;
        }
        quadXZ(pose, vc, s, light, HOLE, (float) x, (float) z, (float) x + 0.6f, (float) z + 0.6f, y);
    }

    /**
     * The register's paper runs along the platen at the front (model y 7, z 2.5 to 4.5)
     * from right to left; the inking wheel sits at x 11, pressed down while the armature is.
     * Each tick of clockwork is half a pixel of paper.
     */
    private static void drawInked(MorseRegisterBlockEntity reg, PoseStack.Pose pose, VertexConsumer vc,
                                  TextureAtlasSprite s, int light) {
        float y = 7.02f, z0 = 2.5f, z1 = 4.5f, pen = 11;
        if (reg.hasPaper()) {
            quad(pose, vc, s, light, PAPER, 1, z0, 15, z1, y);
            String ink = reg.recentInk();
            for (int i = 0; i < ink.length(); i++) {
                float x = pen - (ink.length() - i) * 0.5f;
                if (x < 1) {
                    continue;
                }
                if (ink.charAt(i) == '1') {
                    quadXZ(pose, vc, s, light, INK, x, 3.3f, x + 0.5f, 3.7f, y + 0.01f);
                }
            }
        }
        // the inking wheel: a little disc edge-on over the paper, down onto it while the armature is
        float drop = reg.armatureDown() ? 0 : 0.6f;
        box(pose, vc, s, light, WHEEL, pen - 0.6f, y + drop, 2.8f, pen + 0.6f, y + drop + 1.2f, 4.2f);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s, int light, float[] c,
                             float x0, float z0, float x1, float z1, float y) {
        quadXZ(pose, vc, s, light, c, x0, z0, x1, z1, y);
    }

    /** An up-facing quad at height y over [x0,x1] x [z0,z1], model pixels. */
    private static void quadXZ(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s, int light, float[] c,
                               float x0, float z0, float x1, float z1, float y) {
        float u0 = s.getU(x0 / 16f), u1 = s.getU(x1 / 16f), v0 = s.getV(z0 / 16f), v1 = s.getV(z1 / 16f);
        float sx0 = x0 / 16f, sx1 = x1 / 16f, sz0 = z0 / 16f, sz1 = z1 / 16f, sy = y / 16f;
        vertex(pose, vc, c, light, sx0, sy, sz0, u0, v0, 0, 1, 0);
        vertex(pose, vc, c, light, sx0, sy, sz1, u0, v1, 0, 1, 0);
        vertex(pose, vc, c, light, sx1, sy, sz1, u1, v1, 0, 1, 0);
        vertex(pose, vc, c, light, sx1, sy, sz0, u1, v0, 0, 1, 0);
    }

    /** A small solid box, model pixels. */
    private static void box(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite s, int light, float[] c,
                            float x0, float y0, float z0, float x1, float y1, float z1) {
        float a = x0 / 16f, b = x1 / 16f, d = y0 / 16f, e = y1 / 16f, f = z0 / 16f, h = z1 / 16f;
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        // up, down, north, south, west, east
        face(pose, vc, c, light, u0, v0, u1, v1, 0, 1, 0, a, e, f, a, e, h, b, e, h, b, e, f);
        face(pose, vc, c, light, u0, v0, u1, v1, 0, -1, 0, a, d, h, a, d, f, b, d, f, b, d, h);
        face(pose, vc, c, light, u0, v0, u1, v1, 0, 0, -1, b, e, f, b, d, f, a, d, f, a, e, f);
        face(pose, vc, c, light, u0, v0, u1, v1, 0, 0, 1, a, e, h, a, d, h, b, d, h, b, e, h);
        face(pose, vc, c, light, u0, v0, u1, v1, -1, 0, 0, a, e, f, a, d, f, a, d, h, a, e, h);
        face(pose, vc, c, light, u0, v0, u1, v1, 1, 0, 0, b, e, h, b, d, h, b, d, f, b, e, f);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer vc, float[] c, int light, float u0, float v0, float u1,
                             float v1, float nx, float ny, float nz, float... p) {
        vertex(pose, vc, c, light, p[0], p[1], p[2], u0, v0, nx, ny, nz);
        vertex(pose, vc, c, light, p[3], p[4], p[5], u0, v1, nx, ny, nz);
        vertex(pose, vc, c, light, p[6], p[7], p[8], u1, v1, nx, ny, nz);
        vertex(pose, vc, c, light, p[9], p[10], p[11], u1, v0, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float[] c, int light, float x, float y, float z,
                               float u, float v, float nx, float ny, float nz) {
        vc.addVertex(pose, x, y, z).setColor(c[0], c[1], c[2], 1f).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(pose, nx, ny, nz);
    }
}
