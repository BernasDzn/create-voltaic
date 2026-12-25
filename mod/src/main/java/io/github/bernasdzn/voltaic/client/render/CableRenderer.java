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
import io.github.bernasdzn.voltaic.content.wire.WireCutterItem;
import io.github.bernasdzn.voltaic.content.wire.WireSpoolItem;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.grid.ElectricalBlock;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws every wire in the dimension as a sagging line between the two terminals it joins,,
 * and the ghost of the one being strung (see {@link ConnectingHandler}).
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
        PoseStack.Pose pose = ms.last();
        int marked = markedWire(mc, level, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        hang(cables);
        long tick = level.getGameTime();
        BlockPos eye = BlockPos.containing(cam);
        double pixels = event.getProjectionMatrix().m11() * mc.getWindow().getHeight() / 2;
        // one kind of wire after another: each kind is one batch
        for (int g = 0; g < TEXTURES.length; g++) {
            VertexConsumer vc = null;
            for (int index = 0; index < cables.size(); index++) {
                if (gaugeOf(cables.get(index)) != g || index == marked) {
                    continue;
                }
                HungWire w = hung[index];
                // near enough by where it hung last; one not seen before is looked at first
                if (w.box.getXsize() > 0 && (w.box.distanceToSqr(cam) > MAX_DISTANCE_SQR || !event.getFrustum().isVisible(w.box))) {
                    continue;
                }
                w.look(level, cables.get(index), tick, index, eye, THICKNESS[g]);
                if (w.allHidden()) {
                    continue;
                }
                if (vc == null) {
                    vc = buffers.getBuffer(RenderType.entitySolid(TEXTURES[g]));
                }
                float glow = glow(ClientCables.temperature(cables.get(index)));
                w.draw(vc, pose, cam, pixels, THICKNESS[g], colour(glow), glow > 0.4f); // charring insulation shines by itself
            }
        }
        if (marked >= 0) {
            // drawn plain white, tinted cutter-yellow, whatever the cable's own covering
            CableSyncPayload.Entry c = cables.get(marked);
            new HungWire(level, anchor(level, BlockPos.of(c.a()), c.termA()), anchor(level, BlockPos.of(c.b()), c.termB()))
                .draw(buffers.getBuffer(RenderType.entitySolid(MARK_TEXTURE)), pose, cam, pixels, THICKNESS[gaugeOf(c)] * 1.35f,
                    0xFF000000 | MARK_RGB, true);
        }
        for (ResourceLocation tex : TEXTURES) {
            buffers.endBatch(RenderType.entitySolid(tex));
        }
        buffers.endBatch(RenderType.entitySolid(MARK_TEXTURE));
        renderPreview(level, pose, buffers, cam, pixels, event.getPartialTick().getGameTimeDeltaPartialTick(false));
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
            hung[i] = w == null ? new HungWire() : w;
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
        int tint = switch (ghost.fit()) {
            case LOOSE -> 0x90FFFFFF;
            case FITS -> 0xB070F070;
            case NOT -> 0xB0FF5A4A;
        };
        new HungWire(level, ghost.from(), ghost.to()).draw(buffers.getBuffer(type), pose, cam, pixels, THICKNESS[g], tint, true);
        buffers.endBatch(type);
    }

    private static Vec3 anchor(ClientLevel level, BlockPos pos, int term) {
        return WireGeometry.anchor(level, pos, term);
    }

    /** The colour of the wire the cutters would cut. */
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

    /** A wire in a picture of its own (the guide's), in full light. */
    public static void drawCable(MultiBufferSource buffers, PoseStack.Pose pose, Vec3 a, Vec3 b, Wire.Gauge gauge,
                                 float temperatureC) {
        int g = gauge.ordinal();
        new HungWire(null, a, b).draw(buffers.getBuffer(RenderType.entitySolid(TEXTURES[g])), pose, Vec3.ZERO, 0, THICKNESS[g],
            colour(glow(temperatureC)), true);
    }

    /** The texture's own colour, towards a hot orange-red as the wire overheats. */
    private static int colour(float glow) {
        return 0xFFFF0000 | (int) (255 - glow * 165) << 8 | (int) (255 - glow * 225);
    }

    /** Maps the synced gauge index back to the enum (kept for future per-gauge effects). */
    static Wire.Gauge gauge(int index) {
        Wire.Gauge[] all = Wire.Gauge.values();
        return all[Math.max(0, Math.min(all.length - 1, index))];
    }
}
