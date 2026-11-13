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

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Resistor;

/**
 * A panel meter. An ammeter goes in series and has a tiny shunt resistance;
 * a voltmeter goes in parallel and draws almost nothing.
 */
public class MeterDevice extends TwoTerminalDevice<Resistor> {
    public enum Kind {
        AMMETER(1e-3),
        VOLTMETER(1e6);

        public final double resistance;

        Kind(double resistance) {
            this.resistance = resistance;
        }
    }

    private final Kind kind;

    public MeterDevice(long id, Kind kind) {
        super(id);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** What the meter shows: amps for an ammeter, volts for a voltmeter. */
    public double reading() {
        return kind == Kind.AMMETER ? current() : voltage();
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        element = circuit.add(new Resistor(t[0], t[1], kind.resistance));
    }
}
