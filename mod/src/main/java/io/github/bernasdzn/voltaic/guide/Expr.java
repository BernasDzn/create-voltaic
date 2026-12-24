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

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * What a live block reads: {@code lamp.volts}, {@code OUT1}, {@code gen.watts / dyn.watts * 100}.
 * Numbers, names, {@code + - * /}, brackets, {@code abs()}, {@code min(,)} and {@code max(,)};
 * and for goals the comparisons {@code < > <= >=}, joined by {@code and} (1 when true).
 */
public final class Expr {
    private interface Term {
        double eval(ToDoubleFunction<String> names);
    }

    private final String text;
    private final Term root;
    private final List<String> names = new ArrayList<>();
    private int at;

    private Expr(String text) {
        this.text = text;
        root = all();
        skip();
        if (at < text.length()) {
            throw error("unexpected '" + text.substring(at) + "'");
        }
    }

    public static Expr parse(String text) {
        return new Expr(text.strip());
    }

    /** The names it reads, in the order they first appear. */
    public List<String> names() {
        return names;
    }

    public double eval(ToDoubleFunction<String> source) {
        return root.eval(source);
    }

    public boolean holds(ToDoubleFunction<String> source) {
        return eval(source) >= 0.5;
    }

    @Override
    public String toString() {
        return text;
    }

    private GuideException error(String what) {
        return new GuideException("in '" + text + "': " + what);
    }

    private void skip() {
        while (at < text.length() && text.charAt(at) == ' ') {
            at++;
        }
    }

    private boolean take(String s) {
        skip();
        if (!text.startsWith(s, at)) {
            return false;
        }
        at += s.length();
        return true;
    }

    private Term all() {
        Term a = comparison();
        while (take("and ")) {
            Term l = a, r = comparison();
            a = n -> l.eval(n) >= 0.5 && r.eval(n) >= 0.5 ? 1 : 0;
        }
        return a;
    }

    private Term comparison() {
        Term l = sum();
        if (take(">=")) {
            Term r = sum();
            return n -> l.eval(n) >= r.eval(n) ? 1 : 0;
        } else if (take("<=")) {
            Term r = sum();
            return n -> l.eval(n) <= r.eval(n) ? 1 : 0;
        } else if (take(">")) {
            Term r = sum();
            return n -> l.eval(n) > r.eval(n) ? 1 : 0;
        } else if (take("<")) {
            Term r = sum();
            return n -> l.eval(n) < r.eval(n) ? 1 : 0;
        }
        return l;
    }

    private Term sum() {
        Term a = product();
        while (true) {
            Term l = a;
            if (take("+")) {
                Term r = product();
                a = n -> l.eval(n) + r.eval(n);
            } else if (take("- ")) { // a minus needs its spaces: names may hold a hyphen
                Term r = product();
                a = n -> l.eval(n) - r.eval(n);
            } else {
                return a;
            }
        }
    }

    private Term product() {
        Term a = factor();
        while (true) {
            Term l = a;
            if (take("*")) {
                Term r = factor();
                a = n -> l.eval(n) * r.eval(n);
            } else if (take("/")) {
                Term r = factor();
                a = n -> l.eval(n) / r.eval(n);
            } else {
                return a;
            }
        }
    }

    private Term factor() {
        skip();
        if (take("(")) {
            Term t = all();
            close();
            return t;
        }
        if (at >= text.length()) {
            throw error("it stops short");
        }
        char c = text.charAt(at);
        if (c == '-') {
            at++;
            Term t = factor();
            return n -> -t.eval(n);
        }
        int from = at;
        if (Character.isDigit(c)) {
            while (at < text.length() && (Character.isLetterOrDigit(text.charAt(at)) || text.charAt(at) == '.')) {
                at++;
            }
            double v = io.github.bernasdzn.voltaic.solver.board.BoardDesign.parseValue(text.substring(from, at));
            if (Double.isNaN(v)) {
                throw error("'" + text.substring(from, at) + "' is not a number");
            }
            return n -> v;
        }
        while (at < text.length() && (Character.isLetterOrDigit(text.charAt(at)) || "._-+/".indexOf(text.charAt(at)) >= 0
            && at + 1 < text.length() && !Character.isWhitespace(text.charAt(at + 1)))) {
            at++;
        }
        String name = text.substring(from, at);
        if (name.isEmpty()) {
            throw error("expected a name or a number at '" + text.substring(from) + "'");
        }
        if (take("(")) {
            Term a = all();
            if (name.equals("abs")) {
                close();
                return n -> Math.abs(a.eval(n));
            }
            if (!take(",")) {
                throw error(name + "() takes two values");
            }
            Term b = all();
            close();
            return switch (name) {
                case "min" -> n -> Math.min(a.eval(n), b.eval(n));
                case "max" -> n -> Math.max(a.eval(n), b.eval(n));
                default -> throw error("no function " + name + "()");
            };
        }
        if (!names.contains(name)) {
            names.add(name);
        }
        return n -> n.applyAsDouble(name);
    }

    private void close() {
        if (!take(")")) {
            throw error("a bracket is not closed");
        }
    }
}
