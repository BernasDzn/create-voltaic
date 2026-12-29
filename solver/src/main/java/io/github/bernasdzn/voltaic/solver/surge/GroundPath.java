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
package io.github.bernasdzn.voltaic.solver.surge;

import io.github.bernasdzn.voltaic.solver.element.Resistor;

/**
 * The way into the earth under a rod, a machine's feet or a struck tree, for a current of
 * thousands of amps. So much current tears the soil round the electrode with small sparks and
 * makes it a bigger one: {@code R = R0 / sqrt(1 + I/Ig)} with {@code Ig = E0 rho / (2 pi R0^2)}
 * (CIGRE, IEC 62305-2), E0 being the field that breaks soil down. A stake that measures 50 ohms
 * takes lightning at about 15.
 */
final class GroundPath extends Resistor {
    /** Field at which soil ionizes, volts per metre. */
    static final double SOIL_BREAKDOWN = 400e3;

    private final double small;
    private final double onset;
    double peakAmps;
    double peakVolts;

    GroundPath(int node, double ohms, double resistivity) {
        super(node, 0, ohms);
        small = ohms;
        onset = SOIL_BREAKDOWN * resistivity / (2 * Math.PI * ohms * ohms);
    }

    @Override
    protected void stepFinished(double dt) {
        double i = Math.abs(current());
        peakAmps = Math.max(peakAmps, i);
        peakVolts = Math.max(peakVolts, Math.abs(voltageDiff()));
        double r = small / Math.sqrt(1 + i / onset);
        if (Math.abs(r - resistance()) > 0.05 * resistance()) {
            setResistance(r);
        }
    }
}
