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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The copper of a board as metal: how the current at each part's leads and each pin
 * spreads along the traces, vias, jumpers and planes that join them, how hot that makes
 * each piece of copper, and when a piece melts open.
 *
 * <p>The board's circuit treats copper as ideal: each net is one node. Copper is solved
 * here, beside the circuit, as a resistor mesh per net. Every place current enters or
 * leaves a net (a lead, a pin) is a <em>port</em>; the mesh gives, once when the board is
 * built, how a unit of current at each port divides among the net's pieces of copper. As
 * the board runs, the port currents are sampled into a covariance per net, so that at
 * each {@link #update} the true RMS current in every piece follows exactly, direct and
 * alternating alike. The copper's voltage drop (milliohms) is not fed back into the
 * circuit.
 *
 * <p>Sizes are a real board's: points 2.54 mm apart, traces 0.6 mm wide, 35 µm of copper
 * (60 µm on the plated outer layers of a double-sided or 4-layer board), 1.6 mm of
 * laminate, 0.8 mm holes plated 25 µm thick, 0.6 mm wire jumpers. Each piece warms by
 * I²R (with copper's resistance rising 0.39 % a kelvin) into its own copper and the
 * laminate under it, which lose heat to the air; an outer trace's cooling is set so it
 * rises 20 K at the 2.2 A that the IPC-2221 chart gives for it, an inner trace's so it
 * carries half that. A piece that reaches copper's melting point opens for good.
 */
public final class Copper {
    /** Distance between grid points, m. */
    public static final double PITCH = 2.54e-3;
    public static final double TRACE_WIDTH = 0.6e-3;
    /** Copper foil on a single-sided board and on inner layers, m. */
    public static final double BASE_COPPER = 35e-6;
    /** Foil plus plating on the outer layers of a plated (double-sided or 4-layer) board, m. */
    public static final double PLATED_COPPER = 60e-6;
    public static final double BOARD_THICKNESS = 1.6e-3;
    public static final double HOLE_DIAMETER = 0.8e-3;
    public static final double BARREL_PLATING = 25e-6;
    public static final double JUMPER_DIAMETER = 0.6e-3;
    /** Length of each leg of a wire jumper, down into its holes, m. */
    public static final double JUMPER_LEG = 2e-3;

    /** Resistivity of copper at 20 °C, ohm m. */
    public static final double RESISTIVITY = 1.72e-8;
    /** Rise in copper's resistance per kelvin. */
    public static final double ALPHA = 0.00393;
    /** Heat capacity of copper per volume, J/(m³ K). */
    static final double COPPER_HEAT = 3.45e6;
    /** Heat capacity of the laminate per volume, J/(m³ K). */
    static final double BOARD_HEAT = 2.0e6;
    public static final double AMBIENT = 20;
    public static final double MELTING = 1085;
    /** Above this the laminate under the copper browns and smokes. */
    public static final double SCORCHING = 250;
    /** Thermal resistance to the air of an outer 0.6 mm trace one pitch long, K/W. */
    static final double TRACE_TO_AIR = 1850;
    /** An inner trace sheds its heat through the laminate on both sides: four times as hard. */
    static final double INNER_FACTOR = 4;
    /** Share of the thermal resistance between the copper and the laminate right under it. */
    static final double COPPER_SHARE = 0.3;
    /** Thermal resistance to the air of a bare wire, K m/W: a 0.6 mm jumper melts at about 15 A. */
    static final double WIRE_TO_AIR = 15.0;
    /** Port currents are sampled this often (s), whatever the board's step. */
    public static final double SAMPLE_INTERVAL = 2e-4;

    public enum Kind {
        /** A trace between two points on one layer. */
        TRACE,
        /** A via's plated barrel between two layers. */
        VIA,
        /** A wire jumper standing over the board. */
        JUMPER,
        /** A square of a copper plane between two points. Planes carry tens of amps and never burn. */
        PLANE
    }

    /** A piece of copper. */
    public static final class Segment {
        public final Kind kind;
        /** The design part it belongs to (a trace, a via or tie, a jumper), or -1 for a plane. */
        public final int part;
        /** Its layer (the upper one, for a via's barrel). */
        public final int layer;
        public final int x0;
        public final int y0;
        public final int x1;
        public final int y1;
        final int a;
        final int b;
        /** Resistance at 20 °C, ohms. */
        public final double resistance;
        final double toBoard;
        final double toAir;
        final double copperHeat;
        final double boardHeat;
        double copperTemp = AMBIENT;
        double boardTemp = AMBIENT;
        double rms;
        boolean burnt;
        /** Index of its net's mesh, and its row there, or -1 when no current can flow in it. */
        int mesh = -1;
        int row = -1;

        Segment(Kind kind, int part, int layer, int x0, int y0, int x1, int y1, int a, int b, double resistance,
                double toAir, double copperHeat, double boardHeat, double copperShare) {
            this.kind = kind;
            this.part = part;
            this.layer = layer;
            this.x0 = x0;
            this.y0 = y0;
            this.x1 = x1;
            this.y1 = y1;
            this.a = a;
            this.b = b;
            this.resistance = resistance;
            this.toBoard = toAir * copperShare;
            this.toAir = toAir * (1 - copperShare);
            this.copperHeat = copperHeat;
            this.boardHeat = boardHeat;
        }

        /** Temperature of the copper, °C. */
        public double temperature() {
            return copperTemp;
        }

        /** RMS current over the last update, A. */
        public double current() {
            return rms;
        }

        public boolean burnt() {
            return burnt;
        }

        public boolean fusible() {
            return kind != Kind.PLANE;
        }

        /** Resistance at the copper's temperature now. */
        public double hotResistance() {
            return resistance * (1 + ALPHA * (copperTemp - AMBIENT));
        }
    }

    /** One net's copper as a resistor mesh. */
    private static final class Mesh {
        final int[] ports;
        /** Per segment row: the current in it for a unit of current at each port, after taking out what doesn't balance. */
        final double[][] transfer;
        final double[] covariance;

        Mesh(int[] ports, double[][] transfer) {
            this.ports = ports;
            this.transfer = transfer;
            this.covariance = new double[ports.length * ports.length];
        }
    }

    private final List<Segment> segments;
    private final List<Mesh> meshes;
    private final int portCount;
    private double sampledTime;

    private Copper(List<Segment> segments, List<Mesh> meshes, int portCount) {
        this.segments = segments;
        this.meshes = meshes;
        this.portCount = portCount;
    }

    public List<Segment> segments() {
        return segments;
    }

    /** Number of ports {@link #accumulate} expects currents for. */
    public int portCount() {
        return portCount;
    }

    /**
     * Builds the copper of {@code board}'s design.
     *
     * @param portPoints grid point (y * WIDTH + x) of each port, where its current enters
     *                   the net through a hole
     */
    static Copper build(Board board, int[] portPoints) {
        BoardDesign d = board.design();
        int layers = d.layers();
        int w = BoardDesign.WIDTH;
        int plane = BoardDesign.WIDTH * BoardDesign.HEIGHT;
        boolean[] hole = Board.holes(d);
        // a hole with a lead or a pin in it is filled with solder: every layer it joins is
        // one node there. A via or tie is an empty barrel, a resistance between its layers
        boolean[] lead = new boolean[plane];
        for (BoardDesign.Part p : d.parts()) {
            if (p.kind().isTrace() || p.kind().isHole() || p.kind() == BoardDesign.Kind.LABEL) {
                continue;
            }
            for (int[] t : p.terminals()) {
                lead[t[1] * w + t[0]] = true;
            }
        }
        for (BoardDesign.Pin pin : d.pins()) {
            lead[pin.y() * w + pin.x()] = true;
        }
        boolean[][] tiedPlane = new boolean[layers][plane];
        int[] holePart = new int[plane];
        Arrays.fill(holePart, -1);
        for (int i = 0; i < d.parts().size(); i++) {
            BoardDesign.Part p = d.parts().get(i);
            if (p.kind().isHole()) {
                int at = p.y() * w + p.x();
                if (holePart[at] < 0) {
                    holePart[at] = i;
                }
                if (p.kind() == BoardDesign.Kind.TIE && d.isPlane(p.layer())) {
                    tiedPlane[p.layer()][at] = true;
                }
            }
        }

        // nodes: copper at each (layer, point) on a net, a lead's hole being one node
        int[] node = new int[layers * plane];
        Arrays.fill(node, -1);
        int nodes = 0;
        for (int at = 0; at < plane; at++) {
            if (!lead[at]) {
                continue;
            }
            int n = -1;
            for (int l = 0; l < layers; l++) {
                boolean joined = !d.isPlane(l) || tiedPlane[l][at];
                if (joined && board.netAt(l, at % w, at / w) >= 0) {
                    n = n < 0 ? nodes++ : n;
                    node[l * plane + at] = n;
                }
            }
        }
        for (int l = 0; l < layers; l++) {
            for (int at = 0; at < plane; at++) {
                if (node[l * plane + at] < 0 && board.netAt(l, at % w, at / w) >= 0) {
                    node[l * plane + at] = nodes++;
                }
            }
        }
        int[] netOfNode = new int[nodes];
        for (int l = 0; l < layers; l++) {
            for (int at = 0; at < plane; at++) {
                if (node[l * plane + at] >= 0) {
                    netOfNode[node[l * plane + at]] = board.netAt(l, at % w, at / w);
                }
            }
        }

        List<Segment> segs = new ArrayList<>();
        // traces and jumpers
        for (int i = 0; i < d.parts().size(); i++) {
            BoardDesign.Part p = d.parts().get(i);
            int[][] t = p.terminals();
            if (p.kind() == BoardDesign.Kind.WIRE) {
                int l = p.layer();
                int a = node[l * plane + t[0][1] * w + t[0][0]], b = node[l * plane + t[1][1] * w + t[1][0]];
                boolean outer = l == 0 || l == layers - 1;
                double thick = layers > 1 && outer ? PLATED_COPPER : BASE_COPPER;
                double r = RESISTIVITY * PITCH / (TRACE_WIDTH * thick);
                double air = TRACE_TO_AIR * (outer ? 1 : INNER_FACTOR);
                segs.add(new Segment(Kind.TRACE, i, l, t[0][0], t[0][1], t[1][0], t[1][1], a, b, r, air,
                    COPPER_HEAT * PITCH * TRACE_WIDTH * thick, BOARD_HEAT * PITCH * PITCH * BOARD_THICKNESS, COPPER_SHARE));
            } else if (p.kind() == BoardDesign.Kind.JUMPER) {
                int a = node[t[0][1] * w + t[0][0]], b = node[t[1][1] * w + t[1][0]];
                double span = Math.abs(t[1][0] - t[0][0]) + Math.abs(t[1][1] - t[0][1]);
                double len = span * PITCH + 2 * JUMPER_LEG;
                double area = Math.PI * JUMPER_DIAMETER * JUMPER_DIAMETER / 4;
                double heat = COPPER_HEAT * len * area;
                segs.add(new Segment(Kind.JUMPER, i, 0, t[0][0], t[0][1], t[1][0], t[1][1], a, b,
                    RESISTIVITY * len / area, WIRE_TO_AIR / len, heat, heat, 0.01));
            }
        }
        // the barrels of vias and ties without a lead in them, between the layers they join
        if (layers > 1) {
            for (int at = 0; at < plane; at++) {
                if (holePart[at] < 0 || lead[at]) {
                    continue;
                }
                int prev = -1;
                for (int l = 0; l < layers; l++) {
                    boolean joined = !d.isPlane(l) || tiedPlane[l][at];
                    if (!joined || node[l * plane + at] < 0) {
                        continue;
                    }
                    if (prev >= 0) {
                        double len = BOARD_THICKNESS * (l - prev) / (layers - 1);
                        double area = Math.PI * HOLE_DIAMETER * BARREL_PLATING;
                        double air = TRACE_TO_AIR * PITCH * TRACE_WIDTH / (len * Math.PI * HOLE_DIAMETER);
                        segs.add(new Segment(Kind.VIA, holePart[at], prev, at % w, at / w, at % w, at / w,
                            node[prev * plane + at], node[l * plane + at], RESISTIVITY * len / area, air,
                            COPPER_HEAT * len * area, BOARD_HEAT * len * PITCH * PITCH, COPPER_SHARE));
                    }
                    prev = l;
                }
            }
        }
        // planes: a square of copper between each pair of neighbouring points
        for (int l = 0; l < layers; l++) {
            if (!d.isPlane(l)) {
                continue;
            }
            for (int at = 0; at < plane; at++) {
                int x = at % w, y = at / w;
                int here = node[l * plane + at];
                if (here < 0) {
                    continue;
                }
                for (int dir = 0; dir < 2; dir++) {
                    int nx = x + (dir == 0 ? 1 : 0), ny = y + (dir == 1 ? 1 : 0);
                    if (!BoardDesign.inBounds(nx, ny)) {
                        continue;
                    }
                    int there = node[l * plane + ny * w + nx];
                    if (there < 0 || netOfNode[there] != netOfNode[here]) {
                        continue;
                    }
                    segs.add(new Segment(Kind.PLANE, -1, l, x, y, nx, ny, here, there,
                        RESISTIVITY / BASE_COPPER, TRACE_TO_AIR * INNER_FACTOR * TRACE_WIDTH / PITCH,
                        COPPER_HEAT * PITCH * PITCH * BASE_COPPER, BOARD_HEAT * PITCH * PITCH * BOARD_THICKNESS, COPPER_SHARE));
                }
            }
        }

        // a mesh per net with copper between two or more ports
        List<Mesh> meshes = new ArrayList<>();
        int nets = board.netCount();
        List<List<Integer>> portsOf = new ArrayList<>();
        List<List<Integer>> segsOf = new ArrayList<>();
        for (int n = 0; n < nets; n++) {
            portsOf.add(new ArrayList<>());
            segsOf.add(new ArrayList<>());
        }
        int[] portNode = new int[portPoints.length];
        for (int k = 0; k < portPoints.length; k++) {
            portNode[k] = node[portPoints[k]];
            if (portNode[k] >= 0) {
                portsOf.get(netOfNode[portNode[k]]).add(k);
            }
        }
        for (int s = 0; s < segs.size(); s++) {
            Segment g = segs.get(s);
            if (g.a >= 0 && g.b >= 0 && g.a != g.b && netOfNode[g.a] == netOfNode[g.b]) {
                segsOf.get(netOfNode[g.a]).add(s);
            }
        }
        for (int n = 0; n < nets; n++) {
            List<Integer> ports = portsOf.get(n), net = segsOf.get(n);
            if (ports.size() < 2 || net.isEmpty()) {
                continue;
            }
            // local numbering of the net's nodes
            int[] local = new int[nodes];
            Arrays.fill(local, -1);
            int count = 0;
            for (int s : net) {
                Segment g = segs.get(s);
                if (local[g.a] < 0) {
                    local[g.a] = count++;
                }
                if (local[g.b] < 0) {
                    local[g.b] = count++;
                }
            }
            for (int k : ports) {
                if (local[portNode[k]] < 0) {
                    local[portNode[k]] = count++;
                }
            }
            double[] g = new double[count * count];
            double largest = 0;
            for (int s : net) {
                Segment seg = segs.get(s);
                double c = 1 / seg.resistance;
                int a = local[seg.a], b = local[seg.b];
                g[a * count + a] += c;
                g[b * count + b] += c;
                g[a * count + b] -= c;
                g[b * count + a] -= c;
                largest = Math.max(largest, c);
            }
            // a whisker to ground on every node keeps the mesh solvable; it takes nothing
            // from currents that balance, which is all the mesh is ever fed
            for (int i = 0; i < count; i++) {
                g[i * count + i] += largest * 1e-12 + 1e-12;
            }
            cholesky(g, count);
            int k = ports.size();
            double[][] transfer = new double[net.size()][k];
            double[] v = new double[count];
            for (int j = 0; j < k; j++) {
                Arrays.fill(v, 0);
                v[local[portNode[ports.get(j)]]] = 1;
                solve(g, count, v);
                for (int r = 0; r < net.size(); r++) {
                    Segment seg = segs.get(net.get(r));
                    transfer[r][j] = (v[local[seg.a]] - v[local[seg.b]]) / seg.resistance;
                }
            }
            // currents the board doesn't report (a valve's grid, a relay's coil) leave a
            // net's ports a little out of balance: share the difference among them all
            for (double[] row : transfer) {
                double mean = 0;
                for (double t : row) {
                    mean += t;
                }
                mean /= k;
                for (int j = 0; j < k; j++) {
                    row[j] -= mean;
                }
            }
            int[] portIds = new int[k];
            for (int j = 0; j < k; j++) {
                portIds[j] = ports.get(j);
            }
            for (int r = 0; r < net.size(); r++) {
                Segment seg = segs.get(net.get(r));
                seg.mesh = meshes.size();
                seg.row = r;
            }
            meshes.add(new Mesh(portIds, transfer));
        }
        return new Copper(segs, meshes, portPoints.length);
    }

    /** In-place Cholesky factor (lower) of a symmetric positive definite n x n matrix. */
    private static void cholesky(double[] a, int n) {
        for (int j = 0; j < n; j++) {
            double s = a[j * n + j];
            for (int k = 0; k < j; k++) {
                s -= a[j * n + k] * a[j * n + k];
            }
            double d = Math.sqrt(Math.max(s, 1e-300));
            a[j * n + j] = d;
            for (int i = j + 1; i < n; i++) {
                double t = a[i * n + j];
                for (int k = 0; k < j; k++) {
                    t -= a[i * n + k] * a[j * n + k];
                }
                a[i * n + j] = t / d;
            }
        }
    }

    private static void solve(double[] l, int n, double[] b) {
        for (int i = 0; i < n; i++) {
            double s = b[i];
            for (int k = 0; k < i; k++) {
                s -= l[i * n + k] * b[k];
            }
            b[i] = s / l[i * n + i];
        }
        for (int i = n - 1; i >= 0; i--) {
            double s = b[i];
            for (int k = i + 1; k < n; k++) {
                s -= l[k * n + i] * b[k];
            }
            b[i] = s / l[i * n + i];
        }
    }

    /**
     * Adds a sample of the port currents (A into the net at each port), held for
     * {@code seconds}.
     */
    public void accumulate(double[] portCurrents, double seconds) {
        if (!(seconds > 0)) {
            return;
        }
        for (Mesh m : meshes) {
            int k = m.ports.length;
            double[] c = m.covariance;
            for (int i = 0; i < k; i++) {
                double wi = portCurrents[m.ports[i]] * seconds;
                if (wi == 0) {
                    continue;
                }
                for (int j = i; j < k; j++) {
                    c[i * k + j] += wi * portCurrents[m.ports[j]];
                }
            }
        }
        sampledTime += seconds;
    }

    /**
     * Works out each piece's RMS current since the last update from the samples, and
     * warms or cools it over {@code dt} seconds. Returns the design parts whose copper
     * melted open in this update (each once; never a plane).
     */
    public int[] update(double dt) {
        if (sampledTime > 0) {
            for (Segment s : segments) {
                if (s.mesh < 0 || s.burnt) {
                    s.rms = 0;
                    continue;
                }
                Mesh m = meshes.get(s.mesh);
                double[] t = m.transfer[s.row];
                double[] c = m.covariance;
                int k = t.length;
                double sum = 0;
                for (int i = 0; i < k; i++) {
                    if (t[i] == 0) {
                        continue;
                    }
                    double row = t[i] * c[i * k + i];
                    for (int j = i + 1; j < k; j++) {
                        row += 2 * t[j] * c[i * k + j];
                    }
                    sum += t[i] * row;
                }
                s.rms = Math.sqrt(Math.max(0, sum / sampledTime));
            }
            for (Mesh m : meshes) {
                Arrays.fill(m.covariance, 0);
            }
            sampledTime = 0;
        }
        List<Integer> melted = new ArrayList<>();
        for (Segment s : segments) {
            if (s.burnt) {
                continue;
            }
            heat(s, s.rms * s.rms * s.hotResistance(), dt);
            if (s.fusible() && s.copperTemp >= MELTING) {
                s.burnt = true;
                s.rms = 0;
                if (s.part >= 0 && !melted.contains(s.part)) {
                    melted.add(s.part);
                }
            }
        }
        return melted.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Backward Euler over the copper and the laminate under it. */
    private static void heat(Segment s, double power, double dt) {
        double a11 = s.copperHeat / dt + 1 / s.toBoard, a12 = -1 / s.toBoard;
        double a21 = -1 / s.toBoard, a22 = s.boardHeat / dt + 1 / s.toBoard + 1 / s.toAir;
        double b1 = s.copperHeat / dt * s.copperTemp + power;
        double b2 = s.boardHeat / dt * s.boardTemp + AMBIENT / s.toAir;
        double det = a11 * a22 - a12 * a21;
        s.copperTemp = (b1 * a22 - a12 * b2) / det;
        s.boardTemp = (a11 * b2 - a21 * b1) / det;
    }

    /** The hottest piece of copper, or null for a board without any. */
    public Segment hottest() {
        Segment best = null;
        for (Segment s : segments) {
            if (!s.burnt && (best == null || s.copperTemp > best.copperTemp)) {
                best = s;
            }
        }
        return best;
    }

    /** Hottest temperature of design part {@code index}'s copper, °C, or NaN if it has none. */
    public double partTemperature(int index) {
        double t = Double.NaN;
        for (Segment s : segments) {
            if (s.part == index) {
                t = Double.isNaN(t) ? s.copperTemp : Math.max(t, s.copperTemp);
            }
        }
        return t;
    }

    /** Largest RMS current in design part {@code index}'s copper over the last update, A, or NaN if it has none. */
    public double partCurrent(int index) {
        double a = Double.NaN;
        for (Segment s : segments) {
            if (s.part == index) {
                a = Double.isNaN(a) ? s.rms : Math.max(a, s.rms);
            }
        }
        return a;
    }

    /** Whether design part {@code index}'s copper has melted open. */
    public boolean partBurnt(int index) {
        for (Segment s : segments) {
            if (s.part == index && s.burnt) {
                return true;
            }
        }
        return false;
    }
}
