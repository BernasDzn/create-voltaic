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
 * A cadmium-sulphide photocell (light-dependent resistor). Light frees carriers in the
 * CdS film, and its conductance follows a power law of the illuminance {@code E} (lux)
 * with exponent gamma, over a small dark conductance:
 *
 * <pre>
 *   G = (E / 10)^gamma / R10 + Gdark         gamma = 0.7, Gdark = 1 / (200 R10)
 * </pre>
 *
 * with {@code R10} its resistance at 10 lux. The film is slow: trapped carriers take time
 * to fill and empty, so the conductance does not jump but relaxes to the value the light
 * calls for, first order in log-conductance, in 30 ms when it brightens and 300 ms when
 * it darkens.
 */
public class Photocell extends Element {
    public static final double GAMMA = 0.7;
    /** Relaxation time when the light rises, s. */
    public static final double RISE_TIME = 0.030;
    /** Relaxation time when the light falls, s. */
    public static final double FALL_TIME = 0.300;
    private static final double OPEN = 1e9;

    private final double r10;
    private final double gDark;
    private double lux;
    private double logG;
    private double g;
    private boolean open;
    private boolean aged;

    public Photocell(int a, int b, double ohmsAt10Lux) {
        super(a, b);
        if (!(ohmsAt10Lux > 0)) {
            throw new IllegalArgumentException("bad photocell");
        }
        this.r10 = ohmsAt10Lux;
        this.gDark = 1 / (200 * ohmsAt10Lux);
        this.logG = Math.log(target(0));
        this.g = Math.exp(logG);
    }

    /** The conductance steady light of {@code e} lux settles at. */
    public double target(double e) {
        return Math.pow(Math.max(0, e) / 10, GAMMA) / r10 + gDark;
    }

    /** Sets the light on the film, lux. Before the first step the film is taken to have sat in it. */
    public void setLux(double lux) {
        this.lux = Math.max(0, lux);
        if (!aged) {
            logG = Math.log(target(this.lux));
            g = Math.exp(logG);
        }
    }

    /** Present resistance. */
    public double resistance() {
        return open ? OPEN : 1 / g;
    }

    public boolean isOpen() {
        return open;
    }

    /** Burns the film open for good. */
    public void breakOpen() {
        open = true;
        requestRestamp();
    }

    @Override
    public boolean isNonLinear() {
        return true; // its conductance moves from step to step
    }

    @Override
    protected boolean fixedInStep() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        g = Math.exp(logG);
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampResistor(node(0), node(1), resistance());
    }

    @Override
    protected void stepFinished(double dt) {
        aged = true;
        double goal = Math.log(target(lux));
        double tau = goal > logG ? RISE_TIME : FALL_TIME;
        logG += (goal - logG) * (1 - Math.exp(-dt / tau));
    }

    @Override
    public double current() {
        return voltageDiff() / resistance();
    }
}
