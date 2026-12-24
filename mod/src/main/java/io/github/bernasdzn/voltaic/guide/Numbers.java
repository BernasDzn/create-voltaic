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
package io.github.bernasdzn.voltaic.guide;

import java.util.Locale;
import java.util.Set;

/** How the guide writes quantities: three figures, with a prefix where the unit takes one. */
public final class Numbers {
    private static final Set<String> PREFIXED = Set.of("V", "A", "W", "VA", "VAr", "Ω", "F", "H", "Hz", "J", "s", "m",
        "T", "Wh", "S", "C");
    private static final String[] PREFIX = {"p", "n", "µ", "m", "", "k", "M", "G"};

    private Numbers() {}

    public static String of(double v, String unit) {
        if (Double.isNaN(v)) {
            return "?";
        }
        if (Double.isInfinite(v)) {
            return "∞ " + unit;
        }
        if (!PREFIXED.contains(unit)) {
            return plain(v) + (unit.isEmpty() ? "" : unit.equals("%") ? "%" : " " + unit);
        }
        double a = Math.abs(v);
        // what a meter would call nothing
        if (a < 1e-12 || a < 1e-9 && !unit.equals("F") && !unit.equals("A")) {
            return "0 " + unit;
        }
        int e = (int) Math.floor(Math.log10(a * 1.0005) / 3);
        e = Math.max(-4, Math.min(3, e));
        return plain(v / Math.pow(1000, e)) + " " + PREFIX[e + 4] + unit;
    }

    /** Three figures, without zeros that say nothing. */
    public static String plain(double v) {
        double a = Math.abs(v);
        int places = a >= 99.95 || a == 0 ? 0 : a >= 9.995 ? 1 : a >= 0.9995 ? 2 : 3;
        String s = String.format(Locale.ROOT, "%." + places + "f", v);
        if (s.contains(".")) {
            s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return s.equals("-0") ? "0" : s;
    }

    /** Like {@link #of}, but keeps its zeros, so that a changing number holds its width. */
    public static String steady(double v, String unit) {
        double a = Math.abs(v);
        if (!Double.isFinite(v) || a >= 1e12 || a < 1e-9 || unit.isEmpty() && a < 1000 && v == Math.rint(v)) {
            return of(v, unit);
        }
        int e = PREFIXED.contains(unit) ? Math.max(-4, Math.min(3, (int) Math.floor(Math.log10(a * 1.0005) / 3))) : 0;
        double m = v / Math.pow(1000, e);
        double am = Math.abs(m);
        int places = am >= 99.95 ? 0 : am >= 9.995 ? 1 : 2;
        return String.format(Locale.ROOT, "%." + places + "f", m)
            + (unit.equals("%") ? "%" : e == 0 && unit.isEmpty() ? "" : " " + PREFIX[e + 4] + unit);
    }

    /** Round steps for an axis that covers {@code span} with about {@code n} of them. */
    public static double step(double span, int n) {
        double raw = span / Math.max(1, n);
        double p = Math.pow(10, Math.floor(Math.log10(raw)));
        double f = raw / p;
        return p * (f < 1.5 ? 1 : f < 3.5 ? 2 : f < 7.5 ? 5 : 10);
    }
}
