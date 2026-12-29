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

import io.github.bernasdzn.voltaic.Voltaic;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One page of the guide, from its Markdown file: front matter between {@code ---} lines, then
 * the text. See {@code docs/WRITING_THE_GUIDE.md} for how to write one.
 */
public final class GuidePage {
    private static final List<String> KEYS = List.of("title", "summary", "tags", "item", "items", "block", "part",
        "icon", "group", "order", "see", "terminals", "leads", "groups", "yaw", "pitch", "zoom", "height", "minutes");

    /** Its path without the extension: {@code parts/resistor}. */
    public final String id;
    public final String section;
    /** Its title, or empty: the name of its item or part. */
    public final String title;
    public final String summary;
    public final List<String> tags;
    /** The item it is about, or null; its picture, name, recipe and (for a block) 3D view come from it. */
    @Nullable
    public final ResourceLocation item;
    /** Other items that lead here. */
    public final List<ResourceLocation> items;
    /** The block state its 3D view shows, or empty for its item's own. */
    public final String block;
    /** The board part it is about, or null. */
    @Nullable
    public final BoardDesign.Kind part;
    public final String icon;
    public final String group;
    public final double order;
    /** Pages to read next. */
    public final List<String> see;
    /** What to say about each terminal of its block, by {@link RigPart#terminalKey}. */
    public final Map<String, String> terminals;
    /** What to say about each lead of its part, by lead name. */
    public final Map<String, String> leads;
    /** On a section's index page: its groups in order, id to name. */
    public final Map<String, String> groups;
    public final Fields front;
    public final List<Markdown.Node> body;
    /** Whether it is shown in English for want of a translation. */
    public final boolean untranslated;

    private GuidePage(String id, Fields front, List<Markdown.Node> body, boolean untranslated) {
        this.id = id;
        section = id.contains("/") ? id.substring(0, id.indexOf('/')) : "";
        this.front = front;
        this.body = body;
        this.untranslated = untranslated;
        for (Fields.Field f : front.all()) {
            if (!KEYS.contains(f.key())) {
                throw new GuideException("line " + f.line() + ": front matter has no '" + f.key() + "'");
            }
        }
        title = front.get("title", "");
        summary = front.get("summary", "");
        tags = front.list("tags");
        item = front.has("item") ? id(front.get("item", "")) : null;
        items = front.list("items").stream().map(GuidePage::id).toList();
        block = front.get("block", "");
        Fields.Field p = front.field("part");
        BoardDesign.Kind kind = null;
        if (p != null) {
            try {
                kind = BoardDesign.Kind.valueOf(p.value().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new GuideException("line " + p.line() + ": there is no part '" + p.value() + "'");
            }
        }
        part = kind;
        icon = front.get("icon", "");
        group = front.get("group", kind == null ? "" : kind.category);
        order = front.number("order", kind == null ? 1000 : kind.ordinal());
        see = front.list("see");
        terminals = nested("terminals");
        leads = nested("leads");
        groups = nested("groups");
    }

    /** A resource id; the mod's own need no namespace. */
    public static ResourceLocation id(String text) {
        ResourceLocation id = ResourceLocation.tryParse(text.contains(":") ? text : Voltaic.MOD_ID + ":" + text);
        if (id == null) {
            throw new GuideException("'" + text + "' is not an id");
        }
        return id;
    }

    private Map<String, String> nested(String key) {
        Map<String, String> out = new LinkedHashMap<>();
        Fields.Field f = front.field(key);
        if (f != null) {
            for (Fields.Field n : f.nested()) {
                out.put(n.key(), n.value());
            }
        }
        return out;
    }

    /** Reads a page from its file. Throws {@link GuideException} with the line of the first mistake. */
    public static GuidePage parse(String id, String text, boolean untranslated) {
        List<String> lines = new ArrayList<>(text.lines().toList());
        Fields front = new Fields();
        int start = 0;
        if (!lines.isEmpty() && lines.get(0).strip().equals("---")) {
            int end = 1;
            while (end < lines.size() && !lines.get(end).strip().equals("---")) {
                end++;
            }
            if (end >= lines.size()) {
                throw new GuideException("line 1: the front matter is never closed with ---");
            }
            front = Fields.parse(lines.subList(1, end), 2);
            start = end + 1;
        }
        return new GuidePage(id, front, Markdown.parse(lines.subList(start, lines.size()), start + 1), untranslated);
    }

    /** A page nobody has written yet for a board part: what the part itself says. */
    static GuidePage stub(BoardDesign.Kind kind) {
        return parse("parts/" + kind.name().toLowerCase(Locale.ROOT), "---\npart: " + kind.name() + "\n---\n", false);
    }

    public boolean isIndex() {
        return id.equals("index") || id.endsWith("/index");
    }

    /** The live blocks on it. */
    public List<Markdown.Widget> widgets() {
        List<Markdown.Widget> out = new ArrayList<>();
        for (Markdown.Node n : body) {
            if (n instanceof Markdown.Widget w) {
                out.add(w);
            }
        }
        return out;
    }

    /** Its headings of the second level: what its contents list shows. */
    public List<Markdown.Heading> headings() {
        List<Markdown.Heading> out = new ArrayList<>();
        for (Markdown.Node n : body) {
            if (n instanceof Markdown.Heading h && h.level() == 2 && !h.folded()) {
                out.add(h);
            }
        }
        return out;
    }

    /** Every piece of its own text, markup and all. */
    public List<String> texts() {
        List<String> out = new ArrayList<>();
        out.add(summary);
        out.addAll(terminals.values());
        out.addAll(leads.values());
        out.addAll(Markdown.texts(body));
        return out;
    }
}
