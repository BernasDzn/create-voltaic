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
import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.ac.element.RlcBranch;
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import java.util.Arrays;

/**
 * A shunt capacitor bank for power-factor correction, in switched steps. On AC each
 * step draws a leading current that cancels part of the lagging current of motors and
 * arc furnaces, so the machines and cables upstream carry less. Too many steps for the
 * load and the bus voltage rises. Each step has a bleeder resistor that discharges it
 * when it's switched out. On DC the steps are just capacitors that charge and hold.
 */
public class CapacitorBankDevice extends Device {
    /** Loss resistance in series with the bank on AC (dielectric and leads), ohms. */
    public static final double ESR = 0.5;

    private final double ratedVoltage;
    private final double ratedHz;
    private final double stepVar;
    private final int maxSteps;
    /** Capacitance of one step, farads. */
    private final double stepCapacitance;
    /** Bleeder across each step: discharges a step in about a minute. */
    private final double bleeder;
    private int steps;
    /** Each step's capacitor voltage on DC, kept across rebuilds. */
    private final double[] stepVoltage;

    private final Switch[] switches;
    private final Capacitor[] capacitors;
    private RlcBranch bank;
    private double voltage;
    private double current;
    private double power;
    private double reactivePower;

    /**
     * @param stepVar reactive power of one step at the rated voltage and frequency, VAr
     */
    public CapacitorBankDevice(long id, double ratedVoltage, double ratedHz, double stepVar, int maxSteps) {
        super(id);
        this.ratedVoltage = ratedVoltage;
        this.ratedHz = ratedHz;
        this.stepVar = stepVar;
        this.maxSteps = maxSteps;
        this.stepCapacitance = stepVar / (ratedVoltage * ratedVoltage * 2 * Math.PI * ratedHz);
        this.bleeder = 60 / stepCapacitance / 5; // five time constants in a minute
        this.stepVoltage = new double[maxSteps];
        this.switches = new Switch[maxSteps];
        this.capacitors = new Capacitor[maxSteps];
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    public double ratedVoltage() {
        return ratedVoltage;
    }

    public double ratedHz() {
        return ratedHz;
    }

    public double stepVar() {
        return stepVar;
    }

    public int maxSteps() {
        return maxSteps;
    }

    public double stepCapacitance() {
        return stepCapacitance;
    }

    public int steps() {
        return steps;
    }

    /** Switches in the first {@code n} steps and out the rest. */
    public void setSteps(int n) {
        steps = Math.max(0, Math.min(maxSteps, n));
        for (int i = 0; i < maxSteps; i++) {
            if (switches[i] != null) {
                switches[i].setClosed(i < steps);
            }
        }
        if (bank != null) {
            bank.setCapacitance(steps * stepCapacitance);
            bank.setResistance(steps > 0 ? ESR : bleeder / maxSteps);
        }
    }

    public double[] stepVoltages() {
        return stepVoltage.clone();
    }

    public void restore(int steps, double[] voltages) {
        System.arraycopy(voltages, 0, stepVoltage, 0, Math.min(voltages.length, maxSteps));
        setSteps(steps);
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        bank = null;
        for (int i = 0; i < maxSteps; i++) {
            int n = circuit.addNode();
            switches[i] = circuit.add(new Switch(t[0], n, i < steps));
            capacitors[i] = circuit.add(new Capacitor(n, t[1], stepCapacitance, stepVoltage[i], false));
            circuit.add(new Resistor(n, t[1], bleeder));
        }
    }

    @Override
    protected void afterStep(double dt) {
        voltage = 0;
        current = 0;
        for (int i = 0; i < maxSteps; i++) {
            stepVoltage[i] = capacitors[i].voltageDiff();
            current += switches[i].current();
        }
        voltage = switches[0].voltageDiff() + capacitors[0].voltageDiff();
        power = voltage * current;
        reactivePower = 0;
    }

    @Override
    protected void buildAc(AcCircuit circuit, int[] t) {
        Arrays.fill(switches, null);
        Arrays.fill(capacitors, null);
        Arrays.fill(stepVoltage, 0);
        // with no step in, the bleeders are all that's left across the terminals
        bank = circuit.add(new RlcBranch(t[0], t[1], steps > 0 ? ESR : bleeder / maxSteps, 0,
            steps * stepCapacitance));
    }

    @Override
    protected void afterAcStep(double dt) {
        Complex s = bank.power();
        voltage = bank.voltageDiff().abs();
        current = bank.current().abs();
        power = s.re();
        reactivePower = s.im();
    }

    /** Terminal voltage at the last step (RMS on AC). */
    public double voltage() {
        return voltage;
    }

    /** Current at the last step (RMS on AC). */
    public double current() {
        return current;
    }

    /** Real power lost in the bank, W. */
    public double power() {
        return power;
    }

    /** Reactive power absorbed, VAr: negative, since the bank supplies it. */
    public double reactivePower() {
        return reactivePower;
    }
}
