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

/** Stamping helpers for nonlinear multi-terminal elements linearized about an operating point. */
final class Linear {
    private Linear() {}

    /**
     * A current from node {@code a}, through the element, to node {@code c} that grows by
     * {@code g} amps per volt of V({@code xp}) - V({@code xn}): the Jacobian part.
     */
    static void vccs(Stamper s, int a, int c, int xp, int xn, double g) {
        if (g == 0) {
            return;
        }
        s.stampMatrix(a, xp, g);
        s.stampMatrix(a, xn, -g);
        s.stampMatrix(c, xp, -g);
        s.stampMatrix(c, xn, g);
    }

    /** Softplus, ln(1 + e^u), without overflow. */
    static double softplus(double u) {
        return u > 30 ? u : u < -30 ? Math.exp(u) : log1pExp(Math.exp(u));
    }

    /**
     * ln(1 + e) for e = exp(u) &gt;= 0: Math.log1p is StrictMath's, several times slower than
     * Math.log, and valve laws call this sixteen times a carrier cycle per Newton
     * iteration. Below 1e-4 the series is exact to double precision.
     */
    static double log1pExp(double e) {
        return e < 1e-4 ? e * (1 - e * (0.5 - e / 3)) : Math.log(1 + e);
    }

    /** The logistic function, the derivative of {@link #softplus}. */
    static double logistic(double u) {
        return u > 30 ? 1 : u < -30 ? Math.exp(u) : 1 / (1 + Math.exp(-u));
    }

    /**
     * SPICE3's pn-junction voltage limiting: keeps a Newton step on an exponential from
     * leaping far past where the junction can carry current.
     */
    static double pnjlim(double vnew, double vold, double vt, double vcrit) {
        if (vnew > vcrit && Math.abs(vnew - vold) > vt + vt) {
            if (vold > 0) {
                double arg = 1 + (vnew - vold) / vt;
                return arg > 0 ? vold + vt * Math.log(arg) : vcrit;
            }
            return vt * Math.log(vnew / vt);
        }
        return vnew;
    }
}
