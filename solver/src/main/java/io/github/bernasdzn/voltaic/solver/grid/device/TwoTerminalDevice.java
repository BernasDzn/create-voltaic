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

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.grid.Device;

/**
 * Base for devices with two terminals backed by one solver element. Keeps the
 * last voltage, current and power so they can be read after a rebuild.
 */
public abstract class TwoTerminalDevice<E extends Element> extends Device {
    protected E element;
    private double voltage;
    private double current;
    private double power;

    protected TwoTerminalDevice(long id) {
        super(id);
    }

    @Override
    public final int terminalCount() {
        return 2;
    }

    @Override
    protected void afterStep(double dt) {
        voltage = element.voltageDiff();
        current = element.current();
        power = element.power();
    }

    /** Voltage of terminal 0 relative to terminal 1 at the last step. */
    public double voltage() {
        return voltage;
    }

    /** Current through the device from terminal 0 to terminal 1 at the last step. */
    public double current() {
        return current;
    }

    /** Power absorbed at the last step (negative for sources). */
    public double power() {
        return power;
    }
}
