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
package io.github.bernasdzn.voltaic.solver.telecontrol;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;

/**
 * Draws a network as electricians do: one line for each circuit, sources at the top, what they feed underneath, a bar where more
 * than two things meet. It is given what stands in which net and works out where everything goes; the same things always give the
 * same drawing, so that everybody who has the list has the picture.
 *
 * <p>The net that most things hang on becomes the main bar. What only feeds it is drawn above it, what only takes from it below,
 * and a part with machines and customers of its own beside it. Ways that close a ring find their own path round the rest.
 */
public final class SingleLine {
    public enum Role {
        SOURCE, STORE, LOAD,
        /** Between two nets. */
        THROUGH,
        /** In no net: it stands by itself underneath. */
        LOOSE
    }

    /** One thing: {@code a} and {@code b} are the nets it is in, any numbers from 0 up, or -1; b only counts for one between two. */
    public record Item(Role role, int a, int b) {}

    /**
     * Where an item is drawn: the middle of its symbol. {@code flat}: its line goes through from left to right, and not from the top
     * down. Its lettering goes to the right of it, or underneath if it is flat.
     */
    public record Place(int item, int x, int y, boolean flat) {}

    /** The line from an item (its end {@code a} if {@code end} is 0, else {@code b}) to its net: x and y in turn. */
    public record Way(int item, int end, int net, int[] points) {}

    /** A bar where several ways of a net meet. */
    public record Bar(int net, int x0, int x1, int y) {}

    /** A way that leads to nothing that is known: a district. The point is where its line ends. */
    public record End(int item, int net, int x, int y) {}

    /** The room for one item, and the half of a symbol. */
    public static final int WIDE = 84, HIGH = 60, HALF = 7;
    /** Where in that its symbol and line are. */
    public static final int LINE = 14;
    private static final int GRID = 4;

    private final List<Item> items;
    private final List<Place> places = new ArrayList<>();
    private final List<Way> ways = new ArrayList<>();
    private final List<Bar> bars = new ArrayList<>();
    private final List<End> ends = new ArrayList<>();
    private int width, height;

    public List<Item> items() {
        return items;
    }

    public List<Place> places() {
        return places;
    }

    public List<Way> ways() {
        return ways;
    }

    public List<Bar> bars() {
        return bars;
    }

    public List<End> ends() {
        return ends;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** The item whose symbol or lettering is at a point, or -1. */
    public int at(double x, double y) {
        for (Place p : places) {
            double dx = x - p.x, dy = y - p.y;
            if (p.flat ? Math.abs(dx) < WIDE / 2.0 - 4 && dy > -12 && dy < 40 : dx > -12 && dx < WIDE - LINE - 4 && Math.abs(dy) < 22) {
                return p.item;
            }
        }
        return -1;
    }

    // ---- working it out -------------------------------------------------------------------

    private static final class Net {
        final int id;
        final List<Integer> single = new ArrayList<>(), through = new ArrayList<>();
        /** Ways that are not in the tree and begin here. */
        final List<Integer> strays = new ArrayList<>();
        final List<Branch> children = new ArrayList<>();
        /** The items that lead to the net above it in the tree. */
        final List<Integer> feeds = new ArrayList<>();
        boolean seen;
        int sources, stores, loads;
        /** The columns it takes, first column, and its row. */
        int wide, column, row;
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE;

        Net(int id) {
            this.id = id;
        }

        int meets() {
            return single.size() + through.size();
        }

        int y() {
            return row * HIGH;
        }

        void reach(int x) {
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x);
        }
    }

    private enum Side { UP, DOWN, BESIDE }

    private record Branch(Net net, Side side) {}

    private final Map<Integer, Net> nets = new TreeMap<>();
    /** Of the part being drawn: lines still to be routed, once everything else has its place. */
    private final List<Integer> stray = new ArrayList<>();
    private final Map<Integer, Integer> strayFrom = new TreeMap<>();

    public SingleLine(List<Item> items) {
        this.items = List.copyOf(items);
        List<Integer> loose = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            boolean through = it.role == Role.THROUGH;
            if (it.role == Role.LOOSE || it.a < 0 && (!through || it.b < 0) || through && it.a == it.b) {
                loose.add(i);
            } else if (through) {
                // an end that leads nowhere is a net of its own
                net(end(i, 0)).through.add(i);
                net(end(i, 1)).through.add(i);
            } else {
                net(it.a).single.add(i);
            }
        }
        List<Part> parts = new ArrayList<>();
        while (true) {
            Net root = nets.values().stream().filter(n -> !n.seen).max(Comparator.comparingInt(Net::meets)
                .thenComparing(n -> has(n, Role.SOURCE)).thenComparing(n -> -n.id)).orElse(null);
            if (root == null) {
                break;
            }
            parts.add(draw(root));
        }
        arrange(parts, loose);
    }

    private Net net(int id) {
        return nets.computeIfAbsent(id, Net::new);
    }

    /** The net at one end of an item; one that leads nowhere gets a net that nothing else can have. */
    private int end(int item, int end) {
        int n = end == 0 ? items.get(item).a : items.get(item).b;
        return n >= 0 ? n : 1_000_000 + 2 * item + end;
    }

    private Net other(int item, Net n) {
        return nets.get(end(item, 0) == n.id ? end(item, 1) : end(item, 0));
    }

    private boolean has(Net n, Role role) {
        return n.single.stream().anyMatch(i -> items.get(i).role == role);
    }

    /** One connected part of the network, drawn from (0, 0) on. */
    private static final class Part {
        final List<Place> places = new ArrayList<>();
        final List<Way> ways = new ArrayList<>();
        final List<Bar> bars = new ArrayList<>();
        final List<End> ends = new ArrayList<>();
        int width, height;
    }

    private Part draw(Net root) {
        // the tree: everything as near to the main bar as it can be
        Deque<Net> next = new ArrayDeque<>(List.of(root));
        List<Net> order = new ArrayList<>();
        Set<Integer> used = new HashSet<>();
        root.seen = true;
        Map<Net, Net> parents = new java.util.HashMap<>();
        while (!next.isEmpty()) {
            Net n = next.remove();
            order.add(n);
            for (int i : n.through) {
                Net o = other(i, n);
                if (!o.seen) {
                    o.seen = true;
                    parents.put(o, n);
                    o.feeds.add(i);
                    used.add(i);
                    next.add(o);
                } else if (parents.get(o) == n && !used.contains(i)) {
                    o.feeds.add(i); // a second way beside the first
                    used.add(i);
                }
            }
        }
        for (Net n : order) {
            for (int i : n.through) {
                if (used.add(i)) {
                    n.strays.add(i);
                }
            }
        }
        for (int k = order.size() - 1; k >= 0; k--) {
            Net n = order.get(k);
            n.sources += (int) n.single.stream().filter(i -> items.get(i).role == Role.SOURCE).count();
            n.stores += (int) n.single.stream().filter(i -> items.get(i).role == Role.STORE).count();
            n.loads += (int) n.single.stream().filter(i -> items.get(i).role == Role.LOAD).count() + (n.meets() == 1 && n.single.isEmpty() ? 1 : 0);
            Net p = parents.get(n);
            if (p != null) {
                p.sources += n.sources;
                p.stores += n.stores;
                p.loads += n.loads;
            }
        }
        for (Net n : order) {
            Net p = parents.get(n);
            if (p != null) {
                Side side = n.sources > 0 && n.loads > 0 && n.feeds.size() == 1 ? Side.BESIDE
                    : n.loads == 0 && (n.sources > 0 || n.stores > 0) ? Side.UP : Side.DOWN;
                p.children.add(new Branch(n, side));
            }
        }
        Part part = new Part();
        stray.clear();
        strayFrom.clear();
        beside(part, root, 0);
        route(part);
        bounds(part);
        return part;
    }

    /** Draws a main bar with all above and below it from a column on, then those beside it. Returns the first free column. */
    private int beside(Part part, Net n, int column) {
        n.row = 0;
        List<Integer> above = new ArrayList<>(), below = new ArrayList<>();
        n.single.forEach(i -> (items.get(i).role == Role.SOURCE ? above : below).add(i));
        List<Net> up = side(n, Side.UP), down = side(n, Side.DOWN);
        int upper = above.size() + up.stream().mapToInt(u -> measure(u)).sum();
        int lower = below.size() + n.strays.size() + down.stream().mapToInt(d -> measure(d)).sum();
        int wide = Math.max(1, Math.max(upper, lower));
        n.column = column;
        n.wide = wide;
        row(part, n, column + (wide - upper) / 2, above, List.of(), up, -1);
        row(part, n, column + (wide - lower) / 2, below, n.strays, down, 1);
        int free = column + wide;
        boolean first = true;
        for (Net b : side(n, Side.BESIDE)) {
            int tie = b.feeds.get(0);
            if (first) {
                // the bars look at each other over a gap, and the way between them goes straight across
                int from = free;
                free = beside(part, b, free + 1);
                int x = from * WIDE + WIDE / 2;
                n.reach(x - WIDE / 2 + 4);
                b.reach(x + WIDE / 2 - 4);
                part.places.add(new Place(tie, x, 0, true));
                boolean aLeft = end(tie, 0) == n.id;
                part.ways.add(new Way(tie, aLeft ? 0 : 1, n.id, new int[] {x - HALF, 0, x - WIDE / 2 + 4, 0}));
                part.ways.add(new Way(tie, aLeft ? 1 : 0, b.id, new int[] {x + HALF, 0, x + WIDE / 2 - 4, 0}));
                first = false;
            } else {
                b.strays.add(tie);
                free = beside(part, b, free);
            }
        }
        return free;
    }

    private static List<Net> side(Net n, Side side) {
        return n.children.stream().filter(b -> b.side == side).map(Branch::net).toList();
    }

    /** The columns that a net away from the main bar takes, with all behind it. */
    private int measure(Net n) {
        n.wide = Math.max(n.feeds.size(), n.single.size() + n.strays.size() + n.children.stream().mapToInt(b -> measure(b.net)).sum());
        return n.wide;
    }

    private static int line(int column) {
        return column * WIDE + LINE;
    }

    /** What hangs under a bar ({@code way} 1) or stands on it (-1), from a column on. */
    private void row(Part part, Net n, int column, List<Integer> single, List<Integer> strays, List<Net> children, int way) {
        int y = n.y();
        for (int i : single) {
            int x = line(column++);
            n.reach(x);
            part.places.add(new Place(i, x, y + way * HIGH / 2, false));
            part.ways.add(new Way(i, 0, n.id, new int[] {x, y + way * (HIGH / 2 - HALF), x, y}));
        }
        for (Net c : children) {
            c.row = n.row + way;
            c.column = column;
            int from = column + (c.wide - c.feeds.size()) / 2;
            for (int k = 0; k < c.feeds.size(); k++) {
                int i = c.feeds.get(k), x = line(from + k);
                n.reach(x);
                c.reach(x);
                part.places.add(new Place(i, x, y + way * HIGH / 2, false));
                int near = end(i, 0) == n.id ? 0 : 1;
                part.ways.add(new Way(i, near, n.id, new int[] {x, y + way * (HIGH / 2 - HALF), x, y}));
                boolean leads = c.meets() > 1 || !c.single.isEmpty();
                int to = leads ? c.y() : y + way * (HIGH - 6);
                part.ways.add(new Way(i, 1 - near, c.id, new int[] {x, y + way * (HIGH / 2 + HALF), x, to}));
                if (!leads) {
                    part.ends.add(new End(i, c.id, x, to));
                }
            }
            int own = c.single.size() + c.strays.size() + c.children.stream().mapToInt(b -> b.net.wide).sum();
            row(part, c, column + (c.wide - own) / 2, c.single, c.strays, c.children.stream().map(Branch::net).toList(), way);
            column += c.wide;
        }
        for (int i : strays) {
            int x = line(column++);
            n.reach(x);
            part.places.add(new Place(i, x, y + way * HIGH / 2, false));
            int near = end(i, 0) == n.id ? 0 : 1;
            part.ways.add(new Way(i, near, n.id, new int[] {x, y + way * (HIGH / 2 - HALF), x, y}));
            stray.add(i);
            strayFrom.put(i, near);
            Net far = nets.get(end(i, 1 - near));
            if (far.x0 > far.x1) {
                far.reach(line(far.column)); // (its bar is there, whatever else is)
            }
        }
    }

    // ---- ways round the rest -----------------------------------------------------------------

    /** Finds a path for each way that closes a ring: short, with few bends, over other lines only straight across. */
    private void route(Part part) {
        Set<Integer> reached = new HashSet<>();
        stray.forEach(i -> reached.add(end(i, 1 - strayFrom.get(i))));
        for (Net n : partNets(part)) {
            if (n.meets() > 2 || n.x1 > n.x0 || reached.contains(n.id)) {
                part.bars.add(new Bar(n.id, n.x0 - 6, n.x1 + 6, n.y()));
            }
        }
        if (stray.isEmpty()) {
            return;
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (Place p : part.places) {
            minX = Math.min(minX, p.x - LINE);
            maxX = Math.max(maxX, p.x + WIDE);
            minY = Math.min(minY, p.y - HIGH);
            maxY = Math.max(maxY, p.y + HIGH);
        }
        int ox = Math.floorDiv(minX, GRID) - 3, oy = Math.floorDiv(minY, GRID) - 3;
        int w = Math.floorDiv(maxX, GRID) + 4 - ox, h = Math.floorDiv(maxY, GRID) + 4 - oy;
        // bits: 1 a symbol or lettering, 2 a line across, 4 a line up and down
        byte[] map = new byte[w * h];
        for (Place p : part.places) {
            int x0 = p.flat ? p.x - WIDE / 2 + 6 : p.x - 9, x1 = p.flat ? p.x + WIDE / 2 - 6 : p.x + WIDE - LINE - 8;
            int y0 = p.flat ? p.y - 9 : p.y - 18, y1 = p.flat ? p.y + 38 : p.y + 18;
            for (int y = Math.floorDiv(y0, GRID); y <= Math.floorDiv(y1, GRID); y++) {
                for (int x = Math.floorDiv(x0, GRID); x <= Math.floorDiv(x1, GRID); x++) {
                    map[(y - oy) * w + x - ox] |= 1;
                }
            }
        }
        part.ways.forEach(way -> mark(map, w, ox, oy, way.points));
        part.bars.forEach(b -> mark(map, w, ox, oy, new int[] {b.x0, b.y, b.x1, b.y}));
        for (int i : stray) {
            int near = strayFrom.get(i);
            Net to = nets.get(end(i, 1 - near));
            Place p = part.places.stream().filter(q -> q.item == i).findFirst().orElseThrow();
            int way = part.ways.stream().filter(q -> q.item == i).findFirst().orElseThrow().points[3] < p.y ? 1 : -1;
            int sx = Math.floorDiv(p.x, GRID) - ox, sy = Math.floorDiv(p.y + way * 20, GRID) - oy;
            int gy = Math.floorDiv(to.y(), GRID) - oy, g0 = Math.floorDiv(to.x0 - 6, GRID) - ox, g1 = Math.floorDiv(to.x1 + 6, GRID) - ox;
            int[] path = path(map, w, h, sx, sy, way, g0, g1, gy);
            int[] points = new int[path.length + 2];
            points[0] = p.x;
            points[1] = p.y + way * HALF;
            for (int k = 0; k < path.length; k += 2) {
                points[k + 2] = (path[k] + ox) * GRID;
                points[k + 3] = (path[k + 1] + oy) * GRID;
            }
            // the grid is coarser than where symbols stand
            for (int k = 2; k < points.length && points[k] == (sx + ox) * GRID; k += 2) {
                points[k] = p.x;
            }
            points[points.length - 1] = to.y();
            part.ways.add(new Way(i, 1 - near, to.id, points));
            mark(map, w, ox, oy, points);
        }
    }

    private List<Net> partNets(Part part) {
        Set<Net> in = new java.util.LinkedHashSet<>();
        part.ways.forEach(w -> in.add(nets.get(w.net)));
        for (int i : stray) {
            in.add(nets.get(end(i, 1 - strayFrom.get(i))));
        }
        return List.copyOf(in);
    }

    private static void mark(byte[] map, int w, int ox, int oy, int[] points) {
        for (int k = 0; k + 3 < points.length; k += 2) {
            int x0 = Math.floorDiv(points[k], GRID) - ox, y0 = Math.floorDiv(points[k + 1], GRID) - oy;
            int x1 = Math.floorDiv(points[k + 2], GRID) - ox, y1 = Math.floorDiv(points[k + 3], GRID) - oy;
            byte bit = (byte) (y0 == y1 ? 2 : 4);
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    int at = y * w + x;
                    if (at >= 0 && at < map.length) {
                        map[at] |= bit;
                    }
                }
            }
        }
    }

    /** The corners of the cheapest path from a point, going on up or down, to a bar, reached from above or below. */
    private static int[] path(byte[] map, int w, int h, int sx, int sy, int way, int g0, int g1, int gy) {
        int[] dx = {1, -1, 0, 0}, dy = {0, 0, 1, -1};
        int[] cost = new int[w * h * 4], from = new int[w * h * 4];
        Arrays.fill(cost, Integer.MAX_VALUE);
        PriorityQueue<long[]> open = new PriorityQueue<>(Comparator.comparingLong((long[] a) -> a[0]).thenComparingLong(a -> a[1]));
        int start = (sy * w + sx) * 4 + (way > 0 ? 2 : 3), found = -1;
        cost[start] = 0;
        from[start] = -1;
        open.add(new long[] {0, start});
        while (!open.isEmpty()) {
            long[] top = open.poll();
            int at = (int) top[1], d = at & 3, x = (at >> 2) % w, y = (at >> 2) / w;
            if (top[0] > cost[at]) {
                continue;
            }
            if (y == gy && x >= g0 && x <= g1 && d >= 2) {
                found = at;
                break;
            }
            for (int e = 0; e < 4; e++) {
                int nx = x + dx[e], ny = y + dy[e];
                if ((d ^ 1) == e || nx < 0 || ny < 0 || nx >= w || ny >= h) {
                    continue;
                }
                byte there = map[ny * w + nx];
                boolean goal = ny == gy && nx >= g0 && nx <= g1 && e >= 2;
                int c = 1 + (d != e ? 12 : 0);
                if (!goal) {
                    c += (there & 1) != 0 ? 400 : 0;                          // through a symbol: only if there is no way at all
                    c += (there & (e < 2 ? 2 : 4)) != 0 ? 150 : 0;             // along another line
                    c += (there & (e < 2 ? 4 : 2)) != 0 ? 6 : 0;               // across one
                    c += near(map, w, h, nx, ny, e) ? 3 : 0;
                }
                int to = (ny * w + nx) * 4 + e, sum = cost[at] + c;
                if (sum < cost[to]) {
                    cost[to] = sum;
                    from[to] = at;
                    open.add(new long[] {sum, to});
                }
            }
        }
        List<int[]> corners = new ArrayList<>();
        int last = -1;
        for (int at = found; at >= 0; at = from[at]) {
            if ((at & 3) != last || from[at] < 0) {
                corners.add(0, new int[] {(at >> 2) % w, (at >> 2) / w});
            }
            last = at & 3;
        }
        // each corner is the last point of a stretch: the first is where the path begins
        int[] out = new int[corners.size() * 2];
        for (int k = 0; k < corners.size(); k++) {
            out[2 * k] = corners.get(k)[0];
            out[2 * k + 1] = corners.get(k)[1];
        }
        return out;
    }

    /** Whether a line the same way runs right beside. */
    private static boolean near(byte[] map, int w, int h, int x, int y, int e) {
        int bit = e < 2 ? 2 : 4;
        for (int s = -1; s <= 1; s += 2) {
            int nx = e < 2 ? x : x + s, ny = e < 2 ? y + s : y;
            if (nx >= 0 && ny >= 0 && nx < w && ny < h && (map[ny * w + nx] & (bit | 1)) != 0) {
                return true;
            }
        }
        return false;
    }

    // ---- the whole sheet ----------------------------------------------------------------------

    private static void bounds(Part part) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (Place p : part.places) {
            minX = Math.min(minX, p.flat ? p.x - WIDE / 2 : p.x - LINE);
            maxX = Math.max(maxX, p.flat ? p.x + WIDE / 2 : p.x + WIDE - LINE);
            minY = Math.min(minY, p.y - (p.flat ? 14 : 24));
            maxY = Math.max(maxY, p.y + (p.flat ? 40 : 24));
        }
        for (Way w : part.ways) {
            for (int k = 0; k < w.points.length; k += 2) {
                minX = Math.min(minX, w.points[k] - 6);
                maxX = Math.max(maxX, w.points[k] + 6);
                minY = Math.min(minY, w.points[k + 1] - 6);
                maxY = Math.max(maxY, w.points[k + 1] + 6);
            }
        }
        shift(part, -minX, -minY);
        part.width = maxX - minX;
        part.height = maxY - minY;
    }

    private static void shift(Part part, int dx, int dy) {
        part.places.replaceAll(p -> new Place(p.item, p.x + dx, p.y + dy, p.flat));
        part.bars.replaceAll(b -> new Bar(b.net, b.x0 + dx, b.x1 + dx, b.y + dy));
        part.ends.replaceAll(e -> new End(e.item, e.net, e.x + dx, e.y + dy));
        part.ways.replaceAll(w -> {
            int[] p = w.points.clone();
            for (int k = 0; k < p.length; k += 2) {
                p[k] += dx;
                p[k + 1] += dy;
            }
            return new Way(w.item, w.end, w.net, p);
        });
    }

    /** Puts the parts beside and under each other on a sheet about as wide as a board is, the loose items underneath. */
    private void arrange(List<Part> parts, List<Integer> loose) {
        int gap = 16;
        double area = 0;
        int widest = 0;
        for (Part p : parts) {
            area += (double) (p.width + gap) * (p.height + gap);
            widest = Math.max(widest, p.width);
        }
        int limit = Math.max(widest, (int) Math.sqrt(area * 2));
        int x = 0, y = 0, high = 0;
        for (Part p : parts) {
            if (x > 0 && x + p.width > limit) {
                x = 0;
                y += high + gap;
                high = 0;
            }
            shift(p, x, y);
            places.addAll(p.places);
            ways.addAll(p.ways);
            bars.addAll(p.bars);
            ends.addAll(p.ends);
            x += p.width + gap;
            high = Math.max(high, p.height);
            width = Math.max(width, x - gap);
            height = y + high;
        }
        if (!loose.isEmpty()) {
            int across = Math.max(1, Math.max(Math.max(width, limit) / WIDE, Math.min(loose.size(), 4)));
            int top = height == 0 ? 0 : height + 6;
            for (int k = 0; k < loose.size(); k++) {
                places.add(new Place(loose.get(k), k % across * WIDE + LINE, top + k / across * 48 + 24, false));
            }
            width = Math.max(width, Math.min(across, loose.size()) * WIDE);
            height = top + (loose.size() + across - 1) / across * 48;
        }
    }
}
