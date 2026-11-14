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
package io.github.bernasdzn.voltaic.solver;

/** State of the current Newton iteration, shared by all elements. */
public final class Iteration {
    int index;
    boolean converged;
    boolean jacobianMoved;

    /** Zero-based index of this Newton iteration within the timestep. */
    public int index() {
        return index;
    }

    /** Called by a nonlinear element whose operating point is still moving. */
    public void notConverged() {
        converged = false;
    }

    /**
     * Called by a nonlinear element whose linearization changed a lot since the last
     * iteration (a diode switching, an arc striking): a factorization made before is no
     * longer a fair guide, so the solver makes a fresh one.
     */
    public void jacobianMoved() {
        converged = false;
        jacobianMoved = true;
    }

    /** Whether a conductance went from {@code before} to {@code after} by more than a factor of two. */
    public static boolean movedFar(double before, double after) {
        return after > 2 * before || before > 2 * after;
    }
}
