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
 * The winding and iron of a lifting electromagnet, as one nonlinear two-terminal element.
 * Like {@link SaturableInductor} its state is the flux linkage &lambda; (the integral of the
 * voltage across it) and the current is an explicit function of it, but the function comes
 * from a magnetic circuit instead of a fitted curve:
 * <pre>
 *   &Phi; = &lambda; / N                              flux through the iron core
 *   F_ext = &Phi; / P_ext                           magnetic potential across the outside paths
 *   N i = F_ext + l_fe &middot; H_fe(&Phi; / A_c)           Ampere's law round the loop
 * </pre>
 * The outside path is the pole faces into open air ({@code P_open}) in parallel with the path
 * through whatever iron sits at the face, across the air gap ({@code P_gap}); each is two pole
 * faces in series. {@link #setLoad} moves that iron: its gap and the fraction of the face it
 * covers. Closing the gap multiplies the permeance, so the inductance rises and, flux linkage
 * being continuous, the current drops at once when an armature lands.
 *
 * <p>The iron's H(B) is a soft knee: {@code B/(&mu;0 &mu;r)} plus a softplus term that adds
 * {@code 1/&mu;0} of slope past the saturation flux density Bs, so the incremental permeability
 * falls from &mu;0&mu;r to &mu;0. The curve is continuous, odd and strictly increasing.
 *
 * <p>The element stamps a conductance and a current source (a companion model of the flux
 * integral, trapezoidal normally and backward Euler after a jump), so it has no branch current.
 */
public class MagnetCore extends Element {
    public static final double MU0 = 4e-7 * Math.PI;
    /** Residual gap of scale, paint and roughness that even iron in contact keeps, metres. */
    public static final double G_MIN = 0.5e-3;

    /**
     * Construction of the magnet.
     *
     * @param turns N, turns of the winding
     * @param poleArea A_p, area of each of the two pole faces (inner pole and outer ring), m&sup2;
     * @param coreArea A_c, cross-section of the iron core, m&sup2;
     * @param ironPath l_fe, length of the iron path, metres
     * @param muR relative permeability of the iron below saturation
     * @param satFlux Bs, saturation flux density, tesla
     * @param satWidth w, width of the knee, tesla
     * @param openGap g_open, effective air path from pole to pole when nothing is at the face, metres
     */
    public record Geometry(double turns, double poleArea, double coreArea, double ironPath, double muR,
                           double satFlux, double satWidth, double openGap) {
        /** A pot-type lifting magnet filling one 1 m block, its face 0.875 m across, cast-steel body. */
        public static final Geometry DEFAULT = new Geometry(1600, Math.PI * 0.25 * 0.25, Math.PI * 0.25 * 0.25,
            0.6, 1500, 1.6, 0.12, 0.08);

        public Geometry {
            if (!(turns > 0) || !(poleArea > 0) || !(coreArea > 0) || !(ironPath > 0) || !(muR >= 1)
                || !(satFlux > 0) || !(satWidth > 0) || !(openGap > 0)) {
                throw new IllegalArgumentException("bad magnet geometry");
            }
        }
    }

    private final Geometry geo;
    private final double pOpen;
    private volatile double gap = 1;
    private volatile double fill;
    private double pExt;
    private double pGap;
    private final double knee;

    private double flux;          // at the end of the last finished step
    private double voltage;       // across it at the end of the last finished step
    private double stepFlux;      // flux the present iterate implies
    private double lastIterVolts;
    private double lastSlope;
    private double current;
    private boolean trap;
    private double dt;

    public MagnetCore(int a, int b, Geometry geo, double initialFlux) {
        super(a, b);
        this.geo = geo;
        this.pOpen = MU0 * geo.poleArea() / (2 * geo.openGap());
        this.knee = geo.turns() * geo.satFlux() * geo.coreArea();
        this.flux = initialFlux;
        this.stepFlux = initialFlux;
        applyLoad(1, 0);
    }

    public Geometry geometry() {
        return geo;
    }

    /**
     * Puts iron at the face: {@code gapMetres} between it and the poles (plus {@link #G_MIN}),
     * covering {@code fill} (0 to 1) of the face. Call between ticks. The flux linkage is kept,
     * so the current jumps to what the new circuit needs for it.
     */
    public void setLoad(double gapMetres, double fill) {
        if (!(gapMetres >= 0) || Double.isNaN(fill)) {
            throw new IllegalArgumentException("bad load");
        }
        applyLoad(gapMetres, Math.max(0, Math.min(1, fill)));
        requestRestamp();
    }

    private void applyLoad(double gapMetres, double fill) {
        this.gap = gapMetres;
        this.fill = fill;
        this.pGap = fill * MU0 * geo.poleArea() / (2 * (gapMetres + G_MIN));
        this.pExt = pOpen + pGap;
    }

    private static double softplus(double x) {
        return x > 30 ? x : Math.log1p(Math.exp(x));
    }

    private static double sigmoid(double x) {
        return x >= 0 ? 1 / (1 + Math.exp(-x)) : Math.exp(x) / (1 + Math.exp(x));
    }

    /** Field strength in the iron at flux density {@code b}, A/m. */
    double fieldStrength(double b) {
        double ab = Math.abs(b);
        double w = geo.satWidth(), bs = geo.satFlux();
        double h = ab / (MU0 * geo.muR())
            + (w / MU0) * (softplus((ab - bs) / w) - softplus(-bs / w));
        return Math.copySign(h, b);
    }

    /** Winding current that holds flux linkage {@code lambda}, amps. */
    public double currentFor(double lambda) {
        double phi = lambda / geo.turns();
        return (phi / pExt + geo.ironPath() * fieldStrength(phi / geo.coreArea())) / geo.turns();
    }

    /** di/d&lambda;, 1/henry. */
    public double slope(double lambda) {
        double n = geo.turns();
        double b = Math.abs(lambda / n / geo.coreArea());
        double dhdb = 1 / (MU0 * geo.muR()) + sigmoid((b - geo.satFlux()) / geo.satWidth()) / MU0;
        return (1 / pExt + geo.ironPath() / geo.coreArea() * dhdb) / (n * n);
    }

    /** Committed flux linkage, Wb-turns. */
    public double flux() {
        return flux;
    }

    /** Restores the flux linkage (a loaded game); call between ticks. */
    public void setFlux(double lambda) {
        flux = lambda;
        stepFlux = lambda;
        requestRestamp();
    }

    /** Flux in the core, Wb, at the latest step. */
    public double coreFlux() {
        return stepFlux / geo.turns();
    }

    /** Flux density in the core, T. */
    public double fluxDensityCore() {
        return coreFlux() / geo.coreArea();
    }

    private double potential() {
        return coreFlux() / pExt;
    }

    /** Flux that crosses the air gap into iron at the face, Wb. */
    public double gapFlux() {
        return potential() * pGap;
    }

    /** Flux that leaves the poles into open space, Wb. */
    public double openFlux() {
        return potential() * pOpen;
    }

    /** Core flux density over saturation flux density: past 1 the iron is saturating. */
    public double saturation() {
        return Math.abs(fluxDensityCore()) / geo.satFlux();
    }

    /** Incremental inductance at the latest step, henries. */
    public double inductance() {
        return 1 / slope(stepFlux);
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
    protected void startIteration(double dt) {
        this.dt = dt;
        trap = trapezoidalStep();
        lastIterVolts = voltage;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = volts(0) - volts(1);
        // keep each Newton move in flux to a fraction of the knee, past which the curve is steep
        double k = trap ? dt / 2 : dt;
        double base = flux + (trap ? k * voltage : 0);
        double maxStep = 0.05 * knee / k;
        if (Math.abs(base + k * v) > knee && Math.abs(v - lastIterVolts) > maxStep) {
            v = lastIterVolts + Math.copySign(maxStep, v - lastIterVolts);
            it.notConverged();
        }
        if (Math.abs(v - lastIterVolts) > 1e-4 * (1 + Math.abs(v))) {
            it.notConverged();
        }
        lastIterVolts = v;
        double lambda = base + k * v;
        double i = currentFor(lambda);
        double g = slope(lambda) * k;
        if (Iteration.movedFar(lastSlope, g)) {
            it.jacobianMoved();
        }
        lastSlope = g;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
    }

    @Override
    protected void calculateCurrent() {
        double v = volts(0) - volts(1);
        double k = trap ? dt / 2 : dt;
        stepFlux = flux + (trap ? k * voltage : 0) + k * v;
        current = currentFor(stepFlux);
    }

    @Override
    protected void stepFinished(double dt) {
        flux = stepFlux;
        voltage = volts(0) - volts(1);
    }

    @Override
    public double current() {
        return current;
    }
}
