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

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.bernasdzn.voltaic.client.board.look.BoardScene;
import io.github.bernasdzn.voltaic.client.board.look.BoardScene.Finish;
import io.github.bernasdzn.voltaic.client.board.look.BoardSurface;
import io.github.bernasdzn.voltaic.client.render.SeeThrough;
import io.github.bernasdzn.voltaic.client.render.ShadowPass;
import io.github.bernasdzn.voltaic.content.board.BoardLayout;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Gathers what is to be drawn of a board this frame and puts it in the frame's buffers, a kind
 * at a time. Its measure is model pixels of a board lying on the floor.
 *
 * <p>Each side of a thing is as bright as the same side of a block next to it would be. What shines has the
 * same light on it whatever way the board hangs, and still a brighter top than sides, so that it keeps its form.
 */
public final class BoardCanvas implements BoardScene.Stage {
    private record Thing(BoardModels.Mesh mesh, Matrix4f at, int tint, float alpha) {}

    private static final Finish[] ORDER = {Finish.SOLID, Finish.LIGHT, Finish.SHINING, Finish.GLASS};

    private final Map<Finish, List<Thing>> things = new EnumMap<>(Finish.class);
    /** From the board's pixels to the screen's space, and to the block's as it stands. */
    private final Matrix4f pose;
    private final Matrix3f turn;
    private final int light;

    /** @param ms at the corner of the board's block */
    public BoardCanvas(PoseStack ms, BlockState state, int light) {
        Matrix4f turned = BoardLook.turn(state);
        pose = new Matrix4f(ms.last().pose()).mul(turned).scale(1 / 16f);
        turn = turned.normal(new Matrix3f());
        this.light = light;
    }

    public Matrix4f pose() {
        return pose;
    }

    @Override
    public void put(String model, Matrix4f at, Finish finish, int tint, float alpha) {
        things.computeIfAbsent(finish, f -> new ArrayList<>()).add(new Thing(BoardModels.mesh(model), new Matrix4f(at), tint, alpha));
    }

    /** How bright a side facing (x, y, z) on the board is: what Level#getShade gives blocks, and between that for slanted ones. */
    private float shade(Vector3f normal) {
        Vector3f n = turn.transform(normal);
        return n.x * n.x * 0.6f + n.z * n.z * 0.8f + n.y * n.y * (n.y > 0 ? 1 : 0.5f);
    }

    /** A colour as it is on the board's face, which for one on a wall is darker. */
    public int onFace(int argb) {
        return shaded(argb & 0xFFFFFF, argb >>> 24, shade(new Vector3f(0, 1, 0)));
    }

    private static int shaded(int rgb, int alpha, float f) {
        return alpha << 24 | (int) ((rgb >> 16 & 255) * f) << 16 | (int) ((rgb >> 8 & 255) * f) << 8 | (int) ((rgb & 255) * f);
    }

    /** The painted face of a board. */
    public void face(BoardLook look, MultiBufferSource buffers) {
        if (ShadowPass.now()) {
            return; // flat on the plate, which has the same shadow
        }
        FaceAtlas atlas = FaceAtlas.get();
        FaceAtlas.Tile t = look.face(atlas);
        if (t == null) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(BoardRenderTypes.FACE);
        int colour = onFace(0xFFFFFFFF);
        float y = (float) BoardLayout.PLATE_TOP, w = BoardSurface.WIDE;
        // the drawing's top left is at the far corner of the model
        float u0 = atlas.u(t, 0), v0 = atlas.v(t, 0), u1 = atlas.u(t, 1), v1 = atlas.v(t, 1);
        Vector3f n = pose.transformDirection(new Vector3f(0, 1, 0)).normalize(), p = new Vector3f();
        corner(vc, pose.transformPosition(w, y, w, p), colour, u0, v0, light, n);
        corner(vc, pose.transformPosition(w, y, 0, p), colour, u0, v1, light, n);
        corner(vc, pose.transformPosition(0, y, 0, p), colour, u1, v1, light, n);
        corner(vc, pose.transformPosition(0, y, w, p), colour, u1, v0, light, n);
    }

    /** Puts everything gathered in the buffers. Each kind takes its own only once the last is done with. */
    public void draw(MultiBufferSource buffers) {
        for (Finish finish : ORDER) {
            List<Thing> all = things.get(finish);
            if (all != null && (finish == Finish.SOLID || !ShadowPass.now())) {
                VertexConsumer vc = (finish == Finish.SOLID ? buffers : SeeThrough.buffers(buffers)).getBuffer(BoardRenderTypes.of(finish));
                for (Thing thing : all) {
                    draw(vc, thing, finish);
                }
                all.clear();
            }
        }
    }

    private final Matrix4f at = new Matrix4f();
    private final Matrix3f normals = new Matrix3f();
    private final Vector3f normal = new Vector3f(), out = new Vector3f(), corner = new Vector3f();

    private void draw(VertexConsumer vc, Thing thing, Finish finish) {
        boolean shining = finish == Finish.SHINING || finish == Finish.LIGHT;
        pose.mul(thing.at, at);
        thing.at.normal(normals);
        // packs cover with light what it falls on, where it should be added to it: less of it, or words under it are lost
        float strength = finish == Finish.LIGHT && SeeThrough.waiting() ? 0.4f * thing.alpha : thing.alpha;
        int alpha = Math.round(255 * Math.max(0, Math.min(1, strength))), lit = shining ? LightTexture.FULL_BRIGHT : light;
        float[] q = thing.mesh.quads();
        for (int o = 0; o < q.length; o += BoardModels.QUAD) {
            normals.transform(q[o + 20], q[o + 21], q[o + 22], normal).normalize();
            pose.transformDirection(normal, out).normalize();
            int colour = finish == Finish.LIGHT ? alpha << 24 | thing.tint
                : shaded(thing.tint, alpha, finish == Finish.SHINING ? BoardScene.glowing(normal) : shade(normal));
            for (int k = o; k < o + 20; k += 5) {
                corner(vc, at.transformPosition(q[k], q[k + 1], q[k + 2], corner), colour, q[k + 3], q[k + 4], lit, out);
            }
        }
    }

    /** In one call: a buffer takes that several times faster than a part at a time. */
    private static void corner(VertexConsumer vc, Vector3f p, int colour, float u, float v, int light, Vector3f n) {
        vc.addVertex(p.x, p.y, p.z, colour, u, v, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }
}
