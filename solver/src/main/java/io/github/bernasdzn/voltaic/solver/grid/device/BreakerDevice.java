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

/**
 * A circuit breaker: an inline switch that trips open on overcurrent and can be
 * closed again by hand, unlike a fuse. It has a thermal element (I&sup2;t, a little
 * quicker than a fuse) and a magnetic one that trips instantly on a short.
 * Works on AC and DC.
 */
public class BreakerDevice extends TwoTerminalDevice<Switch> {
    /** Thermal trip energy, in units of rating&sup2; seconds: 2&times; rating trips in about 1.3 s. */
    public static final double TRIP_SECONDS = 4;
    /** Multiple of the rating that trips instantly. */
    public static final double MAGNETIC_TRIP = 5;
    /** Cooling time constant of the thermal element below the rating, in seconds. */
    public static final double COOLING_SECONDS = 2;

    private final double rating;
    private boolean closed;
    private boolean tripped;
    private double heat;

    public BreakerDevice(long id, double rating, boolean closed) {
        super(id, true);
        if (!(rating > 0)) {
            throw new IllegalArgumentException("rating " + rating);
        }
        this.rating = rating;
        this.closed = closed;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    public double rating() {
        return rating;
    }

    public boolean isClosed() {
        return closed;
    }

    /** Whether the breaker opened itself on overcurrent (and hasn't been closed since). */
    public boolean isTripped() {
        return tripped;
    }

    public double heatFraction() {
        return Math.min(1, heat / (TRIP_SECONDS * rating * rating));
    }

    /** Opens or closes the breaker by hand. Closing clears the trip flag (but not the heat). */
    public void setClosed(boolean closed) {
        this.closed = closed;
        if (closed) {
            tripped = false;
        }
        apply();
    }

    /** Restores saved state. */
    public void restore(boolean closed, boolean tripped, double heat) {
        this.closed = closed;
        this.tripped = tripped;
        this.heat = heat;
        apply();
    }

    public double heat() {
        return heat;
    }

    private double resistance() {
        return closed ? Switch.DEFAULT_ON_RESISTANCE : Switch.DEFAULT_OFF_RESISTANCE;
    }

    private void apply() {
        if (element != null) {
            element.setClosed(closed);
        }
        if (acElement instanceof RlcBranch b) {
            b.setResistance(resistance());
        }
    }

    @Override
    protected Switch createElement(Circuit circuit, int a, int b) {
        return circuit.add(new Switch(a, b, closed));
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        return circuit.add(RlcBranch.resistor(a, b, resistance()));
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        protect(dt);
    }

    @Override
    protected void afterAcStep(double dt) {
        super.afterAcStep(dt);
        protect(dt);
    }

    private void protect(double dt) {
        double i = Math.abs(current());
        double limit = TRIP_SECONDS * rating * rating;
        if (i > rating) {
            heat += (i * i - rating * rating) * dt;
        } else {
            heat *= Math.exp(-dt / COOLING_SECONDS);
        }
        if (closed && (i > MAGNETIC_TRIP * rating || heat >= limit)) {
            closed = false;
            tripped = true;
            apply();
        }
        heat = Math.min(heat, limit);
    }
}
