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
package io.github.bernasdzn.voltaic.solver.grid;

/** A two-conductor cable between two ports: one positive and one negative wire. */
public record Cable(Connection positive, Connection negative) {
    /** Current flowing out along the positive conductor from the first port's side. */
    public double current() {
        return positive.current();
    }

    public double temperatureC() {
        return Math.max(positive.temperatureC(), negative.temperatureC());
    }

    public boolean isOverheated() {
        return positive.isOverheated() || negative.isOverheated();
    }
}
