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
import io.github.bernasdzn.voltaic.solver.element.InductionMachine;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

/**
 * A three-phase induction motor in star, its middle not brought out: {@link InductionMachine#threePhase} and a shaft.
 * Three windings make a field that turns by itself, so it needs no capacitors, pulls from standstill as hard as anywhere,
 * and goes the other way round when any two of its lines are swapped. Its speed is the frequency's, less the slip.
 *
 * <p>Terminals: 0, 1 and 2 the lines, and 3 that is not there.
 */
public class ThreePhaseMotorDevice extends Device {
    /** Load torque at "rated load", per unit of the rating's torque. */
    public static final double RATED_TORQUE_PU = 0.8;
    public static final double INERTIA_SECONDS = 0.4;
    private static final double RS = 0.03, RR = 0.035, XLS = 0.07, XLR = 0.07, XM = 2.0;
    private static final double TIE_OHMS = 1e6;

    private final double ratedVoltage, ratedVa, ratedRpm, ratedHz;
    private final InductionMachine.State state = new InductionMachine.State();
    private InductionMachine machine;
    private final PowerMeter[] meters = new PowerMeter[3];
    private double loadPu;
    private double volts, amps, power, shaftPower, torquePu, fieldHz;

    /** @param ratedVoltage between two lines */
    public ThreePhaseMotorDevice(long id, double ratedVoltage, double ratedVa, double ratedRpm, double ratedHz) {
        super(id);
        if (!(ratedVoltage > 0) || !(ratedVa > 0) || !(ratedRpm > 0) || !(ratedHz > 0)) {
            throw new IllegalArgumentException("bad motor rating");
        }
        this.ratedVoltage = ratedVoltage;
        this.ratedVa = ratedVa;
        this.ratedRpm = ratedRpm;
        this.ratedHz = ratedHz;
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public Domain domain() {
        return Domain.AC;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        double w = 2 * Math.PI * ratedHz, z = ratedVoltage * ratedVoltage / ratedVa;
        machine = circuit.add(InductionMachine.threePhase(t[0], t[1], t[2], RS * z, RR * z, (XLS + XM) * z / w, (XLR + XM) * z / w,
            XM * z / w, ratedVa, ratedHz, INERTIA_SECONDS, state));
        machine.setLoadTorquePu(loadPu * RATED_TORQUE_PU);
        // two wattmeters would do, but three tell a dead line
        int middle = circuit.addNode();
        for (int n = 0; n < 3; n++) {
            int k = n;
            circuit.add(new Resistor(t[n], middle, TIE_OHMS));
            meters[n] = measurePower(() -> circuit.nodeVoltage(t[k]) - circuit.nodeVoltage(middle), () -> machine.currentInto(k));
        }
        circuit.add(new Resistor(t[3], middle, TIE_OHMS));
    }

    /** Shaft load as a fraction of the rated load; the rotor finds its own speed. */
    public void setLoadFraction(double load) {
        loadPu = Math.max(0, load);
        if (machine != null) {
            machine.setLoadTorquePu(loadPu * RATED_TORQUE_PU);
        }
    }

    public double loadFraction() {
        return loadPu;
    }

    @Override
    protected void afterStep(double dt) {
        volts = amps = power = 0;
        for (PowerMeter m : meters) {
            volts += m.voltage().rms() / Math.sqrt(3); // three of them, over 3, times the root of 3 from line to line
            amps += m.current().rms() / 3;
            power += m.power();
        }
        if (state.span > 0) {
            shaftPower = state.powerIntegral / state.span;
            torquePu = state.torqueIntegral / state.span;
            double hz = state.fieldTurned / (2 * Math.PI) / state.span;
            fieldHz = volts > 0.005 * ratedVoltage ? hz : 0;
        }
        state.powerIntegral = state.torqueIntegral = state.span = state.fieldTurned = 0;
    }

    public InductionMachine.State state() {
        return state;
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

    /** Shaft speed; below 0 with the lines in the other sequence. */
    public double rpm() {
        return state.omega / (2 * Math.PI * ratedHz) * ratedRpm;
    }

    public void setRpm(double rpm) {
        state.omega = rpm / ratedRpm * 2 * Math.PI * ratedHz;
    }

    /** What the field turns with, below 0 the other way. */
    public double fieldRpm() {
        return fieldHz / ratedHz * ratedRpm;
    }

    public double fieldHz() {
        return fieldHz;
    }

    /** How far the rotor is behind the field, of the field's speed: 1 at standstill, below 0 when the shaft is the faster. */
    public double slip() {
        return Math.abs(fieldHz) < 0.5 ? 0 : 1 - state.omega / (2 * Math.PI * fieldHz);
    }

    /** RMS, between two lines; the mean of the three. */
    public double voltage() {
        return volts;
    }

    /** RMS, in a line; the mean of the three. */
    public double current() {
        return amps;
    }

    /** Watts that it takes; negative when it gives some back. */
    public double power() {
        return power;
    }

    public double shaftPower() {
        return shaftPower;
    }

    /** Torque over the last tick, per unit of the rating's. */
    public double torquePu() {
        return torquePu;
    }
}
