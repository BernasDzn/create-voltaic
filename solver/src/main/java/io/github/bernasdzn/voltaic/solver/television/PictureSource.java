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
package io.github.bernasdzn.voltaic.solver.television;

import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;

/**
 * Where a picture signal enters a network. It holds the field's mean, which is all that lamps, meters and wires could tell of
 * it, unless somebody has a scope on the network: then it plays the field itself, sample by sample.
 */
final class PictureSource extends VoltageSource {
    /** Twice the samples' distance: a scope shows no more, and the sound's carrier as a haze. */
    private static final double STEP = 1.0 / Standard.RATE;

    private float[] field;
    private double start = Double.NaN;
    private double finished;

    PictureSource(int negative, int positive) {
        super(negative, positive, 0);
    }

    /** What it plays from the next step on; null for the mean {@code volts} alone. */
    void play(float[] field, double volts) {
        this.field = field;
        start = Double.NaN;
        setVoltage(volts);
    }

    @Override
    protected void startIteration(double dt) {
        if (Double.isNaN(start)) {
            start = stepTime() - dt;
        }
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        double v = voltage();
        if (field != null) {
            int k = (int) Math.round((stepTime() - start) * Standard.RATE) - 1;
            v = field[Math.max(0, Math.min(field.length - 1, k))];
        }
        s.updateVoltageSource(vs(0), v);
    }

    @Override
    protected double maxStep() {
        return field == null ? Double.POSITIVE_INFINITY : STEP;
    }

    @Override
    protected void stepFinished(double dt) {
        finished = stepTime();
    }

    double finished() {
        return finished;
    }
}
