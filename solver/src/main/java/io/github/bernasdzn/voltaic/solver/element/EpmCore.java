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
 * The magnetic core of an electro-permanent lifting magnet (EPM), with its two windings.
 *
 * <p><b>Magnetic circuit.</b> An NdFeB magnet (hard, never switched) and an AlNiCo magnet
 * (soft enough to be reversed by a coil pulse) stand in parallel between two steel pole
 * pieces; both windings are wound round the AlNiCo. Each magnet is a flux source in parallel
 * with its own permeance, and the poles see the permeance {@code P_ext} of whatever is in
 * front of them: the open-air path {@code P_open} plus, with iron at the face, the two small
 * gaps in series, {@code P_gap = fill&middot;&mu;0 A_p / (2 (gap + G_MIN))}, and a leakage permeance
 * {@code P_leak = &mu;0 A_p / (2 g_leak)} between adjacent pole strips a millimetre or so apart (it carries flux
 * between the poles but none in front of the face, and keeps the AlNiCo's demagnetising field below Hc when the face is bare). The magnetic
 * potential across the pole pieces is
 * <pre>  F = (P_a N (i1 - i2) + m &Phi;_A + &Phi;_N) / (P_a + P_n + P_ext)</pre>
 * where {@code m} in [-1, 1] is the AlNiCo's magnetisation (+1: along the NdFeB). With
 * {@code m = +1} the two fluxes add and leave through the face; with {@code m = -1} the AlNiCo
 * almost cancels the NdFeB's flux, which circulates inside the magnet and the face lets go.
 *
 * <p><b>Windings.</b> The grab winding (terminals 0, 1; current i1 from 0 to 1) and the
 * release winding (terminals 2, 3; i2) are wound opposite, so the coil MMF is
 * {@code N (i1 - i2)}. The flux linked by both is the AlNiCo's:
 * {@code &lambda;1 = N &Phi;_a = L (i1 - i2) + &lambda;0}, {@code &lambda;2 = -&lambda;1}, with
 * {@code L = N&sup2; P_a (1 - P_a/&Sigma;)} (which falls as the face opens: iron at the face makes the
 * coil much more inductive) and {@code &lambda;0 = N (m &Phi;_A - P_a (m &Phi;_A + &Phi;_N)/&Sigma;)}. The branch
 * equations are
 * <pre>  V1 = R1 i1 + d&lambda;/dt,   V2 = R2 i2 - d&lambda;/dt.</pre>
 * {@code &lambda;0} is part of the flux that is integrated, so a change of the magnetisation, or of the load
 * between two steps, induces the EMF that this real flux change induces across the windings: the AlNiCo
 * turning takes volt-seconds (2 N &Phi;<sub>a</sub> &asymp; 120 V&middot;s) from the supply. The coupled stamp is the
 * 2&times;2 matrix {@code L [[1,-1],[-1,1]]} plus R on the diagonal; with R1, R2 &gt; 0 it is never singular.
 *
 * <p><b>Hysteresis.</b> The AlNiCo's own field is {@code H_a = (N (i1 - i2) - F) / l_a}. The magnetisation
 * follows the <em>play operator</em>
 * {@code m = clamp(m_prev, tanh((H_a - Hc)/h_w), tanh((H_a + Hc)/h_w))}: it does not move while H_a stays between
 * the two edges (a magnet remembers), is driven to +1 by a field well above +Hc and to -1 by one
 * well below -Hc, and a pulse that only just reaches the edge leaves it partly magnetised. The
 * NdFeB's own field acts back on the AlNiCo (it is the demagnetising field of the open circuit).
 *
 * <p><b>Implicit switching.</b> The magnetisation is not updated after the step but solved inside it:
 * m depends on H_a, which depends on the branch currents and on m itself (through F), so each Newton
 * iteration solves {@code m = play(m_prev, H_a(i, m))} (monotone, by bisection) and linearises
 * the flux {@code &lambda;(i)} with the slope {@code L + N &Phi;_A (1 - P_a/&Sigma;) dm/di}. While the AlNiCo is
 * turning that slope is tens of henries (the switching inductance: the coil must supply the
 * volt-seconds of the flux reversal, so the current plateaus near the coercive field and the
 * clamp varistor of an opened winding takes the energy), and outside the switching band it is just L.
 * That makes switching as fast as the circuit allows and no faster, whatever the step; there is no explicit
 * lag and no jump to reject. Integration is backward Euler throughout (as {@link FieldWinding}: the
 * trapezoidal rule rings against the kinks of the play operator). {@link #maxStep} still holds the
 * steps to a few milliseconds so the pulse is resolved in time.
 */
public class EpmCore extends Element {
    public static final double MU0 = 4e-7 * Math.PI;
    /** Air gap that stays at contact (surface roughness, paint), metres. */
    public static final double G_MIN = 0.5e-3;
    /** Longest sub-step the switching is followed with, seconds. */
    public static final double MAX_STEP = 5e-3;

    /**
     * Geometry and materials, SI.
     *
     * @param turns N, turns of each winding
     * @param alnicoArea A_a, m&sup2;
     * @param alnicoLength l_a, m
     * @param alnicoBr remanence of the AlNiCo, tesla
     * @param alnicoMu recoil relative permeability of the AlNiCo
     * @param coercivity Hc, the field at which the AlNiCo switches, A/m
     * @param switchingWidth h_w, the width of its switching, A/m
     * @param ndfebArea A_n, m&sup2;
     * @param ndfebLength l_n, m
     * @param ndfebBr remanence of the NdFeB, tesla
     * @param ndfebMu recoil relative permeability of the NdFeB
     * @param poleArea A_p, area of one polarity of the face, m&sup2;
     * @param openGap g_open, effective air path from pole to pole with nothing at the face, m
     * @param leakGap g_leak, air gap between adjacent pole strips, m: a leakage path that carries flux
     *                between the poles but reaches nothing in front of the face
     */
    public record Geometry(double turns, double alnicoArea, double alnicoLength, double alnicoBr, double alnicoMu,
                           double coercivity, double switchingWidth, double ndfebArea, double ndfebLength,
                           double ndfebBr, double ndfebMu, double poleArea, double openGap,
                           double leakGap) {
        /** A block-sized lifting magnet: NdFeB beside a long AlNiCo 5 bar, a 0.875 m &times; 0.8 m face, pole strips 1.3 mm apart. */
        public static final Geometry DEFAULT = new Geometry(400, 0.20, 0.10, 1.25, 3.0, 51e3, 10e3,
            0.19, 0.04, 1.30, 1.05, 0.35, 0.08, 1.3e-3);

        public Geometry {
            if (!(turns > 0) || !(alnicoArea > 0) || !(alnicoLength > 0) || !(alnicoBr > 0) || !(alnicoMu >= 1)
                || !(coercivity > 0) || !(switchingWidth > 0) || !(ndfebArea > 0) || !(ndfebLength > 0)
                || !(ndfebBr > 0) || !(ndfebMu >= 1) || !(poleArea > 0) || !(openGap > 0) || !(leakGap > 0)) {
                throw new IllegalArgumentException("bad EPM geometry");
            }
        }
    }

    private final Geometry geo;
    private final double pA;
    private final double pN;
    private final double pOpen;
    private final double pLeak;
    private final double phiA;
    private final double phiN;

    private double r1;
    private double r2;
    private volatile double gap = 1;
    private volatile double fill;
    private double pGap;
    private double sigma;
    private double lm;       // L, the inductance of the pair

    private double m;        // committed magnetisation
    private double i1;
    private double i2;
    private double c1;       // committed currents
    private double c2;
    private double lambdaPrev;   // flux linkage at the end of the last step
    private double lastDm;
    private double h;            // length of the step being solved
    private double lastD = Double.NaN;
    private double lastInc = Double.NaN;

    public EpmCore(int a1, int b1, int a2, int b2, Geometry geo, double r1, double r2, double magnetisation,
                   double i1, double i2) {
        super(a1, b1, a2, b2);
        if (!(r1 > 0) || !(r2 > 0)) {
            throw new IllegalArgumentException("bad winding resistance");
        }
        this.geo = geo;
        this.r1 = r1;
        this.r2 = r2;
        this.pA = MU0 * geo.alnicoMu() * geo.alnicoArea() / geo.alnicoLength();
        this.pN = MU0 * geo.ndfebMu() * geo.ndfebArea() / geo.ndfebLength();
        this.pOpen = MU0 * geo.poleArea() / (2 * geo.openGap());
        this.pLeak = MU0 * geo.poleArea() / (2 * geo.leakGap());
        this.phiA = geo.alnicoBr() * geo.alnicoArea();
        this.phiN = geo.ndfebBr() * geo.ndfebArea();
        this.m = Math.max(-1, Math.min(1, magnetisation));
        this.i1 = i1;
        this.i2 = i2;
        this.c1 = i1;
        this.c2 = i2;
        applyLoad(1, 0);
        this.lambdaPrev = linkage(i1, i2);
    }

    public Geometry geometry() {
        return geo;
    }

    private void applyLoad(double gapMetres, double fillFraction) {
        this.gap = gapMetres;
        this.fill = fillFraction;
        this.pGap = fillFraction * MU0 * geo.poleArea() / (2 * (gapMetres + G_MIN));
        this.sigma = pA + pN + pOpen + pLeak + pGap;
        this.lm = geo.turns() * geo.turns() * pA * (1 - pA / sigma);
    }

    /**
     * Puts iron at the face: {@code gapMetres} between it and the poles (plus {@link #G_MIN}),
     * covering {@code fill} (0 to 1) of the face. Call between ticks. The flux linkage is
     * continuous, so the windings take up the change: with them open the clamp varistors do, with the
     * supply behind them the current does.
     */
    public void setLoad(double gapMetres, double fillFraction) {
        if (!(gapMetres >= 0) || Double.isNaN(fillFraction)) {
            throw new IllegalArgumentException("bad load");
        }
        applyLoad(gapMetres, Math.max(0, Math.min(1, fillFraction)));
        requestRestamp();
    }

    /**
     * Sets the load of a core just built (a network rebuild): the flux linkage is taken at the
     * new load, so nothing is induced. {@link #setLoad} is for a load that changes while it runs.
     */
    public void initialLoad(double gapMetres, double fillFraction) {
        applyLoad(gapMetres, Math.max(0, Math.min(1, fillFraction)));
        lambdaPrev = linkage(c1, c2);
    }

    public double gap() {
        return gap;
    }

    public double fill() {
        return fill;
    }

    public void setGrabResistance(double r) {
        if (r != r1 && r > 0) {
            r1 = r;
            requestRestamp();
        }
    }

    public void setReleaseResistance(double r) {
        if (r != r2 && r > 0) {
            r2 = r;
            requestRestamp();
        }
    }

    public double grabResistance() {
        return r1;
    }

    public double releaseResistance() {
        return r2;
    }

    // ---- state ----------------------------------------------------------------

    /** The AlNiCo's magnetisation, -1 (against the NdFeB) to +1 (along it). */
    public double magnetisation() {
        return m;
    }

    /** Sets the magnetisation (a restore); the flux linkage follows without an induced kick. */
    public void setMagnetisation(double magnetisation) {
        m = Math.max(-1, Math.min(1, magnetisation));
        lambdaPrev = linkage(c1, c2);
        requestRestamp();
    }

    private double mmf(double a, double b) {
        return geo.turns() * (a - b);
    }

    private double potential(double a, double b, double mag) {
        return (pA * mmf(a, b) + mag * phiA + phiN) / sigma;
    }

    private double linkage(double a, double b) {
        return geo.turns() * fluxInAlnico(a, b, m);
    }

    private double fluxInAlnico(double a, double b, double mag) {
        return pA * (mmf(a, b) - potential(a, b, mag)) + mag * phiA;
    }

    /** Magnetic potential across the pole pieces, ampere-turns. */
    public double potential() {
        return potential(i1, i2, m);
    }

    /** Flux in the AlNiCo (linked by both windings), webers. */
    public double alnicoFlux() {
        return fluxInAlnico(i1, i2, m);
    }

    /** Flux crossing the gaps into iron at the face, webers. */
    public double gapFlux() {
        return potential() * pGap;
    }

    /** Flux crossing between adjacent pole strips, which reaches nothing in front of the face, webers. */
    public double leakFlux() {
        return potential() * pLeak;
    }

    /** Flux leaving the face into open air (far-reaching, what items see), webers. */
    public double openFlux() {
        return potential() * pOpen;
    }

    /** Inductance of the winding pair, henries. */
    public double inductance() {
        return lm;
    }

    /** The AlNiCo's own field, A/m (negative: demagnetising). */
    public double alnicoField() {
        return (mmf(i1, i2) - potential()) / geo.alnicoLength();
    }

    /** Change of the magnetisation in the last accepted step. */
    public double stepJump() {
        return lastDm;
    }

    public double current1() {
        return i1;
    }

    public double current2() {
        return i2;
    }

    // ---- implicit magnetisation ---------------------------------------------------

    private double betaFactor() {
        return 1 - pA / sigma;
    }

    /** The AlNiCo's field for a winding MMF difference of {@code d} turns-amps and magnetisation {@code mag}. */
    private double fieldFor(double d, double mag) {
        return (geo.turns() * d * betaFactor() - (mag * phiA + phiN) / sigma) / geo.alnicoLength();
    }

    private double lowerEdge(double field) {
        return Math.tanh((field - geo.coercivity()) / geo.switchingWidth());
    }

    private double upperEdge(double field) {
        return Math.tanh((field + geo.coercivity()) / geo.switchingWidth());
    }

    /** Result of {@link #solveMagnetisation}: the magnetisation and how it moves with the current difference. */
    private double solvedM;
    private double solvedSlope;

    /**
     * Solves {@code m = clamp(m_prev, lower(H(d, m)), upper(H(d, m)))} for the current difference
     * {@code d = i1 - i2} (H falls as m rises, so the root is unique) and its derivative dm/dd.
     */
    private void solveMagnetisation(double d) {
        double lo = -1;
        double hi = 1;
        for (int k = 0; k < 60; k++) {
            double mid = 0.5 * (lo + hi);
            double f = fieldFor(d, mid);
            double target = Math.max(lowerEdge(f), Math.min(upperEdge(f), m));
            if (mid > target) {
                hi = mid;
            } else {
                lo = mid;
            }
        }
        double root = 0.5 * (lo + hi);
        double f = fieldFor(d, root);
        double l = lowerEdge(f);
        double u = upperEdge(f);
        solvedM = root;
        solvedSlope = 0;
        if (l > m || u < m) {
            // riding an edge: m = tanh(.), so dm = t' (H_d dd + H_m dm)
            double t = (1 - root * root) / geo.switchingWidth();
            double hd = geo.turns() * betaFactor() / geo.alnicoLength();
            double hm = -phiA / (sigma * geo.alnicoLength());
            solvedSlope = t * hd / (1 - t * hm);
        }
    }

    private double lambda0(double mag) {
        return geo.turns() * (mag * phiA - pA * (mag * phiA + phiN) / sigma);
    }

    // ---- solver -----------------------------------------------------------------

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
    protected double maxStep() {
        return MAX_STEP;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int row1 = s.voltageSourceIndex(vs(0));
        int row2 = s.voltageSourceIndex(vs(1));
        s.stampMatrix(node(0), row1, 1);
        s.stampMatrix(node(1), row1, -1);
        s.stampMatrix(row1, node(0), 1);
        s.stampMatrix(row1, node(1), -1);
        s.stampMatrix(row1, row1, -r1);
        s.stampMatrix(node(2), row2, 1);
        s.stampMatrix(node(3), row2, -1);
        s.stampMatrix(row2, node(2), 1);
        s.stampMatrix(row2, node(3), -1);
        s.stampMatrix(row2, row2, -r2);
    }

    @Override
    protected void startIteration(double dt) {
        h = dt;
        i1 = c1;
        i2 = c2;
        lastD = Double.NaN;
        lastInc = Double.NaN;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double d = i1 - i2;
        solveMagnetisation(d);
        double lambda = lm * d + lambda0(solvedM);
        double inc = lm + geo.turns() * phiA * betaFactor() * solvedSlope;
        double kk = inc / h;
        int row1 = s.voltageSourceIndex(vs(0));
        int row2 = s.voltageSourceIndex(vs(1));
        // row1: V1 - (R1 + inc/h) i1 + (inc/h) i2 = (lambda - inc d - lambdaPrev)/h;  row2 mirrors it
        double rhs = (lambda - inc * d - lambdaPrev) / h;
        s.stampMatrix(row1, row1, -kk);
        s.stampMatrix(row1, row2, kk);
        s.stampMatrix(row2, row1, kk);
        s.stampMatrix(row2, row2, -kk);
        s.stampRightSide(row1, rhs);
        s.stampRightSide(row2, -rhs);
        if (Iteration.movedFar(lastInc, inc)) {
            it.jacobianMoved();
        }
        lastInc = inc;
        if (!(Math.abs(d - lastD) <= 1e-6 * (1 + Math.abs(d)))) {
            it.notConverged();
        }
        lastD = d;
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        if (index == 0) {
            i1 = current;
        } else {
            i2 = current;
        }
    }

    @Override
    protected void stepFinished(double dt) {
        solveMagnetisation(i1 - i2);
        lastDm = solvedM - m;
        m = solvedM;
        lambdaPrev = linkage(i1, i2);
        c1 = i1;
        c2 = i2;
    }

    @Override
    protected void rollback() {
        i1 = c1;
        i2 = c2;
    }

    @Override
    public double current() {
        return i1;
    }

    /** Energy in the windings' linked flux (the inductive part), joules. */
    public double energy() {
        double d = i1 - i2;
        return 0.5 * lm * d * d;
    }
}
