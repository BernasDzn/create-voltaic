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
 * The motional arm of a quartz crystal on the carrier band: henries, femtofarads and ohms in
 * series, whose reactances (hundreds of megohms) all but cancel at resonance. Solved as one
 * element, because a node between the coil and the capacitor would see the solver's leakage
 * to ground beside those megohms and lose the crystal its Q. Terminals: a and b on the
 * in-phase plane, then a and b on the quadrature plane.
 */
public final class EnvQuartz extends Element implements Band.BandElement {
    private final Band band;
    private final double inductance, capacitance, resistance;
    private final Gear gear = new Gear();
    private double h;
    /** The step's admittance, and one over the capacitor's (a0 / h + j omega). */
    private double gy, by, pr, pq;
    // current through the arm and voltage on its capacitor: now, a step ago, two steps ago
    private double ir, iq, ir1, iq1, ir2, iq2;
    private double cr, cq, cr1, cq1, cr2, cq2;
    private double jr, jq, hr, hq;

    /** An arm in series resonance at {@code hertz}, of motional capacitance {@code farads} and quality {@code q}. */
    public EnvQuartz(int ai, int bi, int aq, int bq, double hertz, double farads, double q, Band band) {
        super(ai, bi, aq, bq);
        double w = 2 * Math.PI * hertz;
        this.capacitance = farads;
        this.inductance = 1 / (w * w * farads);
        this.resistance = 1 / (w * farads * q);
        this.band = band;
        band.register(this);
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
        double a = gear.a0 / dt, w = band.omega(), m = a * a + w * w;
        pr = a / m;
        pq = -w / m;
        double zr = inductance * a + resistance + pr / capacitance, zq = inductance * w + pq / capacitance;
        double z = zr * zr + zq * zq;
        gy = zr / z;
        by = -zq / z;
        Envelope.admittance(s, node(0), node(1), node(2), node(3), gy, by);
    }

    @Override
    protected void startIteration(double dt) {
        // V = Z I - L (history of I) + (history of Vc) / (a0 / h + j omega)
        double a1 = gear.a1 / h, a2 = gear.a2 / h;
        hr = a1 * cr1 - a2 * cr2;
        hq = a1 * cq1 - a2 * cq2;
        double er = inductance * (a1 * ir1 - a2 * ir2) - (pr * hr - pq * hq);
        double eq = inductance * (a1 * iq1 - a2 * iq2) - (pr * hq + pq * hr);
        jr = gy * er - by * eq;
        jq = gy * eq + by * er;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        Envelope.currentSource(s, node(0), node(1), node(2), node(3), jr, jq);
    }

    @Override
    protected void calculateCurrent() {
        double vr = volts(0) - volts(1), vq = volts(2) - volts(3);
        ir = gy * vr - by * vq + jr;
        iq = gy * vq + by * vr + jq;
        double sr = ir / capacitance + hr, sq = iq / capacitance + hq;
        cr = pr * sr - pq * sq;
        cq = pr * sq + pq * sr;
    }

    @Override
    protected void stepFinished(double dt) {
        ir2 = ir1;
        iq2 = iq1;
        cr2 = cr1;
        cq2 = cq1;
        ir1 = ir;
        iq1 = iq;
        cr1 = cr;
        cq1 = cq;
        if (gear.finished(dt, trapezoidalStep())) {
            requestStepRestamp();
        }
    }

    @Override
    protected void rollback() {
        ir = ir1;
        iq = iq1;
        cr = cr1;
        cq = cq1;
    }

    /** Envelope amplitude of the current through it, peak amps at radio frequency. */
    public double currentAmplitude() {
        return Math.hypot(ir, iq);
    }

    /** The envelope of the current through it, in phase and in quadrature, as volts on {@code ohms}. */
    public double[] envelope(double ohms) {
        return new double[] {ir * ohms, iq * ohms};
    }

    @Override
    public double current() {
        return ir;
    }
}
