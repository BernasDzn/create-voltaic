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

/**
 * Outcome of one {@link Circuit#advance}.
 *
 * @param covered    simulated seconds actually covered (less than asked if the deadline passed)
 * @param steps      sub-steps taken
 * @param iterations Newton iterations over all sub-steps, failed ones included
 * @param failures   sub-steps that failed to converge and were retried shorter
 * @param ok         false if even the shortest sub-step failed, so the span was cut short
 */
public record AdvanceResult(double covered, int steps, int iterations, int failures, boolean ok) {}
