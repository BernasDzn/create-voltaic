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
import io.github.bernasdzn.voltaic.content.railway.CatenaryBracketBlock;
import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * One wire as it hangs: where its ends are, how much light falls on each of its pieces and which
 * of them can be seen. All that is kept from frame to frame and looked at again a few times a
 * second, or as soon as a block at either end changes; drawing only has to write it out, in
 * no more pieces than can be told apart from where one stands.
 */
final class HungWire {
    /** Ticks between two looks at the light and at what stands in the way. */
    private static final int LOOK_AGAIN = 10;
    /** The bend a wire may be drawn wrong by, in screen pixels. */
    private static final double PIXELS_OFF = 0.4;

    private Vec3 a = Vec3.ZERO, b = Vec3.ZERO;
    private double length, sag;
    /** A contact wire: level, under a wire of its own that carries it. */
    private final boolean taut;
    @Nullable private HungWire carrier;
    private int pieces;
    /** Of each piece: the packed light on it, or {@link #HIDDEN}. */
    private int[] light = {};
    private static final int HIDDEN = -1;
    private boolean allHidden;
    /** What it hangs in, with a block to spare: an end can have moved since it was last looked at. */
    AABB box = new AABB(0, 0, 0, 0, 0, 0);

    @Nullable private BlockState stateA, stateB;
    private long seen = Long.MIN_VALUE, looked = Long.MIN_VALUE;
    private int changes;

    /** A wire of the world, still to be looked at. */
    HungWire(boolean taut) {
        this.taut = taut;
    }

    /** A wire between two points, lit as they are in {@code level}, or fully. */
    HungWire(@Nullable ClientLevel level, Vec3 a, Vec3 b, boolean taut) {
        this.taut = taut;
        hang(a, b);
        for (int i = 0; i < pieces; i++) {
            light[i] = level == null ? LightTexture.FULL_BRIGHT
                : LevelRenderer.getLightColor(level, BlockPos.containing(WireGeometry.pointAt(a, b, (i + 0.5) / pieces, sag)));
        }
    }

    private void hang(Vec3 a, Vec3 b) {
        this.a = a;
        this.b = b;
        length = a.distanceTo(b);
        sag = WireGeometry.sag(length, taut);
        pieces = WireGeometry.segments(length);
        light = new int[pieces];
        box = new AABB(a, b).expandTowards(0, -sag, 0).inflate(1);
        carrier = null;
    }

    /** Brings what is known of the wire up to date, once a tick. {@code turn} spreads the wires over the ticks. */
    void look(ClientLevel level, CableSyncPayload.Entry wire, long tick, int turn, BlockPos eye, float thickness) {
        if (tick == seen) {
            return;
        }
        seen = tick;
        BlockPos from = BlockPos.of(wire.a()), to = BlockPos.of(wire.b());
        BlockState nowA = level.getBlockState(from), nowB = level.getBlockState(to);
        if (nowA == stateA && nowB == stateB && changes == WalledIn.changes() && tick >= looked
            && tick - looked < LOOK_AGAIN && (tick + turn) % LOOK_AGAIN != 0) {
            return;
        }
        stateA = nowA;
        stateB = nowB;
        changes = WalledIn.changes();
        looked = tick;
        Vec3 endA = WireGeometry.anchor(level, from, wire.termA()), endB = WireGeometry.anchor(level, to, wire.termB());
        if (!endA.equals(a) || !endB.equals(b)) {
            hang(endA, endB);
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        allHidden = true;
        Vec3 prev = a;
        for (int i = 0; i < pieces; i++) {
            Vec3 next = WireGeometry.pointAt(a, b, (i + 1.0) / pieces, sag);
            if (hidden(level, prev, next, thickness, eye, p)) {
                light[i] = HIDDEN;
            } else {
                allHidden = false;
                light[i] = LevelRenderer.getLightColor(level, p.set((prev.x + next.x) / 2, (prev.y + next.y) / 2, (prev.z + next.z) / 2));
            }
            prev = next;
        }
    }

    /** Whether every block a piece runs through is a full one or walled in. */
    private static boolean hidden(ClientLevel level, Vec3 p, Vec3 q, float thickness, BlockPos eye, BlockPos.MutableBlockPos at) {
        double r = thickness / 2;
        int x0 = Mth.floor(Math.min(p.x, q.x) - r), x1 = Mth.floor(Math.max(p.x, q.x) + r);
        int y0 = Mth.floor(Math.min(p.y, q.y) - r), y1 = Mth.floor(Math.max(p.y, q.y) + r);
        int z0 = Mth.floor(Math.min(p.z, q.z) - r), z1 = Mth.floor(Math.max(p.z, q.z) + r);
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (!WalledIn.solid(level, at.set(x, y, z)) && !WalledIn.hides(level, at, eye)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    boolean allHidden() {
        return allHidden;
    }

    /**
     * Writes the wire out, seen from {@code eye}.
     *
     * @param pixels how many pixels a block one block away is high on the screen, which decides
     *               in how many pieces it is drawn; 0 for all of them, both sides of each
     */
    void draw(VertexConsumer vc, PoseStack.Pose pose, Vec3 eye, double pixels, float thickness, int color, boolean bright) {
        draw(vc, pose, eye, pixels, thickness, color, bright, 0, 1);
    }

    /** As above, but only what lies between these two fractions of its length. */
    void draw(VertexConsumer vc, PoseStack.Pose pose, Vec3 eye, double pixels, float thickness, int color, boolean bright,
              double from, double to) {
        int step = 1;
        if (pixels > 0) {
            double away = Math.max(1, Math.sqrt(box.distanceToSqr(eye)));
            // n straight pieces miss a parabola that hangs by s by s / n^2
            double enough = Math.sqrt(sag * pixels / (PIXELS_OFF * away));
            step = Math.max(1, (int) (pieces / Math.max(1, enough)));
        }
        double ax = a.x - eye.x, ay = a.y - eye.y, az = a.z - eye.z, dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        Vector3f v = new Vector3f(), n = new Vector3f();
        for (int i = 0; i < pieces; ) {
            if (light[i] == HIDDEN) {
                i++;
                continue;
            }
            int j = i + 1;
            while (j < pieces && j - i < step && light[j] != HIDDEN) {
                j++;
            }
            double t0 = Math.max(from, (double) i / pieces), t1 = Math.min(to, (double) j / pieces);
            if (t1 <= t0) {
                i = j;
                continue;
            }
            double x0 = ax + dx * t0, y0 = ay + dy * t0 - sag * 4 * t0 * (1 - t0), z0 = az + dz * t0;
            double x1 = ax + dx * t1, y1 = ay + dy * t1 - sag * 4 * t1 * (1 - t1), z1 = az + dz * t1;
            // along the piece, level across it, and square to both
            double lx = x1 - x0, ly = y1 - y0, lz = z1 - z0;
            double l = Math.sqrt(lx * lx + ly * ly + lz * lz), across = Math.sqrt(lx * lx + lz * lz);
            if (l > 1e-9) {
                double sx = across > 1e-3 * l ? -lz / across : 1, sz = across > 1e-3 * l ? lx / across : 0;
                double ux = -sz * ly / l, uy = (sz * lx - sx * lz) / l, uz = sx * ly / l;
                int lit = bright ? LightTexture.FULL_BRIGHT : light[(i + j) / 2];
                float v0 = (float) (t0 * length), v1 = (float) (t1 * length);
                double r = thickness / 2;
                ribbon(vc, pose, v, n, x0, y0, z0, x1, y1, z1, sx * r, 0, sz * r, ux, uy, uz, v0, v1, color, lit, pixels > 0);
                ribbon(vc, pose, v, n, x0, y0, z0, x1, y1, z1, ux * r, uy * r, uz * r, sx, 0, sz, v0, v1, color, lit, pixels > 0);
            }
            i = j;
        }
    }

    /** Blocks between two droppers, and how far the carrying wire comes down to the contact wire in the middle of a span. */
    private static final double DROPPERS = 4, LOWEST = 3 / 16.0;
    private static final float CARRIER_THICK = 0.8f / 16, DROPPER_THICK = 0.4f / 16;

    /** The wire that a contact wire hangs from, and the droppers between them; nothing for others. */
    void drawCarrier(VertexConsumer vc, PoseStack.Pose pose, Vec3 eye, double pixels, boolean bright) {
        if (!taut) {
            return;
        }
        if (carrier == null) {
            carrier = new HungWire(false);
            carrier.hang(a.add(0, CatenaryBracketBlock.CARRIER, 0), b.add(0, CatenaryBracketBlock.CARRIER, 0));
            carrier.sag = Math.min(CatenaryBracketBlock.CARRIER - LOWEST, 0.1 + 0.015 * length);
        }
        carrier.light = light;
        carrier.draw(vc, pose, eye, pixels, CARRIER_THICK, 0xFFFFFFFF, bright);
        int n = (int) Math.round(length / DROPPERS);
        Vector3f v = new Vector3f(), m = new Vector3f();
        double lx = (b.x - a.x) / length, lz = (b.z - a.z) / length, r = DROPPER_THICK / 2;
        for (int i = 1; i < n; i++) {
            double t = (double) i / n;
            int lit = light[Math.min(pieces - 1, (int) (t * pieces))];
            if (lit == HIDDEN) {
                continue;
            }
            Vec3 foot = a.lerp(b, t).subtract(eye), head = WireGeometry.pointAt(carrier.a, carrier.b, t, carrier.sag).subtract(eye);
            int l = bright ? LightTexture.FULL_BRIGHT : lit;
            ribbon(vc, pose, v, m, foot.x, foot.y, foot.z, head.x, head.y, head.z, lx * r, 0, lz * r, -lz, 0, lx, 0, 0.5f, 0xFFFFFFFF, l, pixels > 0);
            ribbon(vc, pose, v, m, foot.x, foot.y, foot.z, head.x, head.y, head.z, -lz * r, 0, lx * r, lx, 0, lz, 0, 0.5f, 0xFFFFFFFF, l, pixels > 0);
        }
    }

    /** A strip reaching {@code (ox, oy, oz)} either side of a piece, square to {@code (nx, ny, nz)}; the side that faces us, or both. */
    private static void ribbon(VertexConsumer vc, PoseStack.Pose pose, Vector3f v, Vector3f n, double x0, double y0, double z0,
                               double x1, double y1, double z1, double ox, double oy, double oz, double nx, double ny, double nz,
                               float v0, float v1, int color, int light, boolean facing) {
        boolean front = nx * x0 + ny * y0 + nz * z0 < 0;
        if (front || !facing) {
            side(vc, pose, v, n, x0, y0, z0, x1, y1, z1, ox, oy, oz, nx, ny, nz, v0, v1, color, light);
        }
        if (!front || !facing) {
            side(vc, pose, v, n, x0, y0, z0, x1, y1, z1, ox, oy, oz, -nx, -ny, -nz, v0, v1, color, light);
        }
    }

    private static void side(VertexConsumer vc, PoseStack.Pose pose, Vector3f v, Vector3f n, double x0, double y0, double z0,
                             double x1, double y1, double z1, double ox, double oy, double oz, double nx, double ny, double nz,
                             float v0, float v1, int color, int light) {
        // the corners go round so that the side with the normal is the one drawn
        double turn = nx * (oy * (z1 - z0) - oz * (y1 - y0)) + ny * (oz * (x1 - x0) - ox * (z1 - z0)) + nz * (ox * (y1 - y0) - oy * (x1 - x0));
        if (turn > 0) {
            ox = -ox;
            oy = -oy;
            oz = -oz;
        }
        pose.transformNormal((float) nx, (float) ny, (float) nz, n);
        float w0 = v0 % 1f, w1 = v1 % 1f, u = 2f / 16; // a thin strip of the texture
        put(vc, pose, v, n, x0 + ox, y0 + oy, z0 + oz, 0, w0, color, light);
        put(vc, pose, v, n, x0 - ox, y0 - oy, z0 - oz, u, w0, color, light);
        put(vc, pose, v, n, x1 - ox, y1 - oy, z1 - oz, u, w1, color, light);
        put(vc, pose, v, n, x1 + ox, y1 + oy, z1 + oz, 0, w1, color, light);
    }

    private static void put(VertexConsumer vc, PoseStack.Pose pose, Vector3f v, Vector3f n, double x, double y, double z, float tu,
                            float tv, int color, int light) {
        pose.pose().transformPosition((float) x, (float) y, (float) z, v);
        vc.addVertex(v.x, v.y, v.z, color, tu, tv, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
    }
}
