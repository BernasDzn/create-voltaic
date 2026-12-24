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

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Knows which places nobody can look into: a machine's inside, with full blocks all round it.
 * The game leaves out whole sections of the world that can't be seen but draws every block
 * entity and wire in the rest, and in a machine most boards and nearly all wires are behind
 * its walls.
 *
 * <p>A pocket is found by filling it from a place in it: if the fill ends, at full blocks only,
 * it is closed. Daylight in it or too many places mean that it is open. What is known of a closed
 * pocket holds until a block in it or round it changes ({@link #blockChanged}); that a place
 * is open is asked again after a while.
 */
public final class WalledIn {
    private WalledIn() {}

    /** A fill of more places than this counts as open. */
    private static final int LARGEST = 4096;
    /** Ticks that places found open aren't looked at again. */
    private static final int OPEN_FOR = 20;
    /** Ticks after which closed pockets are found again, for changes that aren't told (a chunk sent anew). */
    private static final int CLOSED_FOR = 200;

    @Nullable private static ClientLevel level;
    private static final List<LongSet> closed = new ArrayList<>();
    private static final LongSet inClosed = new LongOpenHashSet();
    private static final LongSet open = new LongOpenHashSet();
    private static long openSince, closedSince;
    /** Goes up as a closed pocket is opened: whoever has kept what this class told it asks again. */
    private static int changes;

    static int changes() {
        return changes;
    }

    /** Whether nothing at {@code pos}, a place without a full block, can be seen from {@code eye}. */
    static boolean hides(ClientLevel in, BlockPos pos, BlockPos eye) {
        LongSet pocket = pocket(in, pos.asLong());
        // from within a wall (a spectator's head) one sees everything, and from inside the pocket too
        return pocket != null && !pocket.contains(eye.asLong()) && !solid(in, eye);
    }

    static boolean solid(ClientLevel in, BlockPos pos) {
        BlockState s = in.getBlockState(pos);
        return s.canOcclude() && s.isSolidRender(in, pos);
    }

    /** The closed pocket a place is in, or null when it is open. */
    @Nullable
    private static LongSet pocket(ClientLevel in, long pos) {
        long now = in.getGameTime();
        if (level != in || now - closedSince > CLOSED_FOR || now < closedSince) {
            level = in;
            closed.clear();
            inClosed.clear();
            closedSince = now;
            openSince = now - OPEN_FOR - 1;
        }
        if (now - openSince > OPEN_FOR) {
            open.clear();
            openSince = now;
        }
        if (open.contains(pos)) {
            return null;
        }
        if (inClosed.contains(pos)) {
            for (LongSet p : closed) {
                if (p.contains(pos)) {
                    return p;
                }
            }
        }
        return fill(in, pos);
    }

    @Nullable
    private static LongSet fill(ClientLevel in, long from) {
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue todo = new LongArrayFIFOQueue();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        seen.add(from);
        todo.enqueue(from);
        while (!todo.isEmpty()) {
            long at = todo.dequeueLong();
            p.set(at);
            if (seen.size() > LARGEST || open.contains(at) || !in.hasChunkAt(p) || in.isOutsideBuildHeight(p)
                || in.getBrightness(LightLayer.SKY, p) > 0) {
                open.addAll(seen);
                return null;
            }
            for (Direction d : Direction.values()) {
                long next = BlockPos.offset(at, d);
                if (!seen.contains(next) && !solid(in, p.set(next))) {
                    seen.add(next);
                    todo.enqueue(next);
                }
            }
        }
        closed.add(seen);
        inClosed.addAll(seen);
        return seen;
    }

    /** A block has changed on the client: a pocket it was in, or was a wall of, is found anew. */
    public static void blockChanged(BlockPos pos) {
        if (closed.isEmpty() || level != Minecraft.getInstance().level) {
            return;
        }
        long at = pos.asLong();
        boolean touched = inClosed.contains(at);
        for (Direction d : Direction.values()) {
            touched |= inClosed.contains(BlockPos.offset(at, d));
        }
        if (!touched) {
            return;
        }
        closed.removeIf(pocket -> {
            boolean hit = pocket.contains(at);
            for (Direction d : Direction.values()) {
                hit |= pocket.contains(BlockPos.offset(at, d));
            }
            if (hit) {
                inClosed.removeAll(pocket);
            }
            return hit;
        });
        changes++;
    }
}
