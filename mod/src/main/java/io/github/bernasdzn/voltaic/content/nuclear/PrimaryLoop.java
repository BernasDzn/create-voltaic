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
package io.github.bernasdzn.voltaic.content.nuclear;

import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.bernasdzn.voltaic.solver.reactor.Steam;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Where a reactor's hot water goes. Create moves it, through pipes and pumps of any shape, but doesn't know how hot it is; so this walks
 * with it from the outlets, the way it flows, through what heat exchangers there are, to the inlets, and works out how warm it comes
 * back. Where it parts it goes in equal shares; where it meets it mixes.
 */
final class PrimaryLoop {
    private static final int MOST = 4096;

    /** Nodes in the order in which the water gets to them. */
    private int[][] next = new int[0][];
    private HeatExchangerBlockEntity[] exchangers = new HeatExchangerBlockEntity[0];
    /** The inlet that a node is, or -1. */
    private int[] inlet = new int[0];
    private final int[] starts = new int[4];
    private double[] flow = new double[0], heat = new double[0];

    PrimaryLoop() {
        Arrays.fill(starts, -1);
    }

    @Nullable
    private static FluidTransportBehaviour pipe(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? BlockEntityBehaviour.get(level, pos, FluidTransportBehaviour.TYPE) : null;
    }

    private static boolean flows(FluidTransportBehaviour pipe, Direction side, boolean inbound) {
        PipeConnection.Flow f = pipe.getFlow(side);
        return f != null && f.inbound == inbound;
    }

    /** Looks how the water runs now. */
    void look(ServerLevel level, BlockPos vessel) {
        List<BlockPos> at = new ArrayList<>();
        List<int[]> to = new ArrayList<>();
        Long2IntOpenHashMap known = new Long2IntOpenHashMap();
        known.defaultReturnValue(-1);
        for (int side = 0; side < 4; side++) {
            known.put(ReactorVesselBlock.port(vessel, false, side).asLong(), side);
            at.add(null);
            to.add(new int[0]);
        }
        ArrayDeque<Integer> open = new ArrayDeque<>();
        for (int side = 0; side < 4; side++) {
            Direction d = Direction.from2DDataValue(side);
            BlockPos p = ReactorVesselBlock.port(vessel, true, side).relative(d);
            FluidTransportBehaviour pipe = pipe(level, p);
            starts[side] = -1;
            if (pipe != null && flows(pipe, d.getOpposite(), true)) {
                starts[side] = add(p, at, to, known, open);
            }
        }
        while (!open.isEmpty() && at.size() < MOST) {
            int k = open.poll();
            BlockPos p = at.get(k);
            FluidTransportBehaviour pipe = pipe(level, p);
            int[] out = new int[6];
            int n = 0;
            for (Direction d : Direction.values()) {
                if (pipe == null || !flows(pipe, d, false)) {
                    continue;
                }
                BlockPos q = p.relative(d);
                int there = known.get(q.asLong());
                if (there >= 0 && there < 4) {
                    out[n++] = there;
                    continue;
                }
                FluidTransportBehaviour other = pipe(level, q);
                if (other != null && flows(other, d.getOpposite(), true)) {
                    out[n++] = there >= 0 ? there : add(q, at, to, known, open);
                } else {
                    // it runs out somewhere else: that share is gone
                    out[n++] = -1;
                }
            }
            to.set(k, Arrays.copyOf(out, n));
        }
        order(level, at, to);
    }

    private static int add(BlockPos p, List<BlockPos> at, List<int[]> to, Long2IntOpenHashMap known, ArrayDeque<Integer> open) {
        int had = known.get(p.asLong());
        if (had >= 0) {
            return had;
        }
        int k = at.size();
        known.put(p.asLong(), k);
        at.add(p);
        to.add(new int[0]);
        open.add(k);
        return k;
    }

    /** Puts them so that each comes after all that it gets its water from. */
    private void order(ServerLevel level, List<BlockPos> at, List<int[]> to) {
        int n = at.size();
        int[] waits = new int[n], place = new int[n];
        for (int[] out : to) {
            for (int k : out) {
                if (k >= 0) {
                    waits[k]++;
                }
            }
        }
        Arrays.fill(place, -1);
        int[] row = new int[n];
        int filled = 0;
        for (int k = 0; k < n; k++) {
            if (waits[k] == 0) {
                place[k] = filled;
                row[filled++] = k;
            }
        }
        for (int i = 0; i < filled; i++) {
            for (int k : to.get(row[i])) {
                if (k >= 0 && --waits[k] == 0) {
                    place[k] = filled;
                    row[filled++] = k;
                }
            }
        }
        next = new int[filled][];
        exchangers = new HeatExchangerBlockEntity[filled];
        inlet = new int[filled];
        flow = new double[filled];
        heat = new double[filled];
        for (int i = 0; i < filled; i++) {
            int[] out = to.get(row[i]);
            next[i] = new int[out.length];
            for (int j = 0; j < out.length; j++) {
                next[i][j] = out[j] < 0 ? -1 : place[out[j]];
            }
            inlet[i] = row[i] < 4 ? row[i] : -1;
            exchangers[i] = row[i] >= 4 && level.getBlockEntity(at.get(row[i])) instanceof HeatExchangerBlockEntity be ? be : null;
        }
        for (int s = 0; s < 4; s++) {
            starts[s] = starts[s] < 0 ? -1 : place[starts[s]];
        }
    }

    /**
     * A tick's water runs round.
     *
     * @param drawn kg/s that left by each outlet
     * @param out   what each kilogram of it had, J
     */
    void run(double[] drawn, double out) {
        Arrays.fill(flow, 0);
        Arrays.fill(heat, 0);
        back = brought = 0;
        for (int s = 0; s < 4; s++) {
            if (starts[s] >= 0) {
                flow[starts[s]] += drawn[s];
                heat[starts[s]] += drawn[s] * out;
            }
        }
        for (int i = 0; i < next.length; i++) {
            if (inlet[i] >= 0) {
                back += flow[i];
                brought += heat[i];
                continue;
            }
            if (flow[i] <= 0) {
                continue;
            }
            double each = heat[i] / flow[i];
            if (exchangers[i] != null && !exchangers[i].isRemoved()) {
                each = exchangers[i].pass(flow[i], each);
            }
            for (int k : next[i]) {
                if (k >= 0) {
                    flow[k] += flow[i] / next[i].length;
                    heat[k] += each * flow[i] / next[i].length;
                }
            }
        }
    }

    /** What a kilogram has of the {@code poured} kg/s that came in, those that didn't come round being {@code fresh}. */
    double returns(double poured, double fresh) {
        if (back <= 0 || poured <= 0) {
            return back <= 0 ? fresh : brought / back;
        }
        double own = Math.min(back, poured);
        return (own * brought / back + (poured - own) * fresh) / poured;
    }

    private double back, brought;

    /** Whether any of the outlets' water comes back. */
    boolean closed() {
        return back > 0;
    }

    int exchangers() {
        int n = 0;
        for (HeatExchangerBlockEntity e : exchangers) {
            n += e == null ? 0 : 1;
        }
        return n;
    }
}
