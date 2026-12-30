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
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.solar.SolarBlock;
import io.github.bernasdzn.voltaic.content.solar.SolarPanelBlockEntity;
import io.github.bernasdzn.voltaic.content.solar.SunTrackerBlock;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The panel of a sun tracker, turned about its axle. */
public class SunTrackerRenderer extends SafeBlockEntityRenderer<SolarPanelBlockEntity> {
    public SunTrackerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SolarPanelBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof SunTrackerBlock)) {
            return;
        }
        CachedBuffers.partial(state.getValue(SolarBlock.BURNT) ? VoltaicPartialModels.SUN_TRACKER_BURNT : VoltaicPartialModels.SUN_TRACKER_PANEL, state)
            .rotateCentered(Facing.yRotRadians(state.getValue(SolarBlock.FACING)), Direction.UP)
            .translate(0.5, SunTrackerBlock.AXLE, 0.5)
            .rotateX((float) -be.shownAngle())
            .translateBack(0.5, SunTrackerBlock.AXLE, 0.5)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.cutoutMipped()));
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
