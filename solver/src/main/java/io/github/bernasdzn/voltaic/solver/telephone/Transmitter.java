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

import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;
import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;

/**
 * The carbon microphone of a handset. The same as on a board, but for how it is solved: the change of its resistance
 * works on the current of the step before, an eighth of a millisecond ago, which is as good as steady in a telephone's
 * loop. That way an exchange full of people talking keeps one and the same matrix.
 */
final class Transmitter extends CarbonMicrophone {
    private final double rest;
    private double current;
    private double swing;

    Transmitter(int a, int b, double restOhms) {
        super(a, b, restOhms);
        rest = restOhms;
    }

    @Override
    public boolean isNonLinear() {
        return false;
    }

    @Override
    protected void stamp(Stamper s, double dt) {
        s.stampResistor(node(0), node(1), rest);
    }

    @Override
    protected boolean stampsStep() {
        return false;
    }

    @Override
    protected void startIteration(double dt) {
        super.startIteration(dt);
        swing = current * (rest - resistance()) / rest;
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampCurrentSource(node(0), node(1), swing);
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        current = current();
    }

    @Override
    public double current() {
        return voltageDiff() / rest + swing;
    }
}
