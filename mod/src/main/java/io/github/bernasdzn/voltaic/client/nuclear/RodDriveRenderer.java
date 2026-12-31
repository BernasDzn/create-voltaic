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
import io.github.bernasdzn.voltaic.content.nuclear.RodDriveBlockEntity;
import io.github.bernasdzn.voltaic.util.Facing;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** The pointer that goes up its slot with the rods, and the lamp that is lit while the magnet holds them. */
public class RodDriveRenderer extends SafeBlockEntityRenderer<RodDriveBlockEntity> {
    /** How far the pointer goes, blocks (art/tools/kit/reactor.py). */
    private static final float WAY = 7 / 16f;

    public RodDriveRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(RodDriveBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        float turn = Facing.yRotRadians(Placement.HORIZONTAL.facing(state));
        CachedBuffers.partial(VoltaicPartialModels.ROD_DRIVE_POINTER, state).rotateCentered(turn, Direction.UP)
            .translate(0, WAY * be.shown(partialTicks), 0).light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        if (be.holds()) {
            CachedBuffers.partial(VoltaicPartialModels.ROD_DRIVE_LAMP, state).rotateCentered(turn, Direction.UP)
                .light(LightTexture.FULL_BRIGHT).disableDiffuse().renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        }
    }
}
