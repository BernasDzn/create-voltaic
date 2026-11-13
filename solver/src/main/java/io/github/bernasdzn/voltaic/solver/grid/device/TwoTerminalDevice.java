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
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;

/**
 * Base for devices backed by one two-terminal solver element. Keeps the last
 * voltage, current and power so they can be read after a rebuild.
 *
 * <p>A normal device has one port: terminal 0 positive, terminal 1 negative,
 * with the element between them. An <em>inline</em> device (switch, fuse,
 * ammeter) has two ports, (0, 1) and (2, 3): the element sits in the positive
 * line between terminals 0 and 2, and the negative line passes straight
 * through from 1 to 3.
 */
public abstract class TwoTerminalDevice<E extends Element> extends Device {
    /** Resistance of the pass-through negative conductor of an inline device. */
    public static final double RETURN_RESISTANCE = 1e-4;

    private final boolean inline;
    protected E element;
    private double voltage;
    private double current;
    private double power;

    protected TwoTerminalDevice(long id) {
        this(id, false);
    }

    protected TwoTerminalDevice(long id, boolean inline) {
        super(id);
        this.inline = inline;
    }

    public final boolean isInline() {
        return inline;
    }

    @Override
    public final int terminalCount() {
        return inline ? 4 : 2;
    }

    /** Adds this device's element between nodes {@code a} and {@code b}, restoring saved state. */
    protected abstract E createElement(Circuit circuit, int a, int b);

    @Override
    protected final void build(Circuit circuit, int[] t) {
        if (inline) {
            element = createElement(circuit, t[0], t[2]);
            circuit.add(new Resistor(t[1], t[3], RETURN_RESISTANCE));
        } else {
            element = createElement(circuit, t[0], t[1]);
        }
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
