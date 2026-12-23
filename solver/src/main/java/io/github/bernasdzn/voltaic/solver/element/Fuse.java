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

import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A fuse with a simple I&sup2;t melting model: heat accumulates while the current
 * exceeds the rating and drains while it is below. When the accumulated heat
 * reaches {@code meltingI2t} the fuse blows and becomes an open circuit.
 *
 * <p>With the default {@code meltingI2t = rating&sup2; &times; 10 s}, a fuse
 * carries 2&times; its rating for about 3 s and 10&times; for about 0.1 s.
 */
public class Fuse extends Resistor {
    public static final double BLOWN_RESISTANCE = 1e9;
    /** Melting I&sup2;t of the default fuse, in units of rating&sup2; seconds. */
    public static final double DEFAULT_MELT_SECONDS = 10;

    private final double rating;
    private final double coldResistance;
    private final double meltingI2t;
    private double heat;
    private boolean blown;

    /**
     * Time-delay characteristic: twice the rating blows in about 3 s, ten times in about
     * 0.1 s, so a cold lamp's inrush current doesn't blow a correctly sized fuse.
     */
    public Fuse(int a, int b, double ratedCurrent) {
        this(a, b, ratedCurrent, 1e-3, DEFAULT_MELT_SECONDS * ratedCurrent * ratedCurrent);
    }

    public Fuse(int a, int b, double ratedCurrent, double resistance, double meltingI2t) {
        super(a, b, resistance);
        if (!(ratedCurrent > 0) || !(meltingI2t > 0)) {
            throw new IllegalArgumentException("bad fuse rating");
        }
        this.rating = ratedCurrent;
        this.coldResistance = resistance;
        this.meltingI2t = meltingI2t;
    }

    private double carrierSquared;
    private double lastSquare; // the current squared at the end of the last finished step

    /** Mean square of a radio-frequency current through the link beside the baseband's (A^2). */
    public void setCarrierCurrentSquared(double a2) {
        carrierSquared = Math.max(0, a2);
    }

    public double rating() {
        return rating;
    }

    public boolean isBlown() {
        return blown;
    }

    /** Fraction of the melting energy accumulated, 0 to 1. */
    public double heatFraction() {
        return Math.min(1, heat / meltingI2t);
    }

    /** Accumulated melting energy, in A&sup2;s. */
    public double heat() {
        return heat;
    }

    /** Restores saved state, e.g. after the network was rebuilt. */
    public void restore(double heat, boolean blown) {
        this.heat = Math.max(0, heat);
        this.blown = blown;
        setResistance(blown ? BLOWN_RESISTANCE : coldResistance);
    }

    /** Replaces the fuse element. */
    public void replace() {
        blown = false;
        heat = 0;
        lastSquare = 0;
        setResistance(coldResistance);
    }

    @Override
    protected void stepFinished(double dt) {
        if (blown) {
            return;
        }
        double i = current();
        double i2 = stepMean(lastSquare, i * i);
        lastSquare = i * i;
        heat = Math.max(0, heat + (i2 + carrierSquared - rating * rating) * dt);
        if (heat >= meltingI2t) {
            blown = true;
            setResistance(BLOWN_RESISTANCE);
        }
    }
}
