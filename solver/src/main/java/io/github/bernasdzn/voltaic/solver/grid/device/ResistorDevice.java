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

/** A fixed resistor, e.g. a resistor bank. */
public class ResistorDevice extends TwoTerminalDevice<Resistor> {
    private final Domain domain;
    private double resistance;

    public ResistorDevice(long id, double resistance) {
        this(id, resistance, false);
    }

    /** @param inline two ports, in series with the positive line (see {@link TwoTerminalDevice}) */
    public ResistorDevice(long id, double resistance, boolean inline) {
        this(id, resistance, inline, Domain.ANY);
    }

    /**
     * @param domain {@link Domain#DC} for loads that only make sense on DC, such
     *     as an electrolytic cell; otherwise {@link Domain#ANY}
     */
    public ResistorDevice(long id, double resistance, boolean inline, Domain domain) {
        super(id, inline);
        if (domain == Domain.AC) {
            throw new IllegalArgumentException("a resistor is DC or ANY");
        }
        this.resistance = resistance;
        this.domain = domain;
    }

    @Override
    public Domain domain() {
        return domain;
    }

    public double resistance() {
        return resistance;
    }

    public void setResistance(double resistance) {
        this.resistance = resistance;
        if (element != null) {
            element.setResistance(resistance);
        }
        if (acElement instanceof RlcBranch b) {
            b.setResistance(resistance);
        }
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        return circuit.add(RlcBranch.resistor(a, b, resistance));
    }

    @Override
    protected Resistor createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new Resistor(a, b, resistance));
        return e;
    }
}
