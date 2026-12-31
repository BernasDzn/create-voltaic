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
 * A bridge of four valves with the smoothing capacitor behind it and the leakage of its transformer in front, in one
 * piece: current flows only while the line's volts are above the capacitor's, whichever way round, and the leakage
 * carries it on for a moment after. The same circuit made of four {@link Diode}s takes five times the iterations, as every
 * pair of them has to be talked into conducting.
 *
 * <p>{@link #current()} runs from terminal 0 to terminal 1.
 */
public class BridgeRectifier extends Element {
    private final double ohms;
    private final double henries;
    private final double farads;
    /** What the two valves in the way drop, volts. */
    private final double drop;

    private double load;
    private double volts;
    private double i, i0;
    private double h;
    /** Which way it conducts in this step: 1, -1, or 0 for not at all. */
    private int way, wayNow;
    private boolean decided;

    /**
     * @param ohms    of the windings
     * @param henries of the leakage
     * @param farads  of the smoothing capacitor
     * @param drop    volts lost in the valves
     * @param volts   on the capacitor to begin with
     */
    public BridgeRectifier(int a, int b, double ohms, double henries, double farads, double drop, double volts, double amps) {
        super(a, b);
        if (!(ohms > 0) || !(henries > 0) || !(farads > 0) || !(drop >= 0)) {
            throw new IllegalArgumentException("bad rectifier");
        }
        this.ohms = ohms;
        this.henries = henries;
        this.farads = farads;
        this.drop = drop;
        this.volts = Math.max(0, volts);
        i = i0 = amps;
        way = (int) Math.signum(amps);
    }

    /** What is drawn from the smoothing capacitor, amps. */
    public void setLoad(double amps) {
        load = amps;
    }

    /** On the smoothing capacitor. */
    public double volts() {
        return volts;
    }

    @Override
    public double current() {
        return i0;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    protected boolean storesEnergy() {
        return true;
    }

    @Override
    protected boolean storesInBranchCurrent() {
        return true;
    }

    @Override
    public boolean isNonLinear() {
        return true;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        int row = s.voltageSourceIndex(vs(0));
        s.stampMatrix(node(0), row, 1);
        s.stampMatrix(node(1), row, -1);
    }

    @Override
    protected void startIteration(double dt) {
        h = dt;
        i = i0;
        decided = false;
    }

    /** Volts that stand against the current, while it runs. */
    private double against() {
        // the capacitor takes the current of this very step: its volts at the end of it, not at the start
        return volts + drop - load * h / farads;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        int row = s.voltageSourceIndex(vs(0));
        double r = ohms + (henries / h) + h / farads, kept = henries / h * i0;
        double free = volts(0) - volts(1) + kept; // what drives a current, before what stands against it
        int now = free > against() ? 1 : free < -against() ? -1 : 0;
        if (!decided || now != wayNow) {
            if (decided) {
                it.notConverged();
            }
            if (now != way) {
                it.jacobianMoved();
            }
            wayNow = way = now;
            decided = true;
        }
        s.stampMatrix(row, node(0), now == 0 ? 0 : 1);
        s.stampMatrix(row, node(1), now == 0 ? 0 : -1);
        s.stampMatrix(row, row, now == 0 ? 1 : -r);
        s.stampRightSide(row, now == 0 ? 0 : now * against() - kept);
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        i = current;
    }

    @Override
    protected void stepFinished(double dt) {
        i0 = i;
        volts = Math.max(0, volts + (Math.abs(i) - load) * dt / farads);
    }

    @Override
    protected void rollback() {
        i = i0;
    }
}
