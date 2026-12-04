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
package io.github.bernasdzn.voltaic.solver.grid;

/**
 * Earth electrodes in soil, from the potential of a current spreading out of a buried rod.
 *
 * <p>A rod driven straight down from the surface to depth {@code L} leaks its current evenly
 * along its length into soil of resistivity &rho;. The surface is an insulator (air), which is
 * the same as an image rod above it carrying the same current, so the potential at horizontal
 * distance {@code r} and depth {@code z} is
 * <pre>  V = &rho;I/(4&pi;L) [asinh((L - z)/r) + asinh((L + z)/r)]</pre>
 * Averaged over a rod's own surface ({@code r} = its radius) that gives Dwight's familiar
 * resistance {@code R = &rho;/(2&pi;L)(ln(4L/a) - 1)}; averaged over another rod it is their
 * mutual resistance: two rods a foot apart share most of each other's soil and are barely
 * better than one, while rods a rod's length or more apart come close to halving it.
 *
 * <p>Nothing here is a fitted number: soils differ by their resistivity alone.
 */
public final class Earthing {
    private Earthing() {}

    /** Radius of a standard copper-clad earth rod (16 mm across), m. */
    public static final double ROD_RADIUS = 0.008;

    /**
     * Mean potential over a target rod (depths {@code d1..d2} below the source rod's top, at
     * horizontal distance {@code r}) per ampere leaving a source rod of length {@code ls} in
     * soil of resistivity {@code rho}: ohms.
     */
    public static double transferResistance(double rho, double ls, double r, double d1, double d2) {
        if (!(rho > 0) || !(ls > 0) || !(r > 0)) {
            throw new IllegalArgumentException("bad electrode: rho " + rho + ", length " + ls + ", r " + r);
        }
        double k = rho / (4 * Math.PI * ls);
        if (d2 - d1 < 1e-9) {
            // a point: the potential itself
            double z = d1;
            return k * (asinh((ls - z) / r) + asinh((ls + z) / r));
        }
        double s = f(ls + d2, r) - f(ls + d1, r) - f(ls - d2, r) + f(ls - d1, r);
        return k * s / (d2 - d1);
    }

    /** A rod's own resistance to remote earth: Dwight's formula, from the same field. */
    public static double rodResistance(double rho, double length, double radius) {
        return transferResistance(rho, length, radius, 0, length);
    }

    /**
     * Resistance between two rods' mean potentials per ampere in the other, ohms (symmetric:
     * the mean of the two ways round). Each rod is {top depth below a common reference,
     * length, x, z}; {@code rho} is the soil between them.
     */
    public static double mutualResistance(double rho, double topA, double lengthA, double xA, double zA,
                                          double topB, double lengthB, double xB, double zB) {
        double r = Math.max(Math.hypot(xA - xB, zA - zB), 2 * ROD_RADIUS);
        double ab = transferResistance(rho, lengthA, r, topB - topA, topB - topA + lengthB);
        double ba = transferResistance(rho, lengthB, r, topA - topB, topA - topB + lengthA);
        return (ab + ba) / 2;
    }

    /** ∫ asinh(u/r) du. */
    private static double f(double u, double r) {
        return u * asinh(u / r) - Math.sqrt(u * u + r * r);
    }

    static double asinh(double x) {
        return x < 0 ? -asinh(-x) : Math.log(x + Math.sqrt(x * x + 1));
    }

    /**
     * Resistance of a body standing on soil of resistivity {@code rho} through its feet, ohms:
     * two feet, each a disc of {@code footRadius} on the surface ({@code R = ρ/(4a)}), side by
     * side and so in parallel.
     */
    public static double feetResistance(double rho, double footRadius) {
        return rho / (4 * footRadius) / 2;
    }
}
