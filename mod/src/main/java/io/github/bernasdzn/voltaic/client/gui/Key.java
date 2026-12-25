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

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * A key on a menu, set up as it is drawn: {@code new Key(this, "run", x, y, w, h).icon("play").on(running).press(this::run)}.
 * It goes down while the mouse holds it, and stays down and lit while it is {@link #on}.
 */
public final class Key {
    private final PanelScreen screen;
    private final Object id;
    private final int x;
    private final int y;
    private final int w;
    private final int h;
    @Nullable
    private String icon;
    @Nullable
    private Component label;
    private boolean on;
    private boolean works = true;
    private int cap;
    private boolean cream;
    private int tint;
    @Nullable
    private Component tip;
    @Nullable
    private Component more;

    public Key(PanelScreen screen, Object id, int x, int y, int w, int h) {
        this.screen = screen;
        this.id = id;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public Key icon(@Nullable String name) {
        icon = name;
        return this;
    }

    public Key label(Component text) {
        label = text;
        return this;
    }

    public Key label(String text) {
        return label(Component.literal(text));
    }

    public Key on(boolean lit) {
        on = lit;
        return this;
    }

    /** A key that would do nothing now is dull and doesn't go down. */
    public Key works(boolean can) {
        works = can;
        return this;
    }

    /** A key in this colour while it is on. */
    public Key cap(int color) {
        cap = color;
        return this;
    }

    /** A cream key, for what matters most on the menu. */
    public Key cream() {
        cream = true;
        return this;
    }

    /** The colour of the legend. */
    public Key tint(int color) {
        tint = color;
        return this;
    }

    public Key tip(Component title, @Nullable Component text) {
        tip = title;
        more = text;
        return this;
    }

    /** Draws the key; pressing it runs {@code act}. */
    public Spot press(Runnable act) {
        Canvas c = screen.c;
        Spot s = screen.spot(id, x, y, w, h);
        boolean pushed = works && screen.held(id) && s.hot;
        boolean hot = works && s.hot;
        boolean down = pushed || on || !works;
        int legend = tint != 0 ? tint : Ink.CREAM;
        if (cap != 0 && on) {
            c.sprite(hot ? "cap_hot" : "cap", x, y, w, h, cap);
            legend = 0xFF20160F;
            down = false;
        } else if (cap != 0) {
            c.sprite(pushed ? "key_down" : hot ? "key_hot" : "key", x, y, w, h);
            legend = Ink.mix(0xFF6E6252, cap, hot ? 0.8 : 0.45);
            down = pushed;
        } else if (cream && works) {
            c.sprite(pushed ? "key_cream_down" : hot ? "key_cream_hot" : "key_cream", x, y, w, h);
            legend = 0xFF3A2418;
            down = pushed;
        } else if (on) {
            c.sprite(hot ? "key_lit_hot" : "key_lit", x, y, w, h);
            legend = Ink.LIT;
        } else {
            c.sprite(down ? "key_down" : hot ? "key_hot" : "key", x, y, w, h);
        }
        if (!works) {
            legend = Ink.alpha(legend, 0.3);
        }
        int cy = y + (h - 1) / 2 + (down ? 1 : 0);
        int text = label == null ? 0 : Math.min(c.font.width(label), w - 6 - (icon == null ? 0 : 16));
        int whole = (icon == null ? 0 : 12) + (label == null ? 0 : text) + (icon != null && label != null ? 4 : 0);
        int at = x + (w - whole + 1) / 2;
        if (icon != null) {
            c.icon(icon, at, cy - 6, legend);
            at += 16;
        }
        if (label != null) {
            int room = x + w - 3 - at;
            c.text(text <= room ? label.getVisualOrderText() : c.fit(label, room), at, cy - 4, legend);
        }
        if (tip != null) {
            screen.tip(x, y, w, h, tip, more);
        }
        if (works) {
            s.press(act);
        }
        return s;
    }
}
