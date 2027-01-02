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
package io.github.bernasdzn.voltaic.client.tesla;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.bernasdzn.voltaic.client.VoltaicPartialModels;
import io.github.bernasdzn.voltaic.client.render.Glow;
import io.github.bernasdzn.voltaic.client.render.SeeThrough;
import io.github.bernasdzn.voltaic.client.render.ShadowPass;
import io.github.bernasdzn.voltaic.content.tesla.TeslaCoilBlockEntity;
import io.github.bernasdzn.voltaic.content.tesla.Tower;
import io.github.bernasdzn.voltaic.solver.grid.device.TeslaCoilDevice;
import io.github.bernasdzn.voltaic.solver.tesla.CoilShape;
import io.github.bernasdzn.voltaic.util.Facing;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** The wheel of the spark gap, the clamp on the primary, and all that flashes. */
public class TeslaCoilRenderer extends SafeBlockEntityRenderer<TeslaCoilBlockEntity> {
    /** Middle of the wheel and its front, model pixels, and how far from the middle its electrodes pass the fixed ones (art/tools/kit/tesla.py). */
    private static final double WHEEL_X = 8, WHEEL_Y = 7, WHEEL_Z = -13, WHEEL_R = 4;
    private static final Types TYPES = new Types();

    /** Light on top of what is behind it, seen from both sides, and nothing that hides what comes after. */
    private static final class Types extends RenderType {
        final RenderType sparks = create("voltaic_sparks", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 15, false, false,
            CompositeState.builder().setShaderState(RENDERTYPE_LIGHTNING_SHADER).setTransparencyState(LIGHTNING_TRANSPARENCY)
                .setWriteMaskState(COLOR_WRITE).setCullState(NO_CULL).createCompositeState(false));

        Types() {
            super("voltaic_sparks_types", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 256, false, false, () -> {}, () -> {});
        }
    }

    public TeslaCoilRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(TeslaCoilBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        VertexConsumer cutout = buffer.getBuffer(RenderType.cutout());
        int front = be.getLevel() == null ? light : LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(facing, 2));
        int above = be.getLevel() == null ? light : LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(facing).above());

        // the shaft comes in from behind
        KineticBlockEntityRenderer.renderRotatingBuffer(be, CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, facing.getOpposite()), ms,
            cutout, light);
        float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), facing.getAxis()) * (float) TeslaCoilDevice.GEAR;
        float yRot = Facing.yRotRadians(facing);
        CachedBuffers.partial(VoltaicPartialModels.TESLA_COIL_WHEEL, state).rotateCentered(yRot, Direction.UP)
            .translate(WHEEL_X / 16, WHEEL_Y / 16, 0).rotateZ(angle).translate(-WHEEL_X / 16, -WHEEL_Y / 16, 0)
            .light(front).renderInto(ms, cutout);
        double tap = 10 + 12 * (be.turns() - CoilShape.LEAST_TURNS) / (CoilShape.MOST_TURNS - CoilShape.LEAST_TURNS);
        CachedBuffers.partial(VoltaicPartialModels.TESLA_COIL_TAP, state).rotateCentered(yRot, Direction.UP)
            .translate(0, 0, -tap / 16).light(above).renderInto(ms, cutout);

        if (be.getLevel() == null || be.bangs() <= 0 || ShadowPass.now()) {
            return;
        }
        Show show = Show.of(be);
        show.update(be, partialTicks);
        if (!be.isVirtual()) {
            show.play(be);
        }
        Vec3 corner = Vec3.atLowerCornerOf(be.getBlockPos());
        PoseStack.Pose pose = ms.last();
        Vec3 eye;
        if (be.isVirtual()) { // on a page: from far off, out of the screen
            Vector4f out = pose.pose().invert(new Matrix4f()).transform(new Vector4f(0, 0, 1, 0)).normalize(1000);
            eye = new Vec3(out.x, out.y, out.z);
        } else {
            eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(corner);
        }
        boolean pack = SeeThrough.waiting() && !be.isVirtual();
        // packs turn whatever is drawn as lightning white and make it shine: right for the threads, wrong for the violet round them
        Glow thread = new Glow(buffer.getBuffer(TYPES.sparks), false);
        Glow glow = pack ? SeeThrough.glow() : thread;
        if (show.gap > 0) {
            for (int k = -1; k <= 1; k += 2) {
                Vec3 at = Facing.pixel(WHEEL_X + k * WHEEL_R, WHEEL_Y, WHEEL_Z - 0.6, facing);
                Arc.halo(pose, glow, eye, at, 0.45, 0.45f, 0.5f, 1, 0.55f * show.gap);
                Arc.halo(pose, thread, eye, at, 0.09, 1, 1, 1, show.gap);
            }
        }
        if (!show.arcs.isEmpty()) {
            Tower tower = be.tower();
            Vec3 tip = tower.tip(be.getBlockPos()).subtract(corner);
            Arc.halo(pose, glow, eye, tip, 0.5 + 0.25 * be.sparkLength(), 0.45f, 0.3f, 1, 0.35f);
            Arc.halo(pose, thread, eye, tip, 0.14, 1, 0.95f, 1, 0.9f);
        }
        for (Arc a : show.arcs) {
            a.draw(pose, glow, eye, false);
        }
        for (Arc a : show.arcs) {
            a.draw(pose, thread, eye, true);
        }
        if (pack) { // not every pack makes lightning bright
            Glow shine = SeeThrough.shine();
            for (Arc a : show.arcs) {
                a.draw(pose, shine, eye, true);
            }
        }
    }

    @Override
    public boolean shouldRenderOffScreen(TeslaCoilBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(TeslaCoilBlockEntity be) {
        double r = 2 + be.sparkLength();
        return new AABB(be.getBlockPos()).inflate(r, 1, r).expandTowards(0, 8 + be.sparkLength(), 0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
