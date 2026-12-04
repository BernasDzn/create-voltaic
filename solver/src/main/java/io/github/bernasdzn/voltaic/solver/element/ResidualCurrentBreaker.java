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
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * The contacts and core-balance sensing of an earth-leakage (residual current) breaker.
 * Terminals: line (0) and neutral (1) in, line (2) and neutral (3) out.
 *
 * <p>Both conductors pass through one core, so whatever goes out on the line and comes
 * back on the neutral cancels; what doesn't come back (it went to earth, through a frame
 * or a person) magnetizes the core. That residual current's RMS over about a cycle pulls
 * a latch: past the pick-up (three quarters of the rated residual {@code IΔn}) it charges
 * a little faster the further past, and when it lets go the contacts part a mechanism time
 * later. So the rated residual trips in about 45 ms and five times it in under 20, inside
 * what the standards ask (300 and 40 ms). It senses a steady (DC) residual too.
 *
 * <p>The test button is what it is in a real one: a resistor from the outgoing line to the
 * incoming neutral, around the core, drawing two and a half times the rating.
 */
public class ResidualCurrentBreaker extends Element {
    public static final double CONTACT_OHMS = 1e-4;
    public static final double OPEN_OHMS = 1e9;
    /** Pick-up as a fraction of the rated residual current. */
    public static final double PICKUP = 0.75;
    /** Latch charge (over-pickup seconds) that releases it. */
    public static final double LATCH = 0.01;
    /** From the latch letting go to the contacts parting, s. */
    public static final double MECHANISM_SECONDS = 0.015;
    /** Averaging time of the residual's mean square, s (about half a cycle at 50 Hz). */
    public static final double SENSE_SECONDS = 0.01;

    private final double rated;
    private final double testOhms;
    private boolean closed;
    private boolean test;
    private double meanSquare;
    private double latch;
    private double openAt = Double.POSITIVE_INFINITY;
    private boolean tripped;
    private double residual;

    /**
     * @param rated     rated residual current IΔn, A
     * @param testOhms  the test button's resistor, ohms
     */
    public ResidualCurrentBreaker(int lineIn, int neutralIn, int lineOut, int neutralOut, double rated, double testOhms,
                                  boolean closed) {
        super(lineIn, neutralIn, lineOut, neutralOut);
        if (!(rated > 0) || !(testOhms > 0)) {
            throw new IllegalArgumentException("bad residual breaker rating");
        }
        this.rated = rated;
        this.testOhms = testOhms;
        this.closed = closed;
    }

    public boolean isClosed() {
        return closed;
    }

    /** Whether it opened itself on a residual current (since it was last closed). */
    public boolean isTripped() {
        return tripped;
    }

    public void setClosed(boolean c) {
        if (c != closed) {
            closed = c;
            requestRestamp();
        }
        if (c) {
            tripped = false;
            latch = 0;
            openAt = Double.POSITIVE_INFINITY;
        }
    }

    /** Holds the test button in (true) or lets it go. */
    public void setTest(boolean t) {
        if (t != test) {
            test = t;
            requestRestamp();
        }
    }

    public void restore(double meanSquare, double latch) {
        this.meanSquare = meanSquare;
        this.latch = latch;
    }

    public double meanSquare() {
        return meanSquare;
    }

    public double latch() {
        return latch;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        double g = 1 / (closed ? CONTACT_OHMS : OPEN_OHMS);
        s.stampConductance(node(0), node(2), g);
        s.stampConductance(node(1), node(3), g);
        if (test) {
            s.stampConductance(node(2), node(1), 1 / testOhms);
        }
    }

    /** Line current, in at terminal 0 and out at 2, A. */
    @Override
    public double current() {
        return (volts(0) - volts(2)) / (closed ? CONTACT_OHMS : OPEN_OHMS);
    }

    /** Neutral current, in at terminal 1 and out at 3, A. */
    public double neutralCurrent() {
        return (volts(1) - volts(3)) / (closed ? CONTACT_OHMS : OPEN_OHMS);
    }

    /** The residual: what passes the core and doesn't come back, A (instantaneous). */
    public double residual() {
        return residual;
    }

    /** RMS of the residual as the core senses it, A. */
    public double sensedResidual() {
        return Math.sqrt(meanSquare);
    }

    @Override
    public double voltageDiff() {
        return volts(0) - volts(1);
    }

    @Override
    protected double nextBreakpoint(double time) {
        return openAt > time ? openAt : Double.POSITIVE_INFINITY;
    }

    @Override
    protected void stepFinished(double dt) {
        double t = stepTime();
        if (!closed) {
            residual = 0;
            meanSquare *= Math.exp(-dt / SENSE_SECONDS);
            return;
        }
        // the test resistor's current passes the line contact and skips the core's neutral
        residual = current() + neutralCurrent();
        meanSquare += (residual * residual - meanSquare) * (1 - Math.exp(-dt / SENSE_SECONDS));
        double over = Math.sqrt(meanSquare) / (PICKUP * rated) - 1;
        if (openAt == Double.POSITIVE_INFINITY) {
            latch = over > 0 ? latch + over * dt : latch * Math.exp(-dt / SENSE_SECONDS);
            if (latch >= LATCH) {
                openAt = t + MECHANISM_SECONDS;
            }
        }
        if (t >= openAt - 1e-12) {
            closed = false;
            tripped = true;
            openAt = Double.POSITIVE_INFINITY;
            latch = 0;
            requestRestamp();
        }
    }
}
