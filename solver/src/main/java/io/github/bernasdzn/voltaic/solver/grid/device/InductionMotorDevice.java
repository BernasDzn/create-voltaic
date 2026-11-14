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
import io.github.bernasdzn.voltaic.solver.element.Capacitor;
import io.github.bernasdzn.voltaic.solver.element.InductionMachine;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.grid.Network;

/**
 * A capacitor-start, capacitor-run induction motor on a single-phase supply.
 * Terminals 0 (line) and 1 (neutral).
 *
 * <p>The machine is solved from its flux equations ({@link InductionMachine}). The
 * auxiliary winding is fed through a run capacitor and, while the rotor is below
 * {@link #CUTOUT_FRACTION} of synchronous speed, a much larger start capacitor that a
 * centrifugal switch then cuts out (and puts back if the motor is dragged down below
 * {@link #CUTIN_FRACTION}). So it draws several times its rated current while it
 * starts, pulls up to speed in a second or so, slips more as the load grows, and
 * stalls past its breakdown torque or when the supply sags too far.
 */
public class InductionMotorDevice extends TwoTerminalDevice<InductionMachine> {
    /** Slip at rated load (nominal; the machine's own physics decide the real figure). */
    public static final double RATED_SLIP = 0.03;
    /** Load, in multiples of rated, around which the motor pulls out and stalls. */
    public static final double BREAKDOWN_LOAD = 2.5;
    /** Load torque at "rated load", per unit of the rating's torque. */
    public static final double RATED_TORQUE_PU = 0.75;
    public static final double CUTOUT_FRACTION = 0.75;
    public static final double CUTIN_FRACTION = 0.6;
    /** Inertia constant of rotor and coupling. */
    public static final double INERTIA_SECONDS = 0.4;

    // per-winding parameters, per unit of 2 V^2 / S
    static final double RS = 0.03, RR = 0.035, XLS = 0.07, XLR = 0.07, XM = 2.0;
    static final double RUN_CAP_PU = 1.6;   // reactance of the run capacitor
    static final double START_CAP_PU = 0.3; // reactance of both capacitors in parallel while starting

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedRpm;
    private final double ratedHz;
    private final InductionMachine.State state = new InductionMachine.State();
    private double torquePu;
    private double loadPu;
    private boolean startWinding = true;
    private double runCapVolts;
    private double startCapVolts;
    private Switch centrifugal;
    private Capacitor runCap;
    private Capacitor startCap;
    private double shaftPower;

    public InductionMotorDevice(long id, double ratedVoltage, double ratedVa, double ratedRpm, double ratedHz) {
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

    private double syncOmega() {
        Network n = network();
        double f = n == null ? 0 : n.frequency();
        return 2 * Math.PI * (f > 0 ? f : ratedHz);
    }

    /** Slip against the network's present frequency: 0 at synchronous speed, 1 at standstill. */
    public double slip() {
        return 1 - state.omega / syncOmega();
    }

    /** Forces the rotor to a slip (the Create network holding the shaft back, or a scene). */
    public void setSlip(double slip) {
        state.omega = syncOmega() * (1 - Math.max(-1, Math.min(2, slip)));
    }

    /** Shaft load as a fraction of the rated load; the rotor finds its own speed. */
    public void setLoadFraction(double load) {
        loadPu = Math.max(0, load);
        if (element != null) {
            element.setLoadTorquePu(loadPu * RATED_TORQUE_PU);
        }
    }

    public double loadFraction() {
        return loadPu;
    }

    /** Synchronous speed at the network's present frequency (0 without supply). */
    public double synchronousRpm() {
        Network n = network();
        return n == null ? 0 : ratedRpm * n.frequency() / ratedHz;
    }

    /** Shaft speed. */
    public double rpm() {
        return state.omega / (2 * Math.PI * ratedHz) * ratedRpm;
    }

    /** Whether the rotor has (all but) stopped: no supply, or a load past what it can pull. */
    public boolean isStalled() {
        return state.omega < 0.05 * 2 * Math.PI * ratedHz;
    }

    /** Whether the start capacitor is in (the rotor is still coming up to speed). */
    public boolean isStarting() {
        return startWinding;
    }

    /** Mechanical power at the shaft over the last tick, watts. */
    public double shaftPower() {
        return shaftPower;
    }

    /** Electromagnetic torque over the last tick, per unit of the rating's torque (on one phase it pulses at twice the supply frequency). */
    public double torquePu() {
        return torquePu;
    }

    /** How much load the supply voltage allows, as a multiple of rated (torque goes with V squared). */
    public double capacityFraction() {
        double v = voltage() / ratedVoltage;
        return v * v;
    }

    @Override
    protected InductionMachine createElement(Circuit circuit, int a, int b) {
        double w = 2 * Math.PI * ratedHz;
        double zw = 2 * ratedVoltage * ratedVoltage / ratedVa;
        int x = circuit.addNode();
        int y = circuit.addNode();
        double cRun = 1 / (w * RUN_CAP_PU * zw);
        double cStart = 1 / (w * START_CAP_PU * zw) - cRun;
        runCap = circuit.add(new Capacitor(a, x, cRun, runCapVolts));
        centrifugal = circuit.add(new Switch(a, y, startWinding));
        int z = circuit.addNode();
        circuit.add(new Resistor(y, z, 0.01 * zw)); // start capacitor's resistance, in series
        startCap = circuit.add(new Capacitor(z, x, cStart, startCapVolts));
        InductionMachine m = circuit.add(new InductionMachine(a, b, x,
            RS * zw, RR * zw, (XLS + XM) * zw / w, (XLR + XM) * zw / w, XM * zw / w,
            ratedVa, ratedHz, INERTIA_SECONDS, state));
        m.setLoadTorquePu(loadPu * RATED_TORQUE_PU);
        return m;
    }

    @Override
    protected double elementCurrent() {
        return element.lineCurrent();
    }

    @Override
    protected void beforeStep(double dt) {
        double ws = 2 * Math.PI * ratedHz;
        boolean want = startWinding ? state.omega < CUTOUT_FRACTION * ws : state.omega < CUTIN_FRACTION * ws;
        if (want != startWinding) {
            startWinding = want;
            if (centrifugal != null) {
                centrifugal.setClosed(want);
            }
        }
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        runCapVolts = runCap.voltageDiff();
        startCapVolts = startCap.voltageDiff();
        if (state.span > 0) {
            shaftPower = state.powerIntegral / state.span;
            torquePu = state.torqueIntegral / state.span;
        }
        state.powerIntegral = state.torqueIntegral = state.span = 0;
    }
}
