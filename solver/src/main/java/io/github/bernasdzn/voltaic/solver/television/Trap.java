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

/** A trap for the sound's carrier: takes it out of the picture and leaves what is below it nearly alone. */
final class Trap {
    private static final double NOTCH = -2 * Math.cos(2 * Math.PI * Standard.SOUND_HZ / Standard.RATE), POLE = 0.55;
    private static final double GAIN = (1 + NOTCH * POLE + POLE * POLE) / (2 + NOTCH);

    private double x1, x2, y1, y2;

    double pass(double x) {
        double y = x + NOTCH * x1 + x2 - POLE * NOTCH * y1 - POLE * POLE * y2;
        x2 = x1;
        x1 = x;
        y2 = y1;
        y1 = y;
        return y * GAIN;
    }
}
