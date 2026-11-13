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
import io.github.bernasdzn.voltaic.solver.ac.AcCircuit;
import io.github.bernasdzn.voltaic.solver.ac.AcElement;
import io.github.bernasdzn.voltaic.solver.ac.element.RlcBranch;
import io.github.bernasdzn.voltaic.solver.element.Resistor;

/**
 * A panel meter. An ammeter goes in series and has a tiny shunt resistance;
 * a voltmeter goes in parallel and draws almost nothing.
 */
public class MeterDevice extends TwoTerminalDevice<Resistor> {
    public enum Kind {
        AMMETER(1e-3),
        VOLTMETER(1e6),
        /** A vibrating-reed frequency meter, connected across the line like a voltmeter. */
        FREQUENCY(1e5);

        public final double resistance;

        Kind(double resistance) {
            this.resistance = resistance;
        }
    }

    private final Kind kind;

    public MeterDevice(long id, Kind kind) {
        this(id, kind, false);
    }

    /** @param inline two ports, measuring the positive line (for ammeters) */
    public MeterDevice(long id, Kind kind, boolean inline) {
        super(id, inline);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    /** Moving-iron meters: they read DC, and the RMS value of AC. */
    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        return circuit.add(RlcBranch.resistor(a, b, kind.resistance));
    }

    /** What the meter shows: amps, volts, or hertz (0 when unpowered or on DC). */
    public double reading() {
        return switch (kind) {
            case AMMETER -> current();
            case VOLTMETER -> voltage();
            case FREQUENCY -> network() != null && network().isAc() && voltage() > 1 ? network().frequency() : 0;
        };
    }

    @Override
    protected Resistor createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new Resistor(a, b, kind.resistance));
        return e;
    }
}
