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
package io.github.bernasdzn.voltaic.grid;

import java.util.List;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where a hanging wire is in the world: the same sagging curve the client draws, so the server
 * can tell which wire a player is aiming at (the wire cutter) and the client can mark it.
 */
public final class WireGeometry {
    private WireGeometry() {}

    /** One wire's two ends: terminal {@code termA} of the block at {@code a}, and so on. */
    public record Span(long a, int termA, long b, int termB, boolean taut) {
        public Span(long a, int termA, long b, int termB) {
            this(a, termA, b, termB, false);
        }
    }

    /**
     * The wire a ray passes: its index in the list given, how far along the ray, the point on the
     * wire and what fraction of the wire's length lies before it.
     */
    public record Hit(int index, double distance, Vec3 point, double along) {}

    /** A ray that passes this near counts as going through the wire, in blocks. */
    private static final double THROUGH = 0.06;

    /** Sag at mid-span for a wire this long (straight-line, in blocks). */
    public static double sag(double span) {
        return 0.05 + 0.035 * span;
    }

    /** The same for a wire that may be a contact wire, which hangs level from the wire over it. */
    public static double sag(double span, boolean taut) {
        return taut ? 0 : sag(span);
    }

    /** Whether wires of this kind hang level. */
    public static boolean taut(Wire.Gauge gauge) {
        return gauge == Wire.Gauge.CONTACT;
    }

    /** The point a fraction {@code t} of the way along the wire. */
    public static Vec3 pointAt(Vec3 a, Vec3 b, double t, double sag) {
        Vec3 p = a.lerp(b, t);
        return p.subtract(0, sag * 4 * t * (1 - t), 0);
    }

    /** How many straight pieces the curve is drawn (and picked) with. */
    public static int segments(double span) {
        return (int) Math.max(4, Math.min(32, span * 2));
    }

    /** Terminal {@code term} of the block at {@code pos}, in world coordinates. */
    public static Vec3 anchor(BlockGetter level, BlockPos pos, int term) {
        BlockState state = level.getBlockState(pos);
        Vec3 local = state.getBlock() instanceof ElectricalBlock eb ? eb.terminalAnchor(level, pos, state, term)
            : new Vec3(.5, .5, .5);
        return Vec3.atLowerCornerOf(pos).add(local);
    }

    /**
     * The wire that the ray from {@code from} along unit vector {@code dir} passes nearest to, within
     * {@code radius} and no further than {@code reach}; of those it goes through, the first. Null
     * when it misses them all.
     */
    @Nullable
    public static Hit pick(BlockGetter level, List<Span> spans, Vec3 from, Vec3 dir, double reach, double radius) {
        Hit best = null;
        double bestMiss = Double.MAX_VALUE;
        Vec3 to = from.add(dir.scale(reach));
        for (int i = 0; i < spans.size(); i++) {
            Span s = spans.get(i);
            Vec3 a = anchor(level, BlockPos.of(s.a()), s.termA());
            Vec3 b = anchor(level, BlockPos.of(s.b()), s.termB());
            double span = a.distanceTo(b);
            // a quick reject: the whole wire lies within its bounding sphere
            Vec3 mid = a.lerp(b, 0.5);
            double bound = span / 2 + sag(span) + radius;
            if (distanceToSegment(mid, from, to) > bound) {
                continue;
            }
            double sag = sag(span, s.taut());
            int n = segments(span);
            Vec3 prev = a;
            for (int k = 1; k <= n; k++) {
                Vec3 next = pointAt(a, b, (double) k / n, sag);
                double[] st = closest(from, to, prev, next);
                Vec3 onRay = from.lerp(to, st[0]);
                Vec3 onWire = prev.lerp(next, st[1]);
                double beside = onRay.distanceTo(onWire);
                if (beside <= radius) {
                    double d = st[0] * reach;
                    double miss = Math.max(0, beside - THROUGH) * 100 + d;
                    if (miss < bestMiss) {
                        bestMiss = miss;
                        best = new Hit(i, d, onWire, (k - 1 + st[1]) / n);
                    }
                }
                prev = next;
            }
        }
        return best;
    }

    private static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len2 = ab.lengthSqr();
        double t = len2 < 1e-12 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len2));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    /**
     * Parameters (s on p1-q1, t on p2-q2, both 0..1) of the closest points between two segments
     * (Ericson, Real-Time Collision Detection, 5.1.9).
     */
    static double[] closest(Vec3 p1, Vec3 q1, Vec3 p2, Vec3 q2) {
        Vec3 d1 = q1.subtract(p1), d2 = q2.subtract(p2), r = p1.subtract(p2);
        double a = d1.lengthSqr(), e = d2.lengthSqr(), f = d2.dot(r);
        double s, t;
        if (a <= 1e-12 && e <= 1e-12) {
            return new double[] {0, 0};
        }
        if (a <= 1e-12) {
            return new double[] {0, clamp(f / e)};
        }
        double c = d1.dot(r);
        if (e <= 1e-12) {
            return new double[] {clamp(-c / a), 0};
        }
        double b = d1.dot(d2), denom = a * e - b * b;
        s = denom > 1e-12 ? clamp((b * f - c * e) / denom) : 0;
        t = (b * s + f) / e;
        if (t < 0) {
            t = 0;
            s = clamp(-c / a);
        } else if (t > 1) {
            t = 1;
            s = clamp((b - c) / a);
        }
        return new double[] {s, t};
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
