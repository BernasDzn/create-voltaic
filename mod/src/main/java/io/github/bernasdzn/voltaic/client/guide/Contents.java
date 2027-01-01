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
package io.github.bernasdzn.voltaic.client.guide;

import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.GuideBook;
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.Stage;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** The guide's contents down the left side: chapters that open to their pages, the page that is open to its headings. */
final class Contents {
    private enum Kind { CHAPTER, GROUP, PAGE, STAGE, HEADING }

    /** Height of the strip over the list, with the keys that open and close all chapters. */
    private static final int KEYS = 20;

    private record Row(Kind kind, Component text, ItemStack icon, String page, String anchor, int height, BooleanSupplier done) {
        Row(Kind kind, Component text, ItemStack icon, String page, String anchor, int height) {
            this(kind, text, icon, page, anchor, height, () -> false);
        }
    }

    private final GuideBook book;
    private final Set<String> open = new HashSet<>();
    private List<Row> rows = List.of();
    private String current = "";
    private int x;
    private int y;
    private int w;
    private int h;
    private double scroll;
    /** Where the first of the two keys ends. */
    private int split;
    private boolean reveal;
    private final Bar bar = new Bar(to -> scroll = to);

    Contents(GuideBook book) {
        this.book = book;
        open.add(Stage.PAGE.substring(0, Stage.PAGE.indexOf('/')));
    }

    /** The page now open: its chapter opens, and the list moves to show it. */
    void show(GuidePage page) {
        current = page.id;
        if (!page.section.isEmpty()) {
            open.add(page.section);
        }
        build();
        reveal = true;
    }

    private void openAll(boolean on) {
        open.clear();
        if (on) {
            book.sections().forEach(s -> open.add(s.id()));
        }
        build();
        reveal = true;
    }

    private void build() {
        List<Row> out = new ArrayList<>();
        for (GuideBook.Section s : book.sections()) {
            out.add(new Row(Kind.CHAPTER, Words.title(s.index()), Words.icon(s.index()), s.index().id, s.id(), 19));
            if (!open.contains(s.id())) {
                continue;
            }
            if (s.index().id.equals(Stage.PAGE)) {
                for (Stage stage : book.stages()) {
                    out.add(new Row(Kind.STAGE, Component.literal(stage.name()), new ItemStack(BuiltInRegistries.ITEM.get(stage.icon())),
                        Stage.PAGE, stage.id(), 12, () -> Progress.done(stage)));
                }
            }
            for (Map.Entry<String, List<GuidePage>> e : s.grouped().entrySet()) {
                String name = s.index().groups.get(e.getKey());
                if (name != null) {
                    out.add(new Row(Kind.GROUP, Component.literal(name), ItemStack.EMPTY, "", "", 14));
                }
                for (GuidePage p : e.getValue()) {
                    out.add(new Row(Kind.PAGE, Words.title(p), Words.icon(p), p.id, "", 12, () -> Words.done(p)));
                    if (p.id.equals(current)) {
                        p.headings().forEach(t -> out.add(new Row(Kind.HEADING, Words.of(t.text()), ItemStack.EMPTY,
                            p.id, t.anchor(), 11)));
                    }
                }
            }
        }
        rows = out;
    }

    private int total() {
        return rows.stream().mapToInt(Row::height).sum() + 8;
    }

    void draw(Canvas c, int x, int y, int w, int h, @Nullable String heading) {
        keys(c, x, y, w);
        y += KEYS;
        h -= KEYS;
        this.x = x;
        this.y = y;
        this.h = h;
        // the rows leave the bar its room
        this.w = total() > h ? w - Bar.WIDE : w;
        if (reveal) {
            reveal = false;
            int at = 4;
            for (Row r : rows) {
                if (here(r, null)) {
                    if (at < scroll + 20 || at > scroll + h - 60) {
                        scroll = at - h / 3.0;
                    }
                    break;
                }
                at += r.height;
            }
        }
        scroll = Math.max(0, Math.min(Math.max(0, total() - h), scroll));
        c.clip(x, y, this.w, h);
        int at = y + 4 - (int) Math.round(scroll);
        for (Row r : rows) {
            if (at + r.height > y && at < y + h) {
                row(c, r, at, heading);
            }
            at += r.height;
        }
        c.unclip();
        bar.draw(c, x + this.w, y, h, total(), scroll);
    }

    /** The two keys over the list: words if there is room for both, their icons alone if not. */
    private void keys(Canvas c, int x, int y, int w) {
        Component[] names = {Component.translatable("voltaic.guide.expand_all"), Component.translatable("voltaic.guide.collapse_all")};
        int first = c.font.width(names[0]) + 13, spare = w - 4 - first - c.font.width(names[1]) - 13;
        boolean words = spare >= 8;
        split = x + 2 + (words ? first + spare / 2 : (w - 4) / 2);
        for (int i = 0; i < 2; i++) {
            int kx = i == 0 ? x + 1 : split + 1, wide = i == 0 ? split - 1 - kx : x + w - 1 - kx;
            boolean over = c.over(kx, y + 2, wide, 15);
            c.sprite(over ? "button_hot" : "button", kx, y + 2, wide, 15);
            int left = kx + (wide - (words ? c.font.width(names[i]) + 13 : 12)) / 2;
            c.icon(i == 0 ? "expand" : "collapse", left, y + 4, over ? Look.BRIGHT : Look.BRASS);
            if (words) {
                c.text(names[i], left + 13, y + 6, over ? Look.BRIGHT : Look.ON_WOOD);
            } else if (over) {
                c.tip(names[i]);
            }
        }
    }

    /** Whether a row stands for what is open: the page, or its chapter while that is closed. */
    private boolean here(Row r, @Nullable String heading) {
        return switch (r.kind) {
            case CHAPTER -> r.page.equals(current) || !open.contains(r.anchor) && current.startsWith(r.anchor + "/");
            case PAGE -> r.page.equals(current);
            case STAGE -> r.page.equals(current) && r.anchor.equals(heading);
            default -> false;
        };
    }

    private void row(Canvas c, Row r, int at, @Nullable String heading) {
        boolean over = r.kind != Kind.GROUP && c.over(x, at, w - 3, r.height);
        boolean here = here(r, heading);
        if (here) {
            c.fill(x, at, w - 3, r.height - 1, 0x38E7B95B);
            c.fill(x, at, 2, r.height - 1, Look.BRASS);
        } else if (over) {
            c.fill(x, at, w - 3, r.height - 1, 0x1CFFFFFF);
        }
        switch (r.kind) {
            case CHAPTER -> {
                c.icon(open.contains(r.anchor) ? "down" : "right", x + 2, at + 3, over ? Look.BRIGHT : 0xFFB08A4E);
                if (!r.icon.isEmpty()) {
                    c.item(r.icon, x + 15, at + 1);
                }
                c.text(c.fit(r.text, w - 40), x + 35, at + 5, over || here ? Look.BRIGHT : Look.ON_WOOD);
            }
            case GROUP -> c.text(c.fit(r.text, w - 18), x + 14, at + 5, Look.ON_WOOD_DIM);
            case PAGE, STAGE -> {
                if (!r.icon.isEmpty()) {
                    c.item(r.icon, x + 15, at + 1, 9);
                }
                boolean fits = c.font.width(r.text) <= w - 34;
                // the words say more than a chip's number does
                Component name = fits ? r.text : Component.literal(r.text.getString().replaceFirst(" \\([^)]*\\)$", ""));
                c.text(c.fit(name, w - 34), x + 27, at + 2, over || here ? Look.BRIGHT : Look.ON_WOOD);
                if (over && !fits) {
                    c.tip(r.text);
                }
                if (r.done.getAsBoolean()) {
                    c.sprite("icon_check", x + w - 15, at + 1, 10, 10, Look.GOOD);
                }
            }
            case HEADING -> {
                boolean now = r.anchor.equals(heading);
                c.fill(x + 30, at, 1, r.height, now ? Look.BRASS : 0xFF5A4634);
                c.text(c.fit(r.text, w - 42), x + 36, at + 1, over ? Look.BRIGHT : now ? Look.BRASS : 0xFFA9967A);
            }
        }
    }

    /** What a press leads to: a link, or empty if it opened or closed a chapter; null for nothing there. */
    @Nullable
    String click(double mx, double my) {
        if (my >= y - KEYS + 2 && my < y - KEYS + 17 && mx >= x && mx < x + w + Bar.WIDE) {
            openAll(mx < split);
            return "";
        }
        if (mx < x || my < y || mx >= x + w || my >= y + h) {
            return null;
        }
        int at = y + 4 - (int) Math.round(scroll);
        for (Row r : rows) {
            if (my >= at && my < at + r.height) {
                switch (r.kind) {
                    case GROUP -> {
                        return null;
                    }
                    case CHAPTER -> {
                        boolean arrow = mx < x + 15;
                        if (open.contains(r.anchor) && (arrow || r.page.equals(current))) {
                            open.remove(r.anchor);
                            build();
                            return "";
                        }
                        if (arrow) {
                            open.add(r.anchor);
                            build();
                            return "";
                        }
                        return "guide:" + r.page;
                    }
                    default -> {
                        return "guide:" + r.page + (r.anchor.isEmpty() ? "" : "#" + r.anchor);
                    }
                }
            }
            at += r.height;
        }
        return null;
    }

    /** The bar beside the list. */
    Bar bar() {
        return bar;
    }

    boolean wheel(double mx, double my, double by) {
        if (mx < x || my < y || mx >= x + w + Bar.WIDE || my >= y + h) {
            return false;
        }
        scroll -= by * 26;
        return true;
    }
}
