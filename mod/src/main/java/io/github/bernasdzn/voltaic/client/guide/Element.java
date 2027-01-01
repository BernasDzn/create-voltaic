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
import org.jetbrains.annotations.Nullable;

/**
 * One piece of a page: a paragraph, a table, a live circuit. The page gives it a width and it
 * answers with a height; the page then draws it wherever it has scrolled to.
 */
abstract class Element {
    /** Where it was last drawn, and its size, in guide pixels. */
    int x;
    int y;
    int w;
    int h;
    /** Space the page leaves above it. */
    int above = 6;

    /** Fits itself to {@code width}: sets {@link #w} and {@link #h}. */
    final void fit(int width) {
        w = width;
        h = layout(width);
    }

    /** Height it takes at this width. */
    protected abstract int layout(int width);

    /** Draws it with its top left at ({@link #x}, {@link #y}). */
    abstract void draw(Canvas c);

    /** A press inside it; true if that did something. */
    boolean click(double mx, double my, int button) {
        return false;
    }

    /** The mouse moved with the button still down since a press this element took. */
    void drag(double mx, double my, int button) {}

    void release() {}

    /** The wheel over it; true if it used it (the page scrolls otherwise). */
    boolean wheel(double mx, double my, double by) {
        return false;
    }

    /** Twenty times a second while it can be seen. */
    void tick() {}

    /** The page is gone for good. */
    void close() {}

    /** What a link to this place on the page ends in, or null. */
    @Nullable
    String anchor() {
        return null;
    }

    /** Opens it if it is folded, for a link that leads here; true if it was. */
    boolean unfold() {
        return false;
    }

    /** Set to have the page lay itself out again. */
    boolean stale;
    /** Whether it is folded away for now. */
    boolean hidden;

    final boolean inside(double mx, double my) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
}
