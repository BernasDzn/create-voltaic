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

import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.client.board.look.BoardScene;
import io.github.bernasdzn.voltaic.client.board.look.BoardSurface;
import io.github.bernasdzn.voltaic.content.board.BoardLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The models that stand on circuit boards (see {@link BoardScene}), as plain quads to be turned and coloured. */
public final class BoardModels {
    private BoardModels() {}

    private static final Map<String, PartialModel> PARTIALS = new HashMap<>();
    private static final Map<String, Mesh> MESHES = new ConcurrentHashMap<>();

    /** Must run during mod construction, before models load. */
    public static void init() {
        for (String name : BoardScene.models()) {
            PARTIALS.put(name, PartialModel.of(Voltaic.asResource("block/board/" + name)));
        }
    }

    /** Floats of a quad in {@link Mesh#quads}: x, y, z, u and v of each corner, then the normal. */
    static final int QUAD = 4 * 5 + 3;

    /**
     * A model's quads, in model pixels from the part's own point.
     *
     * @param covers of each face that looks up: x0, z0, x1, z1 and y
     */
    record Mesh(BakedModel source, float[] quads, List<float[]> covers) {
        /** What it covers of the board under it, placed at {@code at}. */
        void shade(Matrix4f at, List<BoardSurface.Shade> into) {
            Vector3f p = new Vector3f(), q = new Vector3f();
            for (float[] c : covers) {
                at.transformPosition(c[0], c[4], c[1], p);
                at.transformPosition(c[2], c[4], c[3], q);
                into.add(new BoardSurface.Shade(BoardSurface.WIDE - Math.max(p.x, q.x), BoardSurface.WIDE - Math.max(p.z, q.z),
                    BoardSurface.WIDE - Math.min(p.x, q.x), BoardSurface.WIDE - Math.min(p.z, q.z), p.y - BoardLayout.PLATE_TOP));
            }
        }
    }

    /** A model by its name; any thread may ask. */
    static Mesh mesh(String name) {
        BakedModel model = PARTIALS.get(name).get();
        Mesh m = MESHES.get(name);
        if (m == null || m.source != model) { // the first time, and after the resources were loaded anew
            m = read(model);
            MESHES.put(name, m);
        }
        return m;
    }

    private static Mesh read(BakedModel model) {
        List<BakedQuad> all = new ArrayList<>();
        RandomSource random = RandomSource.create(42);
        for (int side = -1; side < 6; side++) {
            all.addAll(model.getQuads(null, side < 0 ? null : Direction.from3DDataValue(side), random, ModelData.EMPTY, null));
        }
        float[] out = new float[all.size() * QUAD];
        List<float[]> covers = new ArrayList<>();
        int o = 0;
        for (BakedQuad quad : all) {
            int[] v = quad.getVertices();
            int step = v.length / 4;
            Vector3f[] at = new Vector3f[4];
            for (int i = 0; i < 4; i++) {
                int k = i * step;
                at[i] = new Vector3f(Float.intBitsToFloat(v[k]) * 16 - 8, Float.intBitsToFloat(v[k + 1]) * 16,
                    Float.intBitsToFloat(v[k + 2]) * 16 - 8);
                out[o + 5 * i] = at[i].x;
                out[o + 5 * i + 1] = at[i].y;
                out[o + 5 * i + 2] = at[i].z;
                out[o + 5 * i + 3] = Float.intBitsToFloat(v[k + 4]);
                out[o + 5 * i + 4] = Float.intBitsToFloat(v[k + 5]);
            }
            Vector3f n = at[2].sub(at[0], new Vector3f()).cross(at[3].sub(at[1], new Vector3f())).normalize();
            out[o + 20] = n.x;
            out[o + 21] = n.y;
            out[o + 22] = n.z;
            if (n.y > 0.7f) {
                covers.add(new float[] {Math.min(at[0].x, at[2].x), Math.min(at[0].z, at[2].z), Math.max(at[0].x, at[2].x),
                    Math.max(at[0].z, at[2].z), at[0].y});
            }
            o += QUAD;
        }
        return new Mesh(model, out, covers);
    }
}
