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
import io.github.bernasdzn.voltaic.content.scope.ScopeProbeItem;
import io.github.bernasdzn.voltaic.content.wire.WireCutterItem;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/**
 * Draws every wire in the dimension as a sagging line between the two terminals it joins, and
 * highlights the terminals of the block the player aims a spool at.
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
        int marked = markedWire(mc, level, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        for (int index = 0; index < cables.size(); index++) {
            CableSyncPayload.Entry c = cables.get(index);
            Vec3 a = anchor(level, BlockPos.of(c.a()), c.termA());
            Vec3 b = anchor(level, BlockPos.of(c.b()), c.termB());
            Vec3 mid = a.add(b).scale(0.5);
            if (mid.distanceToSqr(cam) > MAX_DISTANCE_SQR) {
                continue;
            }
            double sag = sag(a.distanceTo(b));
            if (!event.getFrustum().isVisible(new AABB(a, b).expandTowards(0, -sag, 0).inflate(0.25))) {
                continue;
            }
            int g = Math.max(0, Math.min(TEXTURES.length - 1, c.gauge()));
            VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(TEXTURES[g]));
            if (index == marked) {
                // drawn plain white, tinted cutter-yellow, whatever the cable's own covering
                drawCable(buffers.getBuffer(RenderType.entitySolid(MARK_TEXTURE)), pose, level, a, b,
                    THICKNESS[g] * 1.35f, 0, true);
            } else {
                drawCable(vc, pose, level, a, b, THICKNESS[g], glow(ClientCables.temperature(index)));
            }
        }
        renderPreview(mc, level, pose, buffers);
        ms.popPose();
        for (ResourceLocation tex : TEXTURES) {
            buffers.endBatch(RenderType.entitySolid(tex));
        }
        buffers.endBatch(RenderType.entitySolid(MARK_TEXTURE));
        ms.pushPose();
        ms.translate(-cam.x, -cam.y, -cam.z);
        renderTerminals(mc, level, ms, buffers);
        ms.popPose();
    }

    /** The spool held in either hand, or empty. */
    private static ItemStack heldSpool(LocalPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof WireSpoolItem)) {
            stack = player.getOffhandItem();
        }
        return stack.getItem() instanceof WireSpoolItem ? stack : ItemStack.EMPTY;
    }

    /** The electrical block under the crosshair (a multiblock's controller), or null. */
    @Nullable
    private static BlockPos target(Minecraft mc, ClientLevel level) {
        BlockPos pos = mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
            ? MachineFrameBlock.resolve(level, hit.getBlockPos()) : null;
        return pos != null && level.getBlockState(pos).getBlock() instanceof ElectricalBlock ? pos : null;
    }

    /** Half the size of a terminal marker, and of the one under the crosshair, in blocks. */
    private static final double MARK = 1.25 / 16;
    private static final double MARK_HOT = 2.0 / 16;

    /**
     * While the player holds a spool and looks at an electrical block, outlines each of its
     * terminals: red for +, blue for -, brass for an inline device's line and load. The one a
     * click would pick is drawn bigger and white, and named on the action bar.
     */
    private static void renderTerminals(Minecraft mc, ClientLevel level, PoseStack ms,
                                        MultiBufferSource.BufferSource buffers) {
        LocalPlayer player = mc.player;
        boolean probe = player != null && (player.getMainHandItem().getItem() instanceof ScopeProbeItem
            || player.getOffhandItem().getItem() instanceof ScopeProbeItem);
        if (player == null || (heldSpool(player).isEmpty() && !probe)) {
            return;
        }
        BlockPos pos = target(mc, level);
        if (pos == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        ElectricalBlock eb = (ElectricalBlock) state.getBlock();
        int hot = eb.terminalAt(level, state, pos, mc.hitResult.getLocation());
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (int t = 0; t < eb.terminalCount(level, pos, state); t++) {
            if (!eb.hasTerminal(level, pos, state, t)) {
                continue;
            }
            Vec3 p = Vec3.atLowerCornerOf(pos).add(eb.terminalAnchor(level, pos, state, t));
            int tint = t == hot ? 0xFFFFFF : eb.terminalTint(level, pos, state, t);
            float r = (tint >> 16 & 255) / 255f, g = (tint >> 8 & 255) / 255f, b = (tint & 255) / 255f;
            double m = t == hot ? MARK_HOT : MARK;
            LevelRenderer.renderLineBox(ms, lines, new AABB(p.subtract(m, m, m), p.add(m, m, m)), r, g, b, 1f);
        }
        buffers.endBatch(RenderType.lines());
        CompoundTag selection = WireSpoolItem.selection(heldSpool(player));
        if (!probe && selection == null && level.getGameTime() % 4 == 0) {
            mc.gui.setOverlayMessage(Component.translatable("voltaic.wire.target",
                WireSpoolItem.terminalName(level, pos, state, eb, hot)).withStyle(
                    style(eb.terminalTint(level, pos, state, hot))), false);
        }
    }

    /**
     * While the player holds a spool with its first end attached, draws the wire that the
     * next click would string: white when it can be made, red when it's too long or the
     * player is short of wire. The action bar shows the target terminal, length and cost.
     */
    private static void renderPreview(Minecraft mc, ClientLevel level, PoseStack.Pose pose,
                                      MultiBufferSource.BufferSource buffers) {
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        ItemStack stack = heldSpool(player);
        if (!(stack.getItem() instanceof WireSpoolItem spool)) {
            return;
        }
        CompoundTag selection = WireSpoolItem.selection(stack);
        if (selection == null || !selection.getString("Dim").equals(level.dimension().location().toString())) {
            return;
        }
        Vec3 a = anchor(level, BlockPos.of(selection.getLong("Pos")), selection.getInt("Term"));
        Vec3 b;
        BlockPos target = target(mc, level);
        Component name = null;
        if (target != null) {
            BlockState state = level.getBlockState(target);
            ElectricalBlock eb = (ElectricalBlock) state.getBlock();
            int t = eb.terminalAt(level, state, target, mc.hitResult.getLocation());
            b = Vec3.atLowerCornerOf(target).add(eb.terminalAnchor(level, target, state, t));
            name = WireSpoolItem.terminalName(level, target, state, eb, t);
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
            Component msg = Component.translatable("voltaic.wire.preview", String.format(Locale.ROOT, "%.1f", length),
                cost);
            if (name != null) {
                msg = Component.translatable("voltaic.wire.target", name).append("  ").append(msg);
            }
            mc.gui.setOverlayMessage(msg.copy().withStyle(ok ? ChatFormatting.GRAY : ChatFormatting.RED), false);
        }
    }

    private static Vec3 anchor(ClientLevel level, BlockPos pos, int term) {
        return WireGeometry.anchor(level, pos, term);
    }

    /** The action-bar colour for a terminal marker's tint. */
    private static ChatFormatting style(int tint) {
        return switch (tint) {
            case ElectricalBlock.TINT_POSITIVE -> ChatFormatting.RED;
            case ElectricalBlock.TINT_NEGATIVE -> ChatFormatting.BLUE;
            case ElectricalBlock.TINT_INLINE -> ChatFormatting.GOLD;
            default -> ChatFormatting.WHITE;
        };
    }

    /** Sag at mid-span for a cable of this length, in blocks. */
    static double sag(double length) {
        return WireGeometry.sag(length);
    }

    static Vec3 pointAt(Vec3 a, Vec3 b, double t, double sag) {
        return WireGeometry.pointAt(a, b, t, sag);
    }

    /** Marks the wire the cutters would cut (any negative tint): drawn in {@link #MARK_RGB}. */
    private static final float MARK_TINT = -1f;
    private static final int MARK_RGB = 0xFFD65C;
    private static final ResourceLocation MARK_TEXTURE =
        ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

    /** Temperature where the glow starts, and where it is at its brightest (about the burnout point). */
    private static final float GLOW_START_C = 120;
    private static final float GLOW_FULL_C = 300;

    /** How strongly an overheated cable glows, 0 to 1. */
    static float glow(float temperatureC) {
        return Math.max(0, Math.min(1, (temperatureC - GLOW_START_C) / (GLOW_FULL_C - GLOW_START_C)));
    }

    /**
     * While the player holds wire cutters, the index of the wire their crosshair is on (lit up and
     * named on the action bar), or -1.
     */
    private static int markedWire(Minecraft mc, ClientLevel level, float partialTick) {
        LocalPlayer player = mc.player;
        if (player == null || !WireCutterItem.holding(player)) {
            return -1;
        }
        WireGeometry.Hit hit = WireCutterItem.aim(level, player, ClientCables.spans(), partialTick);
        if (hit == null) {
            return -1;
        }
        if (level.getGameTime() % 4 == 0) {
            CableSyncPayload.Entry c = ClientCables.get().get(hit.index());
            mc.gui.setOverlayMessage(Component.translatable("voltaic.wire_cutter.target",
                endName(level, BlockPos.of(c.a()), c.termA()), endName(level, BlockPos.of(c.b()), c.termB()))
                .withStyle(ChatFormatting.YELLOW), false);
        }
        return hit.index();
    }

    /** "Dynamo +" for one end of a wire. */
    private static Component endName(ClientLevel level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ElectricalBlock eb)) {
            return state.getBlock().getName();
        }
        return state.getBlock().getName().copy().append(" ")
            .append(WireSpoolItem.terminalName(level, pos, state, eb, term));
    }

    private static void drawCable(VertexConsumer vc, PoseStack.Pose pose, ClientLevel level, Vec3 a, Vec3 b,
                                  float thickness, float glow) {
        drawCable(vc, pose, level, a, b, thickness, glow, false);
    }

    /** A wire in a picture of its own (the guide's), in full light. */
    public static void drawCable(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 a, Vec3 b, Wire.Gauge gauge,
                                 float temperatureC) {
        int g = gauge.ordinal();
        drawCable(buffers.getBuffer(RenderType.entitySolid(TEXTURES[g])), pose, null, a, b, THICKNESS[g],
            glow(temperatureC), false);
    }

    private static void drawCable(VertexConsumer vc, PoseStack.Pose pose, @Nullable ClientLevel level, Vec3 a, Vec3 b,
                                  float thickness, float glow, boolean marked) {
        double length = a.distanceTo(b);
        int segments = WireGeometry.segments(length);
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
            int light = level == null ? LightTexture.FULL_BRIGHT
                : LevelRenderer.getLightColor(level, BlockPos.containing(prev.lerp(next, 0.5)));
            if (glow > 0.4f || marked) {
                light = LightTexture.FULL_BRIGHT; // charring insulation glows dull red, then orange
            }
            float v0 = (float) ((i - 1) * length / segments);
            float v1 = (float) (i * length / segments);
            float tint = marked ? MARK_TINT : 1f;
            ribbon(vc, pose, prev, next, side, up, light, v0, v1, glow, tint);
            ribbon(vc, pose, prev, next, up, side, light, v0, v1, glow, tint);
            prev = next;
        }
    }

    /** A double-sided quad spanning {@code offset} either side of the segment, facing {@code normal}. */
    private static void ribbon(VertexConsumer vc, PoseStack.Pose pose, Vec3 p0, Vec3 p1, Vec3 offset, Vec3 normal,
                               int light, float v0, float v1, float glow, float tint) {
        Vector3f n = new Vector3f((float) normal.x, (float) normal.y, (float) normal.z).normalize();
        Vec3 a = p0.add(offset);
        Vec3 b = p0.subtract(offset);
        Vec3 c = p1.subtract(offset);
        Vec3 d = p1.add(offset);
        float u0 = 0;
        float u1 = 2f / 16; // a thin strip of the texture
        vertex(vc, pose, a, u0, v0, light, n, glow, tint);
        vertex(vc, pose, b, u1, v0, light, n, glow, tint);
        vertex(vc, pose, c, u1, v1, light, n, glow, tint);
        vertex(vc, pose, d, u0, v1, light, n, glow, tint);
        n.negate();
        vertex(vc, pose, d, u0, v1, light, n, glow, tint);
        vertex(vc, pose, c, u1, v1, light, n, glow, tint);
        vertex(vc, pose, b, u1, v0, light, n, glow, tint);
        vertex(vc, pose, a, u0, v0, light, n, glow, tint);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, Vec3 p, float u, float v, int light,
                               Vector3f n, float glow, float tint) {
        // blend towards a hot orange-red as the cable overheats
        int r, g, b;
        if (tint < 0) {
            r = MARK_RGB >> 16 & 255;
            g = MARK_RGB >> 8 & 255;
            b = MARK_RGB & 255;
        } else {
            float k = tint + (1 - tint) * glow;
            r = (int) (255 * k);
            g = (int) ((255 - glow * 165) * k);
            b = (int) ((255 - glow * 225) * k);
        }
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
