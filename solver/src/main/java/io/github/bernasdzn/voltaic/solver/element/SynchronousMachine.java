package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A single-phase synchronous machine (alternator) in the time domain.
 *
 * <p>Electrically it is an EMF behind the armature resistance and the transient
 * inductance, solved as one branch: V(positive) - V(negative) = e(t) - R&middot;i - L&middot;di/dt.
 * The EMF is a real sine taken from the rotor angle, e(t) = &radic;2&nbsp;Re{E'&middot;e<sup>j&theta;</sup>},
 * whose magnitude follows speed and field excitation, less the armature reaction:
 * the fundamental of the armature current, seen from the rotor, builds up a drop
 * j(X<sub>s</sub> - X')&middot;I over the field's transient time constant. So a fault first
 * meets only the transient reactance (with the DC offset a real short shows) and the
 * machine settles behind its synchronous reactance.
 *
 * <p>Mechanically the rotor obeys the swing equation, 2H&nbsp;d&omega;/dt = T<sub>m</sub> - T<sub>e</sub>, with
 * T<sub>e</sub> the air-gap torque from e&middot;i. The prime mover (the Create shaft) acts as a
 * speed-droop governor: it pushes torque in proportion to how far the rotor lags the
 * shaft's speed. A lone machine slows a little under load, machines in parallel share
 * load by their ratings, and a machine closed onto a live bus out of phase is pulled
 * into step by the synchronizing torque, with the swings and the current surge that go
 * with it.
 *
 * <p>All state lives in a {@link State} owned by the device, so it survives network
 * rebuilds.
 */
public class SynchronousMachine extends Element {
    /** Mutable rotor and field state, kept by the device across rebuilds. */
    public static final class State {
        /** Rotor electrical angle, radians in [0, 2&pi;). */
        public double angle;
        /** Rotor electrical speed in rad/s; NaN until the first build sets it to the shaft's. */
        public double omega = Double.NaN;
        /** Armature-reaction drop E - E' in the rotor's frame (RMS phasor, volts), real and imaginary. */
        public double reactionRe;
        public double reactionIm;
        /** Fundamental of the delivered current in the rotor's frame (RMS phasor, amps). */
        public double currentRe;
        public double currentIm;
        /** Air-gap power at the last step, watts (positive when generating). */
        public double airGapPower;
        /** Shaft power the governor delivered at the last step, watts. */
        public double shaftPower;
    }

    /** Friction and windage at rated speed, per unit of the rated torque. */
    private static final double FRICTION = 0.01;

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedOmega;
    private final double resistance;
    private final double inductance;
    private final double reactionReactance; // (Xs - X') in ohms at rated frequency
    private final double transientSeconds;
    private final double inertiaH;
    private final double droop;
    private final State state;

    private double shaftOmega; // governor set point, electrical rad/s
    private boolean coasting;
    private double excitation = 1;
    private FieldWinding field;

    // step state
    private double compR;     // R + L/h (or 2L/h)
    private double history;   // the inductor's part of the right-hand side
    private double emf;       // e(t) at the end of the step
    private double stepAngle; // rotor angle at the end of the step
    private double current;   // delivered current (out of the positive terminal)
    private double committedCurrent;
    private double inductorVolts; // L di/dt at the end of the last finished step (trapezoidal)
    private double committedInductorVolts;
    private boolean trap;
    private double h;

    /**
     * @param ratedVoltage    RMS terminal voltage at rated speed and excitation
     * @param ratedVa         rating, volt-amperes
     * @param ratedHz         electrical frequency at rated speed
     * @param resistancePu    armature resistance, per unit
     * @param transientPu     transient reactance X', per unit
     * @param synchronousPu   synchronous reactance Xs, per unit
     * @param transientSeconds how fast the armature reaction builds up
     * @param inertiaH        stored energy at rated speed over the rating, seconds
     * @param droop           speed drop, per unit, at which the governor pushes rated torque
     */
    public SynchronousMachine(int negative, int positive, double ratedVoltage, double ratedVa, double ratedHz,
                              double resistancePu, double transientPu, double synchronousPu,
                              double transientSeconds, double inertiaH, double droop, State state) {
        super(negative, positive);
        this.ratedVoltage = ratedVoltage;
        this.ratedVa = ratedVa;
        this.ratedOmega = 2 * Math.PI * ratedHz;
        double zb = ratedVoltage * ratedVoltage / ratedVa;
        this.resistance = resistancePu * zb;
        this.inductance = transientPu * zb / ratedOmega;
        this.reactionReactance = (synchronousPu - transientPu) * zb;
        this.transientSeconds = transientSeconds;
        this.inertiaH = inertiaH;
        this.droop = droop;
        this.state = state;
    }

    public State state() {
        return state;
    }

    /** Speed the shaft turns the rotor toward, as electrical rad/s. */
    public void setShaftOmega(double omega) {
        this.shaftOmega = Math.max(0, omega);
        if (Double.isNaN(state.omega)) {
            state.omega = shaftOmega;
        }
    }

    /**
     * Whether nothing drives or holds the shaft: the rotor then swings on its inertia, its
     * bearings and the network alone, without a governor.
     */
    public void setCoasting(boolean coasting) {
        this.coasting = coasting;
    }

    public void setExcitation(double excitation) {
        this.excitation = Math.max(0, excitation);
    }

    /**
     * Drives the excitation from a real field winding instead: each step the EMF follows the
     * flux its current made at the end of the step before (the field's time constant is
     * seconds, a step at most milliseconds). A reversed field reverses the EMF.
     */
    public void setField(FieldWinding field) {
        this.field = field;
    }

    /** Rotor electrical frequency in hertz. */
    public double frequency() {
        double w = state.omega;
        return Double.isNaN(w) ? 0 : w / (2 * Math.PI);
    }

    /** Open-circuit EMF magnitude (RMS) at the present rotor speed and excitation. */
    public double openCircuitEmf() {
        double w = Double.isNaN(state.omega) ? 0 : state.omega;
        return ratedVoltage * (w / ratedOmega) * excitation;
    }

    /** EMF at simulated time t, given the rotor turns at its present speed until then. */
    private double emfAt(double angle) {
        double e = openCircuitEmf();
        double re = e - state.reactionRe;
        double im = -state.reactionIm;
        return Math.sqrt(2) * (re * Math.cos(angle) - im * Math.sin(angle));
    }

    /**
     * The EMF is a sine: follow it at least 32 times a cycle, or a lightly loaded machine
     * (whose small current lets the step grow) is sampled so coarsely that the meters read
     * its peaks instead of its RMS.
     */
    @Override
    protected double maxStep() {
        double w = Double.isNaN(state.omega) ? 0 : Math.abs(state.omega);
        return w < 1 ? Double.POSITIVE_INFINITY : 2 * Math.PI / w / 32;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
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
        trap = trapezoidalStep();
        h = dt;
        compR = resistance + (trap ? 2 : 1) * inductance / dt;
        s.stampVoltageSource(node(0), node(1), vs(0));
        int row = s.voltageSourceIndex(vs(0));
        s.stampMatrix(row, row, compR);
    }

    @Override
    protected void startIteration(double dt) {
        if (field != null) {
            excitation = field.fluxPu();
        }
        double w = Double.isNaN(state.omega) ? 0 : state.omega;
        stepAngle = state.angle + w * dt;
        emf = emfAt(stepAngle);
        double lk = (trap ? 2 : 1) * inductance / dt;
        // L di/dt = lk (i - i0) [- vL0 when trapezoidal]; the branch row reads
        // V(+) - V(-) + (R + lk) i = e + lk i0 [+ vL0]
        history = lk * current + (trap ? inductorVolts : 0);
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        // stampVoltageSource gives the row V(+) - V(-) (plus the matrix term above) = rhs
        s.updateVoltageSource(vs(0), emf + history);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        // the source row's unknown flows from the negative terminal through the machine to the positive
        this.current = current;
    }

    @Override
    protected void stepFinished(double dt) {
        double lk = (trap ? 2 : 1) * inductance / dt;
        inductorVolts = lk * (current - committedCurrent) - (trap ? committedInductorVolts : 0);
        committedCurrent = current;
        committedInductorVolts = inductorVolts;

        double angle = stepAngle;
        // armature current seen from the rotor: demodulate, smooth over about a cycle
        double c = Math.cos(angle), sn = Math.sin(angle);
        double iRe = Math.sqrt(2) * current * c;
        double iIm = -Math.sqrt(2) * current * sn;
        double k = 1 - Math.exp(-dt / 0.02);
        state.currentRe += (iRe - state.currentRe) * k;
        state.currentIm += (iIm - state.currentIm) * k;
        // armature reaction j (Xs - X') I, at the present frequency
        double w = Double.isNaN(state.omega) ? 0 : state.omega;
        double x = reactionReactance * w / ratedOmega;
        double tRe = -x * state.currentIm;
        double tIm = x * state.currentRe;
        double kr = 1 - Math.exp(-dt / transientSeconds);
        state.reactionRe += (tRe - state.reactionRe) * kr;
        state.reactionIm += (tIm - state.reactionIm) * kr;

        // swing equation in per unit: 2H dw/dt = Tm - Te
        double wPu = w / ratedOmega;
        double airGap = emf * current;
        // the torque over the step by the trapezoid rule, like the network itself: adaptive
        // steps crowd where the wave bends, so one end alone would bias the mean torque
        double gapMean = 0.5 * (airGap + state.airGapPower);
        double tElectric = gapMean / ratedVa / Math.max(Math.abs(wPu), 0.05);
        double tShaft = coasting ? -FRICTION * wPu : (shaftOmega - w) / (droop * ratedOmega);
        double next = w + ratedOmega * dt * (tShaft - tElectric) / (2 * inertiaH);
        if ((coasting || shaftOmega == 0) && next < 0) {
            next = 0; // a stopped shaft holds the rotor; it doesn't spin it backward
        }
        state.omega = next;
        state.airGapPower = airGap;
        state.shaftPower = tShaft * ratedVa * Math.max(wPu, 0);
        double a = angle % (2 * Math.PI);
        state.angle = a < 0 ? a + 2 * Math.PI : a;
    }

    @Override
    protected void rollback() {
        current = committedCurrent;
    }

    /** Current delivered out of the positive terminal. */
    @Override
    public double current() {
        return current;
    }

    /** Terminal voltage, positive over negative. */
    @Override
    public double voltageDiff() {
        return volts(1) - volts(0);
    }

    /** Power absorbed (negative while generating), to match {@link Element#power}. */
    @Override
    public double power() {
        return -voltageDiff() * current;
    }

    /** The EMF at the end of the last step, volts. */
    public double emf() {
        return emf;
    }

    public double inductance() {
        return inductance;
    }
}
