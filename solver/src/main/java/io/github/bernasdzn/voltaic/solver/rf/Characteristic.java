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
package io.github.bernasdzn.voltaic.solver.rf;

/**
 * A device's instantaneous current law: the currents into its terminals for given
 * terminal voltages, with their derivatives. The same law a device uses on the
 * baseband, so {@link SampledDevice} can evaluate it across a carrier cycle.
 */
public interface Characteristic {
    /** Number of terminals. */
    int terminals();

    /**
     * Fills {@code i[t]}, the current flowing into the device at terminal t, and
     * {@code g[t * n + u] = d i[t] / d v[u]} (n = {@link #terminals()}), for terminal
     * voltages {@code v}. The currents sum to zero.
     */
    void evaluate(double[] v, double[] i, double[] g);
}
