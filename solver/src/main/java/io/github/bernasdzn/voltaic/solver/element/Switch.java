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

/**
 * A switch modelled as a resistor that is either very small (closed) or very
 * large (open). Toggling it restamps the circuit.
 */
public class Switch extends Resistor {
    public static final double DEFAULT_ON_RESISTANCE = 1e-4;
    public static final double DEFAULT_OFF_RESISTANCE = 1e9;

    private final double onResistance;
    private final double offResistance;
    private boolean closed;

    public Switch(int a, int b, boolean closed) {
        this(a, b, closed, DEFAULT_ON_RESISTANCE, DEFAULT_OFF_RESISTANCE);
    }

    public Switch(int a, int b, boolean closed, double onResistance, double offResistance) {
        super(a, b, closed ? onResistance : offResistance);
        this.onResistance = onResistance;
        this.offResistance = offResistance;
        this.closed = closed;
    }

    public boolean isClosed() {
        return closed;
    }

    public void setClosed(boolean closed) {
        this.closed = closed;
        setResistance(closed ? onResistance : offResistance);
    }

    public void toggle() {
        setClosed(!closed);
    }
}
