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
package io.github.bernasdzn.voltaic.client.television;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.client.render.ShadowPass;
import io.github.bernasdzn.voltaic.content.television.CameraBlock;
import io.github.bernasdzn.voltaic.content.television.CameraBlockEntity;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** A camera's head, which turns on its stand, with the picture in its viewfinder and the lamp that says it is live. */
public class CameraRenderer extends SafeBlockEntityRenderer<CameraBlockEntity> {
    /** The viewfinder's glass from the pivot: how high, how far behind and how wide (art/tools/kit/television.py), pixels. */
    private static final float FINDER_Y = 1.2f, FINDER_Z = 5.05f, FINDER_WIDE = 4.8f;

    public CameraRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(CameraBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        ms.pushPose();
        ms.translate(0.5, CameraBlock.PIVOT_Y / 16, 0.5);
        ms.mulPose(Axis.YP.rotationDegrees(180 - be.shownYaw(partialTicks)));
        ms.mulPose(Axis.XP.rotationDegrees(-be.shownPitch(partialTicks)));
        CachedBuffers.partial(VoltaicPartialModels.CAMERA_HEAD, state).light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        // the lens barrel comes out as its angle gets narrower
        ms.pushPose();
        ms.translate(0, 0, -1.6 / 16 * be.lens() / (CameraBlock.ANGLES.length - 1));
        CachedBuffers.partial(VoltaicPartialModels.CAMERA_LENS, state).light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        ms.popPose();
        if (!ShadowPass.now()) {
            if (be.live()) {
                CachedBuffers.partial(VoltaicPartialModels.CAMERA_LAMP, state).light(LightTexture.FULL_BRIGHT).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            }
            Tube tube = Tubes.at(be.getBlockPos());
            if (tube != null) {
                ms.mulPose(Axis.YP.rotationDegrees(180));
                tube.render(ms, buffer, 0, FINDER_Y / 16, -FINDER_Z / 16, FINDER_WIDE / 16);
            }
        }
        ms.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CameraBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.5);
    }
}
