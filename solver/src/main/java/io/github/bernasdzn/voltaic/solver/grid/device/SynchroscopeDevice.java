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
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;

/**
 * A synchroscope: compares the incoming machine's voltage (port 1) with the
 * running bus (port 0). The needle shows the phase angle of the incoming voltage
 * relative to the bus and turns at the difference of their frequencies:
 * clockwise (FAST) when the incoming machine runs fast. Close the breaker when
 * it stands at twelve o'clock.
 */
public class SynchroscopeDevice extends Device {
    public static final double INPUT_RESISTANCE = 1e6;
    private static final double RATE_SMOOTHING_SECONDS = 0.5;

    private double angle;
    private double slipHz;
    private double busVoltage;
    private double incomingVoltage;
    private boolean live;

    public SynchroscopeDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        circuit.add(new Resistor(t[0], t[1], INPUT_RESISTANCE));
        circuit.add(new Resistor(t[2], t[3], INPUT_RESISTANCE));
    }

    @Override
    protected void buildAc(AcCircuit circuit, int[] t) {
        circuit.add(RlcBranch.resistor(t[0], t[1], INPUT_RESISTANCE));
        circuit.add(RlcBranch.resistor(t[2], t[3], INPUT_RESISTANCE));
    }

    @Override
    protected void afterStep(double dt) {
        busVoltage = network().voltageBetween(this, 0, 1);
        incomingVoltage = network().voltageBetween(this, 2, 3);
        live = false;
        angle = 0;
        slipHz = 0;
    }

    @Override
    protected void afterAcStep(double dt) {
        Network n = network();
        Complex bus = n.phasor(this, 0).minus(n.phasor(this, 1));
        Complex in = n.phasor(this, 2).minus(n.phasor(this, 3));
        busVoltage = bus.abs();
        incomingVoltage = in.abs();
        live = busVoltage > 1 && incomingVoltage > 1;
        if (!live) {
            slipHz = 0;
            return;
        }
        double next = in.div(bus).arg();
        double d = AlternatorDevice.wrap(next - angle);
        angle = next;
        double rate = d / (2 * Math.PI * dt);
        slipHz += (rate - slipHz) * (1 - Math.exp(-dt / RATE_SMOOTHING_SECONDS));
    }

    /** Whether both sides are live AC, so the needle means something. */
    public boolean isLive() {
        return live;
    }

    /** Phase of the incoming voltage ahead of the bus, in radians (-&pi;, &pi;]. 0 is in phase. */
    public double angle() {
        return angle;
    }

    /** How much faster the incoming machine runs than the bus, in hertz (negative: slow). */
    public double slipHz() {
        return slipHz;
    }

    public double busVoltage() {
        return busVoltage;
    }

    public double incomingVoltage() {
        return incomingVoltage;
    }
}
