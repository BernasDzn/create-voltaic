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

import io.github.bernasdzn.voltaic.solver.ac.AcCircuit;
import io.github.bernasdzn.voltaic.solver.ac.AcElement;
import io.github.bernasdzn.voltaic.solver.ac.element.InductionMotor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Network;

/**
 * A squirrel-cage induction motor. It runs a little below the synchronous speed
 * set by the network frequency, {@code ratedRpm * f / ratedHz}, slipping further
 * as the shaft load rises. The owner sets the slip from the load every tick
 * ({@link #setLoadFraction}); the electrical side then draws the current that
 * load takes, with the poor power factor of a lightly loaded motor and the
 * heavy inrush of a starting one.
 */
public class InductionMotorDevice extends TwoTerminalDevice<Resistor> {
    /** Slip at rated load. */
    public static final double RATED_SLIP = 0.03;
    /** Load, in multiples of rated, beyond which the motor pulls out and stalls. */
    public static final double BREAKDOWN_LOAD = 2.5;
    /** Slip at no load: windage and friction. */
    public static final double NO_LOAD_SLIP = 0.002;

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedRpm;
    private final double ratedHz;
    private double slip = 1;
    private double shaftPower;
    private InductionMotor motor;

    public InductionMotorDevice(long id, double ratedVoltage, double ratedVa, double ratedRpm, double ratedHz) {
        super(id);
        this.ratedVoltage = ratedVoltage;
        this.ratedVa = ratedVa;
        this.ratedRpm = ratedRpm;
        this.ratedHz = ratedHz;
    }

    @Override
    public Domain domain() {
        return Domain.AC;
    }

    public double ratedVoltage() {
        return ratedVoltage;
    }

    public double ratedVa() {
        return ratedVa;
    }

    public double ratedHz() {
        return ratedHz;
    }

    public double ratedRpm() {
        return ratedRpm;
    }

    public double slip() {
        return slip;
    }

    public void setSlip(double slip) {
        this.slip = slip;
        if (motor != null) {
            motor.setSlip(slip);
        }
    }

    /**
     * Sets the slip for a shaft load, as a fraction of the rated load at rated
     * voltage. Torque scales with the square of the voltage, so a sagging supply
     * makes the motor slip more; past the breakdown load it stalls.
     */
    public void setLoadFraction(double load) {
        double v = voltage() / ratedVoltage;
        double capacity = Math.max(1e-3, v * v);
        // windage and friction are a load too, so with no supply even an idle motor stalls
        double perUnit = (Math.max(0, load) + NO_LOAD_SLIP / RATED_SLIP) / capacity;
        setSlip(perUnit >= BREAKDOWN_LOAD ? 1 : RATED_SLIP * perUnit);
    }

    /** Synchronous speed at the network's present frequency. */
    public double synchronousRpm() {
        Network n = network();
        return n == null ? 0 : ratedRpm * n.frequency() / ratedHz;
    }

    /** Shaft speed implied by the slip. */
    public double rpm() {
        return synchronousRpm() * (1 - slip);
    }

    /** Whether the motor has stalled (pulled out, or no supply). */
    public boolean isStalled() {
        return slip >= 1 || synchronousRpm() <= 0;
    }

    /** Mechanical power delivered to the shaft at the last solve, in watts. */
    public double shaftPower() {
        return shaftPower;
    }

    /**
     * How much the motor can carry at the present voltage, as a multiple of its
     * rated load (it pulls out at {@link #BREAKDOWN_LOAD} times this).
     */
    public double capacityFraction() {
        double v = voltage() / ratedVoltage;
        return v * v;
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        motor = circuit.add(new InductionMotor(a, b, ratedVoltage, ratedVa, ratedHz));
        motor.setSlip(slip);
        return motor;
    }

    @Override
    protected void afterAcStep(double dt) {
        super.afterAcStep(dt);
        shaftPower = motor.shaftPower();
    }
}
