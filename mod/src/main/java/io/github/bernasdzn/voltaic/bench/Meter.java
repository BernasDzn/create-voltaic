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
package io.github.bernasdzn.voltaic.bench;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sun.management.OperatingSystemMXBean;
import com.sun.management.ThreadMXBean;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.board.BoardDevice;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.lockstep.LockstepSimulator;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;

/**
 * What a stretch of ticks cost: the server's ticks and what the grid had of each, the solving
 * behind them, how fast every circuit ran against the game, what went to an onlooker, and what
 * the machine under it all gave (processor time, memory, collections).
 */
final class Meter {
    private static final OperatingSystemMXBean OS = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    private final LevelGrid grid;
    private final Onlooker onlooker;
    /** Milliseconds a tick, one entry each. */
    private final Map<String, List<Double>> series = new TreeMap<>();
    private final Map<Network, Double> networkTime = new IdentityHashMap<>();
    private final Map<BoardDevice, Double> boardTime = new IdentityHashMap<>();
    private final Map<Network, Double> networkCost = new IdentityHashMap<>();
    private final Map<BoardDevice, Double> boardCost = new IdentityHashMap<>();
    private final long startNanos;
    private final long startCpu;
    private final Map<Long, Long> startAllocated;
    private final long startCollecting, startCollections;
    private long networkSteps, boardSteps;
    private int ticks;

    /** Starts, on the server thread with the grid idle. */
    Meter(LevelGrid grid, Onlooker onlooker) {
        this.grid = grid;
        this.onlooker = onlooker;
        onlooker.take();
        for (Network n : grid.grid().networks()) {
            networkTime.put(n, n.time());
        }
        for (BoardDevice b : boards()) {
            boardTime.put(b, b.board().circuit().time());
        }
        startCollecting = collecting();
        startCollections = collections();
        startAllocated = allocated();
        startCpu = OS.getProcessCpuTime();
        startNanos = System.nanoTime();
    }

    private List<BoardDevice> boards() {
        List<BoardDevice> out = new ArrayList<>();
        for (Device d : grid.grid().devices()) {
            if (d instanceof BoardDevice b && grid.boardEntry(b) != null) {
                out.add(b);
            }
        }
        return out;
    }

    private void add(String what, double ms) {
        series.computeIfAbsent(what, k -> new ArrayList<>()).add(ms);
    }

    /** At a tick's start, the grid idle: what the solves behind it cost. */
    void solved() {
        double networks = 0, slowest = 0;
        for (Network n : grid.grid().networks()) {
            if (n.isPaused() || n.lastAdvance() == null) {
                continue;
            }
            double ms = n.lastSolveNanos() / 1e6;
            networks += ms;
            slowest = Math.max(slowest, ms);
            networkSteps += n.subSteps();
            networkCost.merge(n, ms, Double::sum);
        }
        double all = 0, dearest = 0;
        for (BoardDevice b : boards()) {
            LockstepSimulator.Board e = grid.boardEntry(b);
            double ms = e.lastNanos() / 1e6;
            all += ms;
            dearest = Math.max(dearest, ms);
            if (ms > 0 && e.lastAdvance() != null) {
                boardSteps += e.lastAdvance().steps();
            }
            boardCost.merge(b, ms, Double::sum);
        }
        add("solve.networks", networks);
        add("solve.networks.slowest", slowest);
        add("solve.boards", all);
        add("solve.boards.dearest", dearest);
        LevelGrid.Load l = grid.lastLoad();
        add("grid.wait.networks", l.networksWait() / 1e6);
        add("grid.wait.boards", l.boardsWait() / 1e6);
        add("grid.swap", l.swap() / 1e6);
        add("grid.service", l.service() / 1e6);
        add("grid.start", l.start() / 1e6);
    }

    /** At a tick's end: the whole of it, and what the levels took of it, less the benchmark's own part. */
    void ticked(long nanos) {
        ticks++;
        add("tick", nanos / 1e6);
    }

    int ticks() {
        return ticks;
    }

    double seconds() {
        return (System.nanoTime() - startNanos) / 1e9;
    }

    JsonObject finish() {
        double wall = seconds();
        JsonObject out = new JsonObject();
        out.addProperty("ticks", ticks);
        out.addProperty("tps", ticks / wall);
        out.addProperty("cores", (OS.getProcessCpuTime() - startCpu) / 1e9 / wall);
        out.addProperty("gc_ms", collecting() - startCollecting);
        out.addProperty("gc_count", collections() - startCollections);
        JsonObject alloc = new JsonObject();
        Map<Long, Long> now = allocated();
        Map<String, Double> byGroup = new TreeMap<>();
        for (var e : now.entrySet()) {
            var info = THREADS.getThreadInfo(e.getKey());
            if (info != null) {
                String group = info.getThreadName().replaceAll("[ -]*[0-9]+$", "");
                byGroup.merge(group, (e.getValue() - startAllocated.getOrDefault(e.getKey(), 0L)) / 1e6 / wall, Double::sum);
            }
        }
        byGroup.forEach((g, mb) -> {
            if (mb > 0.1) {
                alloc.addProperty(g, mb);
            }
        });
        out.add("alloc_mb_s", alloc);
        JsonObject times = new JsonObject();
        series.forEach((k, v) -> times.add(k, spread(v)));
        out.add("ms", times);
        out.addProperty("steps.networks", (double) networkSteps / ticks);
        out.addProperty("steps.boards", (double) boardSteps / ticks);

        // how fast circuits ran: their own clocks against the game's
        double game = ticks * LevelGrid.TICK_SECONDS;
        List<Double> speeds = new ArrayList<>();
        for (Network n : grid.grid().networks()) {
            Double t = networkTime.get(n);
            if (t != null && !n.isPaused()) {
                speeds.add((n.time() - t) / game);
            }
        }
        out.add("speed.networks", speeds(speeds));
        List<Double> boardSpeeds = new ArrayList<>();
        Map<String, double[]> byDesign = new HashMap<>();
        for (BoardDevice b : boards()) {
            Double t = boardTime.get(b);
            if (t == null) {
                continue;
            }
            double speed = (b.board().circuit().time() - t) / game;
            boardSpeeds.add(speed);
            double[] d = byDesign.computeIfAbsent(b.design().name(), k -> new double[] {0, 0, 9});
            d[0]++;
            d[1] += boardCost.getOrDefault(b, 0.0) / ticks;
            d[2] = Math.min(d[2], speed);
        }
        out.add("speed.boards", speeds(boardSpeeds));
        JsonArray dear = new JsonArray();
        byDesign.entrySet().stream().sorted(Comparator.comparingDouble(e -> -e.getValue()[1])).limit(12).forEach(e -> {
            JsonObject o = new JsonObject();
            o.addProperty("board", e.getKey());
            o.addProperty("count", (int) e.getValue()[0]);
            o.addProperty("ms", e.getValue()[1]);
            o.addProperty("slowest", e.getValue()[2]);
            dear.add(o);
        });
        out.add("dearest.boards", dear);
        JsonArray nets = new JsonArray();
        networkCost.entrySet().stream().sorted(Comparator.comparingDouble(e -> -e.getValue())).limit(5).forEach(e -> {
            JsonObject o = new JsonObject();
            Network n = e.getKey();
            o.addProperty("at", n.devices().isEmpty() ? "" : BlockPos.of(n.devices().get(0).id()).toShortString());
            o.addProperty("nodes", n.nodeCount());
            o.addProperty("devices", n.devices().size());
            o.addProperty("hz", n.frequency());
            o.addProperty("ms", e.getValue() / ticks);
            nets.add(o);
        });
        out.add("dearest.networks", nets);
        JsonArray burnt = new JsonArray();
        for (Device d : grid.grid().devices()) {
            if (d instanceof BoardDevice b && b.burnt()) {
                burnt.add(b.design().name() + ": " + b.burnCause());
            }
        }
        out.addProperty("boards.burnt", burnt.size());
        out.add("burnt", burnt);

        JsonObject net = new JsonObject();
        double packets = 0, bytes = 0, wire = 0;
        JsonObject kinds = new JsonObject();
        List<Map.Entry<String, Onlooker.Sent>> sent = new ArrayList<>(onlooker.take().entrySet());
        sent.sort(Comparator.comparingLong(e -> -e.getValue().wire));
        for (var e : sent) {
            Onlooker.Sent s = e.getValue();
            packets += s.packets;
            bytes += s.bytes;
            wire += s.wire;
            if (kinds.size() < 10) {
                JsonObject o = new JsonObject();
                o.addProperty("per_s", s.packets / wall);
                o.addProperty("kb_s", s.bytes / 1e3 / wall);
                o.addProperty("wire_kb_s", s.wire / 1e3 / wall);
                kinds.add(e.getKey(), o);
            }
        }
        net.addProperty("packets_s", packets / wall);
        net.addProperty("kb_s", bytes / 1e3 / wall);
        net.addProperty("wire_kb_s", wire / 1e3 / wall);
        net.add("kinds", kinds);
        out.add("sent", net);
        return out;
    }

    private static JsonObject speeds(List<Double> v) {
        JsonObject o = new JsonObject();
        o.addProperty("count", v.size());
        o.addProperty("mean", v.stream().mapToDouble(x -> x).average().orElse(1));
        o.addProperty("least", v.stream().mapToDouble(x -> x).min().orElse(1));
        o.addProperty("slow", v.stream().filter(x -> x < 0.95).count());
        return o;
    }

    private static JsonObject spread(List<Double> v) {
        double[] a = v.stream().mapToDouble(x -> x).sorted().toArray();
        JsonObject o = new JsonObject();
        o.addProperty("mean", Arrays.stream(a).average().orElse(0));
        o.addProperty("p50", at(a, 0.5));
        o.addProperty("p95", at(a, 0.95));
        o.addProperty("p99", at(a, 0.99));
        o.addProperty("max", a.length == 0 ? 0 : a[a.length - 1]);
        return o;
    }

    private static double at(double[] sorted, double part) {
        return sorted.length == 0 ? 0 : sorted[(int) Math.min(sorted.length - 1, Math.floor(part * sorted.length))];
    }

    private static long collecting() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream()
            .filter(g -> !g.getName().contains("Concurrent")).mapToLong(GarbageCollectorMXBean::getCollectionTime).sum();
    }

    private static long collections() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream()
            .filter(g -> !g.getName().contains("Concurrent")).mapToLong(GarbageCollectorMXBean::getCollectionCount).sum();
    }

    private static Map<Long, Long> allocated() {
        Map<Long, Long> out = new HashMap<>();
        long[] ids = THREADS.getAllThreadIds();
        long[] bytes = THREADS.getThreadAllocatedBytes(ids);
        for (int i = 0; i < ids.length; i++) {
            out.put(ids[i], bytes[i]);
        }
        return out;
    }
}
