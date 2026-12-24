package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A resistance and an inductance in series, solved as one branch whose current is
 * an unknown of its own: V(a) - V(b) = R&middot;i + L&middot;di/dt, with i flowing from a to b.
 * A winding, a reactor or a line. Its resistance and inductance can change (a tap,
 * an arc's length): the circuit restamps.
 */
public class SeriesRl extends Element {
    private double resistance;
    private double inductance;
    private double current;
    private double committedCurrent;
    private double inductorVolts;
    private double committedInductorVolts;
    private double history;
    private final boolean damped;
    private boolean trap;

    public SeriesRl(int a, int b, double resistance, double inductance) {
        this(a, b, resistance, inductance, 0);
    }

    public SeriesRl(int a, int b, double resistance, double inductance, double initialCurrent) {
        this(a, b, resistance, inductance, initialCurrent, false);
    }

    /**
     * @param damped backward Euler always, for a coil something may switch off: with nowhere for
     *     its current to go, the trapezoidal rule throws its voltage to and fro at every step for good
     */
    public SeriesRl(int a, int b, double resistance, double inductance, double initialCurrent, boolean damped) {
        super(a, b);
        if (!(resistance >= 0) || !(inductance >= 0) || resistance + inductance <= 0) {
            throw new IllegalArgumentException("bad R-L branch");
        }
        this.damped = damped;
        this.resistance = resistance;
        this.inductance = inductance;
        this.current = initialCurrent;
        this.committedCurrent = initialCurrent;
    }

    public double resistance() {
        return resistance;
    }

    public double inductance() {
        return inductance;
    }

    public void setResistance(double r) {
        if (r != resistance) {
            resistance = r;
            requestRestamp();
        }
    }

    public void setInductance(double l) {
        if (l != inductance) {
            inductance = l;
            requestRestamp();
        }
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected boolean storesEnergy() {
        return inductance > 0;
    }

    @Override
    protected boolean storesInBranchCurrent() {
        return inductance > 0;
    }

    private double lk(double dt) {
        return (trap ? 2 : 1) * inductance / dt;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        trap = !damped && trapezoidalStep();
        // row: V(a) - V(b) - (R + lk) i = -(lk i0 [+ vL0]); i leaves a through the branch
        int row = s.voltageSourceIndex(vs(0));
        s.stampMatrix(node(0), row, 1);
        s.stampMatrix(node(1), row, -1);
        s.stampMatrix(row, node(0), 1);
        s.stampMatrix(row, node(1), -1);
        s.stampMatrix(row, row, -(resistance + lk(dt)));
    }

    @Override
    protected void startIteration(double dt) {
        history = -(lk(dt) * current + (trap ? inductorVolts : 0));
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampRightSide(s.voltageSourceIndex(vs(0)), history);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.current = current;
    }

    @Override
    protected void stepFinished(double dt) {
        inductorVolts = lk(dt) * (current - committedCurrent) - (trap ? committedInductorVolts : 0);
        committedCurrent = current;
        committedInductorVolts = inductorVolts;
    }

    @Override
    protected void rollback() {
        current = committedCurrent;
    }

    @Override
    public double current() {
        return current;
    }

    public double energy() {
        return 0.5 * inductance * current * current;
    }
}
