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
 * The working part of a carbon-pile voltage regulator: a stack of carbon discs whose
 * resistance falls steeply as it is squeezed, in series with a machine's field. A spring
 * squeezes the pile; a solenoid armature, pulled by a coil that senses the voltage, lifts
 * the spring's pressure off it. So when the voltage rises the coil pulls harder, the pile
 * loosens, its resistance rises and the field weakens, and the other way round.
 *
 * <p>The armature is a real little mechanism: a mass on a spring with a dashpot, moved by
 * a pull that goes with the square of the coil current (so it reads the RMS of an AC
 * voltage as readily as a DC one). Its travel {@code x} runs from 0, pile fully squeezed
 * ({@code rMin}), to 1, pile released ({@code rMax}); the resistance is exponential in
 * between, as a pile's is in its pressure. The pull balances the spring at mid travel
 * when the coil carries {@code pullAmps}; the spring's rise over the stroke is
 * {@code springRise} of that pull, which sets how far the voltage may wander from its
 * setting between full field and none (about half of it).
 *
 * <p>Alone, such a loop hunts: the field and the sensing coil both lag, and by the time the coil has felt a change the
 * pile has long overdone it. So, as on real regulators, a second winding on the armature is fed from the field through a
 * small transformer. It feels only changes, at once, and holds back the armature that causes them.
 */
public class CarbonPile extends Element {
    /** Armature state kept by the device across rebuilds. */
    public static final class State {
        /** Travel: 0 squeezed (least resistance) to 1 released. */
        public double travel = 0;
        public double velocity;
        /** The field current as it was over the last half second, amps: what the steadying winding compares with. */
        double field = Double.NaN;
    }

    /** Longest step for the mechanism's integration, seconds. */
    private static final double MECH_STEP = 5e-4;
    /** The steadying winding: its transformer's time constant, how hard it pulls against the coil, and where it saturates. */
    private static final double STEADY_SECONDS = 0.5, STEADY_PULL = 0.6, STEADY_MOST = 0.1;

    private final double rMin;
    private final double rMax;
    private final Element coil;
    private final double pullAmps;
    private final double springRise;
    private final double naturalHz;
    private final double damping;
    private final State state;
    private double resistance;
    private double lastCoilCurrent = Double.NaN;
    private double lastG = Double.NaN;

    public CarbonPile(int a, int b, double rMin, double rMax, Element coil, double pullAmps, double springRise,
                      double naturalHz, double damping, State state) {
        super(a, b);
        if (!(rMin > 0) || !(rMax > rMin) || !(pullAmps > 0) || !(springRise > 0) || !(naturalHz > 0)) {
            throw new IllegalArgumentException("bad carbon pile");
        }
        this.rMin = rMin;
        this.rMax = rMax;
        this.coil = coil;
        this.pullAmps = pullAmps;
        this.springRise = springRise;
        this.naturalHz = naturalHz;
        this.damping = damping;
        this.state = state;
        this.resistance = resistanceAt(state.travel);
    }

    private double resistanceAt(double x) {
        return rMin * Math.pow(rMax / rMin, Math.max(0, Math.min(1, x)));
    }

    public double resistance() {
        return resistance;
    }

    public double travel() {
        return state.travel;
    }

    @Override
    public boolean isNonLinear() {
        return true; // its resistance moves from step to step
    }

    @Override
    protected boolean fixedInStep() {
        return true;
    }

    @Override
    protected double maxStep() {
        // the regulating loop (field, pile, armature) works at a few hertz: follow it
        return 0.004;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double g = 1 / resistance;
        if (Iteration.movedFar(lastG, g)) {
            it.jacobianMoved();
        }
        lastG = g;
        s.stampConductance(node(0), node(1), g);
    }

    @Override
    protected void stepFinished(double dt) {
        double field = Math.abs(current());
        state.field = Double.isNaN(state.field) ? field : state.field + (field - state.field) * Math.min(1, dt / STEADY_SECONDS);
        double change = state.field > 1e-6 ? (field - state.field) / state.field : 0;
        double i = Math.abs(coil.current()) + pullAmps * Math.max(-STEADY_MOST, Math.min(STEADY_MOST, STEADY_PULL * change));
        double i0 = Double.isNaN(lastCoilCurrent) ? i : lastCoilCurrent;
        lastCoilCurrent = i;
        // the pull over the step, by the trapezoid rule
        double pull = 0.5 * (i * i + i0 * i0) / (pullAmps * pullAmps);
        double w = 2 * Math.PI * naturalHz;
        int n = (int) Math.ceil(dt / MECH_STEP);
        double h = dt / n;
        double x = state.travel;
        double v = state.velocity;
        for (int k = 0; k < n; k++) {
            // m x'' = pull - spring(x) - c x'   (normalized so pull = spring at mid travel, 1 A = pullAmps)
            double a = w * w * ((pull - 1) / springRise - (x - 0.5)) - 2 * damping * w * v;
            v += a * h;
            x += v * h;
            if (x < 0) {
                x = 0;
                v = Math.max(0, v);
            } else if (x > 1) {
                x = 1;
                v = Math.min(0, v);
            }
        }
        state.travel = x;
        state.velocity = v;
        resistance = resistanceAt(x);
    }

    @Override
    public double current() {
        return voltageDiff() / resistance;
    }
}
