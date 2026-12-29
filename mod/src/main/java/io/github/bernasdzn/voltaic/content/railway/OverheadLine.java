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
package io.github.bernasdzn.voltaic.content.railway;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The contact wires over the tracks of a dimension, by where they are, so that a pantograph finds the one it
 * is under. The grid keeps one on the server, the renderers one on the client.
 *
 * @param <T> what a wire is known by
 */
public final class OverheadLine<T> {
    /** A contact wire: straight from {@code a} to {@code b}. */
    public record Span<T>(T wire, Vec3 a, Vec3 b) {}

    /** Where a pantograph touches: which wire, how far along it from its end a (0 to 1), and how high above the pantograph's foot. */
    public record Touch<T>(T wire, double along, double height) {}

    /** How far beside the middle of its pan a pantograph still has the wire on it, blocks. */
    public static final double REACH = 0.95;
    /** The least and the most a pantograph stands up, from the roof it is on to the wire, blocks. */
    public static final double LOWEST = 0.6, HIGHEST = 3.6;

    private static final int CELL = 8;
    private final Map<T, Span<T>> spans = new HashMap<>();
    private final Map<Long, List<Span<T>>> cells = new HashMap<>();

    public void add(T wire, Vec3 a, Vec3 b) {
        remove(wire);
        Span<T> s = new Span<>(wire, a, b);
        spans.put(wire, s);
        each(s, k -> cells.computeIfAbsent(k, c -> new ArrayList<>()).add(s));
    }

    public void remove(T wire) {
        Span<T> s = spans.remove(wire);
        if (s != null) {
            each(s, k -> {
                List<Span<T>> in = cells.get(k);
                if (in != null && in.remove(s) && in.isEmpty()) {
                    cells.remove(k);
                }
            });
        }
    }

    public void clear() {
        spans.clear();
        cells.clear();
    }

    @Nullable
    public Span<T> span(T wire) {
        return spans.get(wire);
    }

    public boolean isEmpty() {
        return spans.isEmpty();
    }

    private void each(Span<T> s, java.util.function.LongConsumer to) {
        int x0 = cell(Math.min(s.a.x, s.b.x) - REACH), x1 = cell(Math.max(s.a.x, s.b.x) + REACH);
        int z0 = cell(Math.min(s.a.z, s.b.z) - REACH), z1 = cell(Math.max(s.a.z, s.b.z) + REACH);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                to.accept(key(x, z));
            }
        }
    }

    private static int cell(double v) {
        return Math.floorDiv((int) Math.floor(v), CELL);
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /** The wire that a pantograph with its foot at {@code foot} touches: the lowest one over it within its reach. Null when there is none. */
    @Nullable
    public Touch<T> above(Vec3 foot) {
        return find(foot, LOWEST, HIGHEST, REACH);
    }

    /** The lowest wire no further than so much beside {@code foot} and between these heights over it. */
    @Nullable
    public Touch<T> find(Vec3 foot, double lowest, double highest, double reach) {
        Touch<T> best = null;
        for (Span<T> s : cells.getOrDefault(key(cell(foot.x), cell(foot.z)), List.of())) {
            double dx = s.b.x - s.a.x, dz = s.b.z - s.a.z, l2 = dx * dx + dz * dz;
            if (l2 < 1e-6) {
                continue;
            }
            double t = ((foot.x - s.a.x) * dx + (foot.z - s.a.z) * dz) / l2;
            // the horns run on a little past the end, so that a pan doesn't miss the joint of two wires
            double over = 0.1 / Math.sqrt(l2);
            if (t < -over || t > 1 + over) {
                continue;
            }
            t = Math.max(0, Math.min(1, t));
            double bx = s.a.x + dx * t - foot.x, bz = s.a.z + dz * t - foot.z;
            double height = s.a.y + (s.b.y - s.a.y) * t - foot.y;
            if (bx * bx + bz * bz > reach * reach || height < lowest || height > highest) {
                continue;
            }
            if (best == null || height < best.height) {
                best = new Touch<>(s.wire, t, height);
            }
        }
        return best;
    }
}
