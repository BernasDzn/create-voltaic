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
package io.github.bernasdzn.voltaic.client.handbook;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.bernasdzn.voltaic.Voltaic;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * The handbook's text: docs/GUIDE.md (copied into assets/voltaic/handbook/&lt;lang&gt;.md at
 * build time, so the repository guide and the in-game book are one text), split into
 * chapters (##) and entries (###), with handbook/layout.json naming each entry's items.
 */
public final class HandbookContent {
    /** A block of text in an entry. */
    public sealed interface Node permits Heading, Paragraph, Table, Code {}

    public record Heading(String markdown) implements Node {}

    /** A paragraph or list item; {@code marker} is "" for plain text, "•" or "1." for list items. */
    public record Paragraph(String markdown, int indent, String marker) implements Node {}

    public record Table(List<List<String>> rows) implements Node {}

    public record Code(List<String> lines) implements Node {}

    public record Entry(String title, String anchor, Chapter chapter, List<ResourceLocation> items, List<Node> nodes,
                        StringBuilder text) {
        public String searchText() {
            return (title + "\n" + text).toLowerCase(Locale.ROOT);
        }
    }

    public record Chapter(String title, @Nullable ResourceLocation icon, List<Entry> entries) {}

    public final List<Chapter> chapters = new ArrayList<>();
    private final Map<String, Entry> anchors = new LinkedHashMap<>();

    @Nullable
    public Entry byAnchor(String anchor) {
        return anchors.get(anchor.startsWith("#") ? anchor.substring(1) : anchor);
    }

    public List<Entry> entries() {
        List<Entry> all = new ArrayList<>();
        chapters.forEach(c -> all.addAll(c.entries()));
        return all;
    }

    /** The entry about this block or item, if any. */
    @Nullable
    public Entry about(ResourceLocation id) {
        for (Entry e : entries()) {
            if (e.items().contains(id)) {
                return e;
            }
        }
        return null;
    }

    // ---- loading ----

    public static HandbookContent load(ResourceManager resources, String language) {
        JsonObject layout = new JsonObject();
        try (Reader r = resources.openAsReader(Voltaic.asResource("handbook/layout.json"))) {
            layout = JsonParser.parseReader(r).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            Voltaic.LOGGER.warn("Handbook layout missing or broken", e);
        }
        Optional<Resource> text = resources.getResource(Voltaic.asResource("handbook/" + language + ".md"));
        if (text.isEmpty()) {
            text = resources.getResource(Voltaic.asResource("handbook/en_us.md"));
        }
        List<String> lines = new ArrayList<>();
        if (text.isPresent()) {
            try (BufferedReader r = text.get().openAsReader()) {
                r.lines().forEach(lines::add);
            } catch (IOException e) {
                Voltaic.LOGGER.warn("Couldn't read the handbook", e);
            }
        }
        return parse(lines, layout);
    }

    public static HandbookContent parse(List<String> lines, JsonObject layout) {
        HandbookContent book = new HandbookContent();
        new Parser(book, layout).run(lines);
        return book;
    }

    /** GitHub's heading anchors: lower case, punctuation dropped, spaces to hyphens. */
    public static String slug(String heading) {
        StringBuilder sb = new StringBuilder();
        for (char c : heading.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_') {
                sb.append(c);
            } else if (c == ' ') {
                sb.append('-');
            }
        }
        return sb.toString();
    }

    private static final class Parser {
        private final HandbookContent book;
        private final JsonObject layout;
        private final List<String> skipSections = new ArrayList<>();
        private final List<String> skipLines = new ArrayList<>();

        private Chapter chapter;
        private Entry entry;
        private boolean skipping;
        private StringBuilder paragraph;
        private int paragraphIndent;
        private String paragraphMarker = "";
        private List<List<String>> table;
        private List<String> code;

        Parser(HandbookContent book, JsonObject layout) {
            this.book = book;
            this.layout = layout;
            if (layout.has("skip_sections")) {
                layout.getAsJsonArray("skip_sections").forEach(e -> skipSections.add(e.getAsString()));
            }
            if (layout.has("skip_lines_starting")) {
                layout.getAsJsonArray("skip_lines_starting").forEach(e -> skipLines.add(e.getAsString()));
            }
        }

        void run(List<String> lines) {
            chapter = new Chapter("Welcome", Voltaic.asResource("engineers_handbook"), new ArrayList<>());
            book.chapters.add(chapter);
            entry = newEntry("Introduction");
            for (String raw : lines) {
                line(raw);
            }
            flush();
            book.chapters.removeIf(c -> {
                c.entries().removeIf(e -> e.nodes().isEmpty() && e.items().isEmpty());
                return c.entries().isEmpty();
            });
            // a link to an empty chapter intro goes to the chapter's first entry
            book.anchors.replaceAll((k, e) -> e.chapter().entries().contains(e) ? e
                : e.chapter().entries().isEmpty() ? null : e.chapter().entries().get(0));
            book.anchors.values().removeIf(java.util.Objects::isNull);
        }

        private void line(String raw) {
            if (code != null) {
                if (raw.trim().startsWith("```")) {
                    if (!skipping) {
                        entry.nodes().add(new Code(code));
                    }
                    code = null;
                } else {
                    code.add(raw);
                    entry.text().append(raw).append('\n');
                }
                return;
            }
            String t = raw.trim();
            if (t.startsWith("# ")) {
                return; // the book's own title
            }
            if (t.startsWith("## ")) {
                flush();
                String title = t.substring(3).replaceFirst("^\\d+\\.\\s*", "");
                skipping = skipSections.stream().anyMatch(title::contains);
                ResourceLocation icon = layout.has("icons") && layout.getAsJsonObject("icons").has(title)
                    ? ResourceLocation.tryParse(layout.getAsJsonObject("icons").get(title).getAsString()) : null;
                chapter = new Chapter(title, icon, new ArrayList<>());
                if (!skipping) {
                    book.chapters.add(chapter);
                }
                entry = newEntry(title);
                book.anchors.put(slug(t.substring(3)), entry);
                return;
            }
            if (skipping) {
                return;
            }
            if (t.startsWith("### ")) {
                flush();
                entry = newEntry(t.substring(4));
                return;
            }
            if (t.startsWith("```")) {
                flush();
                code = new ArrayList<>();
                return;
            }
            if (t.isEmpty() || t.equals("---")) {
                flush();
                return;
            }
            for (String s : skipLines) {
                if (t.startsWith(s)) {
                    flush();
                    return;
                }
            }
            entry.text().append(t).append('\n');
            if (t.startsWith("#### ")) {
                flush();
                entry.nodes().add(new Heading(t.substring(5)));
                return;
            }
            if (t.startsWith("|")) {
                flushParagraph();
                List<String> cells = cells(t);
                if (cells.stream().allMatch(c -> c.matches(":?-{2,}:?"))) {
                    return; // the header separator
                }
                if (table == null) {
                    table = new ArrayList<>();
                }
                table.add(cells);
                return;
            }
            flushTable();
            int indent = (raw.length() - raw.stripLeading().length()) / 2;
            var list = java.util.regex.Pattern.compile("^([-*]|\\d+\\.)\\s+(.*)$").matcher(t);
            if (list.matches()) {
                flushParagraph();
                paragraph = new StringBuilder(list.group(2));
                paragraphIndent = indent + 1;
                paragraphMarker = list.group(1).endsWith(".") ? list.group(1) : "•";
                return;
            }
            if (paragraph == null) {
                paragraph = new StringBuilder(t);
                paragraphIndent = 0;
                paragraphMarker = "";
            } else {
                paragraph.append(' ').append(t);
            }
        }

        private Entry newEntry(String heading) {
            String title = heading.replaceAll("\\s*\\((?:multiblock|item)[^)]*\\)", "");
            List<ResourceLocation> items = new ArrayList<>();
            if (layout.has("items")) {
                String best = null;
                for (String key : layout.getAsJsonObject("items").keySet()) {
                    if (title.startsWith(key) && (best == null || key.length() > best.length())) {
                        best = key;
                    }
                }
                if (best != null) {
                    layout.getAsJsonObject("items").getAsJsonArray(best).forEach(e -> {
                        ResourceLocation id = ResourceLocation.tryParse(e.getAsString());
                        if (id != null) {
                            items.add(id);
                        }
                    });
                }
            }
            Entry e = new Entry(title, slug(heading), chapter, items, new ArrayList<>(), new StringBuilder());
            chapter.entries().add(e);
            book.anchors.putIfAbsent(slug(heading), e);
            return e;
        }

        private static List<String> cells(String row) {
            String s = row.trim();
            if (s.startsWith("|")) {
                s = s.substring(1);
            }
            if (s.endsWith("|")) {
                s = s.substring(0, s.length() - 1);
            }
            List<String> out = new ArrayList<>();
            for (String c : s.split("\\|", -1)) {
                out.add(c.trim());
            }
            return out;
        }

        private void flushParagraph() {
            if (paragraph != null) {
                entry.nodes().add(new Paragraph(paragraph.toString(), paragraphIndent, paragraphMarker));
                paragraph = null;
            }
        }

        private void flushTable() {
            if (table != null) {
                entry.nodes().add(new Table(table));
                table = null;
            }
        }

        private void flush() {
            flushParagraph();
            flushTable();
        }
    }
}
