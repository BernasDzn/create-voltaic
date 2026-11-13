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
package io.github.bernasdzn.voltaic.util;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Unit conversions and formatting shared by blocks. */
public final class Units {
    /** How many watts of shaft power one Create stress unit stands for. */
    public static final double WATTS_PER_SU = 1.0;
    public static final double RPM_TO_RAD_PER_SEC = 2 * Math.PI / 60;

    private Units() {}

    /** Formats a value with an SI prefix: 1530 W -> "1.53 kW". */
    public static String si(double value, String unit) {
        double a = Math.abs(value);
        if (a >= 1e6) {
            return String.format(Locale.ROOT, "%.2f M%s", value / 1e6, unit);
        }
        if (a >= 1e3) {
            return String.format(Locale.ROOT, "%.2f k%s", value / 1e3, unit);
        }
        if (a >= 1 || a < 1e-9) {
            return String.format(Locale.ROOT, "%.1f %s", value, unit);
        }
        if (a >= 1e-3) {
            return String.format(Locale.ROOT, "%.1f m%s", value * 1e3, unit);
        }
        return String.format(Locale.ROOT, "%.1f µ%s", value * 1e6, unit);
    }

    /** Appends the standard "Electrical" goggle section: voltage, current, power. */
    public static void addElectricalLines(List<Component> tooltip, double volts, double amps) {
        addElectricalLines(tooltip, volts, amps, false);
    }

    /**
     * Appends the "Electrical" goggle section. For an AC machine, volts times amps is
     * the apparent power, so it is shown in VA; the machine adds its real power itself.
     */
    public static void addElectricalLines(List<Component> tooltip, double volts, double amps, boolean ac) {
        tooltip.add(Component.literal("    ").append(
            Component.translatable("voltaic.goggles.electrical").withStyle(ChatFormatting.GRAY)));
        tooltip.add(line(si(volts, "V"), ChatFormatting.AQUA));
        tooltip.add(line(si(amps, "A"), ChatFormatting.GOLD));
        tooltip.add(line(si(Math.abs(volts * amps), ac ? "VA" : "W"), ChatFormatting.YELLOW));
    }

    private static Component line(String text, ChatFormatting color) {
        return Component.literal("     ").append(Component.literal(text).withStyle(color));
    }
}
