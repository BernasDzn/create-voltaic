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

/** What a menu's front plate is made of, and how things are written on it. */
public enum Front {
    /** Precision instruments: a brass plate in a dark wood case, engraved. */
    BRASS("brass", "case_brass", "window", 0xFF4A2A1C, 0x70FFF2C4, 0xB04A2A1C),
    /** The creative instruments: a violet plate in a woven black case, lettered in enamel. */
    VIOLET("violet", "case_violet", "window_violet", 0xFFF4E2F4, 0x70160620, 0xFFB793C4),
    /** Workshop furniture: dark boards in a spruce case. */
    WOOD("wood", "case_spruce", "window", 0xFFE8DCC0, 0x80000000, 0xFFA08C70);

    final String box;
    final String plate;
    final String group;
    final String well;
    public final String window;
    /** The lettering, the light or shade a pixel below it, and lettering that matters less. */
    public final int ink;
    final int under;
    public final int faint;

    Front(String name, String box, String window, int ink, int under, int faint) {
        this.box = box;
        this.plate = "plate_" + name;
        this.group = "group_" + name;
        this.well = name.equals("brass") ? "well" : "well_" + name;
        this.window = window;
        this.ink = ink;
        this.under = under;
        this.faint = faint;
    }
}
