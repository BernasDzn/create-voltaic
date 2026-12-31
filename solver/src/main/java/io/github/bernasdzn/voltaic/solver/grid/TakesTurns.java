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

/**
 * Something in a network that running circuits elsewhere (boards) work with by turns: all have a tick, and the next only
 * when all are through with it. So nothing is lost between them on a server too busy to have both cover each tick.
 */
public interface TakesTurns {
    /** Whether there is anything going on that somebody could miss a part of. */
    boolean isRunning();

    /** Has it go on for {@code seconds} more of its network's time and then wait; infinite, it waits for nobody. Only between ticks. */
    void letRun(double seconds);

    /** How much longer it is to run before it waits, s. */
    double toRun();
}
