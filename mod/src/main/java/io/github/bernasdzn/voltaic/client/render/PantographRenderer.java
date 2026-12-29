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
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.railway.PantographBlock;
import io.github.bernasdzn.voltaic.content.railway.PantographBlockEntity;
import io.github.bernasdzn.voltaic.content.railway.PantographMovement;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The moving arms of a pantograph: a lower arm from a hinge over the middle of its frame, forward to the knee, an upper one
 * back from there, as long, and the pan, which so stays over the hinge however high it is.
 */
public class PantographRenderer extends SafeBlockEntityRenderer<PantographBlockEntity> {
    /** Length of an arm, height of the hinge, and of the pan's strips over the upper arm's end; blocks. Also in art/tools/kit/railway.py. */
    private static final double ARM = 28 / 16.0, HINGE = 5 / 16.0, PAN = 3 / 16.0;
    /** How high its strips are when it is down. */
    public static final double FOLDED = HINGE + PAN + 1 / 16.0;

    public PantographRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(PantographBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.5, 0.5, 1.5);
    }

    @Override
    protected void renderSafe(PantographBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        VertexConsumer to = buffer.getBuffer(RenderType.cutoutMipped());
        BlockState state = be.getBlockState();
        for (int i = 0; i < 3; i++) {
            place(CachedBuffers.partial(part(i), state), state, i, FOLDED).light(light).renderInto(ms, to);
        }
    }

    public static void renderInContraption(MovementContext context, VirtualRenderWorld world, ContraptionMatrices matrices, MultiBufferSource buffer) {
        double height = context.temporaryData instanceof PantographMovement.Reach r
            ? Mth.lerp(AnimationTickHolder.getPartialTicks(), r.before, r.height) : FOLDED;
        VertexConsumer to = buffer.getBuffer(RenderType.cutoutMipped());
        int light = LevelRenderer.getLightColor(world, context.localPos);
        for (int i = 0; i < 3; i++) {
            SuperByteBuffer b = CachedBuffers.partial(part(i), context.state);
            b.transform(matrices.getModel());
            place(b, context.state, i, height).light(light).useLevelLight(context.world, matrices.getWorld())
                .renderInto(matrices.getViewProjection(), to);
        }
    }

    private static PartialModel part(int i) {
        return i == 0 ? VoltaicPartialModels.PANTOGRAPH_LOWER : i == 1 ? VoltaicPartialModels.PANTOGRAPH_UPPER : VoltaicPartialModels.PANTOGRAPH_PAN;
    }

    /** Half of an arm is modelled on each side of its block, so its joint is this far from the middle. */
    private static final double JOINT = 12 / 16.0;


    private static SuperByteBuffer place(SuperByteBuffer b, BlockState state, int part, double height) {
        double up = Math.max(0, Math.min(1.98 * ARM, height - HINGE - PAN)), angle = Math.asin(up / 2 / ARM);
        double knee = Math.cos(angle) * ARM;
        b.rotateCentered((float) Math.toRadians(-Facing.yRot(state.getValue(PantographBlock.FACING))), Direction.UP);
        b.translate(0, HINGE - 0.5 + (part == 0 ? 0 : part == 1 ? up / 2 : up), part == 1 ? -knee : 0);
        if (part < 2) {
            b.rotateCentered((float) (part == 0 ? angle : -angle), Direction.EAST);
            b.translate(0, 0, part == 0 ? -JOINT : JOINT);
        }
        return b;
    }
}
