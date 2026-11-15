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
import io.github.bernasdzn.voltaic.solver.element.ElectronicLoad;

/** A creative electronic load (see {@link ElectronicLoad}). Terminal 0 is positive, 1 negative. */
public class ElectronicLoadDevice extends TwoTerminalDevice<ElectronicLoad> {
    private ElectronicLoad.Mode mode;
    private double resistance;
    private double setCurrent;
    private double setPower;
    private boolean enabled = true;

    public ElectronicLoadDevice(long id, ElectronicLoad.Mode mode, double resistance, double current,
                                double power) {
        super(id);
        this.mode = mode;
        this.resistance = resistance;
        this.setCurrent = current;
        this.setPower = power;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    public ElectronicLoad.Mode mode() {
        return mode;
    }

    public double setResistance() {
        return resistance;
    }

    public double setCurrent() {
        return setCurrent;
    }

    public double setPower() {
        return setPower;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Changes every setting at once. */
    public void configure(ElectronicLoad.Mode mode, double resistance, double current, double power,
                          boolean enabled) {
        this.mode = mode;
        this.resistance = resistance;
        this.setCurrent = current;
        this.setPower = power;
        this.enabled = enabled;
        if (element != null) {
            push(element);
        }
    }

    private void push(ElectronicLoad e) {
        e.setMode(mode);
        e.setResistance(resistance);
        e.setCurrent(setCurrent);
        e.setPower(setPower);
        e.setEnabled(enabled);
    }

    @Override
    protected ElectronicLoad createElement(Circuit circuit, int a, int b) {
        ElectronicLoad e = circuit.add(new ElectronicLoad(a, b, mode, resistance, setCurrent, setPower));
        push(e);
        return e;
    }
}
