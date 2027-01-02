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
package io.github.bernasdzn.voltaic.client.render.board;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.bernasdzn.voltaic.client.board.look.BoardScene.Finish;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterRenderBuffersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * How things on circuit boards are put on the screen: with the shaders of blocks, so that they
 * take light as the blocks round them do.
 *
 * <p>Each kind has a buffer of its own, sent off once all block entities are drawn, so that the
 * boards of a computer take a few draw calls and not a few each.
 */
public final class BoardRenderTypes extends RenderType {
    private BoardRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                             Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    /**
     * A little nearer to the eye than it is: light lies on the board's face, which lies on the plate, and a lit
     * lens is drawn over the dark one.
     */
    private static final LayeringStateShard NEARER = new LayeringStateShard("voltaic_nearer", () -> {
        com.mojang.blaze3d.systems.RenderSystem.polygonOffset(-2, -20);
        com.mojang.blaze3d.systems.RenderSystem.enablePolygonOffset();
    }, () -> {
        com.mojang.blaze3d.systems.RenderSystem.polygonOffset(0, 0);
        com.mojang.blaze3d.systems.RenderSystem.disablePolygonOffset();
    });

    /** The painted faces of boards. */
    static final RenderType FACE = create("voltaic_board_face", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1 << 16, false, false,
        CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_CUTOUT_MIPPED_SHADER)
            .setTextureState(new TextureStateShard(FaceAtlas.LOCATION, false, true)).setLayeringState(POLYGON_OFFSET_LAYERING)
            .createCompositeState(false));
    private static final RenderType SOLID = create("voltaic_board_solid", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1 << 18, false,
        false, CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_CUTOUT_MIPPED_SHADER)
            .setTextureState(BLOCK_SHEET_MIPPED).createCompositeState(false));
    /** Seen through: glass, and what shines, as strongly as it does. */
    private static final RenderType CLEAR = create("voltaic_board_clear", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1 << 16, false,
        false, CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
            .setTextureState(BLOCK_SHEET_MIPPED).setTransparencyState(TRANSLUCENT_TRANSPARENCY).setWriteMaskState(COLOR_WRITE)
            .setLayeringState(NEARER).createCompositeState(false));
    private static final RenderType LIGHT = create("voltaic_board_light", DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 1 << 16, false,
        false, CompositeState.builder().setLightmapState(LIGHTMAP).setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
            .setTextureState(BLOCK_SHEET_MIPPED).setTransparencyState(LIGHTNING_TRANSPARENCY).setWriteMaskState(COLOR_WRITE)
            .setLayeringState(NEARER).createCompositeState(false));

    /** In the order they are drawn. */
    private static final List<RenderType> ALL = List.of(FACE, SOLID, LIGHT, CLEAR);

    /** Those that aren't solid. */
    public static List<RenderType> seeThrough() {
        return List.of(LIGHT, CLEAR);
    }

    static RenderType of(Finish finish) {
        return switch (finish) {
            case SOLID -> SOLID;
            case GLASS, SHINING -> CLEAR;
            case LIGHT -> LIGHT;
        };
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener((RegisterRenderBuffersEvent event) -> ALL.forEach(event::registerRenderBuffer));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent event) -> {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
                MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
                ALL.forEach(buffers::endBatch);
                FaceAtlas.afterFrame();
            }
        });
    }
}
