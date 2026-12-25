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
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/** Wrapped text with links in it. */
final class Flow {
    /** Pixels from one line to the next: a little air between Minecraft's nine-pixel lines. */
    static final int LEADING = 11;

    private final List<FormattedCharSequence> lines;
    private int x;
    private int y;

    Flow(Component text, int width) {
        lines = Minecraft.getInstance().font.split(text, Math.max(20, width));
    }

    List<FormattedCharSequence> lines() {
        return lines;
    }

    int height() {
        return lines.size() * LEADING;
    }

    int widest() {
        return lines.stream().mapToInt(Minecraft.getInstance().font::width).max().orElse(0);
    }

    void draw(Canvas c, int x, int y, int color) {
        this.x = x;
        this.y = y;
        for (int i = 0; i < lines.size(); i++) {
            int ly = y + i * LEADING;
            if (c.visible(ly, LEADING)) {
                c.text(lines.get(i), x, ly, color);
            }
        }
        String link = c.over(x, y, 10_000, height()) ? linkAt(c.mx, c.my) : null;
        if (link != null) {
            Words.hover(c, link);
        }
    }

    /** The link under this point of where it was last drawn, or null. */
    @Nullable
    String linkAt(double mx, double my) {
        int i = (int) Math.floor((my - y) / LEADING);
        if (i < 0 || i >= lines.size() || mx < x) {
            return null;
        }
        Style s = Minecraft.getInstance().font.getSplitter().componentStyleAtWidth(lines.get(i), (int) (mx - x));
        return Words.link(s);
    }
}
