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

import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;

/**
 * Something on a block that a hand sets: hold right-click on it and drag. It has the
 * positions 0 to {@code last} and stands at {@code step}.
 *
 * @param part  which of the block's dials it is (a board's part index; 0 where there is one)
 * @param title what it sets, shown over the slider
 * @param text  what a position means, shown on the slider's cursor
 * @param live  whether it follows the hand; if not, it is set when the hand lets go, so
 *              that passing a low setting on the way to a high one does no harm
 * @param round whether it goes on past its end from the start again, as a compass does
 */
public record Dial(int part, Component title, int last, int step, IntFunction<Component> text, boolean live,
                   boolean round) {
    public Dial {
        step = Math.max(0, Math.min(last, step));
    }

    /** One dial of a block, following the hand. */
    public static Dial live(Component title, int last, int step, IntFunction<Component> text) {
        return new Dial(0, title, last, step, text, true, false);
    }

    /** One dial of a block, set when the hand lets go. */
    public static Dial onRelease(Component title, int last, int step, IntFunction<Component> text) {
        return new Dial(0, title, last, step, text, false, false);
    }

    /** The place of the setting nearest {@code value}. */
    public static int nearest(double[] settings, double value) {
        int best = 0;
        for (int i = 1; i < settings.length; i++) {
            if (Math.abs(settings[i] - value) < Math.abs(settings[best] - value)) {
                best = i;
            }
        }
        return best;
    }
}
