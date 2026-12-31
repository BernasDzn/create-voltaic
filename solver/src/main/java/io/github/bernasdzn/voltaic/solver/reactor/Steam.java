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
package io.github.bernasdzn.voltaic.solver.reactor;

/**
 * Water and its steam where both are present, from freezing to the critical point: the equations for the saturated state of the
 * International Association for the Properties of Water and Steam (Wagner and Pruss, 1993). Temperatures in &deg;C, pressures in
 * pascals, all else in SI units.
 */
public final class Steam {
    private static final double TC = 647.096, PC = 22.064e6, RHO_C = 322;
    /** Just below the critical point, where the difference between water and steam ends. */
    public static final double HOTTEST = 373.9;
    public static final double ATMOSPHERE = 101_325;

    // a table for each degree: these are asked for hundreds of times a tick
    private static final int N = 375;
    private static final double[] P = new double[N], WATER = new double[N], VAPOUR = new double[N], HEAT = new double[N], LATENT = new double[N];

    static {
        for (int i = 0; i < N; i++) {
            double t = Math.min(HOTTEST, i) + 273.15, th = 1 - t / TC;
            double sum = -7.85951783 * th + 1.84408259 * Math.pow(th, 1.5) - 11.7866497 * Math.pow(th, 3) + 22.6807411 * Math.pow(th, 3.5)
                - 15.9618719 * Math.pow(th, 4) + 1.80122502 * Math.pow(th, 7.5);
            P[i] = PC * Math.exp(TC / t * sum);
            WATER[i] = RHO_C * (1 + 1.99274064 * Math.pow(th, 1 / 3.0) + 1.09965342 * Math.pow(th, 2 / 3.0) - 0.510839303 * Math.pow(th, 5 / 3.0)
                - 1.75493479 * Math.pow(th, 16 / 3.0) - 45.5170352 * Math.pow(th, 43 / 3.0) - 6.74694450e5 * Math.pow(th, 110 / 3.0));
            VAPOUR[i] = RHO_C * Math.exp(-2.03150240 * Math.pow(th, 1 / 3.0) - 2.68302940 * Math.pow(th, 2 / 3.0) - 5.38626492 * Math.pow(th, 4 / 3.0)
                - 17.2991605 * Math.pow(th, 3) - 44.7586581 * Math.pow(th, 37 / 6.0) - 63.9201063 * Math.pow(th, 71 / 6.0));
            double slope = -P[i] / t * (Math.log(P[i] / PC) + -7.85951783 + 1.5 * 1.84408259 * Math.pow(th, 0.5) - 3 * 11.7866497 * th * th
                + 3.5 * 22.6807411 * Math.pow(th, 2.5) - 4 * 15.9618719 * Math.pow(th, 3) + 7.5 * 1.80122502 * Math.pow(th, 6.5));
            double r = t / TC;
            double alpha = 1000 * (-1135.905627715 - 5.65134998e-8 * Math.pow(r, -19) + 2690.66631 * r + 127.287297 * Math.pow(r, 4.5)
                - 135.003439 * Math.pow(r, 5) + 0.981825814 * Math.pow(r, 54.5));
            HEAT[i] = alpha + t / WATER[i] * slope;
            LATENT[i] = t * slope * (1 / VAPOUR[i] - 1 / WATER[i]);
        }
    }

    private Steam() {}

    private static double at(double[] table, double celsius) {
        double x = Math.max(0, Math.min(HOTTEST, celsius));
        int i = Math.min(N - 2, (int) x);
        return table[i] + (x - i) * (table[i + 1] - table[i]);
    }

    /** The pressure at which water boils at this temperature. */
    public static double pressure(double celsius) {
        double x = Math.max(0, Math.min(HOTTEST, celsius));
        int i = Math.min(N - 2, (int) x);
        // straight between degrees in the logarithm
        return P[i] * Math.pow(P[i + 1] / P[i], x - i);
    }

    /** The temperature at which water boils under this pressure. */
    public static double boilingPoint(double pascals) {
        if (pascals <= P[0]) {
            return 0;
        }
        int lo = 0, hi = N - 1;
        if (pascals >= P[hi]) {
            return HOTTEST;
        }
        while (hi - lo > 1) {
            int mid = (lo + hi) / 2;
            if (P[mid] <= pascals) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return Math.min(HOTTEST, lo + Math.log(pascals / P[lo]) / Math.log(P[hi] / P[lo]));
    }

    /** kg/m&sup3; of the water. */
    public static double water(double celsius) {
        return at(WATER, celsius);
    }

    /** kg/m&sup3; of the steam over it. */
    public static double vapour(double celsius) {
        return at(VAPOUR, celsius);
    }

    /** J/kg in the water, counted from 0 &deg;C. */
    public static double heat(double celsius) {
        return at(HEAT, celsius);
    }

    /** J/kg to turn it into steam. */
    public static double latent(double celsius) {
        return at(LATENT, celsius);
    }

    /** J/kg for one more degree of the water. */
    public static double capacity(double celsius) {
        int i = Math.max(0, Math.min(N - 6, (int) celsius));
        return (HEAT[i + 4] - HEAT[i]) / 4;
    }

    /** The temperature of water that has this much heat in it. */
    public static double celsius(double heat) {
        if (heat <= HEAT[0]) {
            return 0;
        }
        int lo = 0, hi = N - 1;
        if (heat >= HEAT[hi]) {
            return HOTTEST;
        }
        while (hi - lo > 1) {
            int mid = (lo + hi) / 2;
            if (HEAT[mid] <= heat) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return Math.min(HOTTEST, lo + (heat - HEAT[lo]) / (HEAT[hi] - HEAT[lo]));
    }
}
