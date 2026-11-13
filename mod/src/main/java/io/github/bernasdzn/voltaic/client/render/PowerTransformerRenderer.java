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
import io.github.bernasdzn.voltaic.content.transformer.PowerTransformerBlock;
import io.github.bernasdzn.voltaic.content.transformer.PowerTransformerBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Sets the tap changer handle: 30 degrees per tap position about its hub (art/renders/power_transformer-NOTES.md). */
public class PowerTransformerRenderer extends SafeBlockEntityRenderer<PowerTransformerBlockEntity> {
    private static final float PIVOT_X = 12.5f / 16;
    private static final float PIVOT_Y = 11.5f / 16;
    private static final float PIVOT_Z = 1.75f / 16;

    public PowerTransformerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public boolean shouldRenderOffScreen(PowerTransformerBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(PowerTransformerBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2);
    }

    @Override
    protected void renderSafe(PowerTransformerBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(PowerTransformerBlock.FACING);
        float degrees = 30 * state.getValue(PowerTransformerBlock.TAP);
        CachedBuffers.partial(VoltaicPartialModels.TRANSFORMER_TAP_HANDLE, state)
            .rotateCentered(Facing.yRotRadians(facing), Direction.UP)
            .translate(PIVOT_X, PIVOT_Y, PIVOT_Z)
            .rotate((float) Math.toRadians(degrees), Direction.SOUTH)
            .translate(-PIVOT_X, -PIVOT_Y, -PIVOT_Z)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
