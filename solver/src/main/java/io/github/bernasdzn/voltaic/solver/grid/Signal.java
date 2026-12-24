package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.ac.Complex;

import java.util.function.DoubleSupplier;

/**
 * One measured quantity (a voltage or a current), read the way an instrument reads
 * it over the last game tick: its mean (what a moving-coil DC meter shows), its true
 * RMS, its peak, and the phasor of its fundamental against the network's reference.
 * The waveform itself was solved sub-step by sub-step; these are summaries of it.
 */
public final class Signal {
    private final DoubleSupplier source;
    // window sums
    double sx, sxc, sxs, sxx;
    private double peakNow;
    // results
    double d, a, b; // fit: d + a cos + b sin
    private double mean;
    private double timeMean;
    private double rms;
    private double peak;
    private boolean ac;
    private double last;
    private boolean primed;

    Signal(DoubleSupplier source) {
        this.source = source;
    }

    void sample(Metering m) {
        double x = source.getAsDouble();
        if (!Double.isFinite(x)) {
            return;
        }
        double p = primed ? last : x;
        primed = true;
        last = x;
        double w = m.w;
        sx += w * (p + x);
        sxc += w * (p * m.cPrev + x * m.c);
        sxs += w * (p * m.sPrev + x * m.s);
        sxx += w * (p * p + x * x);
        peakNow = Math.max(peakNow, Math.abs(x));
    }

    void finish(Metering m) {
        double sw = m.window;
        if (!(sw > 0)) {
            // no step was taken: keep the last readings
            return;
        }
        ac = m.ac;
        timeMean = sx / sw;
        if (ac) {
            double[][] inv = m.inv;
            d = inv[0][0] * sx + inv[0][1] * sxc + inv[0][2] * sxs;
            a = inv[1][0] * sx + inv[1][1] * sxc + inv[1][2] * sxs;
            b = inv[2][0] * sx + inv[2][1] * sxc + inv[2][2] * sxs;
            // the fit's energy over the window, and what the fit leaves over (harmonics)
            double fitted = d * sx + a * sxc + b * sxs;
            double residual = Math.max(0, (sxx - fitted) / sw);
            mean = d;
            rms = Math.sqrt(d * d + 0.5 * (a * a + b * b) + residual);
        } else {
            d = sx / sw;
            a = 0;
            b = 0;
            mean = d;
            rms = Math.sqrt(Math.max(0, sxx / sw));
        }
        peak = peakNow;
        sx = sxc = sxs = sxx = 0;
        peakNow = 0;
    }

    /** Mean over the last tick. */
    public double mean() {
        return mean;
    }

    /**
     * The plain time average over the last tick (the trapezoid integral over every sub-step,
     * divided by the tick's length), with no fit to the fundamental: what something that
     * integrates the quantity itself, like an energy meter, sees.
     */
    public double timeMean() {
        return timeMean;
    }

    /** True RMS over the last tick. */
    public double rms() {
        return rms;
    }

    /** Largest instantaneous magnitude during the last tick. */
    public double peak() {
        return peak;
    }

    /** The value at the end of the last sub-step. */
    public double instant() {
        return last;
    }

    /** RMS phasor of the fundamental against the network's reference (zero on DC). */
    public Complex fundamental() {
        return new Complex(a / Math.sqrt(2), -b / Math.sqrt(2));
    }

    /** RMS of what is not DC: the ripple or the alternating part. */
    public double acRms() {
        return Math.sqrt(Math.max(0, rms * rms - mean * mean));
    }

    /**
     * What a multimeter on auto shows: the signed mean when the quantity is mostly
     * steady (DC, or rectified and smoothed), the true RMS when it mostly alternates.
     */
    public double reading() {
        return acRms() < 0.5 * Math.abs(mean) ? mean : rms;
    }

    /** Whether {@link #reading} is an RMS value of an alternating quantity. */
    public boolean isAlternating() {
        return !(acRms() < 0.5 * Math.abs(mean));
    }

    public boolean measuredAc() {
        return ac;
    }
}
