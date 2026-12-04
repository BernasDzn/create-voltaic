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

/**
 * The magnetization (open-circuit) curve of a machine's field: flux per pole, per unit of
 * its rated value, against field current per unit of its rated value. Iron saturates, so
 * the curve is a Fr&ouml;lich law, steep at first and flattening past the knee, and iron
 * keeps a little <em>residual</em> magnetism once it has been magnetized: with no field
 * current at all a machine still makes a few percent of its voltage, in the direction
 * it was last magnetized. That residual is what lets a shunt dynamo excite itself.
 *
 * <p>The residual is modelled as the curve shifted by a small field current in the
 * direction of the last strong magnetization. A field driven past {@link #coercive} the
 * other way reverses it, as it would reverse the iron.
 */
public final class Magnetization {
    /** Fr&ouml;lich knee: larger is straighter (less saturated at rated field). */
    private final double knee;
    /** Residual magnetism, as the field current (per unit) it is worth. */
    private final double residual;
    /** Reverse field (per unit) that flips the residual. */
    private final double coercive;
    private final double scale;

    public Magnetization(double knee, double residual, double coercive) {
        if (!(knee > 0) || !(residual >= 0) || !(coercive > residual)) {
            throw new IllegalArgumentException("bad magnetization curve");
        }
        this.knee = knee;
        this.residual = residual;
        this.coercive = coercive;
        this.scale = 1 / raw(1 + residual);
    }

    /** A typical machine: rated field sits at the knee; residual about 3 %. */
    public static Magnetization typical() {
        return new Magnetization(1.5, 0.02, 0.12);
    }

    private double raw(double u) {
        return (1 + knee) * u / (knee + Math.abs(u));
    }

    private double rawSlope(double u) {
        double d = knee + Math.abs(u);
        return (1 + knee) * knee / (d * d);
    }

    /**
     * Flux per unit at a field current of {@code x} per unit, with the residual pointing
     * {@code sign} (+1 or -1).
     */
    public double flux(double x, int sign) {
        return scale * raw(x + sign * residual);
    }

    /** d(flux)/dx per unit. */
    public double slope(double x, int sign) {
        return scale * rawSlope(x + sign * residual);
    }

    /** The residual's direction after the field reached {@code x} with it pointing {@code sign}. */
    public int residualAfter(double x, int sign) {
        if (x * sign < -coercive) {
            return x > 0 ? 1 : -1;
        }
        return sign;
    }

    /** Field current per unit that gives {@code flux} per unit (residual pointing forward). */
    public double fieldFor(double flux) {
        // raw(u) = f  =>  u = knee f / (1 + knee - f), for 0 <= f < 1 + knee
        double f = Math.max(0, flux) / scale;
        f = Math.min(f, 0.999 * (1 + knee));
        return knee * f / (1 + knee - f) - residual;
    }

    /** Slope at zero field: how much steeper the air-gap line is than the line through rated. */
    public double initialSlope() {
        return slope(0, 1);
    }
}
