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

import java.util.function.IntConsumer;
import org.jetbrains.annotations.Nullable;

/**
 * A place on a menu that feels the mouse. Menus are drawn afresh each frame, so each control puts
 * its spot down as it is drawn; {@code id} tells which one is held from one frame to the next.
 */
public final class Spot {
    /** What dragging does: how far the mouse went since the last call, and where it is. */
    public interface Drag {
        void move(double dx, double dy, double x, double y);
    }

    final Object id;
    final int x;
    final int y;
    final int w;
    final int h;
    /** Whether the mouse is on it now and nothing lies over it. */
    public final boolean hot;
    @Nullable
    Runnable press;
    @Nullable
    Runnable second;
    @Nullable
    IntConsumer wheel;
    @Nullable
    Drag drag;
    @Nullable
    Runnable release;
    boolean quiet;

    Spot(Object id, int[] box, boolean hot) {
        this.id = id;
        this.x = box[0];
        this.y = box[1];
        this.w = box[2];
        this.h = box[3];
        this.hot = hot;
    }

    boolean has(double mx, double my) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    public Spot press(Runnable act) {
        press = act;
        return this;
    }

    /** The other mouse button. */
    public Spot second(Runnable act) {
        second = act;
        return this;
    }

    /** Called with +1 for each notch away from the player and -1 for each towards. */
    public Spot wheel(IntConsumer act) {
        wheel = act;
        return this;
    }

    public Spot drag(Drag act) {
        drag = act;
        return this;
    }

    public Spot release(Runnable act) {
        release = act;
        return this;
    }

    /** Makes no click. */
    public Spot quiet() {
        quiet = true;
        return this;
    }
}
