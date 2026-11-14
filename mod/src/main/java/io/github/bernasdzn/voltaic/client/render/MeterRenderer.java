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
import io.github.bernasdzn.voltaic.content.meter.MeterBlock;
import io.github.bernasdzn.voltaic.content.meter.MeterBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import io.github.bernasdzn.voltaic.util.Mount;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Swings the meter needle across its 120° scale. */
public class MeterRenderer extends SafeBlockEntityRenderer<MeterBlockEntity> {
    // needle pivot on the dial plane, in block units (see art/renders/gauge-NOTES.md)
    private static final float PIVOT_X = 0.5f;
    private static final float PIVOT_Y = 0.5f;
    private static final float PIVOT_Z = 12.5f / 16;

    public MeterRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(MeterBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(MeterBlock.FACING);
        float degrees = -60 + 120 * be.needle(partialTicks);
        CachedBuffers.partial(VoltaicPartialModels.GAUGE_NEEDLE, state)
            .rotateCentered(Facing.yRotRadians(facing), Direction.UP)
            .rotateCentered(Mount.xRotRadians(state.getValue(MeterBlock.FACE)), Direction.EAST)
            .translate(PIVOT_X, PIVOT_Y, PIVOT_Z)
            .rotate((float) Math.toRadians(degrees), Direction.SOUTH)
            .translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
