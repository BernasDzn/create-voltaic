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
package io.github.bernasdzn.voltaic.content.challenge;

import java.util.Arrays;
import java.util.List;

/** How far one circuit has got with a challenge: which of its steps hold now, and what each reads. */
public final class Marks {
    private final boolean[] held;
    private final String[] readings;

    public Marks(int steps) {
        held = new boolean[steps];
        readings = new String[steps];
        Arrays.fill(readings, "");
    }

    Marks set(int step, boolean holds, String reading) {
        held[step] = holds;
        readings[step] = reading;
        return this;
    }

    Marks set(int step, boolean holds) {
        return set(step, holds, "");
    }

    public boolean held(int step) {
        return held[step];
    }

    public List<String> readings() {
        return List.of(readings);
    }

    /** The steps that hold, a bit each. */
    public int bits() {
        int b = 0;
        for (int i = 0; i < held.length; i++) {
            b |= held[i] ? 1 << i : 0;
        }
        return b;
    }

    public boolean all() {
        return bits() == (1 << held.length) - 1;
    }

    /** The one that has got further; {@code a}, the nearer one, if they are level. */
    static Marks better(Marks a, Marks b) {
        int x = Integer.bitCount(a.bits()), y = Integer.bitCount(b.bits());
        return y > x || y == x && said(b) > said(a) ? b : a;
    }

    private static long said(Marks m) {
        return Arrays.stream(m.readings).filter(r -> !r.isEmpty()).count();
    }
}
