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
 * A capacitor on the carrier band: {@code I = C (dV/dt + j omega V)} for the envelope
 * pair. Terminals: a and b on the in-phase plane, then a and b on the quadrature plane.
 * Second-order backward differences ({@link Gear}), backward Euler on the circuit's damped
 * steps; the rotation term is algebraic, so a stationary envelope is exact at any step
 * length.
 */
public class EnvCapacitor extends Element implements Band.BandElement {
    private final Band band;
    private double capacitance;
    private double g;
    private double h;
    private double b;
    private final Gear gear = new Gear();
    // envelope voltage and current, a to b: this step's, then the last two finished
    private double vr, vq, ir, iq;
    private double vr1, vq1, ir1, iq1, vr2, vq2;
    private double jr, jq;

    public EnvCapacitor(int ai, int bi, int aq, int bq, double capacitance, Band band) {
        super(ai, bi, aq, bq);
        if (!(capacitance > 0)) {
            throw new IllegalArgumentException("capacitance must be positive: " + capacitance);
        }
        this.capacitance = capacitance;
        this.band = band;
        band.register(this);
    }

    public double capacitance() {
        return capacitance;
    }

    /** Turns a variable capacitor. Only between advances. */
    public void setCapacitance(double c) {
        if (c > 0 && c != capacitance) {
            capacitance = c;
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
        g = gear.a0 * capacitance / dt;
        b = band.omega() * capacitance;
        h = dt;
        Envelope.admittance(s, node(0), node(1), node(2), node(3), g, b);
    }

    @Override
    protected void startIteration(double dt) {
        // I_n = (G + jB) V_n + C (-a1 V_{n-1} + a2 V_{n-2}) / h
        double k = capacitance / h;
        jr = k * (-gear.a1 * vr1 + gear.a2 * vr2);
        jq = k * (-gear.a1 * vq1 + gear.a2 * vq2);
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        Envelope.currentSource(s, node(0), node(1), node(2), node(3), jr, jq);
    }

    @Override
    protected void calculateCurrent() {
        vr = volts(0) - volts(1);
        vq = volts(2) - volts(3);
        ir = g * vr - b * vq + jr;
        iq = g * vq + b * vr + jq;
    }

    @Override
    protected void stepFinished(double dt) {
        vr2 = vr1;
        vq2 = vq1;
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
     * Sets the envelope across it between sub-steps (in-phase, quadrature), as if it had
     * always been there: an event moving charge into the band. Call
     * {@code Circuit#discontinuity} with it.
     */
    public void setEnvelope(double inPhase, double quadrature) {
        vr = vr1 = vr2 = inPhase;
        vq = vq1 = vq2 = quadrature;
        ir = ir1 = 0;
        iq = iq1 = 0;
        gear.restart();
        requestRestamp();
    }

    /** Envelope voltage across it, in-phase part. */
    public double voltageI() {
        return vr;
    }

    /** Envelope voltage across it, quadrature part. */
    public double voltageQ() {
        return vq;
    }

    /** Envelope amplitude of the voltage across it (peak volts at radio frequency). */
    public double amplitude() {
        return Math.hypot(vr, vq);
    }

    @Override
    public double current() {
        return ir;
    }

    /** Envelope current, in-phase and quadrature. */
    public double currentI() {
        return ir;
    }

    public double currentQ() {
        return iq;
    }
}
