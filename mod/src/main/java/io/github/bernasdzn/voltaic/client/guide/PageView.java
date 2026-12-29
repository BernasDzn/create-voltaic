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
import java.util.List;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/** An open page: its elements down one column, and how far the reader has scrolled. */
final class PageView {
    private static final int MARGIN = 14;
    /** Widest column that still reads easily. */
    private static final int WIDEST = 500;

    final GuidePage page;
    @Nullable
    final BlockPos lookedAt;
    private final List<Element> all;
    /** Those that aren't folded away. */
    private List<Element> elements = List.of();
    private int width = -1;
    private int total;
    private int x;
    private int y;
    private int w;
    private int h;
    double target;
    private double scroll;
    private double lastTime = Double.NaN;
    @Nullable
    private Element pressed;
    private boolean thumbHeld;
    private double thumbGrip;
    @Nullable
    private String seek;

    PageView(GuidePage page, PageMaker maker, @Nullable BlockPos lookedAt) {
        this.page = page;
        this.lookedAt = lookedAt;
        all = maker.build(lookedAt);
    }

    /** Scrolls to a heading once the page is laid out. */
    void seek(@Nullable String anchor) {
        seek = anchor;
    }

    void jump(double to) {
        target = scroll = to;
    }

    private void layout(int column) {
        width = column;
        elements = all.stream().filter(e -> !e.hidden).toList();
        int at = MARGIN;
        for (Element e : elements) {
            e.fit(column);
            e.stale = false;
            at += e.above;
            e.y = at;
            at += e.h;
        }
        total = at + 24;
    }

    private int limit() {
        return Math.max(0, total - h);
    }

    void draw(Canvas c, int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        int column = Math.min(WIDEST, w - 2 * MARGIN - 8);
        if (column != width || elements.stream().anyMatch(e -> e.stale)) {
            layout(column);
        }
        if (seek != null) {
            for (Element e : elements) {
                if (e instanceof Prose.Head head && head.anchor.equals(seek)) {
                    if (e instanceof Prose.Fold fold) {
                        fold.open(true);
                        layout(column);
                    }
                    int at = top(e);
                    jump(Math.min(at - 8, limit()));
                }
            }
            seek = null;
        }
        target = Math.max(0, Math.min(limit(), target));
        double dt = Double.isNaN(lastTime) ? 1 : c.time - lastTime;
        lastTime = c.time;
        scroll += (target - scroll) * (1 - Math.exp(-dt * 22));
        if (Math.abs(target - scroll) < 0.4) {
            scroll = target;
        }
        int off = (int) Math.round(scroll);
        int left = x + MARGIN + Math.max(0, (w - 8 - 2 * MARGIN - column) / 3);
        c.clip(x, y, w, h);
        int at = y + MARGIN - off;
        for (Element e : elements) {
            at += e.above;
            e.x = left;
            e.y = at;
            // the widest-reaching tags of a page stay within a line of their element
            if (at < y + h && at + e.h > y) {
                e.draw(c);
            }
            at += e.h;
        }
        c.unclip();
        bar(c);
    }

    /** Where an element starts, from the top of the page. */
    private int top(Element e) {
        int at = MARGIN;
        for (Element o : elements) {
            at += o.above;
            if (o == e) {
                return at;
            }
            at += o.h;
        }
        return 0;
    }

    private void bar(Canvas c) {
        if (limit() == 0) {
            return;
        }
        int bx = x + w - 8;
        c.fill(bx + 2, y + 2, 4, h - 4, 0x40000000);
        boolean over = thumbHeld || c.over(bx, y, 8, h);
        c.sprite(over ? "thumb_hot" : "thumb", bx + 1, thumbTop(), 6, thumbHeight());
    }

    private int thumbHeight() {
        return Math.max(16, (int) ((h - 4) * (double) h / total));
    }

    private int thumbTop() {
        return y + 2 + (int) Math.round((h - 4 - thumbHeight()) * scroll / limit());
    }

    /** The heading the reader has come to, or null above the first. */
    @Nullable
    String heading() {
        String now = null;
        int at = MARGIN;
        for (Element e : elements) {
            at += e.above;
            if (e instanceof Prose.Head head && at <= target + 40) {
                now = head.anchor;
            }
            at += e.h;
        }
        return now;
    }

    double scrolled() {
        return target;
    }

    void by(double pixels) {
        target = Math.max(0, Math.min(limit(), target + pixels));
    }

    void to(double at) {
        target = at;
    }

    int height() {
        return h;
    }

    boolean click(double mx, double my, int button) {
        if (mx < x || my < y || mx >= x + w || my >= y + h) {
            return false;
        }
        if (limit() > 0 && mx >= x + w - 8) {
            thumbHeld = true;
            thumbGrip = my >= thumbTop() && my < thumbTop() + thumbHeight() ? my - thumbTop() : thumbHeight() / 2.0;
            drag(mx, my, button);
            return true;
        }
        for (Element e : elements) {
            if (e.inside(mx, my) && e.y + e.h > y && e.click(mx, my, button)) {
                pressed = e;
                return true;
            }
        }
        return false;
    }

    void drag(double mx, double my, int button) {
        if (thumbHeld) {
            jump(Math.max(0, Math.min(limit(), (my - thumbGrip - y - 2) / (h - 4 - thumbHeight()) * limit())));
        } else if (pressed != null) {
            pressed.drag(mx, my, button);
        }
    }

    void release() {
        thumbHeld = false;
        if (pressed != null) {
            pressed.release();
            pressed = null;
        }
    }

    boolean wheel(double mx, double my, double dy) {
        for (Element e : elements) {
            if (e.inside(mx, my) && e.wheel(mx, my, dy)) {
                return true;
            }
        }
        by(-dy * 36);
        return true;
    }

    void tick() {
        for (Element e : elements) {
            if (e.y < y + h && e.y + e.h > y) {
                e.tick();
            }
        }
    }

    void close() {
        all.forEach(Element::close);
    }
}
