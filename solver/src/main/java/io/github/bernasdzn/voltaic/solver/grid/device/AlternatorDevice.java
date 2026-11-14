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
import io.github.bernasdzn.voltaic.solver.element.SynchronousMachine;

/**
 * An alternator: a single-phase synchronous machine driven by a Create shaft. Its
 * EMF is a real sine from the rotor angle, so the network carries actual 50&nbsp;Hz
 * waves; see {@link SynchronousMachine} for the electrical and mechanical model.
 * Terminal 0 is the line (positive), 1 the return.
 *
 * <p>The shaft acts as the governor's set point: at no load the rotor turns at the
 * shaft's speed; under load it slows by up to {@link #DROOP} (4&nbsp;% at full load),
 * which is how machines in parallel share load.
 */
public class AlternatorDevice extends TwoTerminalDevice<SynchronousMachine> {
    /** Synchronous reactance in per unit: stiff enough to hold voltage, soft enough to share load. */
    public static final double SYNCHRONOUS_REACTANCE_PU = 0.3;
    /** Transient reactance in per unit: what a sudden fault or an out-of-phase closure first meets. */
    public static final double TRANSIENT_REACTANCE_PU = 0.15;
    public static final double TRANSIENT_SECONDS = 0.8;
    public static final double ARMATURE_RESISTANCE_PU = 0.01;
    /** Inertia constant: stored energy at rated speed over the rating. */
    public static final double INERTIA_SECONDS = 3;
    /** Speed drop at rated torque. */
    public static final double DROOP = 0.04;

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedRpm;
    private final double ratedHz;
    private double rpm;
    private double excitation = 1;
    private final SynchronousMachine.State state = new SynchronousMachine.State();
    private double outputPower;

    public AlternatorDevice(long id, double ratedVoltage, double ratedVa, double ratedRpm, double ratedHz) {
        super(id);
        if (!(ratedVoltage > 0) || !(ratedVa > 0) || !(ratedRpm > 0) || !(ratedHz > 0)) {
            throw new IllegalArgumentException("bad alternator rating");
        }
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

    public double ratedRpm() {
        return ratedRpm;
    }

    public double ratedHz() {
        return ratedHz;
    }

    /** Shaft speed (the governor's set point). */
    public double rpm() {
        return rpm;
    }

    /** Shaft speed; its sign doesn't matter (an alternator works either way round). */
    public void setRpm(double rpm) {
        this.rpm = Math.abs(rpm);
        if (element != null) {
            element.setShaftOmega(shaftOmega());
        }
    }

    private double shaftOmega() {
        return 2 * Math.PI * ratedHz * rpm / ratedRpm;
    }

    /** Rotor speed in shaft rpm: a little under the shaft's set point under load. */
    public double rotorRpm() {
        return sourceFrequency() / ratedHz * ratedRpm;
    }

    public double excitation() {
        return excitation;
    }

    /** Field excitation, 1.0 for rated EMF at rated speed. Raising it pushes reactive power out. */
    public void setExcitation(double excitation) {
        this.excitation = Math.max(0, excitation);
        if (element != null) {
            element.setExcitation(this.excitation);
        }
    }

    /** Rotor electrical angle, radians. */
    public double angle() {
        return state.angle;
    }

    /** Turns the rotor to an electrical angle (for setting up tests and scenes). */
    public void setAngle(double angle) {
        double a = angle % (2 * Math.PI);
        state.angle = a < 0 ? a + 2 * Math.PI : a;
    }

    /** The rotor's electrical frequency, hertz. */
    @Override
    public double sourceFrequency() {
        double w = state.omega;
        return Double.isNaN(w) ? shaftOmega() / (2 * Math.PI) : w / (2 * Math.PI);
    }

    @Override
    public double frequencyWeight() {
        return ratedVa;
    }

    /** Open-circuit EMF magnitude, RMS: proportional to rotor speed and field. */
    public double emf() {
        return ratedVoltage * (sourceFrequency() / ratedHz) * excitation;
    }

    @Override
    protected SynchronousMachine createElement(Circuit circuit, int a, int b) {
        SynchronousMachine m = circuit.add(new SynchronousMachine(b, a, ratedVoltage, ratedVa, ratedHz,
            ARMATURE_RESISTANCE_PU, TRANSIENT_REACTANCE_PU, SYNCHRONOUS_REACTANCE_PU, TRANSIENT_SECONDS,
            INERTIA_SECONDS, DROOP, state));
        m.setShaftOmega(shaftOmega());
        m.setExcitation(excitation);
        return m;
    }

    @Override
    protected double elementCurrent() {
        return -element.current(); // into the positive terminal, so delivering reads negative power
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        outputPower = -power();
    }

    /** Electrical power delivered to the network over the last tick, watts. */
    public double outputPower() {
        return outputPower;
    }

    /** Power the shaft supplied at the last step, watts (the Create network must carry it). */
    public double shaftPower() {
        return state.shaftPower;
    }

    public SynchronousMachine.State machineState() {
        return state;
    }

    /** Fraction of the rating in use (apparent power), for heating and the goggles. */
    public double loadFraction() {
        return Math.hypot(power(), reactivePower()) / ratedVa;
    }

    static double wrap(double a) {
        a %= 2 * Math.PI;
        if (a > Math.PI) {
            a -= 2 * Math.PI;
        } else if (a <= -Math.PI) {
            a += 2 * Math.PI;
        }
        return a;
    }
}
