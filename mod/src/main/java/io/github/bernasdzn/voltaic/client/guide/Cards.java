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
import io.github.bernasdzn.voltaic.guide.GuidePage;
import io.github.bernasdzn.voltaic.guide.Inline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Pages to go to, each on a card with its picture and what it says in a line or two. */
final class Cards extends Element {
    private static final int GAP = 6;
    private static final int LINES = 2;

    private record Card(GuidePage page, ItemStack icon, Component title, List<FormattedCharSequence> text) {}

    private final PageMaker maker;
    private final List<GuidePage> pages;
    private final List<Card> cards = new ArrayList<>();
    private int across;
    private int wide;
    private int tall;

    Cards(PageMaker maker, List<GuidePage> pages) {
        this.maker = maker;
        this.pages = pages;
        above = 6;
    }

    @Override
    protected int layout(int width) {
        across = Math.max(1, (width + GAP) / (190 + GAP));
        wide = (width - GAP * (across - 1)) / across;
        cards.clear();
        int lines = 0;
        for (GuidePage p : pages) {
            List<FormattedCharSequence> text = summary(Inline.plain(p.summary), wide - 34);
            lines = Math.max(lines, text.size());
            cards.add(new Card(p, Words.icon(p), Words.title(p), text));
        }
        tall = 19 + lines * 10 + 2;
        int rows = (cards.size() + across - 1) / across;
        return rows * (tall + GAP) - GAP;
    }

    /** The first lines of a summary, cut at a word if there is more. */
    private static List<FormattedCharSequence> summary(String text, int w) {
        Font font = Minecraft.getInstance().font;
        if (font.split(Component.literal(text), w).size() <= LINES) {
            return font.split(Component.literal(text), w);
        }
        for (int end = text.lastIndexOf(' '); end > 0; end = text.lastIndexOf(' ', end - 1)) {
            String some = text.substring(0, end);
            List<FormattedCharSequence> cut = font.split(Component.literal(some.endsWith(".") ? some : some + "…"), w);
            if (cut.size() <= LINES) {
                return cut;
            }
        }
        return List.of();
    }

    @Override
    void draw(Canvas c) {
        for (int i = 0; i < cards.size(); i++) {
            Card k = cards.get(i);
            int cx = x + i % across * (wide + GAP), cy = y + i / across * (tall + GAP);
            if (!c.visible(cy, tall)) {
                continue;
            }
            boolean over = c.over(cx, cy, wide, tall);
            c.sprite(over ? "card_hot" : "card", cx, cy, wide, tall);
            if (!k.icon.isEmpty()) {
                c.item(k.icon, cx + 6, cy + (tall - 16) / 2);
            }
            boolean done = Words.done(k.page);
            c.text(c.fit(k.title, wide - (done ? 50 : 34)), cx + 28, cy + 6, over ? Look.BRIGHT : Look.BRASS);
            if (done) {
                c.icon("check", cx + wide - 18, cy + 3, Look.GOOD);
            }
            for (int l = 0; l < k.text.size(); l++) {
                c.text(k.text.get(l), cx + 28, cy + 18 + l * 10, over ? Look.TEXT : Look.DIM);
            }
        }
    }

    @Override
    boolean click(double mx, double my, int button) {
        GuidePage p = at(mx, my);
        if (p != null) {
            Live.press();
            maker.follow("guide:" + p.id);
        }
        return p != null;
    }

    @Nullable
    private GuidePage at(double mx, double my) {
        int col = (int) ((mx - x) / (wide + GAP)), row = (int) ((my - y) / (tall + GAP));
        int i = row * across + col;
        boolean gap = mx - x - col * (wide + GAP) >= wide || my - y - row * (tall + GAP) >= tall;
        return gap || col >= across || i < 0 || i >= cards.size() ? null : cards.get(i).page;
    }

    /** The pages before and after this one, at its foot. */
    static final class Turn extends Element {
        private final PageMaker maker;
        @Nullable
        private final GuidePage before;
        @Nullable
        private final GuidePage after;

        Turn(PageMaker maker, @Nullable GuidePage before, @Nullable GuidePage after) {
            this.maker = maker;
            this.before = before;
            this.after = after;
            above = 20;
        }

        @Override
        protected int layout(int width) {
            return 28;
        }

        @Override
        void draw(Canvas c) {
            c.fill(x, y, w, 1, Look.LINE);
            int half = w / 2 - 4;
            if (before != null) {
                boolean over = c.over(x, y + 4, half, 24);
                c.icon("back", x, y + 10, over ? Look.BRIGHT : Look.BRASS);
                c.text(Component.translatable("voltaic.guide.previous"), x + 18, y + 7, Look.FAINT);
                c.text(c.fit(Words.title(before), half - 20), x + 18, y + 17, over ? Look.BRIGHT : Look.LINK);
            }
            if (after != null) {
                boolean over = c.over(x + w - half, y + 4, half, 24);
                Component next = Component.translatable("voltaic.guide.next");
                FormattedCharSequence name = c.fit(Words.title(after), half - 20);
                c.icon("forward", x + w - 13, y + 10, over ? Look.BRIGHT : Look.BRASS);
                c.text(next, x + w - 18 - c.font.width(next), y + 7, Look.FAINT);
                c.text(name, x + w - 18 - c.font.width(name), y + 17, over ? Look.BRIGHT : Look.LINK);
            }
        }

        @Override
        boolean click(double mx, double my, int button) {
            GuidePage p = mx < x + w / 2.0 ? before : after;
            if (p == null) {
                return false;
            }
            Live.press();
            maker.follow("guide:" + p.id);
            return true;
        }
    }
}
