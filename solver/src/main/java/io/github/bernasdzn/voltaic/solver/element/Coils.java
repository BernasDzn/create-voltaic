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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Circuit;

/**
 * Whether a circuit has anything in it that can kick: a coil, a transformer or a machine. Only
 * those carry a node past what the circuit's sources and charged parts hold.
 */
public final class Coils {
    private Coils() {}

    public static boolean in(Circuit circuit) {
        for (var e : circuit.elements()) {
            if (e instanceof Inductor || e instanceof SaturableInductor || e instanceof SeriesRl || e instanceof IdealTransformer
                || e instanceof Buzzer || e instanceof DcMachine || e instanceof WoundDcMachine || e instanceof FieldWinding
                || e instanceof InductionMachine || e instanceof SynchronousMachine || e instanceof EpmCore) {
                return true;
            }
        }
        return false;
    }
}
