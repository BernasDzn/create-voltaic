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
package io.github.bernasdzn.voltaic.client.creative;

import io.github.bernasdzn.voltaic.CreativeSection;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.locale.Language;
import net.minecraft.world.inventory.Slot;

/** Draws the banners over the rows the creative tab's sections leave free for them. */
public final class SectionBanners {
    private static final int WIDTH = 162;
    private static final int HEIGHT = 18;
    private static final int VISIBLE_ROWS = 5;
    /** The drawing at a banner's right end begins here. */
    private static final int TITLE_WIDTH = 100;

    /** Draws in the coordinates of the screen's own background. */
    public static void draw(GuiGraphics graphics, Font font, CreativeModeInventoryScreen.ItemPickerMenu menu,
                            CreativeSection.Layout layout) {
        for (int row = 0; row < VISIBLE_ROWS; row++) {
            Slot first = menu.slots.get(row * CreativeSection.ROW);
            CreativeSection section = layout.banners().get(first.getItem());
            if (section == null) {
                continue;
            }
            int x = first.x - 1;
            int y = first.y - 1;
            graphics.blitSprite(section.banner(), x, y, WIDTH, HEIGHT);
            Ink ink = Ink.of(section);
            graphics.drawString(font, Language.getInstance().getVisualOrder(fit(font, section.title())),
                x + 8, y + 5, ink.colour, ink.shadow);
        }
    }

    private static FormattedText fit(Font font, Component title) {
        if (font.width(title) <= TITLE_WIDTH) {
            return title;
        }
        return FormattedText.composite(font.substrByWidth(title, TITLE_WIDTH - font.width("...")),
            FormattedText.of("..."));
    }

    /** The colour of the title on each kind of plate (see art/tools/gui/gen_creative_sections.py). */
    private enum Ink {
        ENGRAVED(0xFF5A3421, false), GILT(0xFFF7CB6C, true), SILKSCREEN(0xFFEEF4E6, true), LASER(0xFFD8DDE0, true);

        private final int colour;
        private final boolean shadow;

        Ink(int colour, boolean shadow) {
            this.colour = colour;
            this.shadow = shadow;
        }

        static Ink of(CreativeSection section) {
            return switch (section) {
                case GENERATORS, WIRING, SWITCHES, LOADS, NUCLEAR, RAILWAY, INSTRUMENTS, CREATIVE -> ENGRAVED;
                case RADIO, COMPUTERS, VALVES, RADIO_PARTS -> GILT;
                case FABRICATION, STAGES, PASSIVES, SEMICONDUCTORS, INDICATORS, CONTROLS, SENSORS -> SILKSCREEN;
                case CHIPMAKING, ANALOG, POWER, GATES, ROUTING, REGISTERS, COUNTERS -> LASER;
            };
        }
    }

    private SectionBanners() {}
}
