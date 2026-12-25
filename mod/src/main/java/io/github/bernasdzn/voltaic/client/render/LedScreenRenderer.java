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
import io.github.bernasdzn.voltaic.client.bus.ScreenPicture;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlock;
import io.github.bernasdzn.voltaic.content.bus.LedScreenBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** The picture on a LED screen: one quad over all its blocks, from the one at its top left. */
public class LedScreenRenderer extends SafeBlockEntityRenderer<LedScreenBlockEntity> {
    /** The frame round the picture, and how far it lies behind the front, a hair before the dark panel. */
    private static final float FRAME = 1 / 16f, Z = 0.98f / 16;
    private static final int FAR = 160;

    public LedScreenRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(LedScreenBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        ScreenPicture picture = be.brightness() > 0 ? ScreenPicture.of(be) : null;
        if (picture == null) {
            return;
        }
        int l = Mth.clamp((int) (be.brightness() * 255), 0, 255);
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotation(Facing.yRotRadians(be.getBlockState().getValue(LedScreenBlock.FACING))));
        ms.translate(-0.5, 0, -0.5);
        PoseStack.Pose at = ms.last();
        VertexConsumer vc = buffer.getBuffer(picture.type());
        // of a front that looks north the left is east
        float left = 1 - FRAME, right = 1 - be.across() + FRAME, top = 1 - FRAME, bottom = 1 - be.down() + FRAME;
        corner(vc, at, left, top, 0, 0, l);
        corner(vc, at, left, bottom, 0, 1, l);
        corner(vc, at, right, bottom, 1, 1, l);
        corner(vc, at, right, top, 1, 0, l);
        ms.popPose();
    }

    private static void corner(VertexConsumer vc, PoseStack.Pose at, float x, float y, float u, float v, int light) {
        vc.addVertex(at, x, y, Z).setColor(light, light, light, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT).setNormal(at, 0, 0, -1);
    }

    @Override
    public boolean shouldRenderOffScreen(LedScreenBlockEntity be) {
        return be.across() > 1 || be.down() > 1;
    }

    @Override
    public AABB getRenderBoundingBox(LedScreenBlockEntity be) {
        BlockPos home = be.getBlockPos();
        Direction right = be.getBlockState().getValue(LedScreenBlock.FACING).getCounterClockWise();
        return AABB.encapsulatingFullBlocks(home, home.relative(right, Math.max(0, be.across() - 1)).below(Math.max(0, be.down() - 1)));
    }

    @Override
    public int getViewDistance() {
        return FAR;
    }
}
