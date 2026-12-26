/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
package io.github.bernasdzn.voltaic.solver.board;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thirty-two lines of text that somebody else writes, for a processor to read from $9800 on: page n has the line's
 * number (low byte, high byte), then the text, its length first.
 */
public final class MeterPort extends BusPort {
    public static final int LINES = PAGES;
    private static final Pattern NUMBER = Pattern.compile("([-−]?)(\\d[\\d.,'\\u00a0\\u202f\\u2009]*)\\s*([kKMGmµu]?)");

    private final String[] lines = new String[LINES];
    private final int[] values = new int[LINES];
    private final boolean[] news = new boolean[LINES];

    public MeterPort() {
        super(0);
        Arrays.fill(lines, "");
    }

    /** Has line {@code n} (from 0) say {@code text}. */
    public void show(int n, String text) {
        String flat = plain(text);
        int value = number(text);
        if (!lines[n].equals(flat) || values[n] != value) {
            lines[n] = flat;
            values[n] = value;
            news[n] = true;
        }
    }

    public String line(int n) {
        return lines[n];
    }

    public int value(int n) {
        return values[n];
    }

    @Override
    void started(boolean goesOn) {
        for (int n = 0; n < LINES; n++) {
            news[n] = !goesOn;
            if (goesOn) { // (what it says goes on until somebody shows it something else)
                lines[n] = getText(n * PAGE + 2);
                values[n] = (short) (get(n * PAGE) | get(n * PAGE + 1) << 8);
            }
        }
    }

    @Override
    void work() {
        for (int n = 0; n < LINES; n++) {
            if (news[n]) {
                news[n] = false;
                putText(n * PAGE + 2, lines[n]);
                put(n * PAGE, values[n]);
                put(n * PAGE + 1, values[n] >> 8);
            }
        }
    }

    /**
     * The first number in a text as a processor of 8 bits has it: whole, from -32768 to 32767, and 0 if there is none. A
     * k, M or m behind it counts, when a unit or nothing follows: "2.4 kW" is 2400. So do the commas and spaces between
     * thousands.
     */
    public static int number(String text) {
        Matcher m = NUMBER.matcher(text);
        if (!m.find()) {
            return 0;
        }
        String digits = m.group(2).replaceAll("[\\s'\\u00a0\\u202f\\u2009]", "").replaceAll("[.,]$", "");
        // the last of the marks is the point, unless it is a comma with three digits behind it or not the first of its kind
        int point = Math.max(digits.lastIndexOf('.'), digits.lastIndexOf(','));
        boolean thousands = point >= 0 && (digits.indexOf(digits.charAt(point)) != point
            || digits.charAt(point) == ',' && digits.length() - point == 4 && digits.indexOf('.') < 0);
        digits = point < 0 || thousands ? digits.replaceAll("[.,]", "")
            : digits.substring(0, point).replaceAll("[.,]", "") + '.' + digits.substring(point + 1);
        double v = Double.parseDouble(digits);
        String rest = text.substring(m.end());
        String prefix = m.group(3);
        if (!prefix.isEmpty() && rest.matches("(V|A|W|J|Wh|Hz|SU|su|RPM|F|Ω|B|b)?([^A-Za-z].*)?")) {
            v *= switch (prefix) {
                case "k", "K" -> 1e3;
                case "M" -> rest.isEmpty() || !Character.isLetter(rest.charAt(0)) ? 1 : 1e6;
                case "G" -> 1e9;
                case "m" -> rest.isEmpty() || !Character.isLetter(rest.charAt(0)) ? 1 : 1e-3;
                default -> 1e-6;
            };
        }
        long whole = Math.round(m.group(1).isEmpty() ? v : -v);
        return (int) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, whole));
    }
}
