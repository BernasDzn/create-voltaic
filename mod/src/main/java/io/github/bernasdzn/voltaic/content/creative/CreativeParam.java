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
package io.github.bernasdzn.voltaic.content.creative;

import java.util.Locale;
import net.minecraft.nbt.CompoundTag;

/**
 * One setting on a creative source's panel: a number (stepped along a 1-1.2-1.5-2-2.5-3-4-5-6-8
 * ladder per decade, or in fixed steps) or a choice. The server clamps whatever a client sends
 * through the same definitions, so the panel can't set what the block doesn't allow.
 *
 * @param key     NBT key and translation suffix ({@code voltaic.creative.param.<key>})
 * @param kind    how it steps
 * @param unit    shown after the value, with an SI prefix
 * @param min     smallest value; for {@link Kind#SIGNED_LOG}, the smallest magnitude other than zero
 * @param max     largest value (magnitude, for {@link Kind#SIGNED_LOG})
 * @param def     default
 * @param step    fixed step of a {@link Kind#LINEAR} setting
 * @param choices translation suffixes of a {@link Kind#CHOICE}'s options
 *                ({@code voltaic.creative.choice.<choice>})
 */
public record CreativeParam(String key, Kind kind, String unit, double min, double max, double def, double step,
                            String[] choices) {
    public enum Kind {
        /** Positive, stepped along the decade ladder. */
        LOG,
        /** Either sign or zero, stepped along the decade ladder by magnitude. */
        SIGNED_LOG,
        /** Fixed steps. */
        LINEAR,
        /** One of a list. */
        CHOICE
    }

    private static final double[] LADDER = {1, 1.2, 1.5, 2, 2.5, 3, 4, 5, 6, 8};

    public static CreativeParam log(String key, String unit, double min, double max, double def) {
        return new CreativeParam(key, Kind.LOG, unit, min, max, def, 0, new String[0]);
    }

    public static CreativeParam signed(String key, String unit, double minMagnitude, double max, double def) {
        return new CreativeParam(key, Kind.SIGNED_LOG, unit, minMagnitude, max, def, 0, new String[0]);
    }

    public static CreativeParam linear(String key, String unit, double min, double max, double def, double step) {
        return new CreativeParam(key, Kind.LINEAR, unit, min, max, def, step, new String[0]);
    }

    public static CreativeParam choice(String key, int def, String... choices) {
        return new CreativeParam(key, Kind.CHOICE, "", 0, choices.length - 1, def, 1, choices);
    }

    public boolean isChoice() {
        return kind == Kind.CHOICE;
    }

    public String translationKey() {
        return "voltaic.creative.param." + key;
    }

    /** {@code value} made legal. */
    public double clamp(double value) {
        if (!Double.isFinite(value)) {
            return def;
        }
        return switch (kind) {
            case LOG -> Math.max(min, Math.min(max, value));
            case SIGNED_LOG -> {
                double a = Math.abs(value);
                if (a < min * 0.5) {
                    yield 0;
                }
                yield Math.signum(value) * Math.max(min, Math.min(max, a));
            }
            case LINEAR -> Math.max(min, Math.min(max, value));
            case CHOICE -> Math.max(0, Math.min(choices.length - 1, Math.round(value)));
        };
    }

    /** The next value up ({@code dir} = 1) or down (-1); {@code coarse} jumps a decade or ten steps. */
    public double step(double value, int dir, boolean coarse) {
        return clamp(switch (kind) {
            case LOG -> coarse ? value * Math.pow(10, dir) : ladder(value, dir);
            case SIGNED_LOG -> signedStep(value, dir, coarse);
            case LINEAR -> value + dir * step * (coarse ? 10 : 1);
            case CHOICE -> Math.floorMod((int) Math.round(value) + dir, choices.length);
        });
    }

    private double signedStep(double value, int dir, boolean coarse) {
        if (value == 0) {
            return dir * min;
        }
        double a = Math.abs(value);
        int along = (int) Math.signum(value) * dir; // +1: away from zero
        if (along < 0 && a <= min * 1.0001) {
            return 0;
        }
        double next = coarse ? a * Math.pow(10, along) : ladder(a, along);
        if (along < 0 && next < min) {
            return 0;
        }
        return Math.signum(value) * next;
    }

    /** The next rung of the decade ladder above (dir 1) or below (-1) {@code value}. */
    public static double ladder(double value, int dir) {
        if (!(value > 0)) {
            return dir > 0 ? 1e-6 : 0;
        }
        int decade = (int) Math.floor(Math.log10(value));
        double best = dir > 0 ? Double.POSITIVE_INFINITY : 0;
        for (int d = decade - 1; d <= decade + 1; d++) {
            double scale = Math.pow(10, d);
            for (double rung : LADDER) {
                double v = rung * scale;
                if (dir > 0 && v > value * 1.0001 && v < best) {
                    best = v;
                }
                if (dir < 0 && v < value * 0.9999 && v > best) {
                    best = v;
                }
            }
        }
        return best;
    }

    /** The value as the panel shows it (choices show their name instead, client side). */
    public String format(double value) {
        if (kind == Kind.LINEAR && "%".equals(unit)) {
            return String.format(Locale.ROOT, "%.0f %%", value);
        }
        if (kind == Kind.LINEAR && "°".equals(unit)) {
            return String.format(Locale.ROOT, "%.0f°", value);
        }
        return si(value, unit);
    }

    /** Three significant figures with an SI prefix: 1530 -> "1.53 k", 0.05 -> "50 m". */
    public static String si(double value, String unit) {
        if (value == 0) {
            return "0 " + unit;
        }
        double a = Math.abs(value);
        String[] prefixes = {"n", "µ", "m", "", "k", "M", "G"};
        int i = (int) Math.floor(Math.log10(a) / 3) + 3;
        i = Math.max(0, Math.min(prefixes.length - 1, i));
        double scaled = value / Math.pow(1000, i - 3);
        String num = String.format(Locale.ROOT, Math.abs(scaled) >= 100 ? "%.0f" : Math.abs(scaled) >= 10 ? "%.1f"
            : "%.2f", scaled);
        if (num.contains(".")) {
            num = num.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        if (num.equals("0") || num.equals("-0")) {
            return "0 " + unit;
        }
        return num + " " + prefixes[i] + unit;
    }

    /**
     * Reads a typed value: a number with an optional SI prefix ("2.2k", "500m", "10u", "1M"),
     * the unit itself optional ("12V", "50 Hz"). NaN if it doesn't parse.
     */
    public static double parse(String text, String unit) {
        String s = text.trim().replace(",", ".").replace(" ", "");
        if (!unit.isEmpty() && s.toLowerCase(Locale.ROOT).endsWith(unit.toLowerCase(Locale.ROOT))) {
            s = s.substring(0, s.length() - unit.length());
        }
        if (s.endsWith("%") || s.endsWith("°")) {
            s = s.substring(0, s.length() - 1);
        }
        if (s.isEmpty()) {
            return Double.NaN;
        }
        s = s.replaceFirst("^([-+]?\\d+)([nuµmkKMG])(\\d+)$", "$1.$3$2"); // "3k3" as parts are marked
        double mult = 1;
        char last = s.charAt(s.length() - 1);
        switch (last) {
            case 'n' -> mult = 1e-9;
            case 'u', 'µ' -> mult = 1e-6;
            case 'm' -> mult = 1e-3;
            case 'k', 'K' -> mult = 1e3;
            case 'M' -> mult = 1e6;
            case 'G' -> mult = 1e9;
            default -> mult = 0;
        }
        if (mult != 0) {
            s = s.substring(0, s.length() - 1);
        } else {
            mult = 1;
        }
        try {
            return Double.parseDouble(s) * mult;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    public double read(CompoundTag tag) {
        return tag.contains(key) ? clamp(tag.getDouble(key)) : def;
    }
}
