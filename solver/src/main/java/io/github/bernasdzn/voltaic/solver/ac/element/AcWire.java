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
package io.github.bernasdzn.voltaic.solver.ac.element;

import io.github.bernasdzn.voltaic.solver.element.Wire;

/**
 * One conductor of a cable on an AC network: the copper resistance of
 * {@link Wire} plus the loop inductance of a two-conductor run, with the same
 * thermal model driven by RMS current.
 */
public class AcWire extends RlcBranch {
    /** Inductance per metre of each conductor of a twin cable (about 0.6 &micro;H/m per loop). */
    public static final double INDUCTANCE_PER_METRE = 0.3e-6;
    private static final double THERMAL_TIME_CONSTANT = 20;

    private final Wire.Gauge gauge;
    private final double length;
    private double temperatureC = Wire.AMBIENT_C;

    public AcWire(int a, int b, Wire.Gauge gauge, double lengthMetres) {
        super(a, b, Math.max(1e-6, gauge.resistancePerMetre() * lengthMetres),
            INDUCTANCE_PER_METRE * lengthMetres, 0);
        this.gauge = gauge;
        this.length = lengthMetres;
    }

    public Wire.Gauge gauge() {
        return gauge;
    }

    public double length() {
        return length;
    }

    public double temperatureC() {
        return temperatureC;
    }

    public void setTemperatureC(double celsius) {
        temperatureC = celsius;
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        double ratio = current().abs() / gauge.ampacity;
        double steady = Wire.AMBIENT_C + ratio * ratio * (gauge.maxTemperatureC - Wire.AMBIENT_C);
        temperatureC += (steady - temperatureC) * (1 - Math.exp(-dt / THERMAL_TIME_CONSTANT));
    }
}
