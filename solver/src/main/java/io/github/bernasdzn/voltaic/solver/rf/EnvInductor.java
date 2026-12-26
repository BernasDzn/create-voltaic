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
 * An inductor on the carrier band: {@code V = L (dI/dt + j omega I)} for the envelope
 * pair, as a Norton equivalent. Terminals: a and b on the in-phase plane, then a and b
 * on the quadrature plane.
 */
public class EnvInductor extends Element implements Band.BandElement {
    private final Band band;
    private double inductance;
    private final Gear gear = new Gear();
    /** Step impedance z = r + jx, and its admittance y = gy + j by. */
    private double r, x, gy, by, h;
    private double vr, vq, ir, iq;
    private double vr1, vq1, ir1, iq1, ir2, iq2;
    private double jr, jq;

    public EnvInductor(int ai, int bi, int aq, int bq, double inductance, Band band) {
        super(ai, bi, aq, bq);
        if (!(inductance > 0)) {
            throw new IllegalArgumentException("inductance must be positive: " + inductance);
        }
        this.inductance = inductance;
        this.band = band;
        band.register(this);
    }

    public double inductance() {
        return inductance;
    }

    /** Changes the inductance (a tapped coil or variometer). Only between advances. */
    public void setInductance(double l) {
        if (l > 0 && l != inductance) {
            inductance = l;
            requestRestamp();
        }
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
        r = gear.a0 * inductance / dt;
        x = band.omega() * inductance;
        double m = r * r + x * x;
        gy = r / m;
        by = -x / m;
        Envelope.admittance(s, node(0), node(1), node(2), node(3), gy, by);
    }

    @Override
    protected void startIteration(double dt) {
        // V_n = (r + jx) I_n - L (a1 I_{n-1} - a2 I_{n-2}) / h, so I_n = Y V_n + Y H
        double k = inductance / h;
        double hr = k * (gear.a1 * ir1 - gear.a2 * ir2);
        double hq = k * (gear.a1 * iq1 - gear.a2 * iq2);
        jr = gy * hr - by * hq;
        jq = gy * hq + by * hr;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        Envelope.currentSource(s, node(0), node(1), node(2), node(3), jr, jq);
    }

    @Override
    protected void calculateCurrent() {
        vr = volts(0) - volts(1);
        vq = volts(2) - volts(3);
        ir = gy * vr - by * vq + jr;
        iq = gy * vq + by * vr + jq;
    }

    @Override
    protected void stepFinished(double dt) {
        ir2 = ir1;
        iq2 = iq1;
        vr1 = vr;
        vq1 = vq;
        ir1 = ir;
        iq1 = iq;
        if (gear.finished(dt, trapezoidalStep())) {
            requestStepRestamp();
        }
    }

    @Override
    protected void rollback() {
        vr = vr1;
        vq = vq1;
        ir = ir1;
        iq = iq1;
    }

    /**
     * Adds to the envelope current through it between sub-steps (a to b), as if it had
     * always been there: an event moving energy into the band. Call
     * {@code Circuit#discontinuity} with it.
     */
    public void addCurrent(double inPhase, double quadrature) {
        ir += inPhase;
        iq += quadrature;
        ir1 = ir2 = ir;
        iq1 = iq2 = iq;
        gear.restart();
        requestRestamp();
    }

    /** Envelope amplitude of the current through it (peak amps at radio frequency). */
    public double currentAmplitude() {
        return Math.hypot(ir, iq);
    }

    @Override
    public double current() {
        return ir;
    }
}
