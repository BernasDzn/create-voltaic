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
import io.github.bernasdzn.voltaic.solver.ac.element.AcLamp;
import io.github.bernasdzn.voltaic.solver.element.Lamp;

/** An incandescent lamp. */
public class LampDevice extends TwoTerminalDevice<Lamp> {
    private final double ratedVoltage;
    private final double ratedPower;
    private double temperature = Lamp.AMBIENT_K;
    private double brightness;

    public LampDevice(long id, double ratedVoltage, double ratedPower) {
        super(id);
        this.ratedVoltage = ratedVoltage;
        this.ratedPower = ratedPower;
    }

    public double ratedVoltage() {
        return ratedVoltage;
    }

    public double ratedPower() {
        return ratedPower;
    }

    /** Relative light output, 1.0 at rated voltage. */
    public double brightness() {
        return brightness;
    }

    /** Filament temperature in kelvin. */
    public double temperature() {
        return temperature;
    }

    public void restore(double temperature) {
        this.temperature = temperature;
        if (element != null) {
            element.setTemperature(temperature);
        }
        if (acElement instanceof AcLamp l) {
            l.setTemperature(temperature);
        }
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        AcLamp l = circuit.add(new AcLamp(a, b, ratedVoltage, ratedPower));
        l.setTemperature(temperature);
        return l;
    }

    @Override
    protected void afterAcStep(double dt) {
        super.afterAcStep(dt);
        AcLamp l = (AcLamp) acElement;
        temperature = l.temperature();
        brightness = l.brightness();
    }

    @Override
    protected Lamp createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new Lamp(a, b, ratedVoltage, ratedPower));
        e.setTemperature(temperature);
        return e;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        temperature = element.temperature();
        brightness = element.brightness();
    }
}
