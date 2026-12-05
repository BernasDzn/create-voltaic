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
package io.github.bernasdzn.voltaic.solver.grid.device;

/**
 * What a block entity needs from a magnet device with a pole face: the field at the face, the
 * pull on iron there, and a way to put the iron in front of the face into the magnetic circuit.
 * Shared by {@link ElectromagnetDevice} and {@link LiftingMagnetDevice}.
 */
public interface FaceMagnetDevice {
    /** RMS over the last tick of the field at the pole face reaching into open air, tesla. */
    double faceField();

    /** Mean pull on iron at the face over the last tick, newtons. */
    double loadForce();

    /** Whether the pull on iron at the face beats the weight of {@code massKg}. */
    boolean holdsLoad(double massKg);

    /** Puts iron at the face: the gap to it in metres and the fraction of the face it covers. */
    void setLoad(double gapMetres, double fill);

    /** Whether the windings have burnt out. */
    boolean isBurnt();

    /** Winding temperature, &deg;C. */
    double temperature();
}
