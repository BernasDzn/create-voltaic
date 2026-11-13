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

import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.element.Lamp;

/**
 * An incandescent lamp on AC: the filament model of {@link Lamp}, heated by the
 * RMS power. A filament is far too slow to flicker at mains frequency, so the
 * quasi-static treatment matches reality.
 */
public class AcLamp extends RlcBranch {
    private static final double TEMP_EXPONENT = 1.2;

    private final double coldResistance;
    private final double radiationCoefficient;
    private final double thermalTimeConstant;
    private double temperature = Lamp.AMBIENT_K;

    public AcLamp(int a, int b, double ratedVoltage, double ratedPower) {
        this(a, b, ratedVoltage, ratedPower, 0.08);
    }

    public AcLamp(int a, int b, double ratedVoltage, double ratedPower, double thermalTimeConstant) {
        super(a, b, 1, 0, 0);
        if (!(ratedVoltage > 0) || !(ratedPower > 0) || !(thermalTimeConstant > 0)) {
            throw new IllegalArgumentException("bad lamp rating");
        }
        double hot = ratedVoltage * ratedVoltage / ratedPower;
        coldResistance = hot / factor(Lamp.RATED_FILAMENT_K);
        radiationCoefficient = ratedPower
            / (Math.pow(Lamp.RATED_FILAMENT_K, 4) - Math.pow(Lamp.AMBIENT_K, 4));
        this.thermalTimeConstant = thermalTimeConstant;
        setTemperature(Lamp.AMBIENT_K);
    }

    private static double factor(double kelvin) {
        return Math.pow(kelvin / Lamp.AMBIENT_K, TEMP_EXPONENT);
    }

    public double temperature() {
        return temperature;
    }

    public void setTemperature(double kelvin) {
        temperature = Math.max(Lamp.AMBIENT_K, kelvin);
        setResistance(coldResistance * factor(temperature));
    }

    /** Relative light output, as {@link Lamp#brightness()}. */
    public double brightness() {
        return temperature < 900 ? 0 : Math.pow(temperature / Lamp.RATED_FILAMENT_K, 8);
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        Complex i = current();
        double power = i.abs2() * resistance();
        double steady = Math.pow(power / radiationCoefficient + Math.pow(Lamp.AMBIENT_K, 4), 0.25);
        setTemperature(temperature + (steady - temperature) * (1 - Math.exp(-dt / thermalTimeConstant)));
    }
}
