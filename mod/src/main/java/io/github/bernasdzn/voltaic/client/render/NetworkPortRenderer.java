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
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.bus.NetworkPortBlockEntity;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

/** Shows a network port's number, and what goes over its cable. */
public class NetworkPortRenderer extends SafeBlockEntityRenderer<NetworkPortBlockEntity> {
    private static final int INK = 0xFF2A2320;

    public NetworkPortRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(NetworkPortBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotation(Placement.HORIZONTAL.yRotRadians(state)));
        ms.translate(-0.5, -0.5, -0.5);
        if (be.says()) {
            CachedBuffers.partial(VoltaicPartialModels.NETWORK_PORT_SAYS, state).light(LightTexture.FULL_BRIGHT).renderInto(ms, solid);
        }
        if (be.hears()) {
            CachedBuffers.partial(VoltaicPartialModels.NETWORK_PORT_HEARS, state).light(LightTexture.FULL_BRIGHT).renderInto(ms, solid);
        }
        if (!ShadowPass.now()) {
            String number = Integer.toString(be.station());
            Font font = Minecraft.getInstance().font;
            ms.translate(8 / 16.0, 5 / 16.0, 0.23 / 16);
            ms.mulPose(Axis.YP.rotationDegrees(180));
            float size = 4f / 16 / 8;
            ms.scale(size, -size, size);
            font.drawInBatch(number, -(font.width(number) - 1) / 2f, -3.5f, INK, false, ms.last().pose(), buffer, Font.DisplayMode.POLYGON_OFFSET, 0, light);
        }
        ms.popPose();
    }

    @Override
    public int getViewDistance() {
        return 64;
    }
}
