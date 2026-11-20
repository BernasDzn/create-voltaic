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
package io.github.bernasdzn.voltaic.content.telegraph;

import io.github.bernasdzn.voltaic.VoltaicDataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * Morse tape, as the perforator punches it and the transmitter reads it. Timing is in
 * Morse units: a dot is one unit of mark, a dash three, each followed by a unit of space; a
 * space punch feeds two more units of plain tape, so one space between letters makes the
 * usual three-unit letter gap and two make a word gap of five. The transmitter's feed
 * wheel moves {@link #UNITS_PER_TURN} units a turn.
 */
public final class MorseTape {
    /** Most punches a tape holds. */
    public static final int MAX_HOLES = 512;
    /** Most ticks of paper a register's roll holds. */
    public static final int ROLL_TICKS = 2400;
    /** Morse units the transmitter's feed wheel moves a turn: 64 RPM is about 10 words a minute. */
    public static final double UNITS_PER_TURN = 8;

    private MorseTape() {}

    /** Only dots, dashes and spaces, at most {@link #MAX_HOLES}. */
    public static String clean(String holes) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < holes.length() && b.length() < MAX_HOLES; i++) {
            char c = holes.charAt(i);
            if (c == '.' || c == '-' || c == ' ') {
                b.append(c);
            }
        }
        return b.toString();
    }

    public static String holes(ItemStack stack) {
        String h = stack.get(VoltaicDataComponents.TAPE_HOLES.get());
        return h == null ? "" : h;
    }

    public static String ink(ItemStack stack) {
        String h = stack.get(VoltaicDataComponents.TAPE_INK.get());
        return h == null ? "" : h;
    }

    /** The keying the holes make, a unit at a time: true for mark. */
    public static boolean[] units(String holes) {
        int n = 0;
        for (int i = 0; i < holes.length(); i++) {
            n += switch (holes.charAt(i)) {
                case '.' -> 2;
                case '-' -> 4;
                default -> 2;
            };
        }
        boolean[] u = new boolean[n];
        int k = 0;
        for (int i = 0; i < holes.length(); i++) {
            switch (holes.charAt(i)) {
                case '.' -> {
                    u[k] = true;
                    k += 2;
                }
                case '-' -> {
                    u[k] = u[k + 1] = u[k + 2] = true;
                    k += 4;
                }
                default -> k += 2;
            }
        }
        return u;
    }

    /** Whether any mark of {@code units} overlaps [from, to) (units; wraps if {@code loop}). */
    public static boolean markIn(boolean[] units, double from, double to, boolean loop) {
        if (units.length == 0) {
            return false;
        }
        int a = (int) Math.floor(from), b = (int) Math.ceil(to);
        for (int k = a; k < b; k++) {
            int i = loop ? Math.floorMod(k, units.length) : k;
            if (i >= 0 && i < units.length && units[i]) {
                return true;
            }
        }
        return false;
    }

    /** Words a minute at {@code rpm} (PARIS: 50 units a word). */
    public static double wordsPerMinute(double rpm) {
        return Math.abs(rpm) * UNITS_PER_TURN / 50;
    }
}
