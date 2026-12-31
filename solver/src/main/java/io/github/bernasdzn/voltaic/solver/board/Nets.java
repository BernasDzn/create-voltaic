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

import java.util.Arrays;
import java.util.List;

/**
 * What a design's copper joins: its points sorted into nets, by a union-find over the points of every layer. Traces join points on their
 * own layer; anything through the board (leads, pins, vias) joins every layer at its point, and a jumper joins its two ends.
 */
final class Nets {
    /** Net of each point of each layer, layer by layer; -1 where there is nothing. */
    final int[] ofPoint;
    final int count;
    private final int[] parent;
    private final boolean[] used;

    Nets(BoardDesign d) {
        int w = d.size(), plane = w * w, layers = d.layers();
        parent = new int[plane * layers];
        used = new boolean[parent.length];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        // a plane (an inner layer poured solid) joins the holes tied to it, and passes every
        // other hole in a clearance ring: those points of the plane are not copper
        boolean[] tied = new boolean[parent.length];
        boolean[] hole = Board.holes(d);
        for (BoardDesign.Part p : d.parts()) {
            int[][] t = p.terminals();
            if (p.kind().isTrace()) {
                int base = p.layer() * plane;
                for (int[] pt : t) {
                    used[base + pt[1] * w + pt[0]] = true;
                }
                union(base + t[0][1] * w + t[0][0], base + t[1][1] * w + t[1][0]);
                continue;
            }
            for (int[] pt : t) {
                throughHole(d, plane, pt[1] * w + pt[0]);
            }
            if (p.kind() == BoardDesign.Kind.TIE && d.isPlane(p.layer())) {
                int at = p.y() * w + p.x();
                tied[p.layer() * plane + at] = true;
                used[p.layer() * plane + at] = true;
                union(at, p.layer() * plane + at);
            }
            if (p.kind() == BoardDesign.Kind.JUMPER) {
                union(t[0][1] * w + t[0][0], t[1][1] * w + t[1][0]);
            }
        }
        for (BoardDesign.Pin pin : d.pins()) {
            throughHole(d, plane, pin.y() * w + pin.x());
        }
        for (int l = 0; l < layers; l++) {
            if (!d.isPlane(l)) {
                continue;
            }
            int first = -1;
            for (int i = 0; i < plane; i++) {
                if (tied[l * plane + i]) {
                    first = l * plane + i;
                    break;
                }
            }
            if (first < 0) {
                continue; // a plane tied to nothing is copper on no net
            }
            for (int i = 0; i < plane; i++) {
                int k = l * plane + i;
                if (tied[k] || !hole[i]) {
                    used[k] = true;
                    union(first, k);
                }
            }
        }
        if (d.isDie()) {
            feedBlocks(d, w);
        }
        int[] netOfRoot = new int[parent.length];
        ofPoint = new int[parent.length];
        Arrays.fill(netOfRoot, -1);
        Arrays.fill(ofPoint, -1);
        int nets = 0;
        for (int i = 0; i < parent.length; i++) {
            if (used[i]) {
                int r = find(i);
                if (netOfRoot[r] < 0) {
                    netOfRoot[r] = nets++;
                }
                ofPoint[i] = netOfRoot[r];
            }
        }
        count = nets;
    }

    /**
     * On a chip the supply runs under everything. Cells are on it without a word; a whole chip's circuit set down as a block of
     * another is too, by its VCC and GND leads, unless something is drawn to them.
     */
    private void feedBlocks(BoardDesign d, int w) {
        int[] rail = {-1, -1};
        for (BoardDesign.Pin pin : d.pins()) {
            int k = pin.kind() == BoardDesign.PinKind.VCC ? 0 : pin.kind() == BoardDesign.PinKind.GND ? 1 : -1;
            if (k >= 0 && rail[k] < 0) {
                rail[k] = pin.y() * w + pin.x();
            }
        }
        int[] size = new int[parent.length];
        for (int i = 0; i < w * w; i++) {
            size[find(i)] += used[i] ? 1 : 0;
        }
        for (int i = w * w; i < parent.length; i++) {
            size[find(i)] += used[i] && find(i) != find(i % (w * w)) ? 1 : 0;
        }
        for (BoardDesign.Part p : d.parts()) {
            if (!p.kind().isIntegrated()) {
                continue;
            }
            List<String> names = Arrays.asList(p.leadNames());
            int[][] t = p.terminals();
            for (int k = 0; k < 2; k++) {
                int lead = names.indexOf(k == 0 ? "VCC" : "GND");
                if (lead < 0 && k == 0) {
                    lead = names.indexOf("V+");
                }
                if (lead < 0 || rail[k] < 0) {
                    continue;
                }
                int at = t[lead][1] * w + t[lead][0];
                if (size[find(at)] == 1) {
                    union(at, rail[k]);
                }
            }
        }
    }

    /** A hole at {@code point}: it joins every signal layer there (a plane only where it is tied). */
    private void throughHole(BoardDesign d, int plane, int point) {
        for (int l = 0; l < d.layers(); l++) {
            if (d.isPlane(l)) {
                continue;
            }
            used[l * plane + point] = true;
            if (l > 0) {
                union(point, l * plane + point);
            }
        }
    }

    private int find(int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private void union(int a, int b) {
        parent[find(a)] = find(b);
    }
}
