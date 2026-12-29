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
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.telephone.LineSelectorBlock;
import io.github.bernasdzn.voltaic.content.telephone.LineSelectorBlockEntity;
import io.github.bernasdzn.voltaic.solver.telephone.LineSelectorDevice.State;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Moves a line selector's armatures and its shaft, and shows its number and whether its line is in use. */
public class LineSelectorRenderer extends SafeBlockEntityRenderer<LineSelectorBlockEntity> {
    private static final int INK = 0xFF2A2320;
    /** Relays, in columns of five from the reader's left, and where the armatures are, in pixels (art/tools/kit/telephone.py). */
    private static final int ROWS = 5;
    private static final double[] COLUMNS = {5, 1};
    private static final double FOOT = 1, PITCH = 3, AT_REST = 2.45, PULLED = 2;
    private static final double SHAFT_X = 12, SHAFT_Z = 7;
    /** Further off than this nobody sees an armature move, blocks. */
    private static final double SMALL = 24;

    public LineSelectorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(LineSelectorBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        VertexConsumer solid = buffer.getBuffer(RenderType.solid());
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotation(Placement.HORIZONTAL.yRotRadians(state)));
        ms.translate(-0.5, -0.5, -0.5);

        // the wipers stand to the reader's left at rest, and go round by the back
        CachedBuffers.partial(VoltaicPartialModels.LINE_SELECTOR_SHAFT, state)
            .translate(SHAFT_X / 16, be.height(partialTicks) / 32, SHAFT_Z / 16)
            .rotateYDegrees(9 - 18 * be.turn(partialTicks))
            .light(light).renderInto(ms, solid);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean near = eye.distanceToSqr(Vec3.atCenterOf(be.getBlockPos())) < SMALL * SMALL;
        for (int k = 0; k < 2 * ROWS; k++) {
            double y = FOOT + PITCH * (ROWS - 1 - k % ROWS) + AT_REST + (PULLED - AT_REST) * be.relay(k, partialTicks);
            CachedBuffers.partial(VoltaicPartialModels.LINE_SELECTOR_ARMATURE, state)
                .translate(COLUMNS[k / ROWS] / 16, y / 16, 0)
                .light(light).renderInto(ms, solid);
        }
        if (be.state() != State.IDLE) {
            CachedBuffers.partial(VoltaicPartialModels.LINE_SELECTOR_LAMP, state).light(LightTexture.FULL_BRIGHT).renderInto(ms, solid);
        }
        if (near && !ShadowPass.now()) {
            ms.translate(11 / 16.0, 14.5 / 16, 1.98 / 16);
            ms.mulPose(Axis.YP.rotationDegrees(180));
            float size = 2.6f / 16 / 8;
            ms.scale(size, -size, size);
            Minecraft.getInstance().font.drawInBatch(LineSelectorBlock.figures(be.number()), -5.5f, -3.5f, INK, false, ms.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        }
        ms.popPose();
    }

    @Override
    public int getViewDistance() {
        return 64;
    }
}
