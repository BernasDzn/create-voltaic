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
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.bus.MagneticDrumBlockEntity;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Turns a magnetic drum behind its window, and lights the lamp of what it does. */
public class MagneticDrumRenderer extends SafeBlockEntityRenderer<MagneticDrumBlockEntity> {
    public MagneticDrumRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(MagneticDrumBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = Placement.HORIZONTAL.facing(state);
        Direction.Axis axis = facing.getClockWise().getAxis();
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());
        KineticBlockEntityRenderer.renderRotatingKineticBlock(be, KineticBlockEntityRenderer.shaft(axis), ms, solid, light);
        float yRot = Placement.HORIZONTAL.yRotRadians(state), angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis);
        if (facing == Direction.SOUTH || facing == Direction.WEST) {
            angle = -angle; // (the model's +X points along the negative world axis)
        }
        CachedBuffers.partial(VoltaicPartialModels.MAGNETIC_DRUM_ROTOR, state).rotateCentered(yRot, Direction.UP).rotateCentered(angle, Direction.EAST)
            .light(light).renderInto(ms, solid);
        if (be.busy() != 0) {
            CachedBuffers.partial(be.busy() == 1 ? VoltaicPartialModels.MAGNETIC_DRUM_READS : VoltaicPartialModels.MAGNETIC_DRUM_WRITES, state)
                .rotateCentered(yRot, Direction.UP).light(LightTexture.FULL_BRIGHT).renderInto(ms, solid);
        }
    }
}
