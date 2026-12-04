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
 * A machine's field winding on its own (an alternator's rotor, fed through slip rings):
 * V = R i + d&lambda;/dt, with the flux linkage &lambda; following the machine's
 * {@linkplain Magnetization saturating curve} plus a little leakage. Solved as an
 * inductive branch for its current, like {@link WoundDcMachine}'s field. The machine
 * reads the flux it makes with {@link #fluxPu()}.
 */
public class FieldWinding extends Element {
    /** Field state kept by the device across rebuilds. */
    public static final class State {
        public double current;
        public int residual = 1;
    }

    private final double r;
    private final double ifRated;
    private final double linkScale;
    private final double leakage;
    private final Magnetization curve;
    private final State state;

    private boolean trap;
    private double h;
    private double j, j0, vl0, lambda0;
    private double lastInc = Double.NaN;
    private double lastJ = Double.NaN;

    public FieldWinding(int pos, int neg, double resistance, double ifRated, double timeConstant,
                        Magnetization curve, State state) {
        super(pos, neg);
        if (!(resistance > 0) || !(ifRated > 0) || !(timeConstant > 0)) {
            throw new IllegalArgumentException("bad field winding");
        }
        this.r = resistance;
        this.ifRated = ifRated;
        this.curve = curve;
        this.state = state;
        double l0 = resistance * timeConstant;
        this.leakage = 0.1 * l0;
        this.linkScale = 0.9 * l0 * ifRated / curve.initialSlope();
        this.j = j0 = state.current;
        this.lambda0 = linkage(j0);
    }

    private double linkage(double i) {
        return linkScale * curve.flux(i / ifRated, state.residual) + leakage * i;
    }

    private double incremental(double i) {
        return linkScale * curve.slope(i / ifRated, state.residual) / ifRated + leakage;
    }

    /** Flux per unit of rated at the last finished step (signed). */
    public double fluxPu() {
        return curve.flux(j0 / ifRated, state.residual);
    }

    @Override
    public double current() {
        return j0;
    }

    @Override
    protected int voltageSourceCount() {
        return 1;
    }

    @Override
    public boolean isNonLinear() {
        return true;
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
    protected void stamp(Stamper s, double dt) {
        s.stampVoltageSource(node(0), node(1), vs(0)); // row: V(-) - V(+); current + -> -
    }

    @Override
    protected void startIteration(double dt) {
        // backward Euler always: these branches can meet only other inductors at a node (a
        // field and an armature joined by a cable, a regulator's coil beside them), where the
        // trapezoidal rule rings undamped; the field's seconds-long time constant doesn't need it
        trap = false;
        h = dt;
        j = j0;
        lastJ = Double.NaN;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double kk = (trap ? 2 : 1) / h;
        int row = s.voltageSourceIndex(vs(0));
        double lam = linkage(j);
        double inc = incremental(j);
        s.stampMatrix(row, row, r + kk * inc);
        s.stampRightSide(row, -kk * (lam - inc * j - lambda0) + (trap ? vl0 : 0));
        if (Iteration.movedFar(lastInc, inc)) {
            it.jacobianMoved();
        }
        lastInc = inc;
        if (!(Math.abs(j - lastJ) <= 1e-6 * (ifRated + Math.abs(j)))) {
            it.notConverged();
        }
        lastJ = j;
    }

    @Override
    protected void setVoltageSourceCurrent(int index, double current) {
        j = current;
    }

    @Override
    protected void stepFinished(double dt) {
        double kk = (trap ? 2 : 1) / dt;
        double lam = linkage(j);
        vl0 = kk * (lam - lambda0) - (trap ? vl0 : 0);
        j0 = j;
        int res = curve.residualAfter(j / ifRated, state.residual);
        if (res != state.residual) {
            state.residual = res;
            lam = linkage(j);
        }
        lambda0 = lam;
        state.current = j;
    }

    @Override
    protected void rollback() {
        j = j0;
    }
}
