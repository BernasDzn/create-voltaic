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
package io.github.bernasdzn.voltaic.client.gui;

import net.minecraft.util.Mth;

/** How far a list is scrolled: it glides to where it is sent, and has a bar to drag. */
public final class Scroll {
    private double at;
    private double to;
    private double most;

    /** The first pixel of the list that shows. */
    public int at() {
        return (int) Math.round(at);
    }

    public void by(double pixels) {
        to = Mth.clamp(to + pixels, 0, most);
    }

    /** Moves as little as it takes to show rows {@code y} to {@code y + h} in a window {@code room} high. */
    public void show(int y, int h, int room) {
        to = Mth.clamp(to, y + h - room, y);
        to = Math.max(0, to);
    }

    public void top() {
        to = at = 0;
    }

    /** Draws the bar, if the list is longer than its window. Call once a frame, before the list. */
    public void bar(PanelScreen s, Object id, int x, int y, int h, int length, double seconds) {
        most = Math.max(0, length - h);
        to = Mth.clamp(to, 0, most);
        at += (to - at) * (1 - Math.exp(-22 * seconds));
        if (Math.abs(to - at) < 0.3) {
            at = to;
        }
        if (most <= 0) {
            return;
        }
        s.c.sprite("track", x, y, 6, h);
        int size = Math.max(14, (int) ((long) h * h / length));
        int top = y + (int) Math.round((h - size) * at / most);
        Spot spot = s.spot(id, x - 1, y, 8, h).quiet().drag((dx, dy, mx, my) -> {
            to = at = Mth.clamp(at + dy * most / Math.max(1, h - size), 0, most);
        });
        s.c.sprite(spot.hot || s.held(id) ? "thumb_hot" : "thumb", x, top, 6, size);
    }
}
