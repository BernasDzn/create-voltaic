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
package io.github.bernasdzn.voltaic.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;

/**
 * The label above the hotbar that says what a click with a tool will do. It fades and slides in
 * and out, opens and closes to the size of what it says, and its lines fade over.
 */
final class HintPanel {
    private HintPanel() {}

    /** Colours of lines: plain, not possible, mind this, and fine. */
    static final int LABEL = 0xDDDDDD, RED = 0xE8897B, AMBER = 0xF0C265, GREEN = 0x9FD694;

    private static final int PANEL = 0xB0101010;
    /** Height of the label's foot over the bottom of the screen: just above Create's row of needed items, clear of the crosshair. */
    private static final int FOOT = 100;
    /** Seconds the label takes to come and to go, and how quickly it changes size and its lines colour, per second. */
    private static final float COMES = 0.14f, GOES = 0.18f, RESIZE = 18, RECOLOUR = 14;

    /** A line of the label. {@code about} is what it tells of: the line fades in anew when that changes. */
    record Line(Component text, int colour, Object about) {
        Line(Component text, int colour) {
            this(text, colour, text.getContents() instanceof TranslatableContents t ? t.getKey() : text);
        }
    }

    /** A line as it is drawn. */
    private static final class Row {
        Line line;
        final Ease.Colour colour = new Ease.Colour();
        float on;
    }

    private static List<Line> lines = List.of();
    private static final List<Row> ROWS = new ArrayList<>();
    private static final Ease.Clock CLOCK = new Ease.Clock();
    private static float shown, wide, high;

    /** What there is to say from now on; nothing makes the label go away. */
    static void show(List<Line> say) {
        lines = say;
    }

    static void clear() {
        lines = List.of();
        ROWS.clear();
        shown = 0;
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        float dt = CLOCK.step();
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null) {
            return;
        }
        List<Line> now = lines;
        shown = Ease.turn(shown, !now.isEmpty(), now.isEmpty() ? GOES : COMES, dt);
        if (shown == 0) {
            ROWS.clear();
            return;
        }
        Font font = mc.font;
        if (!now.isEmpty()) {
            boolean fresh = ROWS.isEmpty();
            rows(now, fresh, dt);
            int width = 0;
            for (Line l : now) {
                width = Math.max(width, font.width(l.text()));
            }
            float part = fresh ? 1 : Ease.part(RESIZE, dt);
            wide = Mth.lerp(part, wide, width + 10);
            high = Mth.lerp(part, high, now.size() * 11 + 4);
        }
        float on = Ease.smooth(shown);
        // an even width stays in the middle
        int width = Math.round(wide / 2) * 2, height = Math.round(high);
        int left = g.guiWidth() / 2 - width / 2, top = g.guiHeight() - FOOT - height;
        int panel = Math.round((PANEL >>> 24) * on) << 24 | PANEL & 0xFFFFFF;
        g.pose().pushPose();
        g.pose().translate(0, (1 - on) * 4, 0);
        g.fill(left, top, left + width, top + height, panel);
        g.fill(left + 1, top - 1, left + width - 1, top, panel);
        g.fill(left + 1, top + height, left + width - 1, top + height + 1, panel);
        // while the panel opens, no text hangs out of it
        g.enableScissor(left, top, left + width, top + height + 4);
        float y = g.guiHeight() - FOOT - high + 3;
        for (Row row : ROWS) {
            int colour = row.colour.argb(on * Ease.smooth(row.on));
            // the font takes a colour with next to no alpha for a solid one
            if (colour >>> 24 >= 8) {
                g.drawString(font, row.line.text().getVisualOrderText(), (g.guiWidth() - font.width(row.line.text())) / 2f, y, colour, false);
            }
            y += 11;
        }
        g.disableScissor();
        g.pose().popPose();
    }

    /** Brings the rows in step with the lines there are now. */
    private static void rows(List<Line> now, boolean fresh, float dt) {
        for (int i = 0; i < now.size(); i++) {
            Line line = now.get(i);
            if (i == ROWS.size()) {
                ROWS.add(new Row());
            }
            Row row = ROWS.get(i);
            if (row.line == null || !row.line.about().equals(line.about())) {
                row.on = fresh ? 1 : 0; // the first ones come with the panel
                row.colour.set(line.colour());
            }
            row.line = line;
            row.colour.toward(line.colour(), Ease.part(RECOLOUR, dt));
            row.on = Ease.turn(row.on, true, COMES, dt);
        }
        for (int i = ROWS.size() - 1; i >= now.size(); i--) {
            Row row = ROWS.get(i);
            row.on = Ease.turn(row.on, false, COMES, dt);
            if (row.on == 0) {
                ROWS.remove(i);
            }
        }
    }
}
