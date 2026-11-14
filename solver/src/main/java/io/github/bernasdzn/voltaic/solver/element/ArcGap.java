package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * An electric arc between electrodes, quasi-static: below the arc voltage the gap
 * barely conducts, above it the current climbs steeply, so while the arc burns the
 * voltage across it sits near &plusmn;V<sub>arc</sub> whatever the current. Fed through a
 * reactor, that makes the flat-topped voltage and the distorted, harmonic-rich current
 * of a real arc furnace; the arc goes out near every current zero and strikes again
 * once the supply has swung past V<sub>arc</sub> the other way. The arc voltage grows with
 * the arc's length, which the electrode regulator (and the scrap caving in) keeps
 * changing: that is the flicker.
 */
public class ArcGap extends Element {
    private double arcVoltage;
    private final double onConductance;
    private final double offConductance;
    private final double softness; // volts over which the arc strikes
    private double lastVolts;
    private double lastSlope;

    public ArcGap(int a, int b, double arcVoltage, double onResistance, double offResistance) {
        super(a, b);
        this.arcVoltage = arcVoltage;
        this.onConductance = 1 / onResistance;
        this.offConductance = 1 / offResistance;
        this.softness = Math.max(1, 0.02 * arcVoltage);
    }

    public double arcVoltage() {
        return arcVoltage;
    }

    /** Sets the arc voltage (longer arc, higher voltage). 0 or less: no arc, the gap is open. */
    public void setArcVoltage(double v) {
        arcVoltage = v;
    }

    private double currentFor(double v) {
        double i = offConductance * v;
        if (arcVoltage > 0) {
            double x = (Math.abs(v) - arcVoltage) / softness;
            // softplus: zero below the arc voltage, a straight line of the on-conductance above
            double over = x > 30 ? x : Math.log1p(Math.exp(x));
            i += Math.copySign(onConductance * softness * over, v);
        }
        return i;
    }

    private double slope(double v) {
        double g = offConductance;
        if (arcVoltage > 0) {
            double x = (Math.abs(v) - arcVoltage) / softness;
            g += onConductance / (1 + Math.exp(-x));
        }
        return g;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = volts(0) - volts(1);
        // the arc's curve is a knee: from below it, where the gap barely conducts, Newton
        // would leap far up the steep branch, so strike just past the knee first. Above
        // the knee the curve is nearly straight and needs no help
        double limit = 2 * softness;
        boolean wasBurning = Math.abs(lastVolts) >= arcVoltage && Math.signum(lastVolts) == Math.signum(v);
        if (arcVoltage > 0 && !wasBurning && Math.abs(v) > arcVoltage + limit) {
            v = Math.copySign(arcVoltage + limit, v);
            it.notConverged();
        }
        if (Math.abs(v - lastVolts) > 1e-3 * (1 + Math.abs(v))) {
            it.notConverged();
        }
        lastVolts = v;
        double g = slope(v);
        if (Iteration.movedFar(lastSlope, g)) {
            it.jacobianMoved();
        }
        lastSlope = g;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), currentFor(v) - g * v);
    }

    @Override
    public double current() {
        return currentFor(voltageDiff());
    }
}
