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

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.simibubi.create.AllSpecialTextures;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.render.board.BoardRenderTypes;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * What block entities draw of glass and light while a shader pack is on. Packs take all that is drawn with the block
 * entities for solid, and many put it on the screen without blending, or light it once it is there: glass hid the
 * needle behind it, and light was a blot. So it waits here until the pack gets to what is seen through, and is
 * drawn just before the water and the stained glass of the world, as those are.
 */
public final class SeeThrough {
    private SeeThrough() {}

    private static MultiBufferSource.BufferSource later;
    private static boolean waiting;

    /** The buffers for something seen through: {@code now}, without a shader pack. */
    public static MultiBufferSource buffers(MultiBufferSource now) {
        if (!waiting || ShadowPass.now()) {
            return now;
        }
        if (later == null) {
            var fixed = new Object2ObjectLinkedOpenHashMap<RenderType, ByteBufferBuilder>();
            // each must be named here: one that isn't is drawn as soon as the next comes, which is too early
            List<RenderType> types = new ArrayList<>(BoardRenderTypes.seeThrough());
            Collections.addAll(types, RenderType.translucent(), Marks.PAINT, Marks.CHECKERED, Marks.GLOW, Marks.SHINE);
            for (RenderType type : types) {
                fixed.put(type, new ByteBufferBuilder(type.bufferSize()));
            }
            later = MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(1 << 16));
        }
        return later;
    }

    /** Whether a shader pack is drawing the world, and isn't yet at what is seen through. */
    public static boolean waiting() {
        return waiting;
    }

    /** What marks things for the player: paint of any colour, seen through as far as its colour is. */
    public static VertexConsumer paint() {
        return buffers(null).getBuffer(Marks.PAINT);
    }

    /** The same, with the chequers of Create's outlines. */
    public static VertexConsumer checkered() {
        return buffers(null).getBuffer(Marks.CHECKERED);
    }

    /** Light that fades to its edges, seen from both sides. */
    public static Glow glow() {
        return new Glow(buffers(null).getBuffer(Marks.GLOW), true);
    }

    /** What shines in the middle of it, drawn on top. Packs are told how far off it is, or some take it for a part of the sky. */
    public static Glow shine() {
        return new Glow(buffers(null).getBuffer(Marks.SHINE), true);
    }

    private static final class Marks extends RenderType {
        static final RenderType PAINT = mark("voltaic_mark", ResourceLocation.withDefaultNamespace("textures/misc/white.png"), false, false),
            CHECKERED = mark("voltaic_mark_checkered", AllSpecialTextures.CUTOUT_CHECKERED.getLocation(), false, false),
            GLOW = mark("voltaic_mark_glow", Voltaic.asResource("textures/effect/glow.png"), true, false),
            SHINE = mark("voltaic_mark_shine", Voltaic.asResource("textures/effect/glow.png"), true, true);

        private static RenderType mark(String name, ResourceLocation texture, boolean light, boolean depth) {
            return create(name, DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1 << 12, false, true,
                CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
                    .setTextureState(new TextureStateShard(texture, light, false)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(depth ? COLOR_DEPTH_WRITE : COLOR_WRITE).setCullState(light ? NO_CULL : CULL).createCompositeState(false));
        }

        private Marks() {
            super("", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 0, false, false, () -> {}, () -> {});
        }
    }

    /** A shader pack begins to draw the world. */
    public static void begin() {
        waiting = true;
    }

    /** All that is solid is drawn, and lit. */
    public static void end() {
        waiting = false;
        if (later != null) {
            later.endBatch();
        }
    }
}
