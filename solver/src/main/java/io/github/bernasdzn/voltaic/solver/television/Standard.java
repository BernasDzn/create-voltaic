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
package io.github.bernasdzn.voltaic.solver.television;

/**
 * The television standard: 125 lines to a picture, sent as two fields of 62.5 lines each, the lines of one between those
 * of the other, 20 fields a second. A field is a game tick long. Everything about it follows from that: a line takes
 * 800 microseconds, and the picture needs 110 kHz, a hundredth of what later television did and ten times what speech does.
 *
 * <p>The signal on a wire ({@link #TIP} to {@link #WHITE} volts across 75 ohms) goes to its lowest for a fifth of a
 * millisecond at the start of every line, the line sync pulse, and stays low for most of two and a half lines at the
 * start of every field, the field sync pulse. A receiver has nothing else to tell it where on the tube the beam should be.
 * The sound rides on top, on a carrier of its own at {@link #SOUND_HZ} whose frequency it swings.
 */
public final class Standard {
    public static final int LINES = 125, FIELDS_PER_SECOND = 20;
    /** Samples of a line, a field, a second. */
    public static final int LINE = 256, FIELD = LINES * LINE / 2, RATE = FIELD * FIELDS_PER_SECOND;
    /** A line: the sync pulse, a pause at black for the beam to fly back, the picture, and a short pause again. */
    public static final int SYNC = 20, BACK = 13, ACTIVE = 218, FRONT = LINE - SYNC - BACK - ACTIVE;
    /** The field pulse: so many half lines low but for a notch at the end of each. */
    public static final int BROAD = 5, NOTCH = 20;
    /** Lines of a field with picture, and how many lines after the start of the field the first of them starts (the second field: half a line more). */
    public static final int ROWS = 57, FIRST_ROW = 5;
    /** Points along a line that a camera tells apart. */
    public static final int COLUMNS = 160;

    /** Volts at the bottom of a sync pulse, of black and of white. */
    public static final double TIP = 0, BLACK = 0.3, WHITE = 1.0;
    /** The impedance of everything that carries pictures. */
    public static final double OHMS = 75;

    /** The sound carrier, its amplitude on the wire, and how far full volume swings it. */
    public static final double SOUND_HZ = 140_000, SOUND_VOLTS = 0.06, SOUND_SWING = 12_000;

    /** The vision carriers of the five channels, Hz (those of British Band I). */
    private static final double[] CARRIERS = {45.00e6, 51.75e6, 56.75e6, 61.75e6, 66.75e6};
    public static final int CHANNELS = CARRIERS.length;

    private Standard() {}

    /** The carrier of channel 1 to {@link #CHANNELS}. */
    public static double carrier(int channel) {
        return CARRIERS[channel - 1];
    }
}
