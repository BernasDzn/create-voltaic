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
package io.github.bernasdzn.voltaic.client.nuclear;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.nuclear.ReactorGaugeBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import io.github.bernasdzn.voltaic.util.Mount;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The needle of a reactor's gauge. */
public class ReactorGaugeRenderer extends SafeBlockEntityRenderer<ReactorGaugeBlockEntity> {
    /** Where it turns, in blocks (art/tools/kit/reactor.py). */
    private static final float X = 0.5f, Y = 9.5f / 16, Z = 11 / 16f;

    public ReactorGaugeRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(ReactorGaugeBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        float degrees = -120 + 240 * be.shown(partialTicks);
        CachedBuffers.partial(VoltaicPartialModels.REACTOR_GAUGE_NEEDLE, state)
            .rotateCentered(Facing.yRotRadians(Placement.SURFACE.facing(state)), Direction.UP)
            .rotateCentered(Mount.xRotRadians(Placement.SURFACE.face(state)), Direction.EAST)
            .translate(X, Y, Z).rotate((float) Math.toRadians(degrees), Direction.SOUTH).translate(-X, -Y, -Z)
            .light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }
}
