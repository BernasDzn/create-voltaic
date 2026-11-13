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
package io.github.bernasdzn.voltaic.solver.ac.element;

import io.github.bernasdzn.voltaic.solver.element.Fuse;

/** A fuse on AC: the I&sup2;t model of {@link Fuse} with RMS current. */
public class AcFuse extends RlcBranch {
    private final double rating;
    private final double coldResistance;
    private final double meltingI2t;
    private double heat;
    private boolean blown;

    public AcFuse(int a, int b, double ratedCurrent) {
        this(a, b, ratedCurrent, 1e-3, Fuse.DEFAULT_MELT_SECONDS * ratedCurrent * ratedCurrent);
    }

    public AcFuse(int a, int b, double ratedCurrent, double resistance, double meltingI2t) {
        super(a, b, resistance, 0, 0);
        if (!(ratedCurrent > 0) || !(meltingI2t > 0)) {
            throw new IllegalArgumentException("bad fuse rating");
        }
        rating = ratedCurrent;
        coldResistance = resistance;
        this.meltingI2t = meltingI2t;
    }

    public double rating() {
        return rating;
    }

    public boolean isBlown() {
        return blown;
    }

    public double heat() {
        return heat;
    }

    public double heatFraction() {
        return Math.min(1, heat / meltingI2t);
    }

    public void restore(double heat, boolean blown) {
        this.heat = Math.max(0, heat);
        this.blown = blown;
        setResistance(blown ? Fuse.BLOWN_RESISTANCE : coldResistance);
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        if (blown) {
            return;
        }
        heat = Math.max(0, heat + (current().abs2() - rating * rating) * dt);
        if (heat >= meltingI2t) {
            blown = true;
            setResistance(Fuse.BLOWN_RESISTANCE);
        }
    }
}
