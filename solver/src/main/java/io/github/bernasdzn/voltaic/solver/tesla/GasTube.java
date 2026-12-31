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
package io.github.bernasdzn.voltaic.solver.tesla;

/**
 * A glass tube of thin gas with nothing connected to it. In the field of a Tesla coil its two ends are at different
 * volts, by far more than it takes to break the gas down, and then the field pushes charge to and fro through it at every
 * wave: the gas glows. How much charge is a matter of what the tube holds as a capacitor.
 */
public final class GasTube {
    /** Its length, metres, and farads of its ends to the air around them. */
    static final double LENGTH = 0.9, FARADS = 5e-12;
    /** Volts from end to end that break the gas down, with some of it still charged from the last burst a few milliseconds ago. */
    static final double STRIKES = 300;

    private GasTube() {}

    /**
     * Mean amps through a tube {@code x} metres beside a coil and {@code y} over its ground.
     *
     * @param peak the most volts on the coil's top
     * @param mean its mean volts over all the time
     */
    public static double amps(double farads, double height, double hertz, double peak, double mean, double x, double y) {
        double field = CoilShape.fieldPerVolt(farads, height, x, y);
        if (field * peak * LENGTH < STRIKES) {
            return 0;
        }
        return 2 * Math.PI * hertz * FARADS * field * mean * LENGTH;
    }

    /**
     * How bright that is as a light level. The eye takes light by its order of magnitude, and a glow of a tenth of a
     * milliamp is easily seen in the dark.
     */
    public static int light(double amps) {
        return amps < 5e-6 ? 0 : (int) Math.max(1, Math.min(14, Math.round(14 + 4.5 * Math.log10(amps / 1.5e-3))));
    }
}
