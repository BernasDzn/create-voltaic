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
package io.github.bernasdzn.voltaic.client.television;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.client.render.ShadowPass;
import io.github.bernasdzn.voltaic.content.television.SetBlock;
import io.github.bernasdzn.voltaic.content.television.SetBlockEntity;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

/** A set's knobs, and what is on its tube. */
public class SetRenderer extends SafeBlockEntityRenderer<SetBlockEntity> {
    /** The glass: its middle, how wide, and just before the model's (art/tools/kit/television.py), pixels. */
    private static final float X = 8, Y = 9.2f, WIDE = 12.8f, Z = 2.95f;

    public SetRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(SetBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotation(((SetBlock) state.getBlock()).placement().yRotRadians(state)));
        ms.translate(-0.5, -0.5, -0.5);
        for (int k = 0; k < SetBlock.KNOBS; k++) {
            int most = k == SetBlock.CHANNEL ? Standard.CHANNELS : 20;
            ms.pushPose();
            ms.translate((SetBlock.FIRST_KNOB - k * SetBlock.KNOBS_APART) / 16, SetBlock.KNOB_Y / 16, 2 / 16.0);
            ms.mulPose(Axis.ZP.rotationDegrees(-135 + 270f * be.knob(k) / most));
            CachedBuffers.partial(VoltaicPartialModels.TELEVISION_KNOB, state).light(light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
            ms.popPose();
        }
        Tube tube = ShadowPass.now() ? null : Tubes.of(be);
        if (tube != null) {
            tube.render(ms, buffer, X / 16, Y / 16, Z / 16, WIDE / 16);
        }
        ms.popPose();
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
