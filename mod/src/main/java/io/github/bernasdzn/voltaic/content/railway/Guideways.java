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

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.graph.TrackNode;
import io.github.bernasdzn.voltaic.grid.CableLink;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayConnectorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.GuidewayStationDevice;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The maglev guideways of a dimension: which power stations feed them, how far along the track each point is from
 * each station, and which station drives which train.
 *
 * <p>The current that a station makes has the frequency of one train's speed, so a station drives one train at a time: the
 * nearest that wants to move. Where one station's train comes nearer to another station, that one takes it over; stations
 * that no other train needs help, and their currents add up in the winding under it.
 */
public final class Guideways {
    /** Ticks between two looks at whether the tracks have changed. */
    private static final int LOOK = 20;
    /** How far from the middle of a guideway a connector's shoe reaches it, and how near it is in the train's way, blocks. */
    public static final double REACH = 2.6, CLEAR = 1.4;
    /** How far along the guideway its cables go, blocks. */
    public static final double FARTHEST = 2048;
    /** How much nearer another station has to be to take a train over, blocks. */
    private static final double KEEPS = 24;

    /** Where the cable of a station goes into a guideway: how far along that piece, and metres of cable. */
    private record Feed(RailNet.Edge edge, double at, double cable) {}

    /** A station and the guideway it feeds. */
    private static final class Station {
        final GuidewayStationDevice device;
        final List<Feed> feeds = new ArrayList<>(1);
        /** Blocks of cable and guideway to each node in reach, by its number. */
        final Map<Integer, Double> away = new HashMap<>();
        @Nullable GuidewayPower train;

        Station(GuidewayStationDevice device) {
            this.device = device;
        }

        /** Blocks of guideway to a wheel, or infinity. */
        double to(TravellingPoint w) {
            double length = w.edge.getLength();
            double way = Math.min(away.getOrDefault(w.node1.getNetId(), Double.POSITIVE_INFINITY) + w.position,
                away.getOrDefault(w.node2.getNetId(), Double.POSITIVE_INFINITY) + length - w.position);
            for (Feed f : feeds) {
                if (f.edge.a() == w.node1 && f.edge.b() == w.node2) {
                    way = Math.min(way, f.cable + Math.abs(w.position - f.at));
                } else if (f.edge.a() == w.node2 && f.edge.b() == w.node1) {
                    way = Math.min(way, f.cable + Math.abs(length - w.position - f.at));
                }
            }
            return way <= FARTHEST ? way : Double.POSITIVE_INFINITY;
        }

        boolean isReady() {
            return device.network() != null && (device.network().isPaused() || device.isLive());
        }
    }

    private record Pair(Station station, GuidewayPower train, double way, double rank, boolean idle) {
        void gives() {
            station.train = train;
            train.give(station.device, way);
        }
    }

    private final LevelGrid levelGrid;
    private final Map<Long, Station> stations = new HashMap<>();
    /** The connectors at a guideway, and those that a station has a cable to, with the first such station. */
    private final Set<Long> onTrack = new HashSet<>();
    private final Map<Long, GuidewayStationDevice> cabled = new HashMap<>();
    private final Set<Long> withCable = new HashSet<>();
    private long laidFor = Long.MIN_VALUE;
    private long looked = Long.MIN_VALUE;

    Guideways(LevelGrid levelGrid) {
        this.levelGrid = levelGrid;
    }

    /** Whether the station at {@code pos} feeds a guideway. */
    public boolean hasTrack(BlockPos pos) {
        return stations.containsKey(pos.asLong());
    }

    /** Whether a cable goes from the station at {@code pos} to a connector. */
    public boolean hasCable(BlockPos pos) {
        return withCable.contains(pos.asLong());
    }

    /** Whether the connector at {@code pos} has a guideway. */
    public boolean isOnTrack(BlockPos pos) {
        return onTrack.contains(pos.asLong());
    }

    /** The station that feeds the connector at {@code pos}, or null. */
    @Nullable
    public GuidewayStationDevice stationOf(BlockPos pos) {
        return cabled.get(pos.asLong());
    }

    /** How far the train is that the station at {@code pos} drives, blocks of guideway; NaN if none. */
    public double trainOf(BlockPos pos) {
        Station s = stations.get(pos.asLong());
        return s == null || s.train == null ? Double.NaN : s.train.distanceTo(s.device);
    }

    /** Has the guideways looked at again at once, rather than in a second. */
    public void look() {
        looked = Long.MIN_VALUE;
    }

    /**
     * Whether a station has to run on though it stands in land that is not loaded: its train is in land that is. (The
     * guideway between them is as much a part of its network as the wires on the other side.)
     */
    public boolean wakes(Device device, ServerLevel level) {
        Station s = device instanceof GuidewayStationDevice ? stations.get(device.id()) : null;
        if (s == null || s.train == null || s.device != device) {
            return false;
        }
        TravellingPoint w = s.train.wheel(level);
        if (w == null) {
            return false;
        }
        BlockPos at = BlockPos.containing(w.getPosition(s.train.train.graph));
        return level.shouldTickBlocksAt(ChunkPos.asLong(at));
    }

    /** At the start of each tick, while the grid is idle and before the trains are looked after. */
    void service(ServerLevel level) {
        long now = level.getGameTime();
        if (looked == Long.MIN_VALUE || now - looked >= LOOK || now < looked) {
            looked = now;
            survey(level);
        }
        assign(level);
    }

    // ---- which station has which guideway -------------------------------------------

    private void survey(ServerLevel level) {
        List<GuidewayStationDevice> all = new ArrayList<>();
        List<GuidewayConnectorDevice> connectors = new ArrayList<>();
        long signature = 0;
        for (Device d : levelGrid.grid().devices()) {
            if (d instanceof GuidewayStationDevice g) {
                all.add(g);
            } else if (d instanceof GuidewayConnectorDevice c) {
                connectors.add(c);
            } else {
                continue;
            }
            signature += d.id() * 0x9E3779B97F4A7C15L ^ System.identityHashCode(d);
        }
        Map<GuidewayStationDevice, Map<Long, Double>> cables = new HashMap<>();
        for (GuidewayStationDevice d : all) {
            Map<Long, Double> to = cables(d);
            cables.put(d, to);
            for (Map.Entry<Long, Double> e : to.entrySet()) {
                signature += (d.id() * 31 + e.getKey()) * 0xC2B2AE3D27D4EB4FL ^ Double.hashCode(e.getValue());
            }
        }
        if (!connectors.isEmpty()) {
            signature += 1 + RailNet.tracks();
        }
        if (signature == laidFor) {
            return;
        }
        laidFor = signature;
        for (Station s : stations.values()) {
            if (s.train != null) {
                s.train.none(false);
            }
        }
        stations.clear();
        onTrack.clear();
        cabled.clear();
        withCable.clear();
        if (connectors.isEmpty()) {
            return;
        }
        List<RailNet.Edge> edges = RailNet.edges(level, MaglevTrackBlock::isGuideway);
        Map<TrackNode, List<RailNet.Edge>> at = new HashMap<>();
        for (RailNet.Edge e : edges) {
            at.computeIfAbsent(e.a(), k -> new ArrayList<>(2)).add(e);
            at.computeIfAbsent(e.b(), k -> new ArrayList<>(2)).add(e);
        }
        Map<Long, Feed> shoes = new HashMap<>();
        for (GuidewayConnectorDevice c : connectors) {
            Vec3 p = Vec3.atBottomCenterOf(BlockPos.of(c.id()));
            double nearest = REACH * REACH;
            for (RailNet.Edge e : edges) {
                double[] n = RailNet.nearest(e, p, REACH);
                if (n != null && n[1] < nearest) {
                    nearest = n[1];
                    shoes.put(c.id(), new Feed(e, n[0], 0));
                }
            }
            if (nearest < CLEAR * CLEAR) {
                shoes.remove(c.id());
            }
        }
        onTrack.addAll(shoes.keySet());
        for (GuidewayStationDevice d : all) {
            Station s = new Station(d);
            cables.get(d).forEach((id, metres) -> {
                withCable.add(d.id());
                cabled.putIfAbsent(id, d);
                Feed shoe = shoes.get(id);
                if (shoe != null) {
                    s.feeds.add(new Feed(shoe.edge, shoe.at, metres));
                }
            });
            if (!s.feeds.isEmpty()) {
                measure(s, at);
                stations.put(d.id(), s);
            }
        }
    }

    /** The connectors that maglev cables lead to from a station, one after the other, and metres of cable to each. */
    private Map<Long, Double> cables(GuidewayStationDevice d) {
        Map<Long, Double> metres = new HashMap<>();
        List<Long> next = new ArrayList<>(List.of(d.id()));
        while (!next.isEmpty()) {
            long from = next.remove(next.size() - 1);
            for (CableLink c : levelGrid.cablesAt(BlockPos.of(from))) {
                long to = c.a() == from ? c.b() : c.a();
                double way = metres.getOrDefault(from, 0.0) + c.length();
                if (c.gauge() == Wire.Gauge.GUIDEWAY && levelGrid.grid().device(to) instanceof GuidewayConnectorDevice
                    && way < metres.getOrDefault(to, Double.POSITIVE_INFINITY)) {
                    metres.put(to, way);
                    next.add(to);
                }
            }
        }
        return metres;
    }

    /** The shortest way along the guideway from the station to every node in reach. */
    private static void measure(Station s, Map<TrackNode, List<RailNet.Edge>> at) {
        record Reached(TrackNode node, double way) {}
        PriorityQueue<Reached> next = new PriorityQueue<>(Comparator.comparingDouble(Reached::way));
        for (Feed f : s.feeds) {
            next.add(new Reached(f.edge.a(), f.cable + f.at));
            next.add(new Reached(f.edge.b(), f.cable + f.edge.length() - f.at));
        }
        while (!next.isEmpty()) {
            Reached r = next.poll();
            if (r.way > FARTHEST || s.away.putIfAbsent(r.node.getNetId(), r.way) != null) {
                continue;
            }
            for (RailNet.Edge e : at.getOrDefault(r.node, List.of())) {
                next.add(new Reached(e.a() == r.node ? e.b() : e.a(), r.way + e.length()));
            }
        }
    }

    // ---- which train has which station -----------------------------------------------

    private void assign(ServerLevel level) {
        if (stations.isEmpty()) {
            return;
        }
        List<Pair> pairs = new ArrayList<>();
        Set<GuidewayPower> waiting = new HashSet<>();
        for (Train t : Create.RAILWAYS.trains.values()) {
            if (!(Railways.power(t) instanceof GuidewayPower p)) {
                continue;
            }
            TravellingPoint w = p.wheel(level);
            if (w == null) {
                continue;
            }
            waiting.add(p);
            p.none(false);
            boolean idle = t.speed == 0 && t.targetSpeed == 0;
            for (Station s : stations.values()) {
                double way = s.to(w);
                if (way < Double.POSITIVE_INFINITY) {
                    // one that is ready goes before one that isn't
                    pairs.add(new Pair(s, p, way, way - (s.train == p ? KEEPS : 0) + (s.isReady() ? 0 : 1e6) , idle));
                }
            }
        }
        for (Station s : stations.values()) {
            s.train = null;
        }
        pairs.sort(Comparator.comparingDouble(Pair::rank));
        Set<GuidewayPower> beside = new HashSet<>();
        for (Pair p : pairs) {
            beside.add(p.train);
            if (!p.idle && p.station.train == null && waiting.remove(p.train)) {
                p.gives();
            }
        }
        for (Pair p : pairs) { // those left over help
            if (!p.idle && p.station.train == null && p.station.isReady()) {
                p.gives();
            }
        }
        for (Pair p : pairs) { // and a train that stands has one ready if nobody needs it
            if (p.station.train == null && waiting.remove(p.train)) {
                p.gives();
            }
        }
        for (GuidewayPower p : waiting) {
            p.none(beside.contains(p));
        }
    }
}
