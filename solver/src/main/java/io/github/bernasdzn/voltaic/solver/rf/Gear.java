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

/**
 * Step coefficients for the carrier band's energy-storing elements: the derivative at
 * the new point is {@code (a0 x_n - a1 x_{n-1} + a2 x_{n-2}) / h}.
 *
 * <p>The band uses second-order backward differences (BDF2, Gear) rather than the
 * trapezoidal rule. An envelope equation has, beside the circuit's real resonances, the
 * image of each one at about -2 omega (the negative-frequency half of a real signal). It
 * is damped in the circuit just as the real mode is, but the trapezoidal rule at steps
 * far longer than a carrier cycle keeps it ringing undamped from step to step, and the
 * ringing then holds the steps short. BDF2 damps what a step can't follow and is second
 * order on what it can. The first step, one far longer than the last, and every step the
 * circuit damps (after a switch or a breakpoint), is backward Euler.
 */
final class Gear {
    /** Backward differences over a step this much longer than the last let errors grow from step to step. */
    private static final double STABLE = 1 + Math.sqrt(2);

    double a0 = 1, a1 = 1, a2 = 0;
    /** Committed steps of history (0, 1 or 2+). */
    private int history;
    private double lastDt;
    private boolean secondOrder;

    /** Forgets the history: the next step is backward Euler. */
    void restart() {
        history = 0;
    }

    /** Sets the coefficients for a step of {@code dt}; {@code wanted}: the circuit is not damping this step. */
    void prepare(double dt, boolean wanted) {
        secondOrder = wanted && history >= 2 && lastDt > 0 && dt < STABLE * lastDt;
        if (secondOrder) {
            double rho = dt / lastDt;
            a0 = (1 + 2 * rho) / (1 + rho);
            a1 = 1 + rho;
            a2 = rho * rho / (1 + rho);
        } else {
            a0 = 1;
            a1 = 1;
            a2 = 0;
        }
    }

    /**
     * Records a finished step of {@code dt}. Returns whether the next step of the same
     * length needs other coefficients than this one had (so the element must restamp).
     */
    boolean finished(double dt, boolean trapezoidalCircuit) {
        history++;
        lastDt = dt;
        if (!trapezoidalCircuit) {
            return false;
        }
        boolean nextSecond = history >= 2;
        return nextSecond != secondOrder || secondOrder && Math.abs(a0 - 1.5) > 1e-12;
    }
}
