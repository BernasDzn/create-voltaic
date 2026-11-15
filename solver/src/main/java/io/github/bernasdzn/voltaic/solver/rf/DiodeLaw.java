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
package io.github.bernasdzn.voltaic.solver.rf;

/**
 * A pn or point-contact junction, {@code I = Is (exp(V / n Vt) - 1)}, anode then
 * cathode. Past {@code maxCurrent} the exponential continues as its tangent, which a
 * real junction's bulk resistance does anyway, and keeps Newton steps finite.
 */
public final class DiodeLaw implements Characteristic {
    public static final double VT = 0.025865;
    private final double is;
    private final double vscale;
    private final double vmax;
    private final double emax;
    private final double gmin;

    public DiodeLaw(double saturationCurrent, double emission, double maxCurrent) {
        if (!(saturationCurrent > 0) || !(emission > 0) || !(maxCurrent > saturationCurrent)) {
            throw new IllegalArgumentException("bad diode law");
        }
        this.is = saturationCurrent;
        this.vscale = emission * VT;
        this.vmax = vscale * Math.log(maxCurrent / saturationCurrent + 1);
        this.emax = Math.exp(vmax / vscale);
        this.gmin = 1e-12;
    }

    /** A diode dropping {@code drop} volts at {@code atCurrent} amps with emission coefficient n. */
    public static DiodeLaw withDrop(double drop, double atCurrent, double n) {
        double is = atCurrent / (Math.exp(drop / (n * VT)) - 1);
        return new DiodeLaw(is, n, 50 * atCurrent);
    }

    @Override
    public int terminals() {
        return 2;
    }

    /** Current anode to cathode at voltage {@code vd}. */
    public double current(double vd) {
        if (vd <= vmax) {
            return is * (Math.exp(vd / vscale) - 1) + gmin * vd;
        }
        return is * (emax * (1 + (vd - vmax) / vscale) - 1) + gmin * vd;
    }

    @Override
    public void evaluate(double[] v, double[] i, double[] g) {
        double vd = v[0] - v[1];
        double cur, cond;
        if (vd <= vmax) {
            double e = Math.exp(vd / vscale);
            cur = is * (e - 1);
            cond = is * e / vscale;
        } else {
            cur = is * (emax * (1 + (vd - vmax) / vscale) - 1);
            cond = is * emax / vscale;
        }
        cur += gmin * vd;
        cond += gmin;
        i[0] = cur;
        i[1] = -cur;
        g[0] = cond;
        g[1] = -cond;
        g[2] = -cond;
        g[3] = cond;
    }
}
