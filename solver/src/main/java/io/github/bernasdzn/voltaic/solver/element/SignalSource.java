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
 * A voltage source that follows a {@link Waveform}, behind an output resistance, with an
 * output relay and a keying envelope: what a bench supply, a function generator or a
 * transmitter's final stage looks like from its terminals.
 *
 * <p>Terminal 0 is positive, 1 negative. Inside, an ideal source drives an internal node,
 * and the output resistance joins that node to the positive terminal. With the relay open
 * the output resistance becomes {@link #OPEN_RESISTANCE}: an open circuit. Keying fades
 * the waveform in or out over {@code keyRamp} seconds with a raised cosine (a hard key
 * would splatter, as it does on a real transmitter); the output stays connected while
 * keyed off, holding 0 V.
 *
 * <p>{@link #current()} follows {@link Element}'s convention (from + to &minus; through the
 * source), so it is negative while the source delivers power.
 */
public class SignalSource extends Element {
    public static final double OPEN_RESISTANCE = 1e9;
    public static final double MIN_RESISTANCE = 1e-4;

    private Waveform waveform;
    private double resistance;
    private boolean connected = true;
    /** Simulated time at circuit time 0, so the wave keeps its phase across rebuilds. */
    private final double timeOrigin;
    private double sourceCurrent;

    // keying envelope
    private double keyRamp = 0.005;
    private boolean keyed = true;
    private boolean pendingKeyed = true;
    private double envFrom = 1;
    private double envTo = 1;
    private double envStart = Double.NEGATIVE_INFINITY;

    public SignalSource(int positive, int negative, Waveform waveform, double resistance, double timeOrigin) {
        super(positive, negative);
        this.waveform = waveform.copy();
        this.resistance = checked(resistance);
        this.timeOrigin = timeOrigin;
    }

    private static double checked(double r) {
        if (!(r > 0) || Double.isInfinite(r)) {
            throw new IllegalArgumentException("bad output resistance " + r);
        }
        return Math.max(MIN_RESISTANCE, r);
    }

    public Waveform waveform() {
        return waveform.copy();
    }

    /** Takes a copy of {@code w}; only the right-hand side changes, so no restamp. */
    public void setWaveform(Waveform w) {
        this.waveform = w.copy();
    }

    public double resistance() {
        return resistance;
    }

    public void setResistance(double r) {
        double c = checked(r);
        if (c != resistance) {
            resistance = c;
            requestRestamp();
        }
    }

    public boolean isConnected() {
        return connected;
    }

    /** Closes or opens the output relay. */
    public void setConnected(boolean connected) {
        if (connected != this.connected) {
            this.connected = connected;
            requestRestamp();
        }
    }

    /** Keys the output on or off; it fades over the key ramp from the next step on. */
    public void setKeyed(boolean keyed) {
        this.pendingKeyed = keyed;
    }

    /** Sets the state at once, without a fade (for a source that starts keyed off). */
    public void forceKeyed(boolean keyed) {
        this.keyed = keyed;
        this.pendingKeyed = keyed;
        envFrom = envTo = keyed ? 1 : 0;
        envStart = Double.NEGATIVE_INFINITY;
    }

    public void setKeyRamp(double seconds) {
        this.keyRamp = Math.max(1e-5, seconds);
    }

    public boolean isKeyed() {
        return pendingKeyed;
    }

    /** Envelope 0..1 at circuit time {@code t}. */
    double envelope(double t) {
        if (envStart == Double.NEGATIVE_INFINITY) {
            return envTo;
        }
        double x = (t - envStart) / keyRamp;
        if (x >= 1) {
            return envTo;
        }
        if (x <= 0) {
            return envFrom;
        }
        double s = 0.5 - 0.5 * Math.cos(Math.PI * x);
        return envFrom + (envTo - envFrom) * s;
    }

    /** Open-circuit voltage at circuit time {@code t}. */
    public double emfAt(double t) {
        return envelope(t) * waveform.value(timeOrigin + t);
    }

    @Override
    protected int internalNodeCount() {
        return 1;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        s.stampVoltageSource(node(1), node(2), vs(0));
        s.stampResistor(node(2), node(0), connected ? resistance : OPEN_RESISTANCE);
    }

    @Override
    protected void startIteration(double dt) {
        if (pendingKeyed != keyed) {
            double start = stepTime() - dt;
            envFrom = envelope(start);
            envTo = pendingKeyed ? 1 : 0;
            envStart = start;
            keyed = pendingKeyed;
        }
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.updateVoltageSource(vs(0), emfAt(stepTime()));
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        this.sourceCurrent = current;
    }

    @Override
    protected double nextBreakpoint(double time) {
        // the raised-cosine key envelope has no corners: maxStep() samples it instead
        return waveform.nextBreakpoint(timeOrigin + time) - timeOrigin;
    }

    @Override
    protected double maxStep() {
        double h = waveform.maxStep();
        if (pendingKeyed != keyed || envStart != Double.NEGATIVE_INFINITY && envFrom != envTo) {
            h = Math.min(h, keyRamp / 16);
        }
        return h;
    }

    @Override
    protected void stepFinished(double dt) {
        if (envStart != Double.NEGATIVE_INFINITY && stepTime() >= envStart + keyRamp) {
            envFrom = envTo;
            envStart = Double.NEGATIVE_INFINITY;
        }
    }

    /** Current from + to &minus; through the source: negative while it delivers. */
    @Override
    public double current() {
        return -sourceCurrent;
    }

    /** Current the source delivers out of its + terminal. */
    public double deliveredCurrent() {
        return sourceCurrent;
    }
}
