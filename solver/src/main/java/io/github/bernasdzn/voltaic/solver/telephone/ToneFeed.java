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
package io.github.bernasdzn.voltaic.solver.telephone;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * The exchange's tone generator as a line sees it while a relay has it there: a sine wave behind a high resistance.
 * It fades in and out over a few milliseconds, or every beep would be a click as well.
 */
final class ToneFeed extends Element {
    /** Of all its tones, Hz: the European 425. */
    static final double HERTZ = 425;
    private static final double OHMS = 20_000;
    private static final double AMPS = 1.5e-3;
    private static final double FADE = 0.004;
    private static final double PERIOD = 1.0 / 8000;

    private boolean on;
    private double level;
    private double drive;
    private boolean there;

    ToneFeed(int a, int b) {
        super(a, b);
    }

    void sound(boolean on) {
        if (on && !isSounding()) {
            requestRestamp();
        }
        this.on = on;
    }

    boolean isSounding() {
        return on || level > 0;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        there = isSounding();
        if (there) {
            s.stampResistor(node(0), node(1), OHMS);
        }
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    private double next(double dt) {
        return on ? Math.min(1, level + dt / FADE) : Math.max(0, level - dt / FADE);
    }

    @Override
    protected void startIteration(double dt) {
        double l = next(dt);
        drive = l == 0 ? 0 : AMPS * l * Math.sin(2 * Math.PI * HERTZ * stepTime());
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampCurrentSource(node(0), node(1), drive);
    }

    @Override
    protected void stepFinished(double dt) {
        level = next(dt);
        if (level == 0 && drive == 0 && !on && there) {
            requestRestamp();
        }
    }

    @Override
    protected double maxStep() {
        return isSounding() ? PERIOD : Double.POSITIVE_INFINITY;
    }

    @Override
    public double current() {
        return (there ? voltageDiff() / OHMS : 0) + drive;
    }
}
