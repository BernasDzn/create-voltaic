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
package io.github.bernasdzn.voltaic.solver.board;

/**
 * What the world around a placed board does to its sensors: the air temperature (a
 * thermistor), the light (a photocell, a photodiode) and iron near a search coil.
 * Handed to the board by the game between ticks (see {@link BoardDevice#setSurroundings}).
 *
 * @param ambientCelsius air temperature at the board, degrees Celsius
 * @param lux            illuminance on the board, lux (0 or more)
 * @param ferrous        the fractional rise of a search coil's inductance (&Delta;L/L,
 *                       at least -0.5): positive near iron, negative near a conductor
 */
public record Surroundings(double ambientCelsius, double lux, double ferrous) {
    /** A room: 20 degrees C, 300 lux, nothing near the coil. */
    public static final Surroundings DEFAULT = new Surroundings(20, 300, 0);

    public Surroundings {
        if (Double.isNaN(ambientCelsius)) {
            ambientCelsius = 20;
        }
        lux = Double.isNaN(lux) ? 300 : Math.max(0, lux);
        ferrous = Double.isNaN(ferrous) ? 0 : Math.max(-0.5, ferrous);
    }
}
