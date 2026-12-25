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
import io.github.bernasdzn.voltaic.content.board.fab.TestFixtureBlock;
import net.createmod.catnip.platform.CatnipServices;
import net.createmod.catnip.render.FluidRenderHelper;
import net.neoforged.neoforge.fluids.FluidStack;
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
    private enum Kind { CNC_ROUTER, UV_EXPOSURE, ASSEMBLY_BENCH, TEST_FIXTURE }

    private final Kind kind;

    // Referenced as method references so a dedicated server never loads this class.
    public static <T extends SmartBlockEntity & FabMachine> FabMachineRenderer<T> cncRouter(
        BlockEntityRendererProvider.Context ctx) {
        return new FabMachineRenderer<>(Kind.CNC_ROUTER);
    }

    public static <T extends SmartBlockEntity & FabMachine> FabMachineRenderer<T> uvExposure(
        BlockEntityRendererProvider.Context ctx) {
        return new FabMachineRenderer<>(Kind.UV_EXPOSURE);
    }

    public static <T extends SmartBlockEntity & FabMachine> FabMachineRenderer<T> assemblyBench(
        BlockEntityRendererProvider.Context ctx) {
        return new FabMachineRenderer<>(Kind.ASSEMBLY_BENCH);
    }

    public static <T extends SmartBlockEntity & FabMachine> FabMachineRenderer<T> testFixture(
        BlockEntityRendererProvider.Context ctx) {
        return new FabMachineRenderer<>(Kind.TEST_FIXTURE);
    }

    private FabMachineRenderer(Kind kind) {
        this.kind = kind;
    }

    @Override
    protected void renderSafe(T be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        float progress = be.progress();
        boolean working = be.working();
        float time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() + partialTicks;

        // shaft angle about the model's Z axis (the block's facing axis)
        float angle = 0;
        if (be instanceof KineticBlockEntity kbe) {
            angle = KineticBlockEntityRenderer.getAngleForBe(kbe, be.getBlockPos(), facing.getAxis());
            if (facing == Direction.EAST || facing == Direction.SOUTH) {
                angle = -angle; // model +Z ends up pointing along the negative world axis
            }
        }

        // everything below is in the north-facing model frame, in pixels
        ms.pushPose();
        ms.translate(0.5, 0, 0.5);
        ms.mulPose(Axis.YP.rotation(Facing.yRotRadians(facing)));
        ms.translate(-0.5, 0, -0.5);

        ItemStack board = be.slots().board();
        if (!board.isEmpty()) {
            // where the board lies, in model pixels, and how big it's drawn
            float x = 8;
            float y;
            float z = 8;
            float scale = 0.6f;
            switch (kind) {
                case CNC_ROUTER -> y = 9.1f;
                case TEST_FIXTURE -> {
                    y = 8.8f;
                    z = 6.5f;
                    scale = 0.5f;
                }
                case ASSEMBLY_BENCH -> {
                    y = 12.2f;
                    z = 5f;
                    scale = 0.375f;
                }
                default -> {
                    y = 5.1f; // on the glass over the lamps, under the lid
                    z = 7f;
                }
            }
            ms.pushPose();
            ms.translate(x / 16, y / 16, z / 16);
            ms.mulPose(Axis.XP.rotationDegrees(-90));
            ms.scale(scale, scale, scale);
            Minecraft.getInstance().getItemRenderer().renderStatic(board, ItemDisplayContext.FIXED, light, overlay,
                ms, buffer, be.getLevel(), 0);
            ms.popPose();
        }

        switch (kind) {
            case CNC_ROUTER -> {
                CachedBuffers.partial(VoltaicPartialModels.CNC_ROUTER_SHAFT, state)
                    .rotateCentered(angle, Direction.SOUTH)
                    .light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.solid()));
                // the spindle rasters across the bed: fast along x, the gantry stepping along z with the job
                float x = working ? 4f * Mth.sin(time * 0.35f) : 0;
                float z = working ? Mth.lerp(progress, -4f, 4f) : 0;
                float plunge = working ? Math.max(0, Mth.sin(time * 1.3f)) * 0.4f : 0;
                CachedBuffers.partial(VoltaicPartialModels.CNC_ROUTER_GANTRY, state)
                    .translate(0, 0, z / 16)
                    .light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
                CachedBuffers.partial(VoltaicPartialModels.CNC_ROUTER_SPINDLE, state)
                    .translate(x / 16, -plunge / 16, z / 16)
                    .light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            }
            case TEST_FIXTURE -> {
                // the press clamps the card while testing; the needle swings to the verdict
                boolean clamped = !board.isEmpty();
                float press = clamped ? 1.5f : 0;
                CachedBuffers.partial(VoltaicPartialModels.TEST_FIXTURE_PRESS, state)
                    .translate(0, -press / 16, 0)
                    .light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
                CachedBuffers.partial(VoltaicPartialModels.TEST_FIXTURE_LEVER, state)
                    .translate(8 / 16f, 1, 13 / 16f)
                    .rotateXDegrees(clamped ? -15.1f : 0)
                    .translate(-8 / 16f, -1, -13 / 16f)
                    .light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
                TestFixtureBlock.Result result = state.getValue(TestFixtureBlock.RESULT);
                float needle = working ? 35 * Mth.sin(time * 0.6f) * (1 - progress)
                    : result == TestFixtureBlock.Result.PASS ? 30 : result == TestFixtureBlock.Result.FAIL ? -30 : 0;
                CachedBuffers.partial(VoltaicPartialModels.TEST_FIXTURE_NEEDLE, state)
                    .translate(11.5f / 16, 2.5f / 16, 0.5f / 16)
                    .rotateZDegrees(needle)
                    .translate(-11.5f / 16, -2.5f / 16, -0.5f / 16)
                    .light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            }
            case UV_EXPOSURE, ASSEMBLY_BENCH -> { }
        }
        ms.popPose();
    }

    @SuppressWarnings("unchecked")
    private static FluidRenderHelper<FluidStack> fluidRenderer() {
        return (FluidRenderHelper<FluidStack>) CatnipServices.FLUID_RENDERER;
    }
}
