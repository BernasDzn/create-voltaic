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
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.content.board.fab.FabMachine;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Draws a fabrication machine's moving bits: the half shaft at the back of the kinetic
 * ones, the board lying in the machine, and the CNC spindle tracking across it.
 */
public class FabMachineRenderer<T extends SmartBlockEntity & FabMachine> extends SafeBlockEntityRenderer<T> {
    private enum Kind { CNC_ROUTER, LAMINATOR, UV_EXPOSURE }

    private final Kind kind;

    // Referenced as method references so a dedicated server never loads this class.
    public static <T extends SmartBlockEntity & FabMachine> FabMachineRenderer<T> cncRouter(
        BlockEntityRendererProvider.Context ctx) {
        return new FabMachineRenderer<>(Kind.CNC_ROUTER);
    }

    public static <T extends SmartBlockEntity & FabMachine> FabMachineRenderer<T> laminator(
        BlockEntityRendererProvider.Context ctx) {
        return new FabMachineRenderer<>(Kind.LAMINATOR);
    }

    public static <T extends SmartBlockEntity & FabMachine> FabMachineRenderer<T> uvExposure(
        BlockEntityRendererProvider.Context ctx) {
        return new FabMachineRenderer<>(Kind.UV_EXPOSURE);
    }

    private FabMachineRenderer(Kind kind) {
        this.kind = kind;
    }

    @Override
    protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (be instanceof KineticBlockEntity kbe) {
            KineticBlockEntityRenderer.standardKineticRotationTransform(
                    CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, facing.getOpposite()), kbe, light)
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
        }

        float progress = be.progress();
        boolean working = be.working();
        float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partialTicks;

        // everything below is in the north-facing model frame, in pixels
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotation(Facing.yRotRadians(facing)));
        ms.translate(-0.5, 0, -0.5);

        ItemStack board = be.slots().board();
        if (!board.isEmpty()) {
            float y = switch (kind) {
                case CNC_ROUTER -> 9.1f;
                case LAMINATOR -> 6f;
                case UV_EXPOSURE -> 6.1f;
            };
            // the laminator feeds the board from the front through the rollers to the back
            float z = kind == Kind.LAMINATOR && working ? Mth.lerp(progress, -5f, 5f) : 0;
            ms.pushPose();
            ms.translate(0.5, y / 16, 0.5 + z / 16);
            ms.mulPose(Axis.XP.rotationDegrees(90));
            ms.scale(0.6f, 0.6f, 0.6f);
            Minecraft.getInstance().getItemRenderer().renderStatic(board, ItemDisplayContext.FIXED, light, overlay,
                ms, buffer, be.getLevel(), 0);
            ms.popPose();
        }

        if (kind == Kind.CNC_ROUTER) {
            // the spindle rasters across the bed: fast along x, stepping along z with the job
            float x = working ? 3.5f * Mth.sin(time * 0.35f) : 0;
            float z = working ? Mth.lerp(progress, -3.5f, 3.5f) : 0;
            float dip = working ? Math.max(0, Mth.sin(time * 1.3f)) * 0.8f : 0;
            CachedBuffers.partial(VoltaicPartialModels.CNC_ROUTER_SPINDLE, state)
                .translate(x / 16, -dip / 16, z / 16)
                .light(light)
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        }
        ms.popPose();
    }
}
