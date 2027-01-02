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
import io.github.bernasdzn.voltaic.client.ConnectingHandler;
import io.github.bernasdzn.voltaic.client.CuttingHandler;
import io.github.bernasdzn.voltaic.client.MultimeterHandler;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Draws every wire in the dimension as a sagging line between the two terminals it joins,
 * the light on those about to be cut (see {@link CuttingHandler}) and the ghost of the one being
 * strung (see {@link ConnectingHandler}).
 */
public final class CableRenderer {
    private static final double MAX_DISTANCE_SQR = 160 * 160;
    /** Farther off the shadow of a wire is thinner than a shader pack can draw one. */
    private static final double SHADOW_DISTANCE_SQR = 64 * 64;
    private static final ResourceLocation[] TEXTURES = {
        ResourceLocation.withDefaultNamespace("textures/block/copper_block.png"),  // light: bare enamelled copper
        ResourceLocation.withDefaultNamespace("textures/block/brown_wool.png"),    // medium: braided cotton
        ResourceLocation.withDefaultNamespace("textures/block/black_wool.png"),    // heavy: tarred cloth
        ResourceLocation.withDefaultNamespace("textures/block/exposed_copper.png"), // contact wire: bare, and worn by the pans
        ResourceLocation.withDefaultNamespace("textures/block/iron_block.png"),    // rails: never drawn
        ResourceLocation.withDefaultNamespace("textures/block/orange_wool.png"),   // maglev cable: orange, for high voltage
    };
    /** Visual thickness in blocks per gauge. */
    private static final float[] THICKNESS = {1.2f / 16, 1.8f / 16, 2.6f / 16, 1.1f / 16, 1 / 16f, 4f / 16};

    /** The kind that hangs level. */
    private static final int TAUT = Wire.Gauge.CONTACT.ordinal();

    private CableRenderer() {}

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ms = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        double pixels = event.getProjectionMatrix().m11() * mc.getWindow().getHeight() / 2;
        draw(level, buffers, RenderType::entitySolid, ms.last(), cam, pixels, MAX_DISTANCE_SQR, event.getFrustum());
        for (ResourceLocation tex : TEXTURES) {
            buffers.endBatch(RenderType.entitySolid(tex));
        }
        // these lie over wires: a little nearer to the eye, so that they win
        ms.pushPose();
        ms.scale(NEARER, NEARER, NEARER);
        renderLit(ms.last(), buffers, cam, pixels);
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        renderPreview(level, ms.last(), buffers, cam, pixels, partialTick);
        renderLeads(level, ms.last(), buffers, cam, pixels, partialTick);
        ms.popPose();
        if (SeeThrough.waiting()) {
            ConnectingHandler.outlinesForPack(ms, buffers, cam, partialTick);
        }
    }

    /**
     * The shadows of the wires near {@code cam}, for a shader pack: Iris draws the world once more as the sun
     * sees it, and tells nobody but block entities. The caller sends the buffers off.
     *
     * @param pose as the sun looks at the world, from the camera's place
     */
    public static void drawShadows(PoseStack.Pose pose, MultiBufferSource buffers, Vec3 cam) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        // both sides: the one that faces the camera is not always the one that faces the sun
        draw(mc.level, buffers, RenderType::entityCutoutNoCull, pose, cam, mc.getWindow().getHeight(), SHADOW_DISTANCE_SQR, null);
    }

    /**
     * Writes out the wires no farther than this from {@code cam}.
     *
     * @param type    how to draw what has this texture
     * @param pixels  see {@link HungWire#draw}
     * @param frustum what can be seen, or null for all of it
     */
    private static void draw(ClientLevel level, MultiBufferSource buffers, Function<ResourceLocation, RenderType> type, PoseStack.Pose pose,
                             Vec3 cam, double pixels, double farthestSqr, @Nullable Frustum frustum) {
        List<CableSyncPayload.Entry> cables = ClientCables.get();
        hang(cables);
        long tick = level.getGameTime();
        BlockPos eye = BlockPos.containing(cam);
        // one kind of wire after another: each kind is one batch
        for (int g = 0; g < TEXTURES.length; g++) {
            VertexConsumer vc = null;
            for (int index = 0; index < cables.size(); index++) {
                if (gaugeOf(cables.get(index)) != g) {
                    continue;
                }
                HungWire w = hung[index];
                // near enough by where it hung last; one not seen before is looked at first
                if (w.box.getXsize() > 0 && (w.box.distanceToSqr(cam) > farthestSqr || frustum != null && !frustum.isVisible(w.box))) {
                    continue;
                }
                w.look(level, cables.get(index), tick, index, eye, THICKNESS[g]);
                if (w.allHidden()) {
                    continue;
                }
                if (vc == null) {
                    vc = buffers.getBuffer(type.apply(TEXTURES[g]));
                }
                float glow = glow(ClientCables.temperature(cables.get(index)));
                w.draw(vc, pose, cam, pixels, THICKNESS[g], colour(glow), glow > 0.4f); // charring insulation shines by itself
                w.drawCarrier(vc, pose, cam, pixels, false);
            }
        }
    }

    /** The wires as they hang, in the order of {@link ClientCables#get()}, and the list they are of. */
    private static HungWire[] hung = {};
    private static List<CableSyncPayload.Entry> hungOf = List.of();

    /** Takes over a new list of wires; what is known of those that were there before is kept. */
    private static void hang(List<CableSyncPayload.Entry> cables) {
        if (cables == hungOf) {
            return;
        }
        Map<CableSyncPayload.Entry, HungWire> before = new HashMap<>();
        for (int i = 0; i < hung.length; i++) {
            before.put(hungOf.get(i), hung[i]);
        }
        hung = new HungWire[cables.size()];
        for (int i = 0; i < hung.length; i++) {
            HungWire w = before.remove(cables.get(i));
            hung[i] = w == null ? new HungWire(gaugeOf(cables.get(i)) == TAUT) : w;
        }
        hungOf = cables;
    }

    private static int gaugeOf(CableSyncPayload.Entry c) {
        return Math.max(0, Math.min(TEXTURES.length - 1, c.gauge()));
    }

    /**
     * The wire the next click would string, a ghost of it: green when it can be, red when it
     * can't, white while its end is still in the hand.
     */
    private static void renderPreview(ClientLevel level, PoseStack.Pose pose, MultiBufferSource.BufferSource buffers, Vec3 cam,
                                      double pixels, float partialTick) {
        ConnectingHandler.Ghost ghost = ConnectingHandler.ghost(partialTick);
        if (ghost == null) {
            return;
        }
        int g = ghost.gauge().ordinal();
        RenderType type = RenderType.entityTranslucent(MARK_TEXTURE);
        VertexConsumer vc = SeeThrough.waiting() ? SeeThrough.paint() : buffers.getBuffer(type);
        // a little thicker than a wire: it lies over the one that was just strung as it melts away
        new HungWire(level, ghost.from(), ghost.to(), ghost.gauge() == Wire.Gauge.CONTACT).draw(vc, pose, cam, pixels, THICKNESS[g] * 1.06f, ghost.colour(), true);
        buffers.endBatch(type);
    }

    /** The multimeter's leads, each with a clip where it bites its terminal. */
    private static void renderLeads(ClientLevel level, PoseStack.Pose pose, MultiBufferSource.BufferSource buffers, Vec3 cam,
                                    double pixels, float partialTick) {
        RenderType type = RenderType.entitySolid(MARK_TEXTURE);
        for (MultimeterHandler.Strung s : MultimeterHandler.strung(partialTick)) {
            HungWire lead = new HungWire(level, s.from(), s.to(), false);
            VertexConsumer vc = buffers.getBuffer(type);
            lead.draw(vc, pose, cam, pixels, LEAD, s.colour(), false);
            double clip = Math.min(0.5, 0.16 / Math.max(0.01, s.from().distanceTo(s.to())));
            lead.draw(vc, pose, cam, 0, LEAD * 2.4f, s.colour(), false, 0, clip);
        }
        buffers.endBatch(type);
    }

    /** The light on the wires that wire cutters would cut. */
    private static void renderLit(PoseStack.Pose pose, MultiBufferSource.BufferSource buffers, Vec3 cam, double pixels) {
        List<CuttingHandler.Strip> strips = CuttingHandler.strips();
        if (strips.isEmpty()) {
            return;
        }
        // shines by itself, the same from every side
        RenderType type = RenderType.beaconBeam(LIGHT_TEXTURE, true);
        VertexConsumer vc = SeeThrough.waiting() ? SeeThrough.paint() : buffers.getBuffer(type);
        for (CuttingHandler.Strip s : strips) {
            int g = Math.max(0, Math.min(TEXTURES.length - 1, s.gauge()));
            new HungWire(null, s.a(), s.b(), g == TAUT).draw(vc, pose, cam, pixels, THICKNESS[g] * s.thicker(), s.colour(), true, s.from(), s.to());
        }
        buffers.endBatch(type);
    }

    /** How thick a multimeter's lead is, in blocks. */
    private static final float LEAD = 0.55f / 16;
    private static final float NEARER = 0.997f;
    private static final ResourceLocation MARK_TEXTURE =
        ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

    private static final ResourceLocation LIGHT_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** Temperature where the glow starts, and where it is at its brightest (about the burnout point). */
    private static final float GLOW_START_C = 120;
    private static final float GLOW_FULL_C = 300;

    /** How strongly an overheated cable glows, 0 to 1. */
    static float glow(float temperatureC) {
        return Math.max(0, Math.min(1, (temperatureC - GLOW_START_C) / (GLOW_FULL_C - GLOW_START_C)));
    }

    /** A wire in a picture of its own (the guide's), in full light. */
    public static void drawCable(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 a, Vec3 b, Wire.Gauge gauge,
                                 float temperatureC) {
        int g = gauge.ordinal();
        HungWire w = new HungWire(null, a, b, g == TAUT);
        VertexConsumer vc = buffers.getBuffer(RenderType.entitySolid(TEXTURES[g]));
        w.draw(vc, pose, Vec3.ZERO, 0, THICKNESS[g], colour(glow(temperatureC)), true);
        w.drawCarrier(vc, pose, Vec3.ZERO, 0, true);
    }

    /** The texture's own colour, towards a hot orange-red as the wire overheats. */
    private static int colour(float glow) {
        return 0xFFFF0000 | (int) (255 - glow * 165) << 8 | (int) (255 - glow * 225);
    }

    /** Maps the synced gauge index back to the enum (kept for future per-gauge effects). */
    public static Wire.Gauge gauge(int index) {
        Wire.Gauge[] all = Wire.Gauge.values();
        return all[Math.max(0, Math.min(all.length - 1, index))];
    }
}
