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

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A live circuit on a page: a board ({@link BoardBench}) or blocks and wires in the world
 * ({@link RigBench}). Both run on the mod's own solver, so what a page shows is what the
 * game does. Not thread-safe: one thread builds, sets and advances it.
 */
public interface Bench {
    /** Reads a quantity ({@code lamp.volts}). Throws {@link GuideException} for one that isn't there. */
    double get(String name);

    /** Sets something settable ({@code dyn.rpm}, {@code IN1}). Throws for one that isn't. */
    void set(String name, double value);

    /** Unit of a quantity, for its readout; empty if it has none. */
    String unit(String name);

    /** Runs {@code seconds} of circuit time, spending at most until {@code deadline} (System.nanoTime). */
    void advance(double seconds, long deadline);

    /** Circuit time so far, seconds. */
    double time();

    /** Whether time passes on it: a board wired wrong or burnt through stands still. */
    boolean runs();

    /**
     * Holds its waves at their middle, for a warm-up: a valve's heater takes its seconds at one
     * go then, not a thousandth of a second at a time.
     */
    default void hush(boolean on) {}

    /** What on it has burnt, blown or melted, by name. */
    List<String> broken();

    /** Mistakes that keep it from running, worded for a page's author; empty when it runs. */
    List<String> problems();

    /** A quantity with its unit, what it reads over (its label), and the range a plot of it shows at least. */
    record Reading(Expr expr, String label, String unit, double low, double high) {
        private static final Pattern RANGE = Pattern.compile("(.*\\S)\\s+(-?[\\d.]+[a-zA-Zµ]?)\\.\\.(-?[\\d.]+[a-zA-Zµ]?)");

        /** {@code "lamp.volts * 2 0..240 | Label, unit"}: the range, the label and the unit may be left out. */
        static Reading parse(String text, Bench bench) {
            int bar = text.indexOf('|');
            String e = (bar < 0 ? text : text.substring(0, bar)).strip();
            Matcher range = RANGE.matcher(e);
            double low = Double.NaN, high = Double.NaN;
            if (range.matches()) {
                e = range.group(1);
                low = number(range.group(2));
                high = number(range.group(3));
            }
            Expr expr = Expr.parse(e);
            String label = bar < 0 ? e : text.substring(bar + 1).strip();
            String unit = expr.names().size() == 1 ? bench.unit(expr.names().get(0)) : "";
            int comma = label.lastIndexOf(", ");
            if (bar >= 0 && comma > 0 && label.length() - comma <= 8) {
                unit = label.substring(comma + 2);
                label = label.substring(0, comma);
            }
            return new Reading(expr, label, unit, low, high);
        }
    }

    /** A slider: {@code "dyn.rpm 0..256 = 128 | Shaft speed, RPM"}; {@code log} after the range spaces it by decades. */
    record Slider(String name, double min, double max, double start, boolean log, String label, String unit) {
        static Slider parse(String text, Bench bench) {
            int bar = text.indexOf('|');
            String head = (bar < 0 ? text : text.substring(0, bar)).strip();
            String[] eq = head.split("\\s*=\\s*", 2);
            String[] w = eq[0].split("\\s+");
            if (w.length < 2 || !w[1].contains("..")) {
                throw new GuideException("a slider reads 'name low..high = start | Label', not '" + text + "'");
            }
            String[] range = w[1].split("\\.\\.", 2);
            double lo = number(range[0]);
            double hi = number(range[1]);
            boolean log = w.length > 2 && w[2].equals("log");
            double start = eq.length > 1 ? number(eq[1]) : bench.get(w[0]);
            String label = bar < 0 ? w[0] : text.substring(bar + 1).strip();
            String unit = bench.unit(w[0]);
            int comma = label.lastIndexOf(", ");
            if (comma > 0 && label.length() - comma <= 8) {
                unit = label.substring(comma + 2);
                label = label.substring(0, comma);
            }
            if (!(hi > lo) || log && lo <= 0 || start < lo || start > hi) {
                throw new GuideException("the slider '" + text + "' has a bad range or starts outside it");
            }
            return new Slider(w[0], lo, hi, start, log, label, unit);
        }

        /** The value at {@code t} along the track, 0 to 1. */
        public double at(double t) {
            return log ? min * Math.pow(max / min, t) : min + (max - min) * t;
        }

        /** Where {@code v} sits along the track. */
        public double position(double v) {
            return log ? Math.log(v / min) / Math.log(max / min) : (v - min) / (max - min);
        }
    }

    /** A button that throws {@code name} between two values: {@code "sw.closed | Knife switch"}. */
    record Toggle(String name, String label) {
        static Toggle parse(String text) {
            int bar = text.indexOf('|');
            return new Toggle((bar < 0 ? text : text.substring(0, bar)).strip(),
                bar < 0 ? text : text.substring(bar + 1).strip());
        }
    }

    /** Something for the reader to do: {@code "Light the lamp | lamp.brightness > 0.5"}. */
    record Goal(String text, Expr done) {
        static Goal parse(String text) {
            int bar = text.lastIndexOf('|');
            if (bar < 0) {
                throw new GuideException("a goal reads 'What to do | condition', not '" + text + "'");
            }
            return new Goal(text.substring(0, bar).strip(), Expr.parse(text.substring(bar + 1)));
        }
    }

    static double number(String text) {
        String t = text.strip();
        boolean minus = t.startsWith("-");
        double v = io.github.bernasdzn.voltaic.solver.board.BoardDesign.parseValue(minus ? t.substring(1) : t);
        if (Double.isNaN(v)) {
            throw new GuideException("'" + text + "' is not a number");
        }
        return minus ? -v : v;
    }
}
