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

/**
 * Inline Markdown: {@code **bold**}, {@code *italic*}, {@code `code`} and {@code [text](target)}.
 *
 * <p>A target is one of
 * <ul>
 * <li>{@code guide:parts/resistor} or {@code guide:parts/resistor#wiring-it}: another page;</li>
 * <li>{@code term:shunt}: a glossary entry, shown on hover;</li>
 * <li>{@code item:voltaic:dynamo}: an item, with its icon, leading to its page if it has one;</li>
 * <li>{@code key:key.voltaic.guide}: the key bound to that action (the text is ignored);</li>
 * <li>{@code https://...}: a web page.</li>
 * </ul>
 */
public final class Inline {
    /** A run of text in one style. */
    public record Span(String text, boolean bold, boolean italic, boolean code, @Nullable String link) {}

    private Inline() {}

    public static List<Span> parse(String md) {
        List<Span> out = new ArrayList<>();
        parse(md, false, false, null, out);
        return out;
    }

    private static void parse(String md, boolean bold, boolean italic, @Nullable String link, List<Span> out) {
        StringBuilder run = new StringBuilder();
        int i = 0;
        while (i < md.length()) {
            char c = md.charAt(i);
            if (c == '\\' && i + 1 < md.length() && !Character.isLetterOrDigit(md.charAt(i + 1))) {
                run.append(md.charAt(i + 1));
                i += 2;
            } else if (md.startsWith("**", i)) {
                emit(out, run, bold, italic, link);
                bold = !bold;
                i += 2;
            } else if (c == '*' && (italic ? i > 0 && md.charAt(i - 1) != ' '
                : i + 1 < md.length() && md.charAt(i + 1) != ' ' && md.indexOf('*', i + 1) > 0)) {
                emit(out, run, bold, italic, link);
                italic = !italic;
                i++;
            } else if (c == '`' && md.indexOf('`', i + 1) > 0) {
                int end = md.indexOf('`', i + 1);
                emit(out, run, bold, italic, link);
                out.add(new Span(md.substring(i + 1, end), bold, italic, true, link));
                i = end + 1;
            } else if (c == '[' && link == null && md.indexOf("](", i) > 0
                && md.indexOf(')', md.indexOf("](", i)) > 0) {
                int close = md.indexOf("](", i);
                int end = md.indexOf(')', close);
                emit(out, run, bold, italic, null);
                String target = md.substring(close + 2, end);
                if (close == i + 1) {
                    out.add(new Span("", bold, italic, false, target)); // an icon or a key on its own
                } else {
                    parse(md.substring(i + 1, close), bold, italic, target, out);
                }
                i = end + 1;
            } else {
                run.append(c);
                i++;
            }
        }
        emit(out, run, bold, italic, link);
    }

    private static void emit(List<Span> out, StringBuilder run, boolean bold, boolean italic, @Nullable String link) {
        if (!run.isEmpty()) {
            out.add(new Span(run.toString(), bold, italic, false, link));
            run.setLength(0);
        }
    }

    /** The text alone, without its markup. */
    public static String plain(String md) {
        StringBuilder sb = new StringBuilder();
        for (Span s : parse(md)) {
            sb.append(s.text());
        }
        return sb.toString();
    }

    /** Every link target in {@code md}. */
    public static List<String> links(String md) {
        List<String> out = new ArrayList<>();
        for (Span s : parse(md)) {
            if (s.link() != null && !out.contains(s.link())) {
                out.add(s.link());
            }
        }
        return out;
    }
}
