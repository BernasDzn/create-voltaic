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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A DC machine with a wound field: an armature (terminals 0 +, 1 -) whose EMF is
 * k&phi;&omega;, and a field winding (terminals 2 +, 3 -) whose current makes the flux
 * &phi;. Both are solved together, each as an inductive branch:
 * <ul>
 *   <li>armature: V(+) - V(-) = E + R<sub>a</sub>i + L<sub>a</sub>di/dt, with i into the
 *   positive terminal (motoring), E = &omega;K&phi;(i<sub>f</sub>);</li>
 *   <li>field: V(F+) - V(F-) = R<sub>f</sub>i<sub>f</sub> + d&lambda;/dt, where the flux
 *   linkage &lambda; follows the same {@linkplain Magnetization saturating curve} as the EMF
 *   plus a little leakage. So the field's inductance falls as the iron saturates, and its
 *   current rises and falls with the winding's real time constant.</li>
 * </ul>
 * The EMF depends on the field current through the curve, so Newton sees the coupling
 * (the armature row carries -&omega;K&phi;' on the field current's column). Wire the
 * field across the armature and the machine is a shunt dynamo that builds up from its
 * residual magnetism, if it turns fast enough and the field circuit's resistance is
 * below critical; feed it from elsewhere and it is separately excited.
 *
 * <p>Torque is K&phi;i: weaken the field of a motor and it speeds up and draws more
 * current for the same load; lose it altogether and the armature current is limited only
 * by its resistance.
 */
public class WoundDcMachine extends Element {
    /** Field and armature state kept by the device across network rebuilds. */
    public static final class State {
        /** Field current, amps, into F+. */
        public double fieldCurrent;
        /** Armature current, amps, out of the positive terminal (generating direction). */
        public double armatureCurrent;
        /** Direction of the residual magnetism, +1 or -1. */
        public int residual = 1;
    }

    private final double ra;
    private final double la;
    private final double k;           // V per rad/s at rated flux
    private final double rf;
    private final double ifRated;
    private final double linkScale;   // flux linkage at rated flux, Wb-turns (magnetizing part)
    private final double leakage;     // field leakage inductance, H
    private final Magnetization curve;
    private final State state;
    private double omega;

    // step state
    private boolean trap;
    private double h;
    private double ja;                // armature branch current, this iterate (generating direction)
    private double jf;                // field current, this iterate
    private double ja0, jf0;          // committed at the end of the last step
    private double vla0, vlf0;        // inductor voltages at the end of the last step (trapezoidal)
    private double lambda0;           // field flux linkage at the end of the last step
    private double lastCoupling = Double.NaN;
    private double lastInc = Double.NaN;
    private double lastJf = Double.NaN;

    /**
     * @param ra armature resistance, ohms
     * @param la armature inductance, henries
     * @param k EMF per rad/s at rated flux (equal to torque per amp)
     * @param rf field winding resistance, ohms
     * @param ifRated field current that gives rated flux, amps
     * @param fieldTimeConstant the winding's own L/R below the knee, seconds
     */
    public WoundDcMachine(int aPos, int aNeg, int fPos, int fNeg, double ra, double la, double k, double rf,
                          double ifRated, double fieldTimeConstant, Magnetization curve, State state) {
        super(aPos, aNeg, fPos, fNeg);
        if (!(ra > 0) || !(la > 0) || !(k > 0) || !(rf > 0) || !(ifRated > 0) || !(fieldTimeConstant > 0)) {
            throw new IllegalArgumentException("bad machine parameters");
        }
        this.ra = ra;
        this.la = la;
        this.k = k;
        this.rf = rf;
        this.ifRated = ifRated;
        this.curve = curve;
        this.state = state;
        // unsaturated inductance L0 = rf * tau, 10 % of it leakage
        double l0 = rf * fieldTimeConstant;
        this.leakage = 0.1 * l0;
        this.linkScale = 0.9 * l0 * ifRated / curve.initialSlope();
        this.ja = ja0 = state.armatureCurrent;
        this.jf = jf0 = state.fieldCurrent;
        this.lambda0 = linkage(jf0);
    }

    public State state() {
        return state;
    }

    public void setAngularVelocity(double omega) {
        this.omega = omega;
    }

    public double angularVelocity() {
        return omega;
    }

    /** Flux per unit of rated at a field current. */
    public double fluxPu(double fieldCurrent) {
        return curve.flux(fieldCurrent / ifRated, state.residual);
    }

    /** Flux per unit of rated at the last finished step. */
    public double fluxPu() {
        return fluxPu(jf0);
    }

    private double linkage(double i) {
        return linkScale * fluxPu(i) + leakage * i;
    }

    private double incremental(double i) {
        return linkScale * curve.slope(i / ifRated, state.residual) / ifRated + leakage;
    }

    /** Back-EMF (or generated EMF) at the last finished step, volts. */
    public double emf() {
        return omega * k * fluxPu(jf0);
    }

    /** Armature current into the positive terminal (positive while motoring). */
    @Override
    public double current() {
        return -ja0;
    }

    public double fieldCurrent() {
        return jf0;
    }

    /** Electromagnetic torque, N&middot;m: positive drives the shaft, negative brakes it. */
    public double torque() {
        return k * fluxPu(jf0) * -ja0;
    }

    public double armatureResistance() {
        return ra;
    }

    public double fieldResistance() {
        return rf;
    }

    @Override
    protected int voltageSourceCount() {
        return 2;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected boolean storesInBranchCurrent() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        // armature row: V(A+) - V(A-) = rhs;  field row: V(F-) - V(F+) = rhs
        s.stampVoltageSource(node(1), node(0), vs(0));
        s.stampVoltageSource(node(2), node(3), vs(1));
    }

    @Override
    protected void startIteration(double dt) {
        // backward Euler always: these branches can meet only other inductors at a node (a
        // field and an armature joined by a cable, a regulator's coil beside them), where the
        // trapezoidal rule rings undamped; the field's seconds-long time constant doesn't need it
        trap = false;
        h = dt;
        ja = ja0;
        jf = jf0;
        lastJf = Double.NaN;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double kk = (trap ? 2 : 1) / h;
        int rowA = s.voltageSourceIndex(vs(0));
        int rowF = s.voltageSourceIndex(vs(1));

        // field: V(F+) - V(F-) = rf jf + kk (lambda(jf) - lambda0) [- vlf0]
        //   lambda(jf) ~ lambda_k + Linc (jf - jf_k)
        double lam = linkage(jf);
        double inc = incremental(jf);
        s.stampMatrix(rowF, rowF, rf + kk * inc);
        s.stampRightSide(rowF, -kk * (lam - inc * jf - lambda0) + (trap ? vlf0 : 0));

        // armature (j out of A+): V(A+) - V(A-) + (ra + kk la) j - w K phi'(jf) jf
        //   = w K (phi(jf_k) - phi'(jf_k) jf_k) + kk la j0 [+ vla0]
        double phi = fluxPu(jf);
        double dphi = curve.slope(jf / ifRated, state.residual) / ifRated;
        double coupling = omega * k * dphi;
        s.stampMatrix(rowA, rowA, ra + kk * la);
        s.stampMatrix(rowA, rowF, -coupling);
        s.stampRightSide(rowA, omega * k * (phi - dphi * jf) + kk * la * ja0 + (trap ? vla0 : 0));

        if (Iteration.movedFar(lastInc, inc) || Iteration.movedFar(Math.abs(lastCoupling) + 1e-9,
            Math.abs(coupling) + 1e-9)) {
            it.jacobianMoved();
        }
        lastInc = inc;
        lastCoupling = coupling;
        if (!(Math.abs(jf - lastJf) <= 1e-6 * (ifRated + Math.abs(jf)))) {
            it.notConverged();
        }
        lastJf = jf;
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        if (index == 0) {
            ja = current;
        } else {
            jf = current;
        }
    }

    @Override
    protected void stepFinished(double dt) {
        double kk = (trap ? 2 : 1) / dt;
        vla0 = kk * la * (ja - ja0) - (trap ? vla0 : 0);
        double lam = linkage(jf);
        vlf0 = kk * (lam - lambda0) - (trap ? vlf0 : 0);
        ja0 = ja;
        jf0 = jf;
        int r = curve.residualAfter(jf / ifRated, state.residual);
        if (r != state.residual) {
            state.residual = r;
            lam = linkage(jf); // the iron flipped: measure the linkage on its new curve
        }
        lambda0 = lam;
        state.fieldCurrent = jf;
        state.armatureCurrent = ja;
    }

    @Override
    protected void rollback() {
        ja = ja0;
        jf = jf0;
    }
}
