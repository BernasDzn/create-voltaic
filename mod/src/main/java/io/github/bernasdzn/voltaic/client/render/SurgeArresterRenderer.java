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
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlock;
import io.github.bernasdzn.voltaic.content.surge.SurgeArresterBlockEntity;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

/** Sets the figures on the wheels of a surge arrester's counter. */
public class SurgeArresterRenderer extends SafeBlockEntityRenderer<SurgeArresterBlockEntity> {
    private static final int INK = 0xFF2A2320;
    /** Height of a row of the font on the wheels, blocks. */
    private static final float SIZE = 2.6f / 16 / 8;

    public SurgeArresterRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SurgeArresterBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (state.getValue(SurgeArresterBlock.SPENT) || ShadowPass.now()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotation(Placement.SURFACE.yRotRadians(state)));
        ms.mulPose(Axis.XP.rotation(Placement.SURFACE.xRotRadians(state)));
        ms.translate(-0.5, -0.5, -0.5);
        int count = be.surges() % 1000;
        for (int k = 0; k < 3; k++) {
            String figure = String.valueOf(count / (k == 0 ? 100 : k == 1 ? 10 : 1) % 10);
            ms.pushPose();
            // the wheels stand 3 px apart, from the reader's left (art/tools/kit, surge_arrester)
            ms.translate((10.75 - 3 * k) / 16, 3 / 16.0, 5.48 / 16);
            ms.mulPose(Axis.YP.rotationDegrees(180));
            ms.scale(SIZE, -SIZE, SIZE);
            font.drawInBatch(figure, -2.5f, -3.5f, INK, false, ms.last().pose(), buffer, Font.DisplayMode.POLYGON_OFFSET, 0, light);
            ms.popPose();
        }
        ms.popPose();
    }

    @Override
    public int getViewDistance() {
        return 24;
    }
}
