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
package io.github.bernasdzn.voltaic.content.lamp;

import io.github.bernasdzn.voltaic.solver.grid.device.LedDevice;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;

/** The lens colours of the LED pilot light, in the order of {@link LedDevice.Colour}. */
public enum LedColour implements StringRepresentable {
    RED, AMBER, GREEN, BLUE, WHITE;

    public LedDevice.Colour device() {
        return LedDevice.Colour.of(ordinal());
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The lens a dye picks, or null for dyes no LED comes in. */
    public static LedColour fromDye(DyeColor dye) {
        return switch (dye) {
            case RED, PINK, MAGENTA -> RED;
            case ORANGE, YELLOW, BROWN -> AMBER;
            case GREEN, LIME -> GREEN;
            case BLUE, LIGHT_BLUE, CYAN, PURPLE -> BLUE;
            case WHITE, LIGHT_GRAY -> WHITE;
            default -> null;
        };
    }
}
