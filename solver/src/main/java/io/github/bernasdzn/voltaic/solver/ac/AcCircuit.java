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
package io.github.bernasdzn.voltaic.solver.ac;

import io.github.bernasdzn.voltaic.solver.StepResult;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A network solved with complex (phasor) Modified Nodal Analysis at one
 * frequency. Node 0 is ground; GMIN ties every node to it so floating islands
 * (the secondary of a transformer, say) stay solvable.
 *
 * <p>Unlike {@code Circuit}, the AC system is restamped and solved once per
 * {@link #step}: machines change their impedances every tick, and the networks
 * are small. Nonlinear behaviour is handled quasi-statically by elements in
 * {@link AcElement#stepFinished}.
 */
public final class AcCircuit {
    public static final int GROUND = 0;

    private final List<AcElement> elements = new ArrayList<>();
    private int nodeCount = 1;
    private int voltageSourceCount;
    private double frequency = 50;
    private double gmin = 1e-12;

    private Complex[] nodeVoltages = {Complex.ZERO};
    private double time;
    private final StamperImpl stamper = new StamperImpl();

    public int addNode() {
        return nodeCount++;
    }

    public <T extends AcElement> T add(T element) {
        for (int t : element.terminals()) {
            if (t < 0 || t >= nodeCount) {
                throw new IllegalArgumentException("terminal node " + t + " does not exist");
            }
        }
        int[] internal = new int[element.internalNodeCount()];
        for (int i = 0; i < internal.length; i++) {
            internal[i] = addNode();
        }
        int[] vs = new int[element.voltageSourceCount()];
        for (int i = 0; i < vs.length; i++) {
            vs[i] = voltageSourceCount++;
        }
        element.attach(this, internal, vs);
        elements.add(element);
        return element;
    }

    public List<AcElement> elements() {
        return Collections.unmodifiableList(elements);
    }

    public int nodeCount() {
        return nodeCount;
    }

    /** System frequency in hertz. Zero is allowed (all machines stopped): reactances vanish. */
    public double frequency() {
        return frequency;
    }

    public void setFrequency(double hz) {
        if (!(hz >= 0) || !Double.isFinite(hz)) {
            throw new IllegalArgumentException("frequency " + hz);
        }
        frequency = hz;
    }

    public void setGmin(double gmin) {
        this.gmin = gmin;
    }

    public double time() {
        return time;
    }

    public Complex nodeVoltage(int node) {
        return node < nodeVoltages.length && nodeVoltages[node] != null ? nodeVoltages[node] : Complex.ZERO;
    }

    /** Stamps, solves and advances element state by {@code dt} seconds. */
    public StepResult step(double dt) {
        if (!(dt > 0)) {
            throw new IllegalArgumentException("dt must be positive: " + dt);
        }
        int n = nodeCount - 1 + voltageSourceCount;
        stamper.reset(n);
        for (int i = 1; i < nodeCount; i++) {
            stamper.stampMatrix(i, i, Complex.real(gmin));
        }
        for (AcElement e : elements) {
            e.stamp(stamper);
        }
        int[] ipvt = new int[n];
        if (n > 0 && !ComplexLu.factor(stamper.re, stamper.im, n, ipvt)) {
            return new StepResult(StepResult.Status.SINGULAR, 1);
        }
        double[] xr = stamper.bRe, xi = stamper.bIm;
        if (n > 0) {
            ComplexLu.solve(stamper.re, stamper.im, n, ipvt, xr, xi);
        }
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(xr[i]) || !Double.isFinite(xi[i])) {
                return new StepResult(StepResult.Status.NOT_CONVERGED, 1);
            }
        }
        if (nodeVoltages.length != nodeCount) {
            nodeVoltages = Arrays.copyOf(nodeVoltages, nodeCount);
        }
        nodeVoltages[0] = Complex.ZERO;
        for (int i = 1; i < nodeCount; i++) {
            nodeVoltages[i] = new Complex(xr[i - 1], xi[i - 1]);
        }
        int base = nodeCount - 1;
        for (AcElement e : elements) {
            int[] vs = e.voltageSourceNumbers();
            for (int k = 0; k < vs.length; k++) {
                e.setVoltageSourceCurrent(k, new Complex(xr[base + vs[k]], xi[base + vs[k]]));
            }
        }
        for (AcElement e : elements) {
            e.stepFinished(dt);
        }
        time += dt;
        return new StepResult(StepResult.Status.OK, 1);
    }

    private final class StamperImpl implements AcStamper {
        double[][] re = new double[0][0];
        double[][] im = new double[0][0];
        double[] bRe = new double[0];
        double[] bIm = new double[0];

        void reset(int n) {
            if (re.length != n) {
                re = new double[n][n];
                im = new double[n][n];
                bRe = new double[n];
                bIm = new double[n];
            } else {
                for (int i = 0; i < n; i++) {
                    Arrays.fill(re[i], 0);
                    Arrays.fill(im[i], 0);
                }
                Arrays.fill(bRe, 0);
                Arrays.fill(bIm, 0);
            }
        }

        @Override
        public void stampMatrix(int row, int col, Complex x) {
            if (row > 0 && col > 0) {
                if (!x.isFinite()) {
                    throw new IllegalArgumentException("non-finite matrix stamp " + x);
                }
                re[row - 1][col - 1] += x.re();
                im[row - 1][col - 1] += x.im();
            }
        }

        @Override
        public void stampRightSide(int row, Complex x) {
            if (row > 0) {
                bRe[row - 1] += x.re();
                bIm[row - 1] += x.im();
            }
        }

        @Override
        public int voltageSourceRow(int vs) {
            return nodeCount + vs;
        }
    }
}
