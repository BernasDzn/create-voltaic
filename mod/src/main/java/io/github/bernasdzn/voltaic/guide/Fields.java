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
import org.jetbrains.annotations.Nullable;

/** The {@code key: value} lines of a page's front matter or of a live widget, in order; a key may repeat. */
public final class Fields {
    /** One line. {@code nested} are the indented {@code key: value} lines under it. */
    public record Field(String key, String value, int line, List<Field> nested) {}

    private final List<Field> fields = new ArrayList<>();

    /** Reads {@code lines}; the first is line {@code firstLine} of its file. Blank lines and # comments are skipped. */
    public static Fields parse(List<String> lines, int firstLine) {
        Fields out = new Fields();
        Field parent = null;
        for (int i = 0; i < lines.size(); i++) {
            String raw = lines.get(i);
            String t = raw.strip();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            int colon = t.indexOf(": ") >= 0 ? t.indexOf(": ") : t.endsWith(":") ? t.length() - 1 : -1;
            if (colon <= 0) {
                throw new GuideException("line " + (firstLine + i) + ": expected 'key: value', got '" + t + "'");
            }
            Field f = new Field(t.substring(0, colon).strip(), t.substring(colon + 1).strip(), firstLine + i,
                new ArrayList<>());
            boolean indented = Character.isWhitespace(raw.charAt(0));
            if (indented && parent != null) {
                parent.nested.add(f);
            } else {
                out.fields.add(f);
                parent = f;
            }
        }
        return out;
    }

    public List<Field> all() {
        return fields;
    }

    public boolean has(String key) {
        return field(key) != null;
    }

    @Nullable
    public Field field(String key) {
        for (Field f : fields) {
            if (f.key.equals(key)) {
                return f;
            }
        }
        return null;
    }

    public String get(String key, String otherwise) {
        Field f = field(key);
        return f == null ? otherwise : f.value;
    }

    /** Every value given for {@code key}, in order. */
    public List<Field> each(String key) {
        List<Field> out = new ArrayList<>();
        for (Field f : fields) {
            if (f.key.equals(key)) {
                out.add(f);
            }
        }
        return out;
    }

    /** The same lines without those named in {@code keys}. */
    public Fields without(List<String> keys) {
        Fields out = new Fields();
        for (Field f : fields) {
            if (!keys.contains(f.key)) {
                out.fields.add(f);
            }
        }
        return out;
    }

    /** A comma-separated list, with or without square brackets. */
    public List<String> list(String key) {
        List<String> out = new ArrayList<>();
        for (Field f : each(key)) {
            out.addAll(split(f.value));
        }
        return out;
    }

    /** Splits at commas outside brackets, so block states keep theirs. */
    public static List<String> split(String value) {
        String v = value.strip();
        if (v.startsWith("[") && v.endsWith("]")) {
            v = v.substring(1, v.length() - 1);
        }
        List<String> out = new ArrayList<>();
        int depth = 0;
        int from = 0;
        for (int i = 0; i <= v.length(); i++) {
            char c = i < v.length() ? v.charAt(i) : ',';
            if (c == '[' || c == '(') {
                depth++;
            } else if (c == ']' || c == ')') {
                depth--;
            } else if (c == ',' && (depth <= 0 || i == v.length())) {
                String s = v.substring(from, i).strip();
                if (!s.isEmpty()) {
                    out.add(s);
                }
                from = i + 1;
            }
        }
        return out;
    }

    public double number(String key, double otherwise) {
        Field f = field(key);
        if (f == null) {
            return otherwise;
        }
        try {
            return Double.parseDouble(f.value);
        } catch (NumberFormatException e) {
            throw new GuideException("line " + f.line + ": '" + f.value + "' is not a number");
        }
    }
}
