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
import io.github.bernasdzn.voltaic.solver.grid.Device;

/**
 * A resistor with a contact that something pushes along it, such as the needle of a gauge. Give its ends a voltage, and the contact
 * has the share of it that the needle stands at. Terminals: 0 the low end, 1 the contact, 2 the high end.
 */
public class SlideWireDevice extends Device {
    public static final double OHMS = 10_000;
    private static final double CONTACT = 5;

    private Resistor low, high;
    private double place;

    public SlideWireDevice(long id) {
        super(id);
    }

    /** Its three, and one that is not there. */
    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        low = circuit.add(new Resistor(t[0], t[1], below()));
        high = circuit.add(new Resistor(t[1], t[2], above()));
    }

    private double below() {
        return CONTACT + OHMS * place;
    }

    private double above() {
        return CONTACT + OHMS * (1 - place);
    }

    /** Where the contact stands, 0 at the low end to 1 at the high one. Game thread, between ticks. */
    public void setPlace(double place) {
        double p = Math.max(0, Math.min(1, place));
        if (Math.abs(p - this.place) < 5e-4 && p != 0 && p != 1 || p == this.place) {
            return;
        }
        this.place = p;
        if (low != null) {
            low.setResistance(below());
            high.setResistance(above());
        }
    }

    public double place() {
        return place;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }
}
