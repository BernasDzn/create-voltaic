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
import io.github.bernasdzn.voltaic.solver.element.Switch;

/** A knife switch or lever switch. */
public class SwitchDevice extends TwoTerminalDevice<Switch> {
    private boolean closed;

    public SwitchDevice(long id, boolean closed) {
        this(id, closed, false);
    }

    /** @param inline two ports, switching the positive line (see {@link TwoTerminalDevice}) */
    public SwitchDevice(long id, boolean closed, boolean inline) {
        super(id, inline);
        this.closed = closed;
    }

    public boolean isClosed() {
        return closed;
    }

    public void setClosed(boolean closed) {
        this.closed = closed;
        if (element != null) {
            element.setClosed(closed);
        }
        if (acElement instanceof RlcBranch b) {
            b.setResistance(resistance());
        }
    }

    private double resistance() {
        return closed ? Switch.DEFAULT_ON_RESISTANCE : Switch.DEFAULT_OFF_RESISTANCE;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        return circuit.add(RlcBranch.resistor(a, b, resistance()));
    }

    @Override
    protected Switch createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new Switch(a, b, closed));
        return e;
    }
}
