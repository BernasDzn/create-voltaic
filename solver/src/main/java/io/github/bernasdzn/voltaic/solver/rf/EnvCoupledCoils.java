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
package io.github.bernasdzn.voltaic.solver.rf;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * {@link CoupledCoils} on the carrier band: {@code V = L (dI/dt + j omega I)} with L the
 * inductance matrix. Terminals: in-phase plane a1, b1, a2, b2, then quadrature plane
 * a1, b1, a2, b2.
 */
public class EnvCoupledCoils extends Element implements Band.BandElement {
    private final Band band;
    private final double[] l = new double[4];
    private final double[] gamma = new double[4];
    private final Gear gear = new Gear();
    private double r, x, h;
    /** Admittance scale 1/s = (r - jx)/(r^2 + x^2): Y = gamma / s. */
    private double ys, yb;
    // per winding: envelope voltage and current (re, im)
    private final double[] vr = new double[2], vq = new double[2], ir = new double[2], iq = new double[2];
    private final double[] cvr = new double[2], cvq = new double[2], cir = new double[2], ciq = new double[2];
    private final double[] ir2 = new double[2], iq2 = new double[2];
    private final double[] jr = new double[2], jq = new double[2];

    public EnvCoupledCoils(int[] inPhase, int[] quadrature, double l1, double l2, double k, Band band) {
        super(inPhase[0], inPhase[1], inPhase[2], inPhase[3], quadrature[0], quadrature[1], quadrature[2],
            quadrature[3]);
        CoupledCoils.set(l, gamma, l1, l2, k);
        this.band = band;
        band.register(this);
    }

    /** Self-inductance of winding {@code w}. */
    public double inductance(int w) {
        return l[3 * w];
    }

    public void setInductances(double l1, double l2, double k) {
        CoupledCoils.set(l, gamma, l1, l2, k);
        requestRestamp();
    }

    @Override
    public void bandChanged() {
        requestRestamp();
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        gear.prepare(dt, trapezoidalStep());
        h = dt;
        r = gear.a0 / dt;
        x = band.omega();
        double m = r * r + x * x;
        ys = r / m;
        yb = -x / m;
        for (int a = 0; a < 2; a++) {
            for (int b = 0; b < 2; b++) {
                double gm = gamma[2 * a + b];
                Envelope.transadmittance(s, node(2 * a), node(2 * a + 1), node(4 + 2 * a), node(5 + 2 * a),
                    node(2 * b), node(2 * b + 1), node(4 + 2 * b), node(5 + 2 * b), gm * ys, gm * yb);
            }
        }
    }

    @Override
    protected void startIteration(double dt) {
        // V_n = (a0/h + j omega) L I_n - L (a1 I_{n-1} - a2 I_{n-2}) / h, so I_n = Y V_n + Y H
        double[] hr = new double[2], hq = new double[2];
        for (int a = 0; a < 2; a++) {
            double pr = gear.a1 * cir[0] - gear.a2 * ir2[0], pr2 = gear.a1 * cir[1] - gear.a2 * ir2[1];
            double pq = gear.a1 * ciq[0] - gear.a2 * iq2[0], pq2 = gear.a1 * ciq[1] - gear.a2 * iq2[1];
            hr[a] = (l[2 * a] * pr + l[2 * a + 1] * pr2) / h;
            hq[a] = (l[2 * a] * pq + l[2 * a + 1] * pq2) / h;
        }
        for (int a = 0; a < 2; a++) {
            double sr = gamma[2 * a] * hr[0] + gamma[2 * a + 1] * hr[1];
            double sq = gamma[2 * a] * hq[0] + gamma[2 * a + 1] * hq[1];
            jr[a] = ys * sr - yb * sq;
            jq[a] = ys * sq + yb * sr;
        }
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        for (int a = 0; a < 2; a++) {
            Envelope.currentSource(s, node(2 * a), node(2 * a + 1), node(4 + 2 * a), node(5 + 2 * a), jr[a], jq[a]);
        }
    }

    @Override
    protected void calculateCurrent() {
        for (int a = 0; a < 2; a++) {
            vr[a] = volts(2 * a) - volts(2 * a + 1);
            vq[a] = volts(4 + 2 * a) - volts(5 + 2 * a);
        }
        for (int a = 0; a < 2; a++) {
            double sr = gamma[2 * a] * vr[0] + gamma[2 * a + 1] * vr[1];
            double sq = gamma[2 * a] * vq[0] + gamma[2 * a + 1] * vq[1];
            ir[a] = ys * sr - yb * sq + jr[a];
            iq[a] = ys * sq + yb * sr + jq[a];
        }
    }

    @Override
    protected void stepFinished(double dt) {
        System.arraycopy(cir, 0, ir2, 0, 2);
        System.arraycopy(ciq, 0, iq2, 0, 2);
        if (gear.finished(dt, trapezoidalStep())) {
            requestStepRestamp();
        }
        System.arraycopy(vr, 0, cvr, 0, 2);
        System.arraycopy(vq, 0, cvq, 0, 2);
        System.arraycopy(ir, 0, cir, 0, 2);
        System.arraycopy(iq, 0, ciq, 0, 2);
    }

    @Override
    protected void rollback() {
        System.arraycopy(cvr, 0, vr, 0, 2);
        System.arraycopy(cvq, 0, vq, 0, 2);
        System.arraycopy(cir, 0, ir, 0, 2);
        System.arraycopy(ciq, 0, iq, 0, 2);
    }

    @Override
    public double current() {
        return ir[0];
    }

    /**
     * Adds to the envelope current in winding {@code w} between sub-steps, as if it had
     * always been there. Call {@code Circuit#discontinuity} with it.
     */
    public void addCurrent(int w, double inPhase, double quadrature) {
        for (int a = 0; a < 2; a++) {
            if (a == w) {
                ir[a] += inPhase;
                iq[a] += quadrature;
            }
            cir[a] = ir2[a] = ir[a];
            ciq[a] = iq2[a] = iq[a];
        }
        gear.restart();
        requestRestamp();
    }

    /** Envelope amplitude of the current in winding {@code w} (0 or 1). */
    public double currentAmplitude(int w) {
        return Math.hypot(ir[w], iq[w]);
    }
}
