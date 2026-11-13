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
import io.github.bernasdzn.voltaic.client.ClientCables;
import io.github.bernasdzn.voltaic.VoltaicItems;
import io.github.bernasdzn.voltaic.content.multiblock.MachineFrameBlock;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * Draws every cable in the dimension as a sagging line between its two
 * anchors: two crossed ribbons per segment, textured and lit like the world.
 */
public final class CableRenderer {
    private static final double MAX_DISTANCE_SQR = 160 * 160;
    private static final ResourceLocation[] TEXTURES = {
        ResourceLocation.withDefaultNamespace("textures/block/copper_block.png"),  // light: bare enamelled copper
        ResourceLocation.withDefaultNamespace("textures/block/brown_wool.png"),    // medium: braided cotton
        ResourceLocation.withDefaultNamespace("textures/block/black_wool.png"),    // heavy: tarred cloth
    };
    /** Visual thickness in blocks per gauge. */
    private static final float[] THICKNESS = {1.2f / 16, 1.8f / 16, 2.6f / 16};

    private CableRenderer() {}

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }
        List<CableSyncPayload.Entry> cables = ClientCables.get();
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ms = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        ms.pushPose();
        ms.translate(-cam.x, -cam.y, -cam.z);
        PoseStack.Pose pose = ms.last();
        for (int index = 0; index < cables.size(); index++) {
            CableSyncPayload.Entry c = cables.get(index);
            Vec3 a = anchor(level, BlockPos.of(c.a()), c.portA());
            Vec3 b = anchor(level, BlockPos.of(c.b()), c.portB());
            Vec3 mid = a.add(b).scale(0.5);
            if (mid.distanceToSqr(cam) > MAX_DISTANCE_SQR) {
                continue;
            }
            int g = Math.max(0, Math.min(TEXTURES.length - 1, c.gauge()));
            VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(TEXTURES[g]));
            drawCable(vc, pose, level, a, b, THICKNESS[g], glow(ClientCables.temperature(index)));
        }
        renderPreview(mc, level, pose, buffers);
        ms.popPose();
        for (ResourceLocation tex : TEXTURES) {
            buffers.endBatch(RenderType.entitySolid(tex));
        }
    }

    /**
     * While the player holds a spool with its first end attached, draws the cable that the
     * next click would string: white when it can be made, red when it's too long or the
     * player is short of wire. The action bar shows its length and cost.
     */
    private static void renderPreview(Minecraft mc, ClientLevel level, PoseStack.Pose pose,
                                      MultiBufferSource.BufferSource buffers) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof WireSpoolItem)) {
            stack = player.getOffhandItem();
        }
        if (!(stack.getItem() instanceof WireSpoolItem spool)) {
            return;
        }
        CompoundTag selection = WireSpoolItem.selection(stack);
        if (selection == null || !selection.getString("Dim").equals(level.dimension().location().toString())) {
            return;
        }
        Vec3 a = anchor(level, BlockPos.of(selection.getLong("Pos")), selection.getInt("Port"));
        Vec3 b;
        BlockPos target = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            ? MachineFrameBlock.resolve(level, hit.getBlockPos()) : null;
        if (target != null && level.getBlockState(target).getBlock() instanceof ElectricalBlock eb) {
            BlockState state = level.getBlockState(target);
            b = Vec3.atLowerCornerOf(target).add(eb.portAnchor(state, eb.portAt(state, target, mc.hitResult.getLocation())));
        } else {
            b = player.getEyePosition().add(player.getViewVector(1).scale(2.5)).subtract(0, 0.4, 0);
        }
        double length = WireSpoolItem.cableLength(a, b);
        int cost = VoltaicItems.spoolsFor(length);
        boolean ok = length <= WireSpoolItem.MAX_SPAN && (player.getAbilities().instabuild || stack.getCount() >= cost);
        int g = spool.gauge().ordinal();
        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(TEXTURES[g]));
        drawCable(vc, pose, level, a, b, THICKNESS[g] * 0.8f, ok ? 0 : 0.8f);
        if (level.getGameTime() % 4 == 0) {
            mc.gui.setOverlayMessage(Component.translatable("voltaic.wire.preview",
                String.format(Locale.ROOT, "%.1f", length), cost)
                .withStyle(ok ? ChatFormatting.GRAY : ChatFormatting.RED), false);
        }
    }

    private static Vec3 anchor(ClientLevel level, BlockPos pos, int port) {
        BlockState state = level.getBlockState(pos);
        Vec3 local = state.getBlock() instanceof ElectricalBlock eb ? eb.portAnchor(state, port) : new Vec3(.5, .5, .5);
        return Vec3.atLowerCornerOf(pos).add(local);
    }

    /** Sag at mid-span for a cable of this length, in blocks. */
    static double sag(double length) {
        return 0.05 + 0.035 * length;
    }

    static Vec3 pointAt(Vec3 a, Vec3 b, double t, double sag) {
        Vec3 p = a.lerp(b, t);
        return p.subtract(0, sag * 4 * t * (1 - t), 0);
    }

    /** Temperature where the glow starts, and where it is at its brightest (about the burnout point). */
    private static final float GLOW_START_C = 120;
    private static final float GLOW_FULL_C = 300;

    /** How strongly an overheated cable glows, 0 to 1. */
    static float glow(float temperatureC) {
        return Math.max(0, Math.min(1, (temperatureC - GLOW_START_C) / (GLOW_FULL_C - GLOW_START_C)));
    }

    private static void drawCable(VertexConsumer vc, PoseStack.Pose pose, ClientLevel level, Vec3 a, Vec3 b,
                                  float thickness, float glow) {
        double length = a.distanceTo(b);
        int segments = (int) Math.max(4, Math.min(32, length * 2));
        double sag = sag(length);
        Vec3 prev = pointAt(a, b, 0, sag);
        for (int i = 1; i <= segments; i++) {
            double t = (double) i / segments;
            Vec3 next = pointAt(a, b, t, sag);
            Vec3 dir = next.subtract(prev).normalize();
            Vec3 side = dir.cross(new Vec3(0, 1, 0));
            if (side.lengthSqr() < 1e-6) {
                side = new Vec3(1, 0, 0);
            }
            side = side.normalize().scale(thickness / 2);
            Vec3 up = dir.cross(side).normalize().scale(thickness / 2);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(prev.lerp(next, 0.5)));
            if (glow > 0.4f) {
                light = LightTexture.FULL_BRIGHT; // charring insulation glows dull red, then orange
            }
            float v0 = (float) ((i - 1) * length / segments);
            float v1 = (float) (i * length / segments);
            ribbon(vc, pose, prev, next, side, up, light, v0, v1, glow);
            ribbon(vc, pose, prev, next, up, side, light, v0, v1, glow);
            prev = next;
        }
    }

    /** A double-sided quad spanning {@code offset} either side of the segment, facing {@code normal}. */
    private static void ribbon(VertexConsumer vc, PoseStack.Pose pose, Vec3 p0, Vec3 p1, Vec3 offset, Vec3 normal,
                               int light, float v0, float v1, float glow) {
        Vector3f n = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z).normalize();
        Vec3 a = p0.add(offset);
        Vec3 b = p0.subtract(offset);
        Vec3 c = p1.subtract(offset);
        Vec3 d = p1.add(offset);
        float u0 = 0;
        float u1 = 2f / 16; // a thin strip of the texture
        vertex(vc, pose, a, u0, v0, light, n, glow);
        vertex(vc, pose, b, u1, v0, light, n, glow);
        vertex(vc, pose, c, u1, v1, light, n, glow);
        vertex(vc, pose, d, u0, v1, light, n, glow);
        n.negate();
        vertex(vc, pose, d, u0, v1, light, n, glow);
        vertex(vc, pose, c, u1, v1, light, n, glow);
        vertex(vc, pose, b, u1, v0, light, n, glow);
        vertex(vc, pose, a, u0, v0, light, n, glow);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, int light,
                               Vector3f n, float glow) {
        // blend towards a hot orange-red as the cable overheats
        int r = 255;
        int g = (int) (255 - glow * 165);
        int b = (int) (255 - glow * 225);
        vc.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
            .setColor(r, g, b, 255)
            .setUv(u, v % 1f)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, n.x, n.y, n.z);
    }

    /** Maps the synced gauge index back to the enum (kept for future per-gauge effects). */
    static Wire.Gauge gauge(int index) {
        Wire.Gauge[] all = Wire.Gauge.values();
        return all[Math.max(0, Math.min(all.length - 1, index))];
    }
}
