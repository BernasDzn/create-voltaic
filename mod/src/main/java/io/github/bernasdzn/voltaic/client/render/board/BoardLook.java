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

import io.github.bernasdzn.voltaic.client.board.look.BoardScene;
import io.github.bernasdzn.voltaic.client.board.look.BoardScene.Finish;
import io.github.bernasdzn.voltaic.client.board.look.BoardSurface;
import io.github.bernasdzn.voltaic.content.board.CircuitBoardBlockEntity;
import io.github.bernasdzn.voltaic.content.board.CircuitCardItem;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.util.Placement;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What a board looks like but for what moves and lights on it: its design, and what of it has
 * burnt. It never changes, so the threads that build the world's mesh may read it.
 */
public final class BoardLook {
    /** A part on which something moves, lights or is seen through, and where it stands. */
    public record Live(int index, Part part, Matrix4f at) {}

    private final BoardDesign design;
    private final String code;
    private final BitSet failed;
    private final boolean burnt;
    private final List<String> melted;
    /** The pins that are plugged into a bus. */
    private final BitSet plugged;
    private final String faceKey;
    /** Where each part stands. */
    private final List<Matrix4f> places;
    private final List<Live> live = new ArrayList<>();
    private final List<Part> labels = new ArrayList<>();
    private final List<Part> named = new ArrayList<>();
    @Nullable private FaceAtlas.Tile face;

    private BoardLook(BoardDesign design, String code, BitSet failed, boolean burnt, List<String> melted, BitSet plugged) {
        this.design = design;
        this.code = code;
        this.failed = failed;
        this.burnt = burnt;
        this.melted = List.copyOf(melted);
        this.plugged = plugged;
        faceKey = code + (burnt ? "|burnt|" : "|") + this.melted + plugged;
        places = BoardScene.places(design);
        for (int i = 0; i < design.parts().size(); i++) {
            Part p = design.parts().get(i);
            if (!BoardScene.isStill(p.kind())) {
                live.add(new Live(i, p, places.get(i)));
            }
            if (p.kind() == Kind.LABEL && !p.text().isEmpty()) {
                labels.add(p);
            } else if (p.kind().isCustom() && !p.marking().equals(p.kind().marking())) {
                named.add(p);
            }
        }
    }

    /** How a board looks now: {@code before} itself if it looks as it did, or null without a design. */
    @Nullable
    public static BoardLook of(CircuitBoardBlockEntity be, @Nullable BoardLook before) {
        BoardDesign d = be.design();
        if (d == null) {
            return null;
        }
        boolean burnt = be.burnt();
        List<String> melted = be.meltedCopper();
        String code = null;
        if (before != null) {
            // the design is read anew each time the board is sent
            code = before.design == d ? before.code : d.encode();
            if (code.equals(before.code) && burnt == before.burnt && melted.equals(before.melted) && before.failedAs(be)
                && before.plugged.equals(pluggedPins(be, d))) {
                return before;
            }
        }
        BitSet failed = new BitSet();
        for (int i = 0; i < d.parts().size(); i++) {
            failed.set(i, be.partFailed(i));
        }
        return new BoardLook(d, code == null ? d.encode() : code, failed, burnt, melted, pluggedPins(be, d));
    }

    private static BitSet pluggedPins(CircuitBoardBlockEntity be, BoardDesign d) {
        BitSet pins = new BitSet();
        for (int i = 0; i < d.pins().size(); i++) {
            pins.set(i, be.pinPlugged(i));
        }
        return pins;
    }

    private boolean failedAs(CircuitBoardBlockEntity be) {
        for (int i = 0; i < design.parts().size(); i++) {
            if (failed.get(i) != be.partFailed(i)) {
                return false;
            }
        }
        return true;
    }

    public List<Live> live() {
        return live;
    }

    public List<Part> labels() {
        return labels;
    }

    /** The players' own chips that have a name. */
    public List<Part> named() {
        return named;
    }

    /** Whether a part has failed, by itself or with the whole board. */
    public boolean failed(int part) {
        return burnt || failed.get(part);
    }

    /** The parts' bodies, the pins and the screws: all that stands on the board and stays as it is. */
    public void bodies(BoardScene.Stage stage) {
        List<Part> parts = design.parts();
        for (int i = 0; i < parts.size(); i++) {
            BoardScene.body(parts.get(i), failed(i), places.get(i), stage);
        }
        BoardScene.fittings(design, plugged::get, stage);
    }

    /** Where the board's painted face is in the atlas, or null if it has no room this frame. Render thread only. */
    @Nullable
    FaceAtlas.Tile face(FaceAtlas atlas) {
        face = atlas.tile(face, faceKey, () -> {
            List<BoardSurface.Shade> shades = new ArrayList<>();
            bodies((model, at, finish, tint, alpha) -> {
                if (finish == Finish.SOLID) {
                    BoardModels.mesh(model).shade(at, shades);
                }
            });
            return BoardSurface.top(design, p -> !melted.isEmpty() && melted.contains(CircuitCardItem.copperKey(p)), burnt, shades);
        });
        return face;
    }

    /** {@link #bodies} as the quads of a block standing as {@code state} does. */
    List<BakedQuad> quads(BlockState state) {
        List<BakedQuad> out = new ArrayList<>();
        Matrix4f turn = turn(state).scale(1 / 16f);
        Matrix4f m = new Matrix4f();
        Matrix3f normals = new Matrix3f();
        Vector3f v = new Vector3f();
        bodies((model, at, finish, tint, alpha) -> {
            BoardModels.Mesh mesh = BoardModels.mesh(model);
            turn.mul(at, m).normal(normals);
            int colour = 0xFF000000 | (tint & 0xFF) << 16 | tint & 0xFF00 | tint >> 16 & 0xFF;
            float[] q = mesh.quads();
            for (int o = 0; o < q.length; o += BoardModels.QUAD) {
                int[] data = new int[32];
                normals.transform(q[o + 20], q[o + 21], q[o + 22], v).normalize();
                Direction to = Direction.getNearest(v.x, v.y, v.z);
                int normal = Math.round(v.x * 127) & 0xFF | (Math.round(v.y * 127) & 0xFF) << 8 | (Math.round(v.z * 127) & 0xFF) << 16;
                for (int i = 0; i < 4; i++) {
                    int k = o + 5 * i;
                    m.transformPosition(q[k], q[k + 1], q[k + 2], v);
                    data[8 * i] = Float.floatToRawIntBits(v.x);
                    data[8 * i + 1] = Float.floatToRawIntBits(v.y);
                    data[8 * i + 2] = Float.floatToRawIntBits(v.z);
                    data[8 * i + 3] = colour;
                    data[8 * i + 4] = Float.floatToRawIntBits(q[k + 3]);
                    data[8 * i + 5] = Float.floatToRawIntBits(q[k + 4]);
                    data[8 * i + 7] = normal;
                }
                out.add(new BakedQuad(data, -1, to, mesh.source().getParticleIcon(), true, false));
            }
        });
        return out;
    }

    /** The turn from the model of a board lying on the floor to one standing as {@code state} does, about the block's middle. */
    public static Matrix4f turn(BlockState state) {
        return new Matrix4f().translation(0.5f, 0.5f, 0.5f).rotateY(Placement.SURFACE_FLAT.yRotRadians(state))
            .rotateX(Placement.SURFACE_FLAT.xRotRadians(state)).translate(-0.5f, -0.5f, -0.5f);
    }
}
