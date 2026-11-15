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
 * A current source with a compliance limit, as a bench supply in constant-current mode or a
 * precision current source really is: it pushes the set current (following a
 * {@link Waveform}) out of its + terminal for as long as that takes less than the
 * compliance voltage; beyond it, the output holds the compliance voltage like a stiff
 * voltage source. An ideal current source into an open circuit would drive its node to
 * gigavolts across the network's insulation leakage; this one stops at the limit.
 *
 * <p>Piecewise linear, three regions (clamped low, regulating, clamped high); Newton moves
 * between them and calls {@link Iteration#jacobianMoved()} when it does. A small output
 * conductance ({@link #OUTPUT_CONDUCTANCE}) keeps the regulating region well posed.
 *
 * <p>Terminal 0 is positive, 1 negative. {@link #current()} follows {@link Element}'s
 * convention (from + to &minus; through the source), so it is negative while delivering.
 */
public class CompliantCurrentSource extends Element {
    public static final double OUTPUT_CONDUCTANCE = 1e-9;
    /** Overshoot past the compliance voltage at the set current, as a fraction of it. */
    private static final double CLAMP_SAG = 1e-3;

    private Waveform waveform;
    private double compliance;
    private boolean enabled = true;
    private final double timeOrigin;
    private int region; // -1, 0, 1
    private double current01;

    public CompliantCurrentSource(int positive, int negative, Waveform waveform, double compliance,
                                  double timeOrigin) {
        super(positive, negative);
        this.waveform = waveform.copy();
        this.compliance = checked(compliance);
        this.timeOrigin = timeOrigin;
    }

    private static double checked(double v) {
        if (!(v > 0) || Double.isInfinite(v)) {
            throw new IllegalArgumentException("bad compliance " + v);
        }
        return v;
    }

    public void setWaveform(Waveform w) {
        this.waveform = w.copy();
    }

    public void setCompliance(double v) {
        this.compliance = checked(v);
    }

    public double compliance() {
        return compliance;
    }

    /** Off, it sources nothing: an open circuit. */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** Set current at circuit time {@code t}, amps out of the + terminal. */
    public double setpointAt(double t) {
        return enabled ? waveform.value(timeOrigin + t) : 0;
    }

    /** Whether the output is held at the compliance voltage. */
    public boolean isLimiting() {
        return region != 0;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = volts(0) - volts(1);
        double set = setpointAt(stepTime());
        double clampG = Math.max(Math.abs(set), 1e-3) / (CLAMP_SAG * compliance);
        int r = !enabled ? 0 : v > compliance ? 1 : v < -compliance ? -1 : 0;
        if (r != region) {
            it.jacobianMoved();
            region = r;
        }
        // current from + to - through the source: minus what it delivers
        double g = OUTPUT_CONDUCTANCE;
        double i = -set + OUTPUT_CONDUCTANCE * v;
        if (r != 0) {
            g += clampG;
            i += clampG * (v - r * compliance);
        }
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), i - g * v);
        current01 = i;
    }

    @Override
    protected double nextBreakpoint(double time) {
        return waveform.nextBreakpoint(timeOrigin + time) - timeOrigin;
    }

    @Override
    protected double maxStep() {
        return waveform.maxStep();
    }

    @Override
    public double current() {
        return current01;
    }
}
