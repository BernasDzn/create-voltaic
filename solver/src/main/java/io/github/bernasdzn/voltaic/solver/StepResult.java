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

/** Outcome of one {@link Circuit#step(double)}. */
public record StepResult(Status status, int iterations) {
    public enum Status {
        /** The step converged and the circuit advanced in time. */
        OK,
        /** Newton iteration did not converge; the previous solution was kept. */
        NOT_CONVERGED,
        /** The matrix could not be factored (e.g. two ideal sources in parallel). */
        SINGULAR,
        /**
         * The step converged but {@link Circuit#advance} judged it too long to be
         * accurate; the previous solution was kept and a shorter step follows.
         */
        REJECTED
    }

    public boolean ok() {
        return status == Status.OK;
    }
}
