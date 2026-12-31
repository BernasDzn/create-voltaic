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
package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Draws a chip's sheet from parts, pads and what is to be joined: a router lays the metal, giving way to and fro until no two
 * nets want the same point (as PathFinder does).
 */
final class SheetMaker {
    final BoardDesign sheet;
    private final Map<String, Part> parts = new HashMap<>();
    private final Map<String, int[]> pads = new HashMap<>();
    private final Map<String, String> netOf = new LinkedHashMap<>();
    private final int w;

    SheetMaker(String name) {
        this(BoardDesign.forChip(), name);
    }

    SheetMaker(BoardDesign d, String name) {
        sheet = d;
        sheet.setName(name);
        w = d.size();
    }

    SheetMaker part(String id, Kind kind, int x, int y) {
        return part(id, new Part(kind, x, y, 0, sheet.defaultValue(kind)));
    }

    SheetMaker part(String id, Part p) {
        if (!sheet.holds(p)) {
            throw new IllegalArgumentException(id + " is off the sheet");
        }
        sheet.addPart(p);
        parts.put(id, p);
        return this;
    }

    SheetMaker pad(PinKind kind, String name, int x, int y) {
        int index = 1;
        for (Pin p : sheet.pins()) {
            index += p.kind() == kind ? 1 : 0;
        }
        if (sheet.addPin(new Pin(kind, index, x, y, 0, name)) == null) {
            throw new IllegalArgumentException("no room for pad " + name);
        }
        pads.put(name, new int[] {x, y});
        return this;
    }

    /** Joins what has these names: a pad's, or a part's and its lead's ("ff.CLK"). */
    SheetMaker join(String... ends) {
        String net = null;
        for (String e : ends) {
            net = netOf.getOrDefault(e, net);
        }
        if (net == null) {
            net = ends[0];
        }
        for (String e : ends) {
            String was = netOf.get(e), now = net;
            if (was != null && !was.equals(net)) {
                netOf.replaceAll((k, v) -> v.equals(was) ? now : v);
            }
            netOf.put(e, net);
        }
        return this;
    }

    private int point(String end) {
        int[] at = pads.get(end);
        if (at == null) {
            int dot = end.indexOf('.');
            Part p = parts.get(end.substring(0, dot));
            int lead = Arrays.asList(p.leadNames()).indexOf(end.substring(dot + 1));
            at = p.terminals()[lead < 0 ? Integer.parseInt(end.substring(dot + 1)) - 1 : lead];
        }
        return at[1] * w + at[0];
    }

    BoardDesign route() {
        int n = w * w, layers = 2;
        int[] owner = new int[n];
        Arrays.fill(owner, -1);
        for (Part p : parts.values()) {
            for (int[] t : p.terminals()) {
                owner[t[1] * w + t[0]] = -2;
            }
        }
        for (int[] p : pads.values()) {
            owner[p[1] * w + p[0]] = -2;
        }
        Map<String, List<Integer>> nets = new LinkedHashMap<>();
        netOf.forEach((end, net) -> nets.computeIfAbsent(net, k -> new ArrayList<>()).add(point(end)));
        List<List<Integer>> ends = new ArrayList<>(nets.values());
        for (int i = 0; i < ends.size(); i++) {
            for (int p : ends.get(i)) {
                if (owner[p] >= 0 && owner[p] != i) {
                    throw new IllegalArgumentException("two nets at one point");
                }
                owner[p] = i;
            }
        }
        // by net: the points it is on (layer * n + point), each with where it came from there
        List<Map<Integer, Integer>> trees = new ArrayList<>();
        int[] use = new int[layers * n];
        double[] history = new double[layers * n];
        for (int i = 0; i < ends.size(); i++) {
            trees.add(Map.of());
        }
        for (int round = 0; round < 400; round++) {
            for (int i = 0; i < ends.size(); i++) {
                for (int p : trees.get(i).keySet()) {
                    use[p]--;
                }
                Map<Integer, Integer> tree = grow(ends.get(i), i, owner, use, history, 0.5 * (round + 1));
                trees.set(i, tree);
                for (int p : tree.keySet()) {
                    use[p]++;
                }
            }
            boolean clash = false;
            for (int p = 0; p < use.length; p++) {
                if (use[p] > 1) {
                    clash = true;
                    history[p] += 1;
                }
            }
            if (!clash) {
                lay(trees, owner);
                return sheet;
            }
        }
        throw new IllegalStateException("no way to join it all");
    }

    private Map<Integer, Integer> grow(List<Integer> ends, int net, int[] owner, int[] use, double[] history, double press) {
        int n = w * w;
        Map<Integer, Integer> tree = new LinkedHashMap<>();
        tree.put(ends.get(0), -1);
        tree.put(n + ends.get(0), ends.get(0));
        java.util.Set<Integer> left = new java.util.HashSet<>(ends);
        left.remove(ends.get(0));
        while (!left.isEmpty()) {
            double[] cost = new double[2 * n];
            int[] from = new int[2 * n];
            Arrays.fill(cost, Double.POSITIVE_INFINITY);
            PriorityQueue<double[]> queue = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
            for (int p : tree.keySet()) {
                cost[p] = 0;
                queue.add(new double[] {0, p});
            }
            int found = -1;
            while (!queue.isEmpty()) {
                double[] q = queue.poll();
                int p = (int) q[1];
                if (q[0] > cost[p]) {
                    continue;
                }
                if (left.contains(p % n) && !tree.containsKey(p)) {
                    found = p;
                    break;
                }
                int at = p % n, layer = p / n, x = at % w, y = at / w;
                for (int d = 0; d < 5; d++) {
                    int to;
                    double c;
                    if (d < 4) {
                        int nx = x + BoardDesign.DX[d], ny = y + BoardDesign.DY[d];
                        if (nx < 0 || ny < 0 || nx >= w || ny >= w) {
                            continue;
                        }
                        to = layer * n + ny * w + nx;
                        // each layer has its own way: across below, up and down above
                        c = (BoardDesign.DX[d] != 0) == (layer == 0) ? 1 : 2.5;
                    } else {
                        to = (1 - layer) * n + at;
                        c = owner[at] == net ? 0 : 3;
                        if (use[to] > 0) {
                            c += press * use[to];
                        }
                    }
                    int o = owner[to % n];
                    if (o != -1 && o != net) {
                        continue;
                    }
                    c = (c + history[to]) * (1 + press * use[to]);
                    if (cost[p] + c < cost[to]) {
                        cost[to] = cost[p] + c;
                        from[to] = p;
                        queue.add(new double[] {cost[to], to});
                    }
                }
            }
            if (found < 0) {
                throw new IllegalStateException("walled in");
            }
            left.remove(found % n);
            for (int p = found; !tree.containsKey(p); p = from[p]) {
                tree.put(p, from[p]);
            }
            int other = found < n ? found + n : found - n;
            tree.putIfAbsent(other, found);
        }
        return tree;
    }

    private void lay(List<Map<Integer, Integer>> trees, int[] owner) {
        int n = w * w;
        java.util.Set<Integer> vias = new java.util.TreeSet<>();
        List<int[]> wires = new ArrayList<>();
        for (Map<Integer, Integer> tree : trees) {
            tree.forEach((p, q) -> {
                if (q < 0) {
                    return;
                }
                if (p % n == q % n) {
                    if (owner[p % n] < 0) {
                        vias.add(p % n);
                    }
                    return;
                }
                int a = Math.min(p, q), b = Math.max(p, q);
                wires.add(new int[] {a / n, a % n, b - a == 1 ? 0 : 1});
            });
        }
        // runs lie one after another, so that they pack
        wires.sort((a, b) -> a[0] != b[0] ? a[0] - b[0] : a[2] != b[2] ? a[2] - b[2]
            : a[2] == 0 ? a[1] - b[1] : a[1] % w != b[1] % w ? a[1] % w - b[1] % w : a[1] - b[1]);
        for (int[] t : wires) {
            int dir = -1;
            for (int d = 0; d < 4; d++) {
                if (BoardDesign.DX[d] == (t[2] == 0 ? 1 : 0) && BoardDesign.DY[d] == (t[2] == 0 ? 0 : 1)) {
                    dir = d;
                }
            }
            sheet.addPart(new Part(Kind.WIRE, t[1] % w, t[1] / w, dir, 0, t[0]));
        }
        for (int v : vias) {
            sheet.addPart(new Part(Kind.VIA, v % w, v / w, 0, 0));
        }
    }
}
