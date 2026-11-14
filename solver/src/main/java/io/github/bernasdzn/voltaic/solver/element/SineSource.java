package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * An ideal sine-wave voltage source: V(positive) - V(negative) =
 * &radic;2&nbsp;V<sub>rms</sub>&nbsp;sin(2&pi;ft + &phi;), worked out at the end of every
 * step, so the circuit sees the real waveform rather than a phasor.
 */
public class SineSource extends Element {
    private double rms;
    private double frequency;
    private double phase;
    private double current;

    public SineSource(int negative, int positive, double rms, double frequency, double phase) {
        super(negative, positive);
        this.rms = rms;
        this.frequency = frequency;
        this.phase = phase;
    }

    public double rms() {
        return rms;
    }

    public void setRms(double rms) {
        this.rms = rms;
    }

    public double frequency() {
        return frequency;
    }

    public void setFrequency(double frequency) {
        this.frequency = frequency;
    }

    /** The source's instantaneous voltage at simulated time {@code t}. */
    public double voltageAt(double t) {
        return Math.sqrt(2) * rms * Math.sin(2 * Math.PI * frequency * t + phase);
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        s.stampVoltageSource(node(0), node(1), vs(0));
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.updateVoltageSource(vs(0), voltageAt(stepTime()));
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.current = current;
    }

    /** Current out of the positive terminal into the circuit. */
    @Override
    public double current() {
        return current;
    }

    @Override
    public double voltageDiff() {
        return volts(1) - volts(0);
    }
}
