package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A two-winding (split-phase) induction machine in the time domain, solved from its
 * flux equations rather than an equivalent circuit at a given slip.
 *
 * <p>The main winding sits across terminals {@code line} and {@code neutral}; the
 * auxiliary winding, at right angles to it, across {@code aux} and {@code neutral}
 * (the device feeds {@code aux} through capacitors, which shift its current ahead of
 * the main winding's and so make the field turn). In the stator frame:
 * <pre>
 *   v_s = R_s i_s + d&psi;_s/dt                    &psi;_s = L_s i_s + L_m i_r
 *   0   = R_r i_r + d&psi;_r/dt + &omega; J &psi;_r          &psi;_r = L_r i_r + L_m i_s
 * </pre>
 * with &omega; the rotor's electrical speed. The four winding currents are unknowns of the
 * network, so starting current, the pull-up from standstill, slip under load,
 * breakdown, the double-frequency torque of a single-phase supply and running on as a
 * generator above synchronous speed all come out of the solve. The rotor obeys
 * 2H&nbsp;d&omega;/dt = T<sub>e</sub> - T<sub>load</sub>, with
 * T<sub>e</sub> = &omega;<sub>s</sub>L<sub>m</sub>(i<sub>a</sub>i<sub>r&beta;</sub> - i<sub>b</sub>i<sub>r&alpha;</sub>).
 * J turns a vector a quarter turn from the main winding's axis toward the auxiliary's, so
 * positive &omega; turns the rotor from the auxiliary axis toward the main one: the way the
 * field turns when the auxiliary current leads, as the capacitors make it.
 */
public class InductionMachine extends Element {
    /** Winding currents, rotor speed and the integrator history, owned by the device. */
    public static final class State {
        public double ia, ib, ira, irb;
        /** Rotor electrical speed, rad/s. */
        public double omega;
        // flux derivatives at the end of the last step, for the trapezoidal rule
        double ga, gb, gra, grb;
        /** Electromagnetic torque at the last step, per unit of the rating's torque. */
        public double torquePu;
        /** Mechanical power at the shaft at the last step, watts. */
        public double shaftPower;
        /** Running integrals of torque (per unit) and shaft power over time, for averages. */
        public double torqueIntegral, powerIntegral, span;
    }

    private final double rs, rr, ls, lr, lm;
    private final double ratedOmega;
    private final double ratedVa;
    private final double inertiaH;
    private final State state;

    /** Load torque, per unit, opposing rotation (set by the device from the shaft's load). */
    private double loadTorquePu;
    private double frictionPu = 0.01;

    private double k;     // 1 / (theta h)
    private double beta;  // (1 - theta) / theta
    private double omega; // used for this step
    private double rhsA, rhsB, rhsRa, rhsRb;
    private double ia, ib, ira, irb;

    /**
     * Parameters in ohms and henries per winding (each winding carries half the rating).
     *
     * @param ratedHz  supply frequency the rating refers to; the synchronous speed is 2&pi; times it
     * @param inertiaH stored energy at synchronous speed over the rating, seconds
     */
    public InductionMachine(int line, int neutral, int aux, double rs, double rr, double ls, double lr, double lm,
                            double ratedVa, double ratedHz, double inertiaH, State state) {
        super(line, neutral, aux);
        this.rs = rs;
        this.rr = rr;
        this.ls = ls;
        this.lr = lr;
        this.lm = lm;
        this.ratedVa = ratedVa;
        this.ratedOmega = 2 * Math.PI * ratedHz;
        this.inertiaH = inertiaH;
        this.state = state;
        this.ia = state.ia;
        this.ib = state.ib;
        this.ira = state.ira;
        this.irb = state.irb;
    }

    public State state() {
        return state;
    }

    /** Load torque on the shaft in per unit of the rating's torque, opposing rotation. */
    public void setLoadTorquePu(double t) {
        loadTorquePu = Math.max(0, t);
    }

    public double loadTorquePu() {
        return loadTorquePu;
    }

    /** Synchronous electrical speed at the rated frequency, rad/s. */
    public double ratedOmega() {
        return ratedOmega;
    }

    @Override
    protected int voltageSourceCount() {
        return 4;
    }

    @Override
    public boolean isNonLinear() {
        // the speed terms change from step to step
        return true;
    }

    @Override
    protected boolean fixedInStep() {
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
        boolean trap = trapezoidalStep();
        double theta = trap ? 0.5 : 1;
        k = 1 / (theta * dt);
        beta = (1 - theta) / theta;
        int a = s.voltageSourceIndex(vs(0)), b = s.voltageSourceIndex(vs(1));
        int ra = s.voltageSourceIndex(vs(2)), rb = s.voltageSourceIndex(vs(3));
        // the stator currents enter at line / aux and leave at neutral
        s.stampMatrix(node(0), a, 1);
        s.stampMatrix(node(1), a, -1);
        s.stampMatrix(node(2), b, 1);
        s.stampMatrix(node(1), b, -1);
        s.stampMatrix(a, node(0), 1);
        s.stampMatrix(a, node(1), -1);
        s.stampMatrix(a, a, -rs - k * ls);
        s.stampMatrix(a, ra, -k * lm);
        s.stampMatrix(b, node(2), 1);
        s.stampMatrix(b, node(1), -1);
        s.stampMatrix(b, b, -rs - k * ls);
        s.stampMatrix(b, rb, -k * lm);
        s.stampMatrix(ra, ra, -rr - k * lr);
        s.stampMatrix(ra, a, -k * lm);
        s.stampMatrix(rb, rb, -rr - k * lr);
        s.stampMatrix(rb, b, -k * lm);
    }

    @Override
    protected void startIteration(double dt) {
        omega = state.omega;
        State st = state;
        double psa = ls * st.ia + lm * st.ira;
        double psb = ls * st.ib + lm * st.irb;
        double pra = lr * st.ira + lm * st.ia;
        double prb = lr * st.irb + lm * st.ib;
        rhsA = -k * psa - beta * st.ga;
        rhsB = -k * psb - beta * st.gb;
        rhsRa = -k * pra - beta * st.gra;
        rhsRb = -k * prb - beta * st.grb;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        int a = s.voltageSourceIndex(vs(0)), b = s.voltageSourceIndex(vs(1));
        int ra = s.voltageSourceIndex(vs(2)), rb = s.voltageSourceIndex(vs(3));
        s.stampMatrix(ra, rb, omega * lr);
        s.stampMatrix(ra, b, omega * lm);
        s.stampMatrix(rb, ra, -omega * lr);
        s.stampMatrix(rb, a, -omega * lm);
        s.stampRightSide(a, rhsA);
        s.stampRightSide(b, rhsB);
        s.stampRightSide(ra, rhsRa);
        s.stampRightSide(rb, rhsRb);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        switch (index) {
            case 0 -> ia = current;
            case 1 -> ib = current;
            case 2 -> ira = current;
            default -> irb = current;
        }
    }

    @Override
    protected void stepFinished(double dt) {
        State st = state;
        double va = volts(0) - volts(1);
        double vb = volts(2) - volts(1);
        double pra = lr * ira + lm * ia;
        double prb = lr * irb + lm * ib;
        st.ga = va - rs * ia;
        st.gb = vb - rs * ib;
        st.gra = -rr * ira + omega * prb;
        st.grb = -rr * irb - omega * pra;
        st.ia = ia;
        st.ib = ib;
        st.ira = ira;
        st.irb = irb;
        // the rotor: 2H dw/dt = Te - Tload
        double teNow = ratedOmega * lm * (ia * irb - ib * ira) / ratedVa;
        // torque over the step by the trapezoid rule (one end alone biases it on adaptive steps)
        double te = 0.5 * (teNow + st.torquePu);
        double wPu = omega / ratedOmega;
        double opposing = (loadTorquePu + frictionPu) * Math.tanh(wPu / 0.005);
        double next = omega + ratedOmega * dt * (te - opposing) / (2 * inertiaH);
        if (loadTorquePu + frictionPu > Math.abs(te) && Math.signum(next) != Math.signum(omega) && omega != 0) {
            next = 0; // friction and load stop it; they don't drive it backward
        }
        st.omega = next;
        st.torquePu = teNow;
        st.shaftPower = te * ratedVa * wPu;
        st.torqueIntegral += te * dt;
        st.powerIntegral += st.shaftPower * dt;
        st.span += dt;
    }

    @Override
    protected void rollback() {
        ia = state.ia;
        ib = state.ib;
        ira = state.ira;
        irb = state.irb;
    }

    /** Main-winding current (line to neutral). */
    @Override
    public double current() {
        return ia;
    }

    public double auxCurrent() {
        return ib;
    }

    /** Current drawn from the line terminal: both windings return through neutral. */
    public double lineCurrent() {
        return ia + ib;
    }
}
