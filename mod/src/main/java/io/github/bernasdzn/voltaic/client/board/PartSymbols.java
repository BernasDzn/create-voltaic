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
package io.github.bernasdzn.voltaic.client.board;

import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import java.util.function.IntBinaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

/**
 * Schematic symbols on the drafting table for part kinds the screen doesn't draw itself.
 * {@link #draw} goes first for every part and returns false for kinds it leaves to the
 * screen; a kind nobody draws shows through {@link #drawGeneric} as a labelled body with a
 * lead to each terminal, so a new kind is always visible and clickable.
 *
 * <p>Grid point (i, j) is at screen (x0 + cell / 2 + i * cell, y0 + cell / 2 + j * cell).
 */
public final class PartSymbols {
    private PartSymbols() {}

    private static final int LEAD = 0xFFB8C4D0;
    private static final int BODY = 0xFF3A4A58;
    private static final int EDGE = 0xFFE8DCC0;

    /**
     * Draws part {@code p} (part {@code index} of the design) if this class has a symbol for
     * its kind. {@code live} is the running preview or null; {@code pointColor} gives a grid
     * point's net colour. Returns whether it drew the part.
     */
    public static boolean draw(GuiGraphics g, Part p, int index, @Nullable Board live, int x0, int y0, int cell,
                               IntBinaryOperator pointColor, double animTime) {
        return false;
    }

    /** The fallback symbol: a labelled body with a lead to each terminal. */
    public static void drawGeneric(GuiGraphics g, Part p, int x0, int y0, int cell) {
        Font font = Minecraft.getInstance().font;
        int[][] t = p.terminals();
        double cx = 0, cy = 0;
        for (int[] pt : t) {
            cx += pt[0];
            cy += pt[1];
        }
        int h = cell / 2;
        int bx = x0 + h + (int) Math.round(cx / t.length * cell), by = y0 + h + (int) Math.round(cy / t.length * cell);
        for (int[] pt : t) {
            line(g, bx, by, x0 + h + pt[0] * cell, y0 + h + pt[1] * cell);
        }
        g.fill(bx - 5, by - 4, bx + 6, by + 5, EDGE);
        g.fill(bx - 4, by - 3, bx + 5, by + 4, BODY);
        String code = p.kind().code;
        g.pose().pushPose();
        g.pose().translate(bx - font.width(code) * 0.25f + 0.5f, by - 1.5f, 0);
        g.pose().scale(0.5f, 0.5f, 1);
        g.drawString(font, code, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
    }

    private static void line(GuiGraphics g, int ax, int ay, int bx, int by) {
        int n = Math.max(Math.abs(bx - ax), Math.abs(by - ay));
        for (int k = 0; k <= n; k++) {
            int x = ax + (bx - ax) * k / Math.max(1, n), y = ay + (by - ay) * k / Math.max(1, n);
            g.fill(x, y, x + 1, y + 1, LEAD);
        }
    }
}
