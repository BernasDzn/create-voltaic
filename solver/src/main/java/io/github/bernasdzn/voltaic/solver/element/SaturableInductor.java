package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * An iron-cored inductor that saturates: its flux linkage &lambda; is the integral of the
 * voltage across it, and the current it takes is
 * i = (&lambda;/L)(1 + (|&lambda;|/&lambda;<sub>knee</sub>)<sup>q</sup>). Below the knee it is an
 * ordinary inductor; past it the current climbs steeply. A transformer's magnetizing
 * branch: switched on at the wrong moment of the wave (or fed DC) its core is driven
 * past the knee and it draws an inrush many times its rating.
 */
public class SaturableInductor extends Element {
    private final double inductance;
    private final double knee;
    private final double exponent;
    private double flux;          // at the end of the last finished step
    private double voltage;       // across it at the end of the last finished step
    private double stepFlux;      // flux the present iterate implies
    private double lastIterVolts;
    private double lastSlope;
    private double current;
    private boolean trap;
    private double dt;

    public SaturableInductor(int a, int b, double inductance, double kneeFlux, double exponent, double initialFlux) {
        super(a, b);
        if (!(inductance > 0) || !(kneeFlux > 0) || !(exponent >= 2)) {
            throw new IllegalArgumentException("bad saturable inductor");
        }
        this.inductance = inductance;
        this.knee = kneeFlux;
        this.exponent = exponent;
        this.flux = initialFlux;
        this.stepFlux = initialFlux;
    }

    public double flux() {
        return flux;
    }

    /** Flux over the knee: past 1 the core is saturating. */
    public double saturation() {
        return Math.abs(flux) / knee;
    }

    private double currentFor(double lambda) {
        return lambda / inductance * (1 + Math.pow(Math.abs(lambda) / knee, exponent));
    }

    private double slope(double lambda) {
        return (1 + (exponent + 1) * Math.pow(Math.abs(lambda) / knee, exponent)) / inductance;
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
