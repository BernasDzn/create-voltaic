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
import io.github.bernasdzn.voltaic.content.inverter.ConverterBlockEntity;
import io.github.bernasdzn.voltaic.util.Placement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The glowing figures in the window of an inverter (hertz) and of a motor drive (revolutions a minute). */
public class ConverterRenderer extends SafeBlockEntityRenderer<ConverterBlockEntity> {
    private static final int AMBER = 0xFFFFB23C, RED = 0xFFFF6040;
    /** Height of a row of the font, blocks: figures of 2.4 px. */
    private static final float SIZE = 2.4f / 16 / 7;

    public ConverterRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(ConverterBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        figures(be.figures(), be.atFault(), be.getBlockState(), 10, 7, ms, buffer);
    }

    /** Figures in a window of a north-facing model, its middle {@code y} pixels up and {@code out} in front of the block's own. */
    static void figures(@Nullable String figures, boolean red, BlockState state, double y, double out, PoseStack ms, MultiBufferSource buffer) {
        if (figures == null || ShadowPass.now()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotation(Placement.HORIZONTAL.yRotRadians(state)));
        // the middle of the window (art/tools/kit/inverter.py)
        ms.translate(0, (y - 8) / 16, -(out + 0.02) / 16);
        ms.mulPose(Axis.YP.rotationDegrees(180));
        ms.scale(SIZE, -SIZE, SIZE);
        font.drawInBatch(figures, (1 - font.width(figures)) / 2f, -3.5f, red ? RED : AMBER, false, ms.last().pose(), buffer,
            Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        ms.popPose();
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
