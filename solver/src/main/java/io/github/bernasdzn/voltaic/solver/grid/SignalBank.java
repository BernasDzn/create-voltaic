package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Wire;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * Everything a network measures, sampled together after every sub-step. A town has thousands of
 * terminals, ports and wires, each with its {@link Signal}, and an AC network makes thousands of
 * sub-steps a second, so their sums stand in arrays and the voltages and wire currents, nearly
 * all of them, are read in one pass over the circuit's nodes.
 */
final class SignalBank {
    private final Circuit circuit;
    private final List<Signal> signals = new ArrayList<>();
    /** Signals that are a voltage between two nodes, times a conductance for the current of a wire. */
    private int plain;
    private int[] from = new int[16];
    private int[] to = new int[16];
    private double[] factor = new double[16];
    private Wire[] wires = new Wire[16];
    /** What the others are read from, null for the product of two of them. */
    private final List<DoubleSupplier> sources = new ArrayList<>();
    private final List<int[]> factors = new ArrayList<>();
    private DoubleSupplier[] sourceArray;
    private int[][] factorArray;

    // sums of the tick by signal, in the order of the arrays: the plain ones, then the others
    private double[] sx, sxc, sxs, sxx, peak;
    /** The values after the last sub-step, and room for the next. */
    private double[] last, now;
    private boolean primed;
    private double[] volts = new double[0];

    SignalBank(Circuit circuit) {
        this.circuit = circuit;
    }

    /** The voltage of {@code a} from {@code b} (0: ground). */
    Signal between(int a, int b) {
        return add(a, b, null);
    }

    Signal through(Wire w, int a, int b) {
        return add(a, b, w);
    }

    private Signal add(int a, int b, Wire w) {
        if (plain == from.length) {
            from = Arrays.copyOf(from, 2 * plain);
            to = Arrays.copyOf(to, 2 * plain);
            factor = Arrays.copyOf(factor, 2 * plain);
            wires = Arrays.copyOf(wires, 2 * plain);
        }
        from[plain] = a;
        to[plain] = b;
        factor[plain] = 1;
        wires[plain] = w;
        Signal s = new Signal(plain++, true);
        signals.add(s);
        return s;
    }

    Signal of(DoubleSupplier source) {
        Signal s = new Signal(sources.size(), false);
        sources.add(source);
        factors.add(null);
        signals.add(s);
        return s;
    }

    /** The product of two signals made by {@link #of}, moment by moment. */
    Signal product(Signal a, Signal b) {
        Signal s = of(null);
        factors.set(s.index, new int[] {a.index, b.index});
        return s;
    }

    /** Call once all signals are there. */
    void seal() {
        int n = plain + sources.size();
        for (Signal s : signals) {
            if (!s.plain) {
                s.index += plain;
            }
        }
        sourceArray = sources.toArray(new DoubleSupplier[0]);
        factorArray = factors.toArray(new int[0][]);
        sx = new double[n];
        sxc = new double[n];
        sxs = new double[n];
        sxx = new double[n];
        peak = new double[n];
        last = new double[n];
        now = new double[n];
    }

    /** Before a tick's first sub-step. */
    void begin() {
        for (int k = 0; k < plain; k++) {
            Wire w = wires[k];
            if (w != null) {
                factor[k] = 1 / w.resistance();
            }
        }
    }

    /** After every sub-step. */
    void sample(Metering m) {
        if (volts.length != circuit.nodeCount()) {
            volts = new double[circuit.nodeCount()];
        }
        circuit.copyVoltages(volts);
        // into locals: these loops are a quarter of what an AC town costs
        double[] v = volts, x = now;
        int[] a = from, b = to;
        double[] g = factor;
        int n = plain;
        for (int k = 0; k < n; k++) {
            x[k] = (v[a[k]] - v[b[k]]) * g[k];
        }
        for (int i = 0; i < sourceArray.length; i++) {
            int[] f = factorArray[i];
            x[n + i] = f == null ? sourceArray[i].getAsDouble() : x[n + f[0]] * x[n + f[1]];
        }
        n = x.length;
        double[] p = last;
        if (!primed) {
            primed = true;
            System.arraycopy(x, 0, p, 0, n);
        }
        for (int k = 0; k < n; k++) {
            if (!(Math.abs(x[k]) <= Double.MAX_VALUE)) {
                x[k] = p[k] == p[k] ? p[k] : 0; // no number: as it was
            }
        }
        double w = m.w;
        double[] s1 = sx, s2 = sxx, top = peak;
        for (int k = 0; k < n; k++) {
            double q = p[k], r = x[k];
            s1[k] += w * (q + r);
            s2[k] += w * (q * q + r * r);
            top[k] = Math.max(top[k], Math.abs(r));
        }
        if (m.turning()) {
            double[] sc = sxc, ss = sxs;
            double c0 = w * m.cPrev, c1 = w * m.c, d0 = w * m.sPrev, d1 = w * m.s;
            for (int k = 0; k < n; k++) {
                double q = p[k], r = x[k];
                sc[k] += q * c0 + r * c1;
                ss[k] += q * d0 + r * d1;
            }
        }
        now = p;
        last = x;
    }

    /** After the tick's last sub-step: every signal gets its readings. Without any, they keep the ones they had. */
    void finish(Metering m) {
        if (!(m.window > 0)) {
            return;
        }
        for (Signal s : signals) {
            int k = s.index;
            s.finish(m, sx[k], sxc[k], sxs[k], sxx[k], peak[k], last[k]);
        }
        Arrays.fill(sx, 0);
        Arrays.fill(sxc, 0);
        Arrays.fill(sxs, 0);
        Arrays.fill(sxx, 0);
        Arrays.fill(peak, 0);
    }
}
