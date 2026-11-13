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
import io.github.bernasdzn.voltaic.solver.ac.element.AcFuse;
import io.github.bernasdzn.voltaic.solver.element.Fuse;

/** A fuse holder. Remembers a blown fuse across rebuilds and world reloads. */
public class FuseDevice extends TwoTerminalDevice<Fuse> {
    private final double rating;
    private double heat;
    private boolean blown;

    public FuseDevice(long id, double rating) {
        this(id, rating, false);
    }

    /** @param inline two ports, fusing the positive line (see {@link TwoTerminalDevice}) */
    public FuseDevice(long id, double rating, boolean inline) {
        super(id, inline);
        this.rating = rating;
    }

    public double rating() {
        return rating;
    }

    public boolean isBlown() {
        return blown;
    }

    public double heat() {
        return heat;
    }

    /** Fraction of the melting energy accumulated, 0 to 1. */
    public double heatFraction() {
        return Math.min(1, heat / (Fuse.DEFAULT_MELT_SECONDS * rating * rating));
    }

    /** Restores saved state. */
    public void restore(double heat, boolean blown) {
        this.heat = heat;
        this.blown = blown;
        if (element != null) {
            element.restore(heat, blown);
        }
        if (acElement instanceof AcFuse f) {
            f.restore(heat, blown);
        }
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        AcFuse f = circuit.add(new AcFuse(a, b, rating));
        f.restore(heat, blown);
        return f;
    }

    @Override
    protected void afterAcStep(double dt) {
        super.afterAcStep(dt);
        AcFuse f = (AcFuse) acElement;
        heat = f.heat();
        blown = f.isBlown();
    }

    /** Puts in a fresh fuse. */
    public void replace() {
        restore(0, false);
    }

    @Override
    protected Fuse createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new Fuse(a, b, rating));
        e.restore(heat, blown);
        return e;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        heat = element.heat();
        blown = element.isBlown();
    }
}
