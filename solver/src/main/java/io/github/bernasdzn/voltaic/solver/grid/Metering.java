package io.github.bernasdzn.voltaic.solver.grid;

/**
 * What a network's instruments share over one measuring window (a game tick): the
 * reference wave the fundamental is measured against, and the sums the least-squares
 * fit of DC + cos + sin needs. Every accepted sub-step adds its trapezoid over its
 * length, so the readings are exact for a sine plus DC whatever fraction of a cycle the
 * window covers, and true RMS for anything else.
 */
final class Metering {
    /** Below this a network counts as DC: a window holds too little of a cycle to fit one. */
    static final double MIN_HZ = 2;
    /**
     * Least part of a cycle a window must hold to fit one. Over a tenth of a cycle (a 2 Hz
     * clock in one 50 ms tick) DC, cos and sin are nearly the same curve: the fit's three
     * terms come out tens of volts apiece and cancel, and the "mean" it gives was -32 V on a
     * line that never left 0..5 V, which burnt boards and fed their exchange garbage.
     */
    static final double MIN_CYCLES = 0.5;

    private double frequency;
    private double phase0; // reference angle at the window's start
    private double t0;     // circuit time at the window's start

    // sample of the step just taken: half its length (the trapezoid weight of each end)
    // and the reference basis at its start and end
    double w;
    double c;
    double s;
    double cPrev;
    double sPrev;

    // basis sums
    private double sw, sc, ss, scc, sss, scs;
    // inverse of the normal matrix, after finish()
    final double[][] inv = new double[3][3];
    boolean ac;
    double window;
    /** The basis sums of the closed window, for products of two fits. */
    double fc, fs, fcc, fss, fcs;

    void begin(double frequency, double phase, double time) {
        this.frequency = frequency >= MIN_HZ ? frequency : 0;
        this.phase0 = phase;
        this.t0 = time;
        sw = sc = ss = scc = sss = scs = 0;
        c = this.frequency > 0 ? Math.cos(phase) : 0;
        s = this.frequency > 0 ? Math.sin(phase) : 0;
    }

    /** Whether the network has a frequency, and so a fundamental to fit. */
    boolean turning() {
        return frequency > 0;
    }

    /** Reference angle at circuit time t. */
    double angle(double t) {
        return phase0 + 2 * Math.PI * frequency * (t - t0);
    }

    void sample(double time, double dt) {
        // every sum is the trapezoid rule over the step: adaptive steps bunch up where the
        // waveform bends, and weighting only one end of each would bias the readings
        w = 0.5 * dt;
        cPrev = c;
        sPrev = s;
        if (frequency > 0) {
            double a = angle(time);
            c = Math.cos(a);
            s = Math.sin(a);
        } else {
            c = 0;
            s = 0;
        }
        sw += dt;
        sc += w * (cPrev + c);
        ss += w * (sPrev + s);
        scc += w * (cPrev * cPrev + c * c);
        sss += w * (sPrev * sPrev + s * s);
        scs += w * (cPrev * sPrev + c * s);
    }

    /** Closes the window; returns the reference angle at its end, for the next one. */
    double finish(double time) {
        window = sw;
        fc = sc;
        fs = ss;
        fcc = scc;
        fss = sss;
        fcs = scs;
        ac = false;
        if (frequency > 0 && sw > 0 && frequency * sw >= MIN_CYCLES) {
            double[][] m = {{sw, sc, ss}, {sc, scc, scs}, {ss, scs, sss}};
            ac = invert(m, inv);
        }
        double end = angle(time) % (2 * Math.PI);
        return end;
    }

    /** Window mean of the product of two fits (d + a cos + b sin). */
    double meanOfProduct(Signal x, Signal y) {
        if (!(window > 0)) {
            return 0;
        }
        double sum = x.d * y.d * window
            + (x.d * y.a + x.a * y.d) * fc + (x.d * y.b + x.b * y.d) * fs
            + x.a * y.a * fcc + x.b * y.b * fss + (x.a * y.b + x.b * y.a) * fcs;
        return sum / window;
    }

    double frequency() {
        return ac ? frequency : 0;
    }

    private static boolean invert(double[][] m, double[][] out) {
        double a = m[0][0], b = m[0][1], c = m[0][2];
        double d = m[1][0], e = m[1][1], f = m[1][2];
        double g = m[2][0], h = m[2][1], k = m[2][2];
        double co0 = e * k - f * h, co1 = f * g - d * k, co2 = d * h - e * g;
        double det = a * co0 + b * co1 + c * co2;
        double scale = Math.abs(a * e * k) + 1e-300;
        if (!(Math.abs(det) > 1e-9 * scale)) {
            return false;
        }
        double id = 1 / det;
        out[0][0] = co0 * id;
        out[0][1] = (c * h - b * k) * id;
        out[0][2] = (b * f - c * e) * id;
        out[1][0] = co1 * id;
        out[1][1] = (a * k - c * g) * id;
        out[1][2] = (c * d - a * f) * id;
        out[2][0] = co2 * id;
        out[2][1] = (b * g - a * h) * id;
        out[2][2] = (a * e - b * d) * id;
        return true;
    }
}
