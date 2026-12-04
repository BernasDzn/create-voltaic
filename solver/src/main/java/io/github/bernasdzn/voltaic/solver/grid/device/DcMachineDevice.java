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
import io.github.bernasdzn.voltaic.solver.element.DcMachine;

/**
 * A DC dynamo or motor coupled to a shaft. The game sets the shaft speed and
 * reads back the electromagnetic torque. Terminal 0 is positive.
 */
public class DcMachineDevice extends TwoTerminalDevice<DcMachine> implements DcDrive {
    private final double armatureResistance;
    private final double torqueConstant;
    private double rpm;
    private double torque;

    public DcMachineDevice(long id, double armatureResistance, double torqueConstant) {
        super(id);
        this.armatureResistance = armatureResistance;
        this.torqueConstant = torqueConstant;
    }

    /** Sized from a nameplate, see {@link DcMachine#fromRating}. */
    public static DcMachineDevice fromRating(long id, double ratedVoltage, double ratedRpm, double ratedCurrent,
                                             double copperLossFraction) {
        double k = ratedVoltage / DcMachine.rpmToRadPerSec(ratedRpm);
        double r = copperLossFraction * ratedVoltage / ratedCurrent;
        return new DcMachineDevice(id, r, k);
    }

    public double rpm() {
        return rpm;
    }

    public void setRpm(double rpm) {
        this.rpm = rpm;
        if (element != null) {
            element.setRpm(rpm);
        }
    }

    /** Electromagnetic torque in N·m at the last step: positive drives the shaft, negative brakes it. */
    public double torque() {
        return torque;
    }

    public double torqueConstant() {
        return torqueConstant;
    }

    public double armatureResistance() {
        return armatureResistance;
    }

    /**
     * Steady-state shaft speed of the machine as a motor: the speed at which, fed with
     * {@code terminalVoltage}, it draws {@code current} (V = k&omega; + R<sub>a</sub>I).
     * Negative voltages give negative speeds; a load the supply can't turn gives 0.
     */
    @Override
    public double steadyRpm(double terminalVoltage, double current) {
        double magnitude = Math.abs(terminalVoltage) - armatureResistance * Math.abs(current);
        if (magnitude <= 0) {
            return 0;
        }
        return Math.copySign(magnitude / torqueConstant, terminalVoltage) * 60 / (2 * Math.PI);
    }

    @Override
    protected DcMachine createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new DcMachine(a, b, armatureResistance, torqueConstant));
        e.setRpm(rpm);
        return e;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        torque = element.torque();
    }
}
