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
 * A resettable fuse (PPTC): carbon-loaded polymer that conducts through its carbon chains
 * while it is solid. Its own heat brings it to the polymer's melting point near 125&deg;C,
 * where it swells, the chains part and the resistance climbs by orders of magnitude; the
 * trickle still flowing then keeps it hot, so it stays tripped until the supply is taken
 * away and it cools. No trip current is set anywhere: it falls out of the heat balance.
 *
 * <pre>
 *   C dT/dt = I^2 R(T) - (T - Tair) / Rth
 * </pre>
 */
public class Polyfuse extends Element {
    public static final double AIR = 25;
    /** Where the polymer melts and the resistance takes off, and how many degrees e-fold it. */
    public static final double MELT = 118;
    private static final double SPREAD = 3;
    /** Molten through: it gets no hotter, its resistance is a wall. */
    public static final double LIMIT = 150;
    /** Rise at the hold current, which the polymer can just stand. */
    private static final double HOLD_RISE = 75;
    public static final double TIME_CONSTANT = 8;
    /** Volts it drops at its hold current, cold. */
    private static final double HOLD_VOLTS = 0.15;

    private final double cold;
    private final double thermalResistance;
    private double celsius = AIR;
    private double resistance;
    private double lastPower;
    private boolean open;

    public Polyfuse(int a, int b, double holdAmps) {
        super(a, b);
        if (!(holdAmps > 0)) {
            throw new IllegalArgumentException("bad hold current");
        }
        this.cold = HOLD_VOLTS / holdAmps;
        this.thermalResistance = HOLD_RISE / (HOLD_VOLTS * holdAmps);
        this.resistance = at(celsius);
    }

    private double at(double t) {
        return cold * (1 + Math.exp((t - MELT) / SPREAD));
    }

    public double celsius() {
        return celsius;
    }

    public double resistance() {
        return open ? 1e9 : resistance;
    }

    /** Whether it has let go: hot enough that its resistance is ten times its cold one. */
    public boolean tripped() {
        return resistance > 10 * cold;
    }

    /** Burnt through for good (far more voltage than it is made for). */
    public void breakOpen() {
        open = true;
        requestRestamp();
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected boolean fixedInStep() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        resistance = at(celsius);
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampResistor(node(0), node(1), resistance());
    }

    @Override
    protected void stepFinished(double dt) {
        double now = open ? 0 : Math.max(0, power());
        double p = 0.5 * (now + lastPower);
        lastPower = now;
        double k = dt / TIME_CONSTANT;
        celsius = Math.min(LIMIT, (celsius + k * (AIR + p * thermalResistance)) / (1 + k));
    }

    @Override
    public double current() {
        return voltageDiff() / resistance();
    }
}
