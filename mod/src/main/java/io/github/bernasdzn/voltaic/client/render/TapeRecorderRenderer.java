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
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlock;
import io.github.bernasdzn.voltaic.content.recorder.TapeRecorderBlockEntity;
import io.github.bernasdzn.voltaic.solver.element.MagneticTape;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The tape recorder's moving parts: the keys, the reels with the tape wound off the left one and onto the
 * right one, and its half shaft (art/tools/create_style/gen_tape_recorder.py has the geometry).
 */
public class TapeRecorderRenderer extends SafeBlockEntityRenderer<TapeRecorderBlockEntity> {
    private static final float LEFT_X = 11.75f, RIGHT_X = 4.25f, REEL_Y = 9.75f;
    /** Radius of the tape on an empty and on a full reel; the pack's model has a radius of 1. */
    private static final double HUB = 1.2, FULL = 3.2;
    /** Radians that a reel turns for each pixel its tape grows. */
    private static final double WINDINGS = 475;
    private static final float KEY_TRAVEL = 0.8f;

    public TapeRecorderRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(TapeRecorderBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());
        KineticBlockEntityRenderer.standardKineticRotationTransform(CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF,
            state, Placement.HORIZONTAL.facing(state).getOpposite()), be, light).renderInto(ms, solid);

        float yRot = Placement.HORIZONTAL.yRotRadians(state);
        for (int i = 0; i < VoltaicPartialModels.TAPE_RECORDER_KEYS.length; i++) {
            CachedBuffers.partial(VoltaicPartialModels.TAPE_RECORDER_KEYS[i], state)
                .rotateCentered(yRot, Direction.UP)
                .translate(0, 0, TapeRecorderBlock.isDown(i, be.key()) ? KEY_TRAVEL / 16 : 0)
                .light(light)
                .renderInto(ms, solid);
        }
        if (be.reel().isEmpty()) {
            return;
        }
        CachedBuffers.partial(VoltaicPartialModels.TAPE_RECORDER_TAPE, state).rotateCentered(yRot, Direction.UP)
            .light(light).renderInto(ms, solid);
        double place = be.place(partialTicks), left = radius(MagneticTape.LENGTH - place), right = radius(place);
        pack(state, yRot, LEFT_X, left, light, ms, solid);
        pack(state, yRot, RIGHT_X, right, light, ms, solid);
        VertexConsumer cutout = buffer.getBuffer(RenderType.cutout());
        reel(state, yRot, LEFT_X, WINDINGS * (FULL - left), light, ms, cutout);
        reel(state, yRot, RIGHT_X, WINDINGS * (right - HUB), light, ms, cutout);
    }

    private static double radius(double cells) {
        return Math.sqrt(HUB * HUB + (FULL * FULL - HUB * HUB) * cells / MagneticTape.LENGTH);
    }

    private static void pack(BlockState state, float yRot, float x, double radius, int light, PoseStack ms, VertexConsumer vc) {
        CachedBuffers.partial(VoltaicPartialModels.TAPE_RECORDER_PACK, state)
            .rotateCentered(yRot, Direction.UP)
            .translate(x / 16, REEL_Y / 16, 0)
            .scale((float) radius, (float) radius, 1)
            .light(light)
            .renderInto(ms, vc);
    }

    /** Seen from the front, both turn against the clock while the tape runs forwards. */
    private static void reel(BlockState state, float yRot, float x, double turned, int light, PoseStack ms, VertexConsumer vc) {
        CachedBuffers.partial(VoltaicPartialModels.TAPE_RECORDER_REEL, state)
            .rotateCentered(yRot, Direction.UP)
            .translate(x / 16, REEL_Y / 16, 0)
            .rotate((float) -(turned % (2 * Math.PI)), Direction.SOUTH)
            .light(light)
            .renderInto(ms, vc);
    }
}
