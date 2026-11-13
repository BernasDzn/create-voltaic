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
import io.github.bernasdzn.voltaic.content.arcfurnace.ArcFurnaceBlock;
import io.github.bernasdzn.voltaic.content.arcfurnace.ArcFurnaceBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Lowers the electrode arms into the shell while working, and shows the arc glow under the roof. */
public class ArcFurnaceRenderer extends SafeBlockEntityRenderer<ArcFurnaceBlockEntity> {
    public ArcFurnaceRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(ArcFurnaceBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(ArcFurnaceBlock.FACING);
        float yRot = Facing.yRotRadians(facing);
        CachedBuffers.partial(VoltaicPartialModels.ARC_FURNACE_ELECTRODES, state)
            .rotateCentered(yRot, Direction.UP)
            .translate(0, -be.electrodeDepth(partialTicks) / 16f, 0)
            .light(light)
            .renderInto(ms, buffer.getBuffer(RenderType.solid()));
        if (be.isArcing()) {
            CachedBuffers.partial(VoltaicPartialModels.ARC_FURNACE_GLOW, state)
                .rotateCentered(yRot, Direction.UP)
                .light(LightTexture.FULL_BRIGHT)
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
        }
    }

    @Override
    public boolean shouldRenderOffScreen(ArcFurnaceBlockEntity be) {
        return true; // the machine extends a block beyond the controller
    }

    @Override
    public AABB getRenderBoundingBox(ArcFurnaceBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2);
    }
}
