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
package io.github.bernasdzn.voltaic.solver.rf;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * An EMF on the carrier band behind a series resistance: it holds a's envelope
 * {@code E} above b's, through {@code resistance}. Terminals: a and b on the in-phase
 * plane, then a and b on the quadrature plane. The EMF is set from outside between
 * steps (an aerial's received signal) or follows a {@link Drive} in time.
 */
public class EnvSource extends Element {
    private double resistance;
    private double ei;
    private double eq;
    private Drive drive;

    /** An EMF that varies in simulated time: fills {@code out[0], out[1]} with the envelope at {@code t}. */
    @FunctionalInterface
    public interface Drive {
        void emf(double t, double[] out);
    }

    private final double[] scratch = new double[2];

    public EnvSource(int ai, int bi, int aq, int bq, double resistance) {
        super(ai, bi, aq, bq);
        if (!(resistance > 0)) {
            throw new IllegalArgumentException("bad resistance " + resistance);
        }
        this.resistance = resistance;
    }

    public double resistance() {
        return resistance;
    }

    /** Only between advances. */
    public void setResistance(double r) {
        if (r > 0 && r != resistance) {
            resistance = r;
            requestRestamp();
        }
    }

    /** Sets a constant EMF envelope (peak volts, in-phase and quadrature). */
    public void setEmf(double ei, double eq) {
        this.drive = null;
        this.ei = ei;
        this.eq = eq;
    }

    public void setDrive(Drive drive) {
        this.drive = drive;
    }

    private double longest = Double.POSITIVE_INFINITY;

    /** Keeps every sub-step at most {@code seconds} long (+&infin;: no limit), so the drive is followed. */
    public void setMaxStep(double seconds) {
        longest = seconds > 0 ? seconds : Double.POSITIVE_INFINITY;
    }

    @Override
    protected double maxStep() {
        return longest;
    }

    private double[] breaks = new double[0];
    private int breakCount;

    /**
     * Circuit times where the drive turns abruptly (sorted ascending, the first {@code count}
     * of {@code times}): a sub-step ends on each. Only between advances.
     */
    public void setBreakpoints(double[] times, int count) {
        if (breaks.length < count) {
            breaks = new double[Math.max(count, 2 * breaks.length)];
        }
        System.arraycopy(times, 0, breaks, 0, count);
        breakCount = count;
    }

    @Override
    protected double nextBreakpoint(double time) {
        int lo = 0, hi = breakCount;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (breaks[mid] > time) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return lo < breakCount ? breaks[lo] : Double.POSITIVE_INFINITY;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        Envelope.admittance(s, node(0), node(1), node(2), node(3), 1 / resistance, 0);
    }

    @Override
    protected void startIteration(double dt) {
        if (drive != null) {
            drive.emf(stepTime(), scratch);
            ei = scratch[0];
            eq = scratch[1];
        }
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double g = 1 / resistance;
        Envelope.currentSource(s, node(0), node(1), node(2), node(3), -g * ei, -g * eq);
    }

    /** Envelope current from a to b through the source, in-phase plane. */
    @Override
    public double current() {
        return (volts(0) - volts(1) - ei) / resistance;
    }

    public double currentQ() {
        return (volts(2) - volts(3) - eq) / resistance;
    }

    public double emfI() {
        return ei;
    }

    public double emfQ() {
        return eq;
    }
}
