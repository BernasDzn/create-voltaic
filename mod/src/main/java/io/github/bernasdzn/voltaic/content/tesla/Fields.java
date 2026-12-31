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
package io.github.bernasdzn.voltaic.content.tesla;

import io.github.bernasdzn.voltaic.solver.tesla.GasTube;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The coils that are running in each level, for whatever feels them: gas tubes, and the coils that catch what they send. Kept on both sides (each level's own maps stay with its thread). */
public final class Fields {
    /** Further than this nobody looks for a coil, blocks. */
    public static final double FURTHEST = 48;
    private static final int STALE_TICKS = 12;

    /**
     * A coil that runs.
     *
     * @param top    the middle of its toroid
     * @param height of that over its foot's ground
     * @param farads of its top
     * @param hertz  that it rings at
     * @param peak   the most volts on top
     * @param mean   mean volts on top over all the time, in between the sparks too
     */
    public record Sender(Vec3 top, double height, double farads, double hertz, double peak, double mean) {}

    private record Heard(Sender sender, long at) {}

    private static final Map<Level, Map<BlockPos, Heard>> SENDERS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Level, Set<BlockPos>> RECEIVERS = Collections.synchronizedMap(new WeakHashMap<>());

    private Fields() {}

    public static void send(Level level, BlockPos foot, Sender sender) {
        SENDERS.computeIfAbsent(level, k -> new HashMap<>()).put(foot.immutable(), new Heard(sender, level.getGameTime()));
    }

    public static void stop(Level level, BlockPos foot) {
        Map<BlockPos, Heard> m = SENDERS.get(level);
        if (m != null) {
            m.remove(foot);
        }
    }

    /** Amps that the coils round about push through a gas tube at {@code at}. */
    public static double tubeAmps(Level level, Vec3 at) {
        Map<BlockPos, Heard> m = SENDERS.get(level);
        if (m == null || m.isEmpty()) {
            return 0;
        }
        double amps = 0;
        for (Iterator<Heard> it = m.values().iterator(); it.hasNext();) {
            Heard h = it.next();
            long age = level.getGameTime() - h.at;
            if (age > STALE_TICKS || age < 0) {
                it.remove();
                continue;
            }
            Sender s = h.sender;
            double x = Math.hypot(at.x - s.top.x, at.z - s.top.z);
            if (x < FURTHEST) {
                double y = Math.max(0.2, at.y - (s.top.y - s.height));
                amps += GasTube.amps(s.farads, s.height, s.hertz, s.peak, s.mean, x, y);
            }
        }
        return amps;
    }

    static void receiver(Level level, BlockPos foot, boolean there) {
        Set<BlockPos> r = RECEIVERS.computeIfAbsent(level, k -> new HashSet<>());
        if (there) {
            r.add(foot.immutable());
        } else {
            r.remove(foot);
        }
    }

    static Set<BlockPos> receivers(Level level) {
        return RECEIVERS.getOrDefault(level, Set.of());
    }

    public static void clear() {
        SENDERS.clear();
        RECEIVERS.clear();
    }
}
