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
package io.github.bernasdzn.voltaic.client.tesla;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.bernasdzn.voltaic.client.render.Glow;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** One crooked spark: its corners, how thick and how bright it is. */
record Arc(Vec3[] points, float width, float light) {
    /** How far aside its middle may lie, against its length. */
    private static final double CROOKED = 0.16;

    /** Adds a spark from {@code a} to {@code b} and its twigs to {@code out}. */
    static void grow(List<Arc> out, RandomSource random, Vec3 a, Vec3 b, float width, float light, int twigs) {
        double metres = a.distanceTo(b);
        int levels = metres > 2 ? 5 : metres > 0.7 ? 4 : 3;
        int n = 1 << levels;
        Vec3[] p = new Vec3[n + 1];
        p[0] = a;
        p[n] = b;
        for (int step = n; step > 1; step /= 2) {
            double off = CROOKED * metres * Math.pow((double) step / n, 0.85);
            for (int i = step / 2; i < n; i += step) {
                p[i] = p[i - step / 2].add(p[i + step / 2]).scale(0.5)
                    .add(off * random.nextGaussian() * 0.6, off * random.nextGaussian() * 0.6, off * random.nextGaussian() * 0.6);
            }
        }
        out.add(new Arc(p, width, light));
        for (int k = 0; k < twigs; k++) {
            int from = n / 6 + random.nextInt(Math.max(1, n * 2 / 3));
            Vec3 along = p[Math.min(n, from + 2)].subtract(p[from]).normalize();
            Vec3 to = p[from].add(along.add(random.nextGaussian() * 0.6, random.nextGaussian() * 0.6, random.nextGaussian() * 0.6).normalize()
                .scale(metres * (1 - (double) from / n) * (0.25 + 0.4 * random.nextDouble())));
            grow(out, random, p[from], to, width * 0.55f, light * 0.6f, metres > 1.5 && twigs > 1 ? 1 : 0);
        }
    }

    /** Draws one half of it, turned to the eye: the wide violet glow, or the thin white thread that belongs on top. */
    void draw(PoseStack.Pose pose, Glow out, Vec3 eye, boolean thread) {
        Matrix4f m = pose.pose();
        int n = points.length - 1;
        Vec3[] sides = new Vec3[n + 1]; // halfway round each corner, so that the pieces join
        for (int i = 0; i <= n; i++) {
            Vec3 in = across(eye, points[Math.max(0, i - 1)], points[Math.max(1, i)]);
            Vec3 on = across(eye, points[Math.min(n - 1, i)], points[Math.min(n, i + 1)]);
            sides[i] = (in.dot(on) > -0.5 ? in.add(on) : on).normalize();
        }
        for (int i = 0; i < n; i++) {
            // thinner and dimmer toward its end
            float rest = 1 - 0.55f * i / n, next = 1 - 0.55f * (i + 1) / n;
            if (thread) {
                band(m, out, points[i], points[i + 1], sides[i], sides[i + 1], width * rest, width * next, 0.93f, 0.88f, 1, light);
            } else {
                band(m, out, points[i], points[i + 1], sides[i], sides[i + 1], width * 7 * rest, width * 7 * next, 0.42f, 0.28f, 1, light * 0.34f * rest);
            }
        }
    }

    private static Vec3 across(Vec3 eye, Vec3 a, Vec3 b) {
        return b.subtract(a).cross(eye.subtract(a)).normalize();
    }

    /** A strip that fades out to both its edges. */
    private static void band(Matrix4f m, Glow out, Vec3 a, Vec3 b, Vec3 sa, Vec3 sb, float wa, float wb, float r, float g, float bl, float alpha) {
        for (int k = -1; k <= 1; k += 2) {
            out.corner(m, a.x, a.y, a.z, r, g, bl, alpha, 1);
            out.corner(m, b.x, b.y, b.z, r, g, bl, alpha, 1);
            out.corner(m, b.x + k * wb * sb.x, b.y + k * wb * sb.y, b.z + k * wb * sb.z, r, g, bl, alpha, 0);
            out.corner(m, a.x + k * wa * sa.x, a.y + k * wa * sa.y, a.z + k * wa * sa.z, r, g, bl, alpha, 0);
        }
    }

    /** A round glow that faces the eye. */
    static void halo(PoseStack.Pose pose, Glow out, Vec3 eye, Vec3 at, double radius, float r, float g, float b, float alpha) {
        Vec3 to = eye.subtract(at).normalize();
        Vec3 u = to.cross(Math.abs(to.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize().scale(radius);
        Vec3 v = to.cross(u);
        Matrix4f m = pose.pose();
        int n = 8;
        for (int i = 0; i < n; i++) {
            Vec3 p = spoke(at, u, v, i, n), q = spoke(at, u, v, i + 0.5, n), s = spoke(at, u, v, i + 1, n);
            out.corner(m, at.x, at.y, at.z, r, g, b, alpha, 1);
            out.corner(m, p.x, p.y, p.z, r, g, b, alpha, 0);
            out.corner(m, q.x, q.y, q.z, r, g, b, alpha, 0);
            out.corner(m, s.x, s.y, s.z, r, g, b, alpha, 0);
        }
    }

    private static Vec3 spoke(Vec3 at, Vec3 u, Vec3 v, double i, int n) {
        double a = 2 * Math.PI * i / n;
        return at.add(u.scale(Math.cos(a))).add(v.scale(Math.sin(a)));
    }
}
