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
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Markdown a guide page is written in: headings, paragraphs, lists, tables, GitHub-style
 * callouts ({@code > [!TIP]}) and fenced blocks. A fenced block of a known type (demo, rig,
 * curve, ...) is a live {@link Widget}; any other is shown as text.
 */
public final class Markdown {
    private Markdown() {}

    public sealed interface Node permits Heading, Paragraph, Item, Table, Callout, Code, Widget, Rule {}

    /**
     * {@code anchor}: what a link {@code guide:page#anchor} names it by. {@code folded}: what comes under it is hidden until
     * the reader asks for it, written {@code ## ? Show me one}.
     */
    public record Heading(int level, String text, String anchor, boolean folded) implements Node {}

    public record Paragraph(String text) implements Node {}

    /** A list item: {@code marker} is empty for a bullet, else its number. */
    public record Item(int indent, String marker, String text) implements Node {}

    public record Table(List<String> head, List<List<String>> rows) implements Node {}

    public enum CalloutKind { NOTE, TIP, IMPORTANT, WARNING, DANGER }

    public record Callout(CalloutKind kind, List<Node> body) implements Node {}

    public record Code(List<String> lines) implements Node {}

    /** A live block. {@code line}: where it starts in the file, for messages. */
    public record Widget(String type, Fields fields, int line) implements Node {}

    public record Rule() implements Node {}

    /** Fenced block types that are widgets. */
    public static final List<String> WIDGETS = List.of("demo", "rig", "curve", "recipe", "view", "machine", "cards", "challenge", "path", "stage");

    private static final Pattern HEADING = Pattern.compile("(#{1,4})\\s+(\\?\\s+)?(.*)");
    private static final Pattern ITEM = Pattern.compile("(\\s*)([-*]|\\d+\\.)\\s+(.*)");
    private static final Pattern CALLOUT = Pattern.compile("\\[!(\\w+)]\\s*(.*)");

    /** Parses {@code lines}; the first is line {@code firstLine} of its file. */
    public static List<Node> parse(List<String> lines, int firstLine) {
        List<Node> out = new ArrayList<>();
        StringBuilder para = new StringBuilder();
        int i = 0;
        while (i < lines.size()) {
            String line = lines.get(i);
            String t = line.strip();
            if (t.startsWith("```")) {
                flush(out, para);
                String type = t.substring(3).strip().toLowerCase(Locale.ROOT);
                int start = i + 1;
                int end = start;
                while (end < lines.size() && !lines.get(end).strip().startsWith("```")) {
                    end++;
                }
                if (end >= lines.size()) {
                    throw new GuideException("line " + (firstLine + i) + ": the block opened here is never closed");
                }
                List<String> body = lines.subList(start, end);
                out.add(WIDGETS.contains(type)
                    ? new Widget(type, Fields.parse(body, firstLine + start), firstLine + i)
                    : new Code(List.copyOf(body)));
                i = end + 1;
                continue;
            }
            if (t.isEmpty()) {
                flush(out, para);
                i++;
                continue;
            }
            Matcher m = HEADING.matcher(t);
            if (m.matches()) {
                flush(out, para);
                out.add(new Heading(m.group(1).length(), m.group(3), anchor(Inline.plain(m.group(3))), m.group(2) != null));
                i++;
                continue;
            }
            if (t.equals("---")) {
                flush(out, para);
                out.add(new Rule());
                i++;
                continue;
            }
            if (t.startsWith(">")) {
                flush(out, para);
                int end = i;
                List<String> body = new ArrayList<>();
                while (end < lines.size() && lines.get(end).strip().startsWith(">")) {
                    String b = lines.get(end).strip().substring(1);
                    body.add(b.startsWith(" ") ? b.substring(1) : b);
                    end++;
                }
                CalloutKind kind = CalloutKind.NOTE;
                Matcher c = CALLOUT.matcher(body.get(0).strip());
                if (c.matches()) {
                    String k = c.group(1).toUpperCase(Locale.ROOT);
                    kind = switch (k) {
                        case "CAUTION" -> CalloutKind.DANGER;
                        case "NOTE", "TIP", "IMPORTANT", "WARNING", "DANGER" -> CalloutKind.valueOf(k);
                        default -> throw new GuideException("line " + (firstLine + i) + ": unknown callout [!" + k + "]");
                    };
                    body.set(0, c.group(2));
                }
                out.add(new Callout(kind, parse(body, firstLine + i)));
                i = end;
                continue;
            }
            if (t.startsWith("|")) {
                flush(out, para);
                int end = i;
                List<List<String>> rows = new ArrayList<>();
                while (end < lines.size() && lines.get(end).strip().startsWith("|")) {
                    rows.add(cells(lines.get(end).strip()));
                    end++;
                }
                if (rows.size() < 2 || !rows.get(1).stream().allMatch(s -> s.matches(":?-+:?"))) {
                    throw new GuideException("line " + (firstLine + i) + ": a table needs a header and a |---| line");
                }
                int columns = rows.get(0).size();
                for (int r = 2; r < rows.size(); r++) {
                    if (rows.get(r).size() != columns) {
                        throw new GuideException("line " + (firstLine + i + r) + ": this row has " + rows.get(r).size()
                            + " cells, the header has " + columns);
                    }
                }
                out.add(new Table(rows.get(0), List.copyOf(rows.subList(2, rows.size()))));
                i = end;
                continue;
            }
            m = ITEM.matcher(line);
            if (m.matches()) {
                flush(out, para);
                StringBuilder text = new StringBuilder(m.group(3));
                int indent = m.group(1).length() / 2;
                String marker = m.group(2).matches("\\d+\\.") ? m.group(2) : "";
                i++;
                // indented lines that follow carry on the item
                while (i < lines.size() && !lines.get(i).isBlank() && Character.isWhitespace(lines.get(i).charAt(0))
                    && !ITEM.matcher(lines.get(i)).matches()) {
                    text.append(' ').append(lines.get(i).strip());
                    i++;
                }
                out.add(new Item(indent, marker, text.toString()));
                continue;
            }
            if (!para.isEmpty()) {
                para.append(' ');
            }
            para.append(t);
            i++;
        }
        flush(out, para);
        return out;
    }

    private static void flush(List<Node> out, StringBuilder para) {
        if (!para.isEmpty()) {
            out.add(new Paragraph(para.toString()));
            para.setLength(0);
        }
    }

    /** The cells of one table line; {@code \|} is a bar inside a cell. */
    private static List<String> cells(String line) {
        String t = line.substring(1, line.endsWith("|") && !line.endsWith("\\|") ? line.length() - 1 : line.length());
        List<String> out = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '\\' && i + 1 < t.length() && t.charAt(i + 1) == '|') {
                cell.append('|');
                i++;
            } else if (c == '|') {
                out.add(cell.toString().strip());
                cell.setLength(0);
            } else {
                cell.append(c);
            }
        }
        out.add(cell.toString().strip());
        return out;
    }

    /** What a heading is linked by: lower case, words joined by hyphens. */
    public static String anchor(String heading) {
        return heading.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-").replaceAll("^-|-$", "");
    }

    /** Every piece of running text in {@code nodes}, for links and search. */
    public static List<String> texts(List<Node> nodes) {
        List<String> out = new ArrayList<>();
        for (Node n : nodes) {
            switch (n) {
                case Heading h -> out.add(h.text());
                case Paragraph p -> out.add(p.text());
                case Item it -> out.add(it.text());
                case Table t -> {
                    out.addAll(t.head());
                    t.rows().forEach(out::addAll);
                }
                case Callout c -> out.addAll(texts(c.body()));
                case Widget w -> {
                    if (w.fields().has("caption")) {
                        out.add(w.fields().get("caption", ""));
                    }
                    if (w.type().equals("stage")) {
                        for (Fields.Field f : w.fields().all()) {
                            if (List.of("name", "gives", "needs").contains(f.key())) {
                                out.add(f.value());
                            } else if (f.value().contains("|")) {
                                out.add(f.value().substring(f.value().indexOf('|') + 1).strip());
                            }
                        }
                    }
                }
                case Code c -> { }
                case Rule r -> { }
            }
        }
        return out;
    }
}
