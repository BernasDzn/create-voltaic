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

import io.github.bernasdzn.voltaic.VoltaicBlocks;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlock;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.common.util.TriState;
import org.jetbrains.annotations.Nullable;

/**
 * A placed board's model with everything on it that stays as it is, so that the world's mesh
 * holds it and lights it like any block and nothing of it is drawn anew each frame. What moves,
 * lights or is painted for the one design, CircuitBoardRenderer draws over it.
 */
public final class BoardModel extends BakedModelWrapper<BakedModel> {
    /** What stands on the board, if its renderer has seen it. */
    public static final ModelProperty<BoardLook> LOOK = new ModelProperty<>();

    /** The quads last made: the cracks on a board being broken ask for the same ones each frame. */
    private record Made(BoardLook look, BlockState state, List<BakedQuad> quads) {}

    private volatile WeakReference<Made> made = new WeakReference<>(null);

    private BoardModel(BakedModel plate) {
        super(plate);
    }

    public static void init(IEventBus modEventBus) {
        modEventBus.addListener((ModelEvent.ModifyBakingResult event) -> {
            for (Map.Entry<net.minecraft.client.resources.model.ModelResourceLocation, BakedModel> e : event.getModels().entrySet()) {
                if (e.getKey().id().equals(VoltaicBlocks.CIRCUIT_BOARD.getId())) {
                    e.setValue(new BoardModel(e.getValue()));
                }
            }
        });
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        ChunkRenderTypeSet plate = super.getRenderTypes(state, random, data);
        return data.has(LOOK) ? ChunkRenderTypeSet.union(plate, ChunkRenderTypeSet.of(RenderType.cutoutMipped())) : plate;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data,
                                    @Nullable RenderType layer) {
        BoardLook look = data.get(LOOK);
        boolean plate = layer == null || state == null || super.getRenderTypes(state, random, data).contains(layer);
        List<BakedQuad> quads = plate ? super.getQuads(state, side, random, data, layer) : List.of();
        if (look == null || side != null || state == null || layer != null && layer != RenderType.cutoutMipped()) {
            return quads;
        }
        Made m = made.get();
        if (m == null || m.look != look || m.state != state) {
            m = new Made(look, state, look.quads(state));
            made = new WeakReference<>(m);
        }
        if (quads.isEmpty()) {
            return m.quads;
        }
        List<BakedQuad> all = new ArrayList<>(quads);
        all.addAll(m.quads);
        return all;
    }

    /** Everything on a board is lit as one, or the face, which is drawn apart, would differ from the rest near walls. */
    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType layer) {
        return CircuitBoardBlock.isCovered(state) ? super.useAmbientOcclusion(state, data, layer) : TriState.FALSE;
    }
}
