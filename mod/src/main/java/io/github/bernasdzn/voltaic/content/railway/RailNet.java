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
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.RailBondDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.RailJointDevice;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The rails of a dimension as conductors: steel that carries the trains' current back. Create knows its tracks as a
 * graph; those of its graphs that a {@linkplain RailBondBlock rail bond} is clamped to are laid out in the
 * grid as wires of steel from junction to junction, and laid out anew when the tracks change.
 */
public final class RailNet {
    /** Ticks between two looks at whether the tracks have changed. */
    private static final int LOOK = 20;
    /** How far from the middle of a track a bond reaches it, sideways and up or down, blocks. */
    public static final double REACH = 2.4, REACH_UP = 1.3;

    private final LevelGrid levelGrid;
    private final List<Device> joints = new ArrayList<>();
    private final List<Connection> rails = new ArrayList<>();
    /** By edge (see {@link #key}): its rails, from its end with the lower number to the other. */
    private final Map<Long, List<Piece>> pieces = new HashMap<>();
    /** The bonds that have found a rail. */
    private final Set<Long> clamped = new HashSet<>();
    private long laidFor = Long.MIN_VALUE;
    private long looked = Long.MIN_VALUE;

    /** Part of an edge, from {@code from} to {@code to} blocks along it: on the rail {@code on}, starting {@code at} along that. */
    private record Piece(double from, double to, Connection on, double at, boolean backwards) {}

    /** A place on the rails: a wire, and what part of the way along it. */
    public record Place(Connection on, double along) {}

    public RailNet(LevelGrid levelGrid) {
        this.levelGrid = levelGrid;
    }

    /** Whether the bond at {@code pos} has a rail in its clamp. */
    public boolean isClamped(BlockPos pos) {
        return clamped.contains(pos.asLong());
    }

    /** Where a wheel is that stands {@code position} blocks along the edge from {@code from} to {@code to}; null where no bond's rails are. */
    @Nullable
    public Place at(TrackNode from, TrackNode to, double position, TrackEdge edge) {
        List<Piece> in = pieces.get(key(from.getNetId(), to.getNetId()));
        if (in == null) {
            return null;
        }
        double x = from.getNetId() < to.getNetId() ? position : edge.getLength() - position;
        for (int i = 0; i < in.size(); i++) {
            Piece p = in.get(i);
            if (x <= p.to || i == in.size() - 1) {
                double d = Math.max(0, Math.min(p.to - p.from, x - p.from));
                double along = p.backwards ? p.at - d : p.at + d;
                return new Place(p.on, Math.max(0, Math.min(1, along / p.on.length())));
            }
        }
        return null;
    }

    /** Has the rails looked at again at once, rather than in a second: a bond was put up or taken away. */
    public void look() {
        looked = Long.MIN_VALUE;
    }

    /** While the grid is idle: lays the rails anew if the tracks or the bonds are others than last time. */
    public void service(ServerLevel level) {
        long now = level.getGameTime();
        if (looked != Long.MIN_VALUE && now - looked < LOOK && now >= looked) {
            return;
        }
        looked = now;
        ElectricalGrid grid = levelGrid.grid();
        List<RailBondDevice> bonds = new ArrayList<>();
        for (Device d : grid.devices()) {
            if (d instanceof RailBondDevice b) {
                bonds.add(b);
            }
        }
        long signature = bonds.isEmpty() ? 0 : signature(bonds);
        if (signature == laidFor) {
            return;
        }
        laidFor = signature;
        takeUp(grid);
        if (!bonds.isEmpty()) {
            lay(level, grid, bonds);
        }
    }

    private static long signature(List<RailBondDevice> bonds) {
        long h = 1;
        for (RailBondDevice b : bonds) {
            h += b.id() * 0x9E3779B97F4A7C15L ^ System.identityHashCode(b);
        }
        for (TrackGraph g : Create.RAILWAYS.trackNetworks.values()) {
            long edges = 0;
            for (TrackNodeLocation l : g.getNodes()) {
                TrackNode n = g.locateNode(l);
                edges += (long) n.getNetId() * 31 * (1 + g.getConnectionsFrom(n).size());
            }
            h += edges * 0xC2B2AE3D27D4EB4FL;
        }
        return h;
    }

    private void takeUp(ElectricalGrid grid) {
        for (Connection c : rails) {
            grid.disconnect(c);
        }
        for (Device d : joints) {
            if (grid.device(d.id()) == d) {
                grid.removeDevice(d.id());
            }
        }
        rails.clear();
        joints.clear();
        pieces.clear();
        clamped.clear();
    }

    // ---- laying ------------------------------------------------------------------

    private static long key(int a, int b) {
        return (long) Math.min(a, b) << 32 | Math.max(a, b);
    }

    /** An edge, from the node with the lower number. */
    private record Edge(TrackGraph graph, TrackNode a, TrackNode b, TrackEdge edge, double length) {}

    /** Where rails meet: a node of the tracks, or a bond somewhere on an edge. */
    private static final class Vertex {
        final Vec3 at;
        final List<Rail> rails = new ArrayList<>(2);
        @Nullable Device device;

        Vertex(Vec3 at) {
            this.at = at;
        }
    }

    /** Part of an edge between two of those. */
    private static final class Rail {
        final Edge edge;
        final double from, to;
        final Vertex a, b;
        boolean laid;

        Rail(Edge edge, double from, double to, Vertex a, Vertex b) {
            this.edge = edge;
            this.from = from;
            this.to = to;
            this.a = a;
            this.b = b;
            a.rails.add(this);
            b.rails.add(this);
        }

        Vertex other(Vertex v) {
            return v == a ? b : a;
        }
    }

    private record Clamp(RailBondDevice bond, double at) {}

    private void lay(ServerLevel level, ElectricalGrid grid, List<RailBondDevice> bonds) {
        List<Edge> edges = new ArrayList<>();
        for (TrackGraph g : Create.RAILWAYS.trackNetworks.values()) {
            for (TrackNodeLocation l : g.getNodes()) {
                if (!level.dimension().equals(l.getDimension())) {
                    continue;
                }
                TrackNode a = g.locateNode(l);
                for (Map.Entry<TrackNode, TrackEdge> e : g.getConnectionsFrom(a).entrySet()) {
                    TrackNode b = e.getKey();
                    if (a.getNetId() < b.getNetId() && !e.getValue().isInterDimensional()) {
                        edges.add(new Edge(g, a, b, e.getValue(), e.getValue().getLength()));
                    }
                }
            }
        }
        Map<Edge, List<Clamp>> clamps = new HashMap<>();
        Set<TrackGraph> live = new HashSet<>();
        for (RailBondDevice bond : bonds) {
            Vec3 at = Vec3.atBottomCenterOf(BlockPos.of(bond.id()));
            Edge best = null;
            double bestAt = 0, nearest = REACH * REACH;
            for (Edge e : edges) {
                double[] d = nearest(e, at);
                if (d != null && d[1] < nearest) {
                    nearest = d[1];
                    bestAt = d[0];
                    best = e;
                }
            }
            if (best != null) {
                clamps.computeIfAbsent(best, k -> new ArrayList<>()).add(new Clamp(bond, bestAt));
                live.add(best.graph);
                clamped.add(bond.id());
            }
        }
        // the tracks as rails between nodes and bonds
        Map<TrackNode, Vertex> nodes = new HashMap<>();
        List<Vertex> vertices = new ArrayList<>();
        for (Edge e : edges) {
            if (!live.contains(e.graph)) {
                continue;
            }
            Vertex from = vertex(nodes, vertices, e.a), last = vertex(nodes, vertices, e.b);
            double x = 0;
            List<Clamp> on = new ArrayList<>(clamps.getOrDefault(e, List.of()));
            on.sort(Comparator.comparingDouble(Clamp::at));
            for (Clamp c : on) {
                Vertex v = new Vertex(Vec3.atCenterOf(BlockPos.of(c.bond.id())));
                v.device = c.bond;
                vertices.add(v);
                new Rail(e, x, c.at, from, v);
                from = v;
                x = c.at;
            }
            new Rail(e, x, e.length, from, last);
        }
        // where more or fewer than two meet, or a bond is, there is a joint; what lies between two is one wire
        for (Vertex v : vertices) {
            if (v.rails.size() != 2) {
                joint(grid, v);
            }
        }
        for (Vertex v : vertices) {
            if (v.device != null) {
                for (Rail r : List.copyOf(v.rails)) {
                    run(grid, v, r);
                }
            }
        }
        for (Vertex v : vertices) { // a ring that nothing branches off
            if (v.device == null && !v.rails.get(0).laid) {
                joint(grid, v);
                run(grid, v, v.rails.get(0));
            }
        }
    }

    private static Vertex vertex(Map<TrackNode, Vertex> nodes, List<Vertex> vertices, TrackNode n) {
        return nodes.computeIfAbsent(n, k -> {
            Vertex v = new Vertex(k.getLocation().getLocation());
            vertices.add(v);
            return v;
        });
    }

    private void joint(ElectricalGrid grid, Vertex v) {
        if (v.device == null) {
            v.device = new RailJointDevice(levelGrid.spareId(BlockPos.containing(v.at)));
            grid.addDevice(v.device);
            joints.add(v.device);
        }
    }

    /** Lays one wire from the joint {@code start} by way of {@code first} to the next joint. */
    private void run(ElectricalGrid grid, Vertex start, Rail first) {
        if (first.laid) {
            return;
        }
        List<Rail> way = new ArrayList<>();
        List<Vertex> by = new ArrayList<>();
        Vertex at = start;
        Rail r = first;
        double length = 0;
        while (true) {
            r.laid = true;
            way.add(r);
            by.add(at);
            length += r.to - r.from;
            at = r.other(at);
            if (at == start) {
                // round to where it began: a wire can't end where it starts, so it is parted half way
                split(grid, way, by, length);
                return;
            }
            if (at.device != null) {
                string(grid, way, by, at, length);
                return;
            }
            r = at.rails.get(0) == r ? at.rails.get(1) : at.rails.get(0);
        }
    }

    private void split(ElectricalGrid grid, List<Rail> way, List<Vertex> by, double length) {
        int half = way.size() / 2;
        Vertex mid = by.get(half);
        joint(grid, mid);
        double first = 0;
        for (int i = 0; i < half; i++) {
            first += way.get(i).to - way.get(i).from;
        }
        string(grid, way.subList(0, half), by.subList(0, half), mid, first);
        string(grid, way.subList(half, way.size()), by.subList(half, by.size()), by.get(0), length - first);
    }

    private void string(ElectricalGrid grid, List<Rail> way, List<Vertex> by, Vertex end, double length) {
        Connection c = grid.connect(new Terminal(by.get(0).device.id(), 0), new Terminal(end.device.id(), 0),
            Wire.Gauge.RAILS, Math.max(0.05, length));
        rails.add(c);
        double at = 0;
        for (int i = 0; i < way.size(); i++) {
            Rail r = way.get(i);
            double l = r.to - r.from;
            boolean backwards = by.get(i) == r.b;
            pieces.computeIfAbsent(key(r.edge.a.getNetId(), r.edge.b.getNetId()), k -> new ArrayList<>())
                .add(new Piece(r.from, r.to, c, backwards ? at + l : at, backwards));
            at += l;
        }
        for (Rail r : way) {
            pieces.get(key(r.edge.a.getNetId(), r.edge.b.getNetId())).sort(java.util.Comparator.comparingDouble(Piece::from));
        }
    }

    /** The point of an edge that is nearest {@code p}, seen from above: how far along it, and the distance squared; null if out of reach. */
    @Nullable
    private static double[] nearest(Edge e, Vec3 p) {
        Vec3 a = e.a.getLocation().getLocation(), b = e.b.getLocation().getLocation();
        double slack = REACH + (e.edge.isTurn() ? e.length : 0);
        if (p.x < Math.min(a.x, b.x) - slack || p.x > Math.max(a.x, b.x) + slack || p.z < Math.min(a.z, b.z) - slack
            || p.z > Math.max(a.z, b.z) + slack || e.length < 1e-3) {
            return null;
        }
        int n = e.edge.isTurn() ? Math.max(4, (int) Math.ceil(e.length)) : 1;
        double[] best = null;
        Vec3 from = n == 1 ? a : e.edge.getPosition(e.graph, 0);
        for (int i = 1; i <= n; i++) {
            Vec3 to = n == 1 ? b : e.edge.getPosition(e.graph, (double) i / n);
            double dx = to.x - from.x, dz = to.z - from.z, l2 = dx * dx + dz * dz;
            double t = l2 < 1e-9 ? 0 : Math.max(0, Math.min(1, ((p.x - from.x) * dx + (p.z - from.z) * dz) / l2));
            Vec3 at = from.lerp(to, t);
            double d = (at.x - p.x) * (at.x - p.x) + (at.z - p.z) * (at.z - p.z);
            if (Math.abs(at.y - p.y) <= REACH_UP && d < REACH * REACH && (best == null || d < best[1])) {
                best = new double[] {(i - 1 + t) / n * e.length, d};
            }
            from = to;
        }
        return best;
    }

    /** How a bond placed at {@code pos} would find its track: the way to it, or null when there is none in reach. */
    @Nullable
    public static Vec3 towardsTrack(net.minecraft.world.level.Level level, BlockPos pos) {
        Vec3 p = Vec3.atBottomCenterOf(pos), way = null;
        double nearest = REACH * REACH;
        for (TrackGraph g : Create.RAILWAYS.sided(level).trackNetworks.values()) {
            for (TrackNodeLocation l : g.getNodes()) {
                if (!level.dimension().equals(l.getDimension())) {
                    continue;
                }
                TrackNode a = g.locateNode(l);
                for (Map.Entry<TrackNode, TrackEdge> t : g.getConnectionsFrom(a).entrySet()) {
                    if (a.getNetId() < t.getKey().getNetId() && !t.getValue().isInterDimensional()) {
                        Edge e = new Edge(g, a, t.getKey(), t.getValue(), t.getValue().getLength());
                        double[] d = nearest(e, p);
                        if (d != null && d[1] < nearest) {
                            nearest = d[1];
                            way = e.edge.getPosition(g, d[0] / e.length).subtract(p);
                        }
                    }
                }
            }
        }
        return way;
    }
}
