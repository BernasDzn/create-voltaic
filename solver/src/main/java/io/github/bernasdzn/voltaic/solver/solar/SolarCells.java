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
package io.github.bernasdzn.voltaic.solver.solar;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * The silicon of a solar panel: 72 cells in series, in three strips of 24 with a bypass diode over each. Terminal 0 is
 * positive.
 *
 * <p>A cell is a big diode that light drives a current through, in proportion to how much falls on it. The diode itself takes
 * back whatever the load leaves, and more of it the higher the voltage. So with nothing connected the voltage stands where the
 * diode takes everything; a small load hardly lowers it; and past the knee, where the load asks for more than the light makes,
 * it falls to nothing while the current stays. A warm diode takes its share at a lower voltage, and a hot panel gives less.
 *
 * <p>All cells of a string must carry the same current. A strip in the shade that can't would be driven backwards by the others;
 * its bypass diode lets the current round it, and the string loses that strip's volts instead of nearly everything.
 *
 * <p>The inside is solved here, so a panel adds no nodes to its circuit however many strips it has.
 */
public final class SolarCells extends Element {
    public static final int STRIPS = 3, CELLS = 72;
    /** Current that full light (1000 W/m&sup2;) makes, amps: what the panel gives into a short circuit. */
    public static final double FULL_AMPS = 5.9;
    /** Temperature its ratings are for, &deg;C, and the light. */
    public static final double RATED_C = 25, FULL_LIGHT = 1000;

    private static final double KELVIN = 273.15, THERMAL_VOLTS = 8.617333e-5;
    private static final double IDEALITY = 1.1, GAP_VOLTS = 1.12;
    /** What the cell's diode lets through backwards at 25 &deg;C, amps: puts a cell's open voltage at 0.62 V. */
    private static final double DARK = 1.75e-9;
    /** Of a cell, ohms: the fingers and ribbons in series with it, and the leak across it. */
    private static final double SERIES = 5.5e-3, LEAK = 30;
    /** A little more current for each degree. */
    private static final double AMPS_PER_KELVIN = 0.0005;
    /** The bypass diode, a Schottky: 0.45 V at 6 A. */
    private static final double BYPASS_VOLTS = 1.05 * 0.025693, BYPASS_DARK = 6 / Math.exp(0.45 / BYPASS_VOLTS);
    private static final double PER_STRIP = (double) CELLS / STRIPS;
    private static final double OHMS = CELLS * SERIES, SHUNT = PER_STRIP * LEAK;

    /** What the light makes in each strip, amps. */
    private final double[] made = new double[STRIPS];
    private double most, warmth, knee, dark;
    private boolean open;

    // the solution: volts of each strip at a current, and of all of them, which fall as the current grows
    private final double[] strip = new double[STRIPS];
    private double amps;
    private double volts, fall;

    private double lastVolts, lastTaken, slope;
    private double stampedConductance, stampedOffset;

    public SolarCells(int positive, int negative) {
        super(positive, negative);
        setTemperature(RATED_C);
    }

    /** The light on strip {@code k}, W/m&sup2;. */
    public void setLight(int k, double wattsPerSquareMetre) {
        made[k] = FULL_AMPS * Math.max(0, wattsPerSquareMetre) / FULL_LIGHT * (1 + AMPS_PER_KELVIN * (warmth - RATED_C));
        most = Math.max(made[0], Math.max(made[1], made[2]));
    }

    /** Temperature of the cells, &deg;C. Set it before the light. */
    public void setTemperature(double celsius) {
        warmth = Math.max(-80, Math.min(200, celsius));
        double t = warmth + KELVIN, t0 = RATED_C + KELVIN;
        knee = PER_STRIP * IDEALITY * THERMAL_VOLTS * t;
        dark = DARK * Math.pow(t / t0, 3 / IDEALITY)
            * Math.exp(GAP_VOLTS / (IDEALITY * THERMAL_VOLTS) * (1 / t0 - 1 / t));
    }

    /** Whether its diodes have burnt through, and nothing gets past them. */
    public void setOpen(boolean open) {
        this.open = open;
    }

    // ---- inside -------------------------------------------------------------------------

    /** Finds the volts of a strip that light makes {@code light} amps in and that carries {@code i}; adds its slope to {@link #fall}. */
    private double solveStrip(double light, double i) {
        double lo, hi, v, spare = light - i;
        if (spare > 0) {
            lo = 0;
            v = hi = Math.min(knee * Math.log(spare / dark + 1), spare * SHUNT);
        } else {
            hi = 0;
            v = lo = Math.max(-BYPASS_VOLTS * Math.log(-spare / BYPASS_DARK + 1), spare * SHUNT);
        }
        double bend = 1;
        for (int n = 0; n < 60; n++) {
            double d = dark * Math.exp(v / knee), b = BYPASS_DARK * Math.exp(-v / BYPASS_VOLTS);
            double f = spare - (d - dark) - v / SHUNT + (b - BYPASS_DARK);
            bend = d / knee + 1 / SHUNT + b / BYPASS_VOLTS;
            if (Math.abs(f) < 1e-9 + 1e-10 * light) {
                break;
            }
            if (f > 0) {
                lo = v;
            } else {
                hi = v;
            }
            double next = v + f / bend;
            if (!(next >= lo && next <= hi)) {
                next = 0.5 * (lo + hi);
            }
            if (Math.abs(next - v) < 1e-12) {
                break;
            }
            v = next;
        }
        fall += 1 / bend;
        return v;
    }

    /** Works out the panel with {@code i} amps going out of it. */
    private void carry(double i) {
        fall = OHMS;
        double sum = 0;
        for (int k = 0; k < STRIPS; k++) {
            boolean same = k > 0 && made[k] == made[k - 1];
            if (same) {
                double before = fall;
                strip[k] = strip[k - 1];
                fall = before + lastBend;
            } else {
                double before = fall;
                strip[k] = solveStrip(made[k], i);
                lastBend = fall - before;
            }
            sum += strip[k];
        }
        amps = i;
        volts = sum - i * OHMS;
    }

    private double lastBend;

    /** Works out the panel with {@code v} volts across it. */
    private void hold(double v) {
        // between nothing and what the light makes it holds from no volts up to its open voltage; beyond, its own ohms are in the way
        double hi = most + Math.max(0, -v) / OHMS + 1e-6, lo = Math.min(0, (openVolts() - v) / OHMS) - 1e-6;
        double i = Math.max(lo, Math.min(hi, amps));
        for (int n = 0; n < 80; n++) {
            carry(i);
            double f = volts - v;
            if (Math.abs(f) < 1e-8 || hi - lo < 1e-13) {
                return;
            }
            if (f > 0) {
                lo = i;
            } else {
                hi = i;
            }
            double next = i + f / fall;
            if (!(next > lo && next < hi)) {
                next = 0.5 * (lo + hi);
            }
            i = next;
        }
    }

    private double openVolts() {
        double sum = 0;
        for (double m : made) {
            sum += knee * Math.log(m / dark + 1); // (a little over the true one, for its leak)
        }
        return sum;
    }

    // ---- the circuit ------------------------------------------------------------------

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = voltageDiff();
        if (open) {
            hold(0);
            stamp(s, it, 1e-9, 0);
            return;
        }
        boolean moved = Math.abs(v - lastVolts) > 0.01;
        double told = lastTaken + slope * (v - lastVolts);
        hold(v);
        if (moved) {
            it.notConverged();
            // the knee is a corner: where more goes in than the last tangent told, the current is to be
            // believed and not the voltage, as for a diode
            if (it.index() > 0 && (v > lastVolts ? -amps > told : -amps < told)) {
                carry(-told);
                v = volts;
            }
            if (it.index() > 8) { // still to and fro across it: close in on it
                v = 0.5 * (v + lastVolts);
                hold(v);
            }
        }
        lastVolts = v;
        lastTaken = -amps;
        slope = 1 / fall;
        stamp(s, it, slope, lastTaken - slope * v);
    }

    private void stamp(Stamper s, Iteration it, double g, double offset) {
        if (Iteration.movedFar(stampedConductance, g)) {
            it.jacobianMoved();
        }
        stampedConductance = g;
        stampedOffset = offset;
        s.stampConductance(node(0), node(1), g);
        s.stampCurrentSource(node(0), node(1), offset);
    }

    /** From + to &minus; inside: negative while it gives. */
    @Override
    public double current() {
        return stampedConductance * voltageDiff() + stampedOffset;
    }

    // ---- what it could do ---------------------------------------------------------------

    /** Volts with nothing connected, as the light and its warmth are now. */
    public double openCircuitVolts() {
        double was = amps;
        carry(0);
        double v = volts;
        amps = was;
        return v;
    }

    /** The most it could give now, watts, at whatever voltage that takes. */
    public double peakWatts() {
        double was = amps, best = 0;
        // each strip that the current gets past makes a hill of its own
        for (double light : made) {
            double lo = 0, hi = light;
            for (int n = 0; n < 24; n++) {
                double a = lo + 0.382 * (hi - lo), b = hi - 0.382 * (hi - lo);
                if (wattsAt(a) < wattsAt(b)) {
                    lo = a;
                } else {
                    hi = b;
                }
            }
            best = Math.max(best, wattsAt(0.5 * (lo + hi)));
        }
        amps = was;
        return best;
    }

    private double wattsAt(double i) {
        carry(i);
        return i * volts;
    }

    /** Strips that the current goes round at the voltage it has now. */
    public int bypassed() {
        int n = 0;
        hold(voltageDiff());
        for (double v : strip) {
            n += v < -0.1 ? 1 : 0;
        }
        return n;
    }
}
