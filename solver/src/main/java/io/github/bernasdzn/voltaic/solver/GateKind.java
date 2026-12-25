/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
package io.github.bernasdzn.voltaic.solver;

import io.github.bernasdzn.voltaic.solver.element.Mosfet;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One make of small transistor circuit (an inverter, a latch's node with its pass gates, a memory
 * column) on one supply voltage, and what comes of every situation it has been found in.
 *
 * <p>Such a circuit stands at rest until one of its gates moves. Where each node stood, which gate moved
 * and how steeply is all there is to know, so a situation is solved the first time it comes up: the
 * transistors' own equations, stepped through the swing as {@link Circuit} would, from this supply. What came of
 * it (which nodes crossed over, when, how steeply, what charge the supply gave) is kept, and the next time
 * the same thing happens to a circuit of the same make it is looked up. Nothing is worked out in advance and
 * nothing is shipped: change a transistor or the supply, and it is another make with everything still to
 * be solved.
 */
final class GateKind {
    /** A gate or channel end in place of a node: ground, the supply, or (less {@code k}) the {@code k}th held voltage. */
    static final int GND = -1, VCC = -2, HELD = -3;
    /** Classes of steepness: the first is a swing of a nanosecond, each after it {@link #RATIO} times as long. */
    static final int SLEWS = 32;
    private static final double RATIO = 1.5;
    private static final double SHORTEST = 1e-9;
    /** A node that moves slower than this at the end of a swing, V/s, is only leaking. */
    private static final double CREEP = 500;
    /** What is left to go at the end of a swing, volts. */
    private static final double SETTLED = 5e-3;
    /** Furthest a node goes in one step, volts. */
    private static final double STEP = 0.25;

    private static final Map<String, GateKind> KINDS = new ConcurrentHashMap<>();

    /** Its nodes and its inputs. */
    final int nodes, inputs;
    private final double volts;
    /** By transistor, what each end is on (see {@link Builder#add}). */
    private final int[] gate, drain, source;
    private final boolean[] pChannel, gateInside;
    private final double[] beta, threshold, lambda;
    private final double[] farads, held;

    private final Map<Long, Outcome> outcomes = new HashMap<>();
    private final Map<Long, double[]> rests = new HashMap<>();

    /** What comes of a situation. */
    static final class Outcome {
        /** How the nodes stand after it, a bit each. */
        long state;
        /** The nodes that crossed the middle, how long after the input did (picoseconds), and their {@link #slew}. */
        int[] node, delay;
        byte[] slew;
        /** Coulombs the supply gave, over what it gives with the circuit at rest before and after. */
        double charge;
    }

    /** The transistors of one such circuit, as they are found. */
    static final class Builder {
        final StringBuilder key = new StringBuilder();
        final int nodes;
        int inputs;
        final double[] farads;
        /** The voltages of the nodes that hardly move ({@link #HELD}), and which nodes those are. */
        double[] held = new double[0];
        int[] heldNodes = new int[0];
        int[] gate, drain, source;
        boolean[] pChannel, gateInside;
        double[] beta, threshold, lambda;
        private int count;
        private GateKind last;

        Builder(int nodes, int transistors) {
            this.nodes = nodes;
            farads = new double[nodes];
            gate = new int[transistors];
            drain = new int[transistors];
            source = new int[transistors];
            pChannel = new boolean[transistors];
            gateInside = new boolean[transistors];
            beta = new double[transistors];
            threshold = new double[transistors];
            lambda = new double[transistors];
        }

        /** {@code gate}: an input if not {@code inside}, else a node; {@code drain}, {@code source}: a node; or one of the rails. */
        void add(int gate, boolean inside, int drain, int source, boolean p, double beta, double threshold, double lambda) {
            int k = count++;
            this.gate[k] = gate;
            gateInside[k] = inside;
            this.drain[k] = drain;
            this.source[k] = source;
            pChannel[k] = p;
            this.beta[k] = beta;
            this.threshold[k] = threshold;
            this.lambda[k] = lambda;
        }

        /** The kind on a supply of {@code volts}. */
        GateKind at(double volts) {
            if (last != null && last.volts == volts && Arrays.equals(last.held, held)) {
                return last;
            }
            if (key.isEmpty()) {
                key.append(nodes).append(' ').append(inputs);
                for (double c : farads) {
                    key.append(' ').append(Math.round(c * 1e15));
                }
                for (int k = 0; k < count; k++) {
                    key.append(pChannel[k] ? 'p' : 'n').append(gateInside[k] ? 'i' : 'o').append(gate[k]).append(',')
                        .append(drain[k]).append(',').append(source[k]).append(',').append((float) beta[k]);
                    if (threshold[k] != 1) {
                        key.append('t').append((float) threshold[k]);
                    }
                    if (lambda[k] != 0.01) {
                        key.append('l').append((float) lambda[k]);
                    }
                }
            }
            last = KINDS.computeIfAbsent(key + " at " + (float) volts + Arrays.toString(held), (k) -> new GateKind(this, volts));
            return last;
        }
    }

    private GateKind(Builder b, double volts) {
        nodes = b.nodes;
        inputs = b.inputs;
        this.volts = volts;
        gate = b.gate;
        drain = b.drain;
        source = b.source;
        pChannel = b.pChannel;
        gateInside = b.gateInside;
        beta = b.beta;
        threshold = b.threshold;
        lambda = b.lambda;
        farads = b.farads;
        held = b.held.clone();
        v = new double[nodes];
        x = new double[nodes];
        rhs = new double[nodes];
        siemens = new double[nodes];
        a = new double[nodes][nodes];
    }

    /** Whether a circuit of so many nodes and inputs can be kept account of in one number. */
    static boolean fits(int nodes, int inputs) {
        return nodes + inputs <= 52 && nodes <= 24 && inputs <= 40;
    }

    /** How many situations have been solved, of all kinds (for benchmarks). */
    static long solved() {
        return KINDS.values().stream().mapToLong(k -> k.outcomes.size()).sum();
    }

    /** Seconds a swing of class {@code slew} takes from rail to rail. */
    static double swing(int slew) {
        return SHORTEST * Math.pow(RATIO, slew);
    }

    /** The class of a swing that takes {@code seconds} from rail to rail. */
    static int slew(double seconds) {
        return Math.max(0, Math.min(SLEWS - 1, (int) Math.round(Math.log(seconds / SHORTEST) / Math.log(RATIO))));
    }

    /** What happens when input {@code moved} goes over, with a swing of class {@code slew}, from nodes and inputs standing so. */
    synchronized Outcome outcome(long state, long in, int moved, int slew) {
        long key = ((state << inputs | in) << 6 | moved) << 5 | slew;
        Outcome o = outcomes.get(key);
        if (o == null) {
            o = solve(state, in, moved, slew);
            outcomes.put(key, o);
        }
        return o;
    }

    /** Where the nodes come to rest from {@code state} with the inputs at {@code in}. */
    synchronized long settled(long state, long in) {
        start(state, in);
        rest();
        return bits();
    }

    /** Amps the circuit draws from the supply at rest: next to none, but for a pull-up that something holds down. */
    synchronized double restAmps(long state, long in) {
        return rests.computeIfAbsent(state << inputs | in, (k) -> {
            start(state, in);
            rest();
            return new double[] {rail};
        })[0];
    }

    // ---- the transistors ------------------------------------------------------------

    private final double[] v, x, rhs, siemens;
    private final double[][] a;
    private double[] in = new double[0];
    /** Amps drawn from the supply in the last step. */
    private double rail;

    private void start(long state, long inputsAt) {
        in = new double[inputs];
        for (int i = 0; i < inputs; i++) {
            in[i] = (inputsAt >> i & 1) * volts;
        }
        for (int i = 0; i < nodes; i++) {
            v[i] = (state >> i & 1) * volts;
        }
    }

    private long bits() {
        long s = 0;
        for (int i = 0; i < nodes; i++) {
            if (v[i] > volts / 2) {
                s |= 1L << i;
            }
        }
        return s;
    }

    private void rest() {
        double h = 1e-9;
        for (int k = 0; k < 200; k++) {
            step(h);
            double most = 0;
            boolean moving = false;
            for (int i = 0; i < nodes; i++) {
                double by = Math.abs(x[i] - v[i]);
                most = Math.max(most, by);
                moving |= by / h > CREEP && by * farads[i] / (h * siemens[i]) > SETTLED / 5;
                v[i] = x[i];
            }
            if (!moving && k > 10 && stands()) {
                return;
            }
            h *= most < 0.3 ? 1.6 : 1;
        }
    }

    /** Whether nothing is on its way any more: given long enough for a creep to matter, no node goes anywhere. */
    private boolean stands() {
        if (!step(SETTLED / CREEP)) {
            return false;
        }
        for (int i = 0; i < nodes; i++) {
            if (Math.abs(x[i] - v[i]) > SETTLED) {
                return false;
            }
        }
        return true;
    }

    private Outcome solve(long state, long inputsAt, int moved, int slew) {
        start(state, inputsAt);
        rest();
        double before = rail;
        double full = swing(slew);
        double from = in[moved], to = volts - from;
        double time = -full / 2;
        double h = Math.min(full / 40, 5e-10);
        int size = 256;
        double[][] trace = new double[size][];
        double[] at = new double[size];
        double[] drawn = new double[size];
        trace[0] = v.clone();
        at[0] = time;
        drawn[0] = before;
        int k = 0;
        while (k < 20_000) {
            double end = time + h;
            if (time < full / 2 && end > full / 2) {
                end = full / 2;
            }
            double dt = end - time;
            in[moved] = from + (to - from) * Math.max(0, Math.min(1, end / full + 0.5));
            boolean ok = step(dt);
            double most = 0;
            boolean moving = false;
            for (int i = 0; i < nodes; i++) {
                double by = Math.abs(x[i] - v[i]);
                most = Math.max(most, by);
                moving |= by / dt > CREEP && by * farads[i] / (dt * siemens[i]) > SETTLED;
            }
            if ((!ok || most > STEP) && h > 1e-13) {
                h = dt / 2;
                continue;
            }
            time = end;
            System.arraycopy(x, 0, v, 0, nodes);
            if (++k == size) {
                size *= 2;
                trace = Arrays.copyOf(trace, size);
                at = Arrays.copyOf(at, size);
                drawn = Arrays.copyOf(drawn, size);
            }
            trace[k] = v.clone();
            at[k] = time;
            drawn[k] = rail;
            if (time >= full / 2 && !moving && h > 1e-9 && stands()) {
                break;
            }
            if (most < 0.4 * STEP) {
                h *= 1.5;
            }
        }
        Outcome o = new Outcome();
        for (int j = 1; j <= k; j++) {
            o.charge += (drawn[j] - (at[j] <= 0 ? before : drawn[k])) * (at[j] - at[j - 1]);
        }
        o.state = bits();
        long crossed = o.state ^ state;
        int n = Long.bitCount(crossed);
        o.node = new int[n];
        o.delay = new int[n];
        o.slew = new byte[n];
        int j = 0;
        for (int i = 0; i < nodes; i++) {
            if ((crossed >> i & 1) == 0) {
                continue;
            }
            boolean up = (o.state >> i & 1) != 0;
            double middle = crossing(trace, at, k, i, 0.5 * volts);
            double first = crossing(trace, at, k, i, (up ? 0.3 : 0.7) * volts), last = crossing(trace, at, k, i, (up ? 0.7 : 0.3) * volts);
            o.node[j] = i;
            // (never before what caused it: a gate that a slow input has turned by its middle turns there and then)
            o.delay[j] = (int) Math.max(100, Math.min(Integer.MAX_VALUE, Math.round(middle * 1e12)));
            o.slew[j++] = (byte) slew(Math.max(SHORTEST, (last - first) / 0.4));
        }
        return o;
    }

    /** The last time node {@code i} passed {@code level}. */
    private static double crossing(double[][] trace, double[] at, int k, int i, double level) {
        for (int j = k; j > 0; j--) {
            double p = trace[j - 1][i], q = trace[j][i];
            if ((p - level) * (q - level) <= 0 && p != q) {
                return at[j - 1] + (at[j] - at[j - 1]) * (level - p) / (q - p);
            }
        }
        return at[k];
    }

    /** One backward-Euler step of {@code h} from {@link #v} to {@link #x}; whether it converged. */
    private boolean step(double h) {
        System.arraycopy(v, 0, x, 0, nodes);
        for (int round = 0; round < 40; round++) {
            if (newton(h)) {
                return true;
            }
        }
        return false;
    }

    private double at(int end) {
        return end >= 0 ? x[end] : end == GND ? 0 : end == VCC ? volts : held[HELD - end];
    }

    private boolean newton(double h) {
        int n = nodes;
        rail = 0;
        for (int i = 0; i < n; i++) {
            Arrays.fill(a[i], 0);
            a[i][i] = 1e-12;
            rhs[i] = -farads[i] / h * (x[i] - v[i]) - 1e-12 * x[i];
        }
        for (int f = 0; f < gate.length; f++) {
            int g = gate[f], d = drain[f], s = source[f];
            double vg = g < 0 ? at(g) : gateInside[f] ? x[g] : in[g], vd = at(d), vs = at(s);
            double p = pChannel[f] ? -1 : 1;
            double vds = p * (vd - vs);
            boolean swapped = vds < 0;
            double over = p * (vg - (swapped ? vd : vs)) - threshold[f];
            if (swapped) {
                vds = -vds;
            }
            // the square law of Mosfet
            double ids = Mosfet.OFF_CONDUCTANCE * vds, gm = 0, gds = Mosfet.OFF_CONDUCTANCE;
            if (over > 0) {
                double b = beta[f], l = lambda[f], clm = 1 + l * vds;
                if (vds < over) {
                    double core = over * vds - vds * vds / 2;
                    ids += b * core * clm;
                    gm = b * vds * clm;
                    gds += b * ((over - vds) * clm + core * l);
                } else {
                    ids += b / 2 * over * over * clm;
                    gm = b * over * clm;
                    gds += b / 2 * over * over * l;
                }
            }
            double i = p * ids;
            int hi = swapped ? s : d, lo = swapped ? d : s;
            boolean own = g >= 0 && gateInside[f];
            if (hi >= 0) {
                rhs[hi] -= i;
                a[hi][hi] += gds;
                if (lo >= 0) {
                    a[hi][lo] -= gds + gm;
                }
                if (own) {
                    a[hi][g] += gm;
                }
            }
            if (lo >= 0) {
                rhs[lo] += i;
                a[lo][lo] += gds + gm;
                if (hi >= 0) {
                    a[lo][hi] -= gds;
                }
                if (own) {
                    a[lo][g] -= gm;
                }
            }
            double down = swapped ? -i : i;
            if (d == VCC) {
                rail += down;
            }
            if (s == VCC) {
                rail -= down;
            }
        }
        for (int i = 0; i < n; i++) {
            siemens[i] = a[i][i];
            a[i][i] += farads[i] / h;
        }
        for (int c = 0; c < n - 1; c++) {
            double inverse = 1 / a[c][c];
            for (int r = c + 1; r < n; r++) {
                double m = a[r][c] * inverse;
                if (m != 0) {
                    for (int j = c + 1; j < n; j++) {
                        a[r][j] -= m * a[c][j];
                    }
                    rhs[r] -= m * rhs[c];
                }
            }
        }
        double worst = 0;
        for (int c = n - 1; c >= 0; c--) {
            double q = rhs[c];
            for (int j = c + 1; j < n; j++) {
                q -= a[c][j] * rhs[j];
            }
            rhs[c] = q / a[c][c];
        }
        for (int i = 0; i < n; i++) {
            worst = Math.max(worst, Math.abs(rhs[i]));
            x[i] += Math.max(-1, Math.min(1, rhs[i]));
        }
        return worst < 1e-4;
    }
}
