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
import io.github.bernasdzn.voltaic.content.telephone.TelephoneBlock;
import io.github.bernasdzn.voltaic.content.telephone.TelephoneBlockEntity;
import io.github.bernasdzn.voltaic.util.Placement;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Turns a telephone's dial, and draws its handset wherever that is, with its curly cord. */
public class TelephoneRenderer extends SafeBlockEntityRenderer<TelephoneBlockEntity> {
    private static final ResourceLocation CORD = ResourceLocation.withDefaultNamespace("textures/block/black_wool.png");
    private static final int INK = 0xFF2A2320;
    /** Size of the handset at an ear, and of one's own as one sees it. */
    private static final float AT_EAR = 0.62f, OWN = 0.5f;
    /** The cord: turns of its coil, how wide that is and how thick the cord, blocks; and how long it hangs, by itself. */
    private static final int TURNS = 26, STEPS = 8;
    private static final double COIL = 0.028, THICK = 0.011, SLACK = 1.3;

    public TelephoneRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    protected void renderSafe(TelephoneBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(Axis.YP.rotation(Placement.UPRIGHT.yRotRadians(state)));
        ms.translate(-0.5, -0.5, -0.5);

        ms.pushPose();
        ms.translate(TelephoneBlock.DIAL_X / 16, TelephoneBlock.DIAL_Y / 16, TelephoneBlock.DIAL_Z / 16);
        // it is dialled clockwise as one faces it, and one faces it looking south
        ms.mulPose(Axis.ZP.rotationDegrees((float) (30 * be.dialPlace(partialTicks))));
        CachedBuffers.partial(VoltaicPartialModels.TELEPHONE_WHEEL, state).light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        if (be.number() >= 0 && !ShadowPass.now()) {
            ms.translate(0, 0, -0.002);
            ms.mulPose(Axis.YP.rotationDegrees(180));
            float size = 1.75f / 16 / 11;
            ms.scale(size, -size, size);
            Minecraft.getInstance().font.drawInBatch(LineSelectorBlock.figures(be.number()), -5.5f, -3.5f, INK, false, ms.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        }
        ms.popPose();

        Player holder = be.holder() == null || be.getLevel() == null ? null : be.getLevel().getPlayerByUUID(be.holder());
        if (holder == null) {
            Vec3 at = TelephoneBlockEntity.rest(state, be.isLaid());
            ms.translate(at.x / 16, at.y / 16, at.z / 16);
            if (be.isLaid()) {
                ms.mulPose(TelephoneBlockEntity.hangs(state) ? Axis.ZP.rotationDegrees(82) : Axis.XP.rotationDegrees(180));
            }
            CachedBuffers.partial(VoltaicPartialModels.TELEPHONE_HANDSET, state).light(light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
        }
        ms.popPose();

        Vec3 end;
        if (holder == null) {
            if (!be.isLaid()) {
                return; // on its hook, the cord is behind the telephone
            }
            end = Placement.UPRIGHT.pixel(state, TelephoneBlockEntity.hangs(state) ? 14.5 : 16, TelephoneBlockEntity.hangs(state) ? -1.2 : 2, TelephoneBlockEntity.hangs(state) ? 6 : 1.8);
        } else {
            light = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(holder.getEyePosition(partialTicks)));
            end = held(be, holder, partialTicks, ms, buffer, light);
        }
        cord(ms, buffer, Placement.UPRIGHT.pixel(state, 14, 3, 9), end, be.getBlockPos(), light);
    }

    /** Draws the handset at somebody's ear; returns where its cord goes in, from the block's corner. */
    private static Vec3 held(TelephoneBlockEntity be, Player holder, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light) {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();
        boolean own = holder == mc.getCameraEntity() && !camera.isDetached();
        Vec3 eye = own ? camera.getPosition() : holder.getEyePosition(partialTicks);
        // which way is what: the handset's cups face the ear, its mouthpiece goes down and forward
        Vec3 look = Vec3.directionFromRotation(own ? camera.getXRot() : holder.getViewXRot(partialTicks) * 0.6f,
            own ? camera.getYRot() : holder.getPreciseBodyRotation(partialTicks) + (holder.getViewYRot(partialTicks) - holder.getPreciseBodyRotation(partialTicks)));
        Vec3 flat = Vec3.directionFromRotation(0, own ? camera.getYRot() : holder.getViewYRot(partialTicks));
        Vec3 right = flat.cross(new Vec3(0, 1, 0)), up = right.cross(look);
        Vec3 at, mouth, out;
        float size;
        if (own) {
            at = eye.add(right.scale(0.4)).add(up.scale(-0.2)).add(look.scale(0.52));
            mouth = up.scale(-0.9).add(look.scale(-0.35)).add(right.scale(-0.12)).normalize();
            out = right.scale(0.75).add(look.scale(0.66));
            size = OWN;
        } else {
            at = eye.add(right.scale(0.26)).add(up.scale(-0.12)).add(look.scale(0.05));
            mouth = up.scale(-0.88).add(look.scale(0.47)).add(right.scale(-0.1)).normalize();
            out = right;
            size = AT_EAR;
        }
        out = out.subtract(mouth.scale(out.dot(mouth))).normalize();
        Vec3 side = mouth.cross(out);
        Vec3 corner = Vec3.atLowerCornerOf(be.getBlockPos());
        at = at.subtract(corner);
        ms.pushPose();
        ms.translate(at.x, at.y, at.z);
        ms.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(vector(mouth), vector(out), vector(side))));
        ms.scale(size, size, size);
        CachedBuffers.partial(VoltaicPartialModels.TELEPHONE_HANDSET, be.getBlockState()).light(light).renderInto(ms, buffer.getBuffer(RenderType.solid()));
        ms.popPose();
        return at.add(mouth.scale(size * 8 / 16)).add(out.scale(size * 2 / 16));
    }

    private static Vector3f vector(Vec3 v) {
        return new Vector3f((float) v.x, (float) v.y, (float) v.z);
    }

    /** A curly cord from one place to another, sagging as far as it has slack. */
    private static void cord(PoseStack ms, MultiBufferSource buffer, Vec3 from, Vec3 to, BlockPos pos, int light) {
        Vec3 along = to.subtract(from);
        double length = along.length();
        if (length < 1e-3) {
            return;
        }
        double sag = 0.45 * Math.sqrt(Math.max(0, SLACK * SLACK - length * length)) + 0.06 * Math.min(length, 3);
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Vec3.atLowerCornerOf(pos));
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(CORD));
        PoseStack.Pose pose = ms.last();
        Vec3 before = null, edgeBefore = null;
        int n = TURNS * STEPS;
        for (int k = 0; k <= n; k++) {
            Vec3 at = curve(from, along, sag, k, n), next = curve(from, along, sag, k + 1, n);
            Vec3 edge = next.subtract(at).cross(eye.subtract(at)).normalize().scale(THICK);
            if (before != null) {
                corner(vc, pose, before.add(edgeBefore), 0, 0, light);
                corner(vc, pose, before.subtract(edgeBefore), 0, 1, light);
                corner(vc, pose, at.subtract(edge), 1, 1, light);
                corner(vc, pose, at.add(edge), 1, 0, light);
            }
            before = at;
            edgeBefore = edge;
        }
    }

    private static Vec3 curve(Vec3 from, Vec3 along, double sag, int k, int n) {
        double t = (double) k / n, a = 2 * Math.PI * k / STEPS;
        Vec3 dir = along.add(0, -4 * sag * (1 - 2 * t), 0).normalize();
        Vec3 side = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : dir.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = side.cross(dir);
        double r = COIL * Math.min(1, 12 * Math.min(t, 1 - t));
        return from.add(along.scale(t)).add(0, -4 * sag * t * (1 - t), 0).add(side.scale(r * Math.cos(a))).add(up.scale(r * Math.sin(a)));
    }

    private static void corner(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, int light) {
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u * 0.25f, v * 0.12f).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** The handset may be in view when the telephone isn't. */
    @Override
    public boolean shouldRenderOffScreen(TelephoneBlockEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(TelephoneBlockEntity be) {
        AABB box = new AABB(be.getBlockPos()).inflate(1);
        Player holder = be.holder() == null || be.getLevel() == null ? null : be.getLevel().getPlayerByUUID(be.holder());
        return holder == null ? box : box.minmax(holder.getBoundingBox().inflate(1));
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
