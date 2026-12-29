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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.network.TelevisionPicturePayload;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.television.Propagation;
import io.github.bernasdzn.voltaic.solver.television.Receiver;
import io.github.bernasdzn.voltaic.solver.television.SignalDevice;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * All the television of one dimension: who is wired to whom, who receives whom through the air, and a tick's work for each
 * camera, transmitter and set. A tick is a field; each works on what the one before it made in the tick before, so all of
 * them can run at once, beside the game, and a picture is a few ticks old when it is seen.
 *
 * <p>Nobody works for nothing: a set runs while a player is near enough to see or hear it, a transmitter's picture
 * matters while such a set receives it, and a camera looks at the world only when somebody will see what it sees.
 */
public final class Televisions {
    /** Players nearer than this see a set's picture, and this far a set runs; a viewfinder can be read from here. */
    private static final double SEEN = 48, RUNS = 64, FINDER = 7, FILMED = 32;
    /** Ticks between looks at who is wired to whom when nothing seems to have changed. */
    private static final int LOOK_AGAIN = 20;
    /** Points of the land between two aerials that are looked at, and how long what they are is believed, ticks. */
    private static final int POINTS = 31, BELIEVED = 2400;
    private static final Map<ServerLevel, Televisions> ALL = Collections.synchronizedMap(new WeakHashMap<>());

    /** Lets everything run with nobody watching, for tests. */
    public static volatile boolean alwaysWatched;

    private record Known(TelevisionBlockEntity it, long at) {}

    /** What reaches socket {@code in} of {@code to}: that much of what socket {@code out} of {@code from} gives. */
    private record Way(TelevisionBlockEntity from, int out, TelevisionBlockEntity to, int in, double share) {}

    private static final class Land {
        volatile double[] heights;
        long since;
    }

    private final Map<BlockPos, Known> here = new LinkedHashMap<>();
    private final Map<Long, Land> lands = new HashMap<>();
    private List<Way> ways = List.of();
    private long looked = Long.MIN_VALUE / 2, waysOf;
    private final List<CompletableFuture<Void>> going = new ArrayList<>();
    private long nextLog;
    /** How long the last tick's work took on its threads, and what the server's thread did for it, ns. */
    private final java.util.concurrent.atomic.AtomicLong spent = new java.util.concurrent.atomic.AtomicLong();
    private long lastSpent, lastMain;

    private Televisions() {}

    public static Televisions of(ServerLevel level) {
        return ALL.computeIfAbsent(level, l -> new Televisions());
    }

    /** Called by each of them as it ticks: one that stands in a chunk that doesn't is out of it. */
    void here(TelevisionBlockEntity it) {
        here.put(it.getBlockPos(), new Known(it, it.getLevel().getGameTime()));
    }

    /** Nanoseconds the last tick's work took on other threads, and on the server's. */
    public long[] load() {
        return new long[] {lastSpent, lastMain};
    }

    /** Once a tick with the networks at rest: hands out what was made, and has the next field made. */
    public static void tick(ServerLevel level, LevelGrid grid, Executor threads) {
        Televisions t = level == null ? null : ALL.get(level);
        if (t != null && (!t.here.isEmpty() || !t.going.isEmpty())) {
            t.run(level, threads);
        }
    }

    private void run(ServerLevel level, Executor threads) {
        for (CompletableFuture<Void> f : going) {
            try {
                f.join();
            } catch (CompletionException e) {
                if (level.getGameTime() >= nextLog) {
                    nextLog = level.getGameTime() + 1200;
                    Voltaic.LOGGER.error("A television's work went wrong", e);
                }
            }
        }
        going.clear();
        long t0 = System.nanoTime();
        lastSpent = spent.getAndSet(0);
        long now = level.getGameTime();
        here.values().removeIf(k -> k.it.isRemoved() || now - k.at > 2);
        List<TelevisionBlockEntity> all = here.values().stream().map(Known::it).toList();
        for (TelevisionBlockEntity it : all) {
            it.publish(level);
        }
        wire(all, now);
        Looks.ask(level.getServer());
        List<ServerPlayer> players = level.players();

        // what each set receives, and so what is worth making
        Set<TelevisionBlockEntity> wanted = new HashSet<>();
        Map<TransmitterBlockEntity, Double> radiated = new HashMap<>();
        for (Way w : ways) {
            if (w.from instanceof TransmitterBlockEntity t && w.to instanceof AerialBlockEntity && w.from.gives(w.out)) {
                radiated.merge(t, t.wattsOut() * w.share * w.share, Double::sum);
            }
        }
        List<Runnable> work = new ArrayList<>();
        for (TelevisionBlockEntity it : all) {
            if (it instanceof TransmitterBlockEntity t) {
                t.radiates(radiated.getOrDefault(t, 0.0));
            }
            if (!(it instanceof SetBlockEntity set)) {
                continue;
            }
            boolean runs = set.awake() && near(players, set, RUNS), watched = near(players, set, SEEN);
            if (set.channel() == 0) {
                double share = 0;
                for (Way w : ways) {
                    if (w.to == set && w.in == 0 && w.from.gives(w.out)) {
                        share = Math.max(share, Math.abs(w.share));
                        if (runs) {
                            wanted.add(w.from);
                        }
                    }
                }
                set.meets(0, share);
                if (runs) {
                    work.add(set.work(null, picture(set, 0), watched));
                }
            } else {
                Map<TransmitterBlockEntity, Double> volts = received(level, set, threads, now);
                double most = 0;
                List<Receiver.Carrier> carriers = new ArrayList<>();
                for (var e : volts.entrySet()) {
                    most = Math.max(most, e.getValue());
                    float[] field = e.getKey().given();
                    if (field != null && e.getValue() > 2e-7) {
                        carriers.add(new Receiver.Carrier(field, e.getValue(), e.getKey().offsetHz(), e.getKey().getBlockPos().asLong()));
                    }
                    if (runs) {
                        wanted.add(e.getKey());
                    }
                }
                set.meets(most, 0);
                if (runs) {
                    work.add(set.work(carriers, null, watched));
                }
            }
        }
        for (TelevisionBlockEntity it : all) {
            if (it instanceof TransmitterBlockEntity t) {
                if (wanted.contains(t)) {
                    for (Way w : ways) {
                        if (w.to == t && w.in == 0) {
                            wanted.add(w.from);
                        }
                    }
                }
                work.add(t.work(picture(t, 0)));
            }
        }
        for (TelevisionBlockEntity it : all) {
            if (it instanceof CameraBlockEntity c) {
                boolean scoped = c.signals() != null && c.signals().network() != null && c.signals().network().tapped();
                boolean seen = wanted.contains(c) || scoped, watched = near(players, c, FINDER);
                work.add(c.work(level, seen, watched, seen || watched ? screens(all, c) : List.of()));
            }
        }
        for (Runnable r : work) {
            if (r != null) {
                going.add(CompletableFuture.runAsync(() -> {
                    long a = System.nanoTime();
                    r.run();
                    spent.addAndGet(System.nanoTime() - a);
                }, threads));
            }
        }
        lastMain = System.nanoTime() - t0;
    }

    /** Sets that are on in front of a camera. */
    private static List<Scene.Screen> screens(List<TelevisionBlockEntity> all, CameraBlockEntity c) {
        List<Scene.Screen> out = new ArrayList<>();
        for (TelevisionBlockEntity it : all) {
            if (it instanceof SetBlockEntity set && set.getBlockPos().closerThan(c.getBlockPos(), FILMED)) {
                Scene.Screen s = set.screen();
                if (s != null) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    private static boolean near(List<ServerPlayer> players, TelevisionBlockEntity it, double blocks) {
        if (alwaysWatched) {
            return true;
        }
        for (ServerPlayer p : players) {
            if (p.distanceToSqr(Vec3.atCenterOf(it.getBlockPos())) < blocks * blocks) {
                return true;
            }
        }
        return false;
    }

    /** Sends a tube's picture to those who can see it. */
    static void send(ServerLevel level, TelevisionBlockEntity it, byte[] trace) {
        BlockPos p = it.getBlockPos();
        PacketDistributor.sendToPlayersNear(level, null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, it instanceof CameraBlockEntity ? FINDER : SEEN,
            new TelevisionPicturePayload(p, trace));
    }

    // ---- wires ------------------------------------------------------------------------

    /** Finds out how much of what each gives reaches each of the others, when a network has changed. */
    private void wire(List<TelevisionBlockEntity> all, long now) {
        Map<TelevisionBlockEntity, SignalDevice> sockets = new LinkedHashMap<>();
        Map<Network, List<TelevisionBlockEntity>> together = new LinkedHashMap<>();
        for (TelevisionBlockEntity it : all) {
            SignalDevice s = it.signals();
            if (s != null && s.network() != null) {
                sockets.put(it, s);
                together.computeIfAbsent(s.network(), n -> new ArrayList<>()).add(it);
            }
        }
        long stamp = all.size();
        for (var e : together.entrySet()) {
            if (e.getValue().size() > 1) {
                e.getKey().prepareDrivingPoints(LevelGrid.TICK_SECONDS);
                stamp = stamp * 31 + e.getKey().drivingPointsVersion();
            }
        }
        for (TelevisionBlockEntity it : all) {
            stamp = stamp * 31 + System.identityHashCode(it);
        }
        if (stamp == waysOf && now - looked < LOOK_AGAIN) {
            return;
        }
        waysOf = stamp;
        looked = now;
        List<Way> found = new ArrayList<>();
        for (List<TelevisionBlockEntity> group : together.values()) {
            for (TelevisionBlockEntity to : group) {
                SignalDevice in = sockets.get(to);
                for (TelevisionBlockEntity from : group) {
                    if (from == to) {
                        continue;
                    }
                    SignalDevice out = sockets.get(from);
                    for (int i = 0; i < in.portCount(); i++) {
                        for (int o = 0; o < out.portCount(); o++) {
                            double share = in.share(i, out, o);
                            if (Math.abs(share) > 1e-4) {
                                found.add(new Way(from, o, to, i, share));
                            }
                        }
                    }
                }
            }
        }
        ways = found;
    }

    /** What comes in at a picture socket: every camera wired to it, on top of each other; null for nothing. */
    private float[] picture(TelevisionBlockEntity to, int in) {
        float[] sum = null;
        boolean mine = false;
        for (Way w : ways) {
            if (w.to != to || w.in != in || !(w.from instanceof CameraBlockEntity c) || c.given() == null) {
                continue;
            }
            float[] field = c.given();
            float share = (float) w.share;
            if (sum == null && Math.abs(share - 1) < 0.02) {
                sum = field;
                continue;
            }
            if (!mine) {
                sum = sum == null ? new float[Standard.FIELD] : sum.clone();
                mine = true;
            }
            for (int i = 0; i < field.length; i++) {
                sum[i] += share * field[i];
            }
        }
        return sum;
    }

    // ---- the air ----------------------------------------------------------------------

    /** The volts behind 75 ohms at a set's aerial socket from each transmitter on its channel. */
    private Map<TransmitterBlockEntity, Double> received(ServerLevel level, SetBlockEntity set, Executor threads, long now) {
        Map<TransmitterBlockEntity, Double> out = new LinkedHashMap<>();
        for (Way mine : ways) {
            if (mine.to != set || mine.in != 1) {
                continue;
            }
            if (mine.from instanceof TransmitterBlockEntity t) { // by wire
                if (t.channel() == set.channel() && t.gives(mine.out)) {
                    out.merge(t, 2 * Math.sqrt(2 * t.wattsOut() * Standard.OHMS) * Math.abs(mine.share), Double::sum);
                }
            } else if (mine.from instanceof AerialBlockEntity roof) {
                for (Way his : ways) {
                    if (his.from instanceof TransmitterBlockEntity t && his.to instanceof AerialBlockEntity mast && mast != roof
                        && t.channel() == set.channel() && t.gives(his.out)) {
                        double volts = Propagation.volts(t.wattsOut() * his.share * his.share, Standard.carrier(t.channel()), mast.aerial(), roof.aerial(),
                            land(level, mast.getBlockPos(), roof.getBlockPos(), threads, now));
                        out.merge(t, volts * Math.abs(mine.share), Double::sum);
                    }
                }
            }
        }
        return out;
    }

    /** The height of the land at even distances between two aerials: as it stands where it is loaded, else as it is made. */
    private double[] land(ServerLevel level, BlockPos a, BlockPos b, Executor threads, long now) {
        long key = a.asLong() * 0x9E3779B97F4A7C15L ^ b.asLong();
        Land land = lands.get(key);
        if (land == null || now - land.since > BELIEVED || now < land.since) {
            if (lands.size() > 500) {
                lands.clear();
            }
            Land next = new Land();
            next.since = now;
            next.heights = land == null ? null : land.heights;
            lands.put(key, next);
            double[] heights = new double[POINTS];
            List<Integer> unknown = new ArrayList<>();
            for (int i = 0; i < POINTS; i++) {
                int x = between(a.getX(), b.getX(), i), z = between(a.getZ(), b.getZ(), i);
                LevelChunk c = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (c != null) {
                    heights[i] = c.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
                } else {
                    unknown.add(i);
                }
            }
            if (unknown.isEmpty()) {
                next.heights = heights;
            } else {
                var chunks = level.getChunkSource();
                CompletableFuture.runAsync(() -> {
                    for (int i : unknown) {
                        heights[i] = chunks.getGenerator().getBaseHeight(between(a.getX(), b.getX(), i), between(a.getZ(), b.getZ(), i),
                            Heightmap.Types.WORLD_SURFACE_WG, level, chunks.randomState());
                    }
                    next.heights = heights;
                }, threads);
            }
            land = next;
        }
        double[] h = land.heights;
        return h == null ? new double[0] : h;
    }

    private static int between(int a, int b, int i) {
        return (int) Math.round(a + (b - a) * (i + 1.0) / (POINTS + 1));
    }
}
