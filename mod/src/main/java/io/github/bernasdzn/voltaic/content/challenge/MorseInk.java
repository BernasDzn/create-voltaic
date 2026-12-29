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

import java.util.ArrayList;
import java.util.List;

/** Looks for SOS on a strip of inked tape, whatever speed and however uneven the hand that keyed it. */
public final class MorseInk {
    private MorseInk() {}

    /** Its marks: three short, three long, three short. */
    public static final int SOS = 9;
    /**
     * How much longer than the dots the dashes are at least, on average. It should be three times, but a detector stretches
     * every mark a little, and now and then one a good deal.
     */
    private static final double DASH = 1.6;

    /**
     * How much of SOS stands on a strip, a letter a tick ('1' inked): {@link #SOS} once all of it does anywhere, else how
     * many of its marks the last ones on the strip are.
     */
    public static int sos(CharSequence ink) {
        List<Integer> marks = new ArrayList<>();
        int run = 0;
        for (int i = 0; i <= ink.length(); i++) {
            if (i < ink.length() && ink.charAt(i) == '1') {
                run++;
            } else if (run > 0) {
                marks.add(run);
                run = 0;
            }
        }
        for (int i = 0; i + SOS <= marks.size(); i++) {
            if (begins(marks.subList(i, i + SOS))) {
                return SOS;
            }
        }
        for (int n = Math.min(SOS - 1, marks.size()); n > 0; n--) {
            if (begins(marks.subList(marks.size() - n, marks.size()))) {
                return n;
            }
        }
        return 0;
    }

    /** Whether these marks are the first ones of SOS: every long one longer than every short one, and on average much longer. */
    private static boolean begins(List<Integer> marks) {
        int longestDot = 0, shortestDot = Integer.MAX_VALUE, shortestDash = Integer.MAX_VALUE;
        double dots = 0, dashes = 0;
        int nDots = 0, nDashes = 0;
        for (int i = 0; i < marks.size(); i++) {
            int mark = marks.get(i);
            if (i / 3 == 1) {
                shortestDash = Math.min(shortestDash, mark);
                dashes += mark;
                nDashes++;
            } else {
                longestDot = Math.max(longestDot, mark);
                shortestDot = Math.min(shortestDot, mark);
                dots += mark;
                nDots++;
            }
        }
        if (nDashes == 0) {
            return longestDot < DASH * shortestDot + 2;
        }
        return shortestDash > longestDot && dashes / nDashes >= DASH * dots / nDots;
    }
}
