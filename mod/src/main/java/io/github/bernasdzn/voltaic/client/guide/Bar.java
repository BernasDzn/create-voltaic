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
import java.util.function.DoubleConsumer;

/** A scroll bar: shows how far one is down something long, and can be dragged, or pressed anywhere to go there. */
final class Bar {
    static final int WIDE = 8;

    private final DoubleConsumer to;
    private int x;
    private int y;
    private int h;
    private int total;
    private int thumbTop;
    private int thumbHigh;
    private double grip;
    private boolean held;

    /** @param to told how far down to scroll */
    Bar(DoubleConsumer to) {
        this.to = to;
    }

    private int limit() {
        return Math.max(0, total - h);
    }

    /** Draws it {@link #WIDE} pixels wide, if {@code total} pixels don't fit in {@code h}. */
    void draw(Canvas c, int x, int y, int h, int total, double scroll) {
        this.x = x;
        this.y = y;
        this.h = h;
        this.total = total;
        if (limit() == 0) {
            return;
        }
        thumbHigh = Math.max(16, (int) ((h - 4) * (double) h / total));
        thumbTop = y + 2 + (int) Math.round((h - 4 - thumbHigh) * scroll / limit());
        c.fill(x + 2, y + 2, 4, h - 4, 0x40000000);
        c.sprite(held || c.over(x, y, WIDE, h) ? "thumb_hot" : "thumb", x + 1, thumbTop, 6, thumbHigh);
    }

    /** A press on it takes hold of it; true if it did. */
    boolean press(double mx, double my) {
        if (limit() == 0 || mx < x || my < y || mx >= x + WIDE || my >= y + h) {
            return false;
        }
        held = true;
        grip = my >= thumbTop && my < thumbTop + thumbHigh ? my - thumbTop : thumbHigh / 2.0;
        drag(my);
        return true;
    }

    boolean held() {
        return held;
    }

    void drag(double my) {
        to.accept(Math.max(0, Math.min(1, (my - grip - y - 2) / Math.max(1, h - 4 - thumbHigh))) * limit());
    }

    void release() {
        held = false;
    }

    /** Nothing to scroll any more. */
    void hide() {
        total = h = 0;
        held = false;
    }
}
