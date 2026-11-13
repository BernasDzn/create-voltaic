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
import io.github.bernasdzn.voltaic.solver.grid.Device;

/**
 * A passive junction with one port, such as a wire connector on a pole: cables
 * meet here and nothing else happens.
 */
public class JunctionDevice extends Device {
    public JunctionDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    protected void build(Circuit circuit, int[] terminalNodes) {
        // nothing: the terminals are plain nodes that cables attach to
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected void buildAc(AcCircuit circuit, int[] terminalNodes) {
        // nothing, as on DC
    }
}
