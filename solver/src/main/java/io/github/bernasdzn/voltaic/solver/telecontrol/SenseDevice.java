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
package io.github.bernasdzn.voltaic.solver.telecontrol;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;
import io.github.bernasdzn.voltaic.solver.grid.Signal;
import io.github.bernasdzn.voltaic.solver.grid.device.BreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;

/**
 * An outstation's instruments, in the power line's network. A breaker or a switch sits in one wire of a line, so volts can only be
 * told with a lead to the line's other wire: terminal 0, which is free until somebody wires it. From there it measures to both ends
 * of what it stands at, and knows the power that goes through. Terminal 1 leads nowhere.
 */
public final class SenseDevice extends Device {
    private static final double OHMS = 1e6;

    private TwoTerminalDevice<?> target;
    private int[] at;
    private Circuit circuit;
    private PowerMeter meter;
    private Signal far;
    private boolean leadWired;

    private double volts = Double.NaN, beyond = Double.NaN, watts = Double.NaN;
    private boolean alternating;

    // the most amps of this tick and the last, and what was beyond the breaker at that moment
    private double most, mostOhms, before, beforeOhms;
    private boolean tripped;
    private double faultAmps = Double.NaN, faultOhms = Double.NaN;

    public SenseDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 2;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    /** What it measures, in one wire of a line, or null. True if that is another than before: the grid has to join them anew. */
    public boolean aim(TwoTerminalDevice<?> inline) {
        if (inline == target) {
            return false;
        }
        boolean same = inline != null && target != null && inline.id() == target.id();
        target = inline;
        if (!same) {
            faultAmps = faultOhms = Double.NaN;
        }
        tripped = inline instanceof BreakerDevice b && b.isTripped();
        return true;
    }

    public TwoTerminalDevice<?> target() {
        return target;
    }

    @Override
    public Device[] linkedDevices() {
        return target == null ? new Device[0] : new Device[] {target};
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        this.circuit = circuit;
        meter = null;
        at = null;
        leadWired = wired(0);
        circuit.add(new Resistor(t[0], t[1], OHMS));
        if (target == null || target.network() != network() || !target.isInline()) {
            return;
        }
        int[] of = terminalNodesOf(target);
        at = new int[] {of[0], of[2], t[0]};
        circuit.add(new Resistor(at[0], at[2], OHMS));
        circuit.add(new Resistor(at[1], at[2], OHMS));
        TwoTerminalDevice<?> measured = target;
        meter = measurePower(() -> circuit.nodeVoltage(at[0]) - circuit.nodeVoltage(at[2]), measured::currentNow);
        far = measure(() -> circuit.nodeVoltage(at[1]) - circuit.nodeVoltage(at[2]));
    }

    @Override
    protected boolean samplesSubSteps() {
        return true;
    }

    @Override
    protected void beforeStep(double dt) {
        before = most;
        beforeOhms = mostOhms;
        most = 0;
        mostOhms = Double.NaN;
    }

    /** As the current stands at its peak it isn't changing, so the coils in the way drop nothing: what is left is resistance. */
    @Override
    protected void subStep(double time, double dt) {
        if (at != null && target instanceof BreakerDevice) {
            double i = target.currentNow();
            if (Math.abs(i) > most) {
                most = Math.abs(i);
                mostOhms = leadWired ? Math.abs((circuit.nodeVoltage(at[1]) - circuit.nodeVoltage(at[2])) / i) : Double.NaN;
            }
        }
    }

    @Override
    protected void afterStep(double dt) {
        if (meter == null || !leadWired) {
            volts = beyond = watts = Double.NaN;
        } else {
            volts = meter.voltage().reading();
            beyond = far.reading();
            watts = meter.power();
            alternating = meter.voltage().isAlternating() && Math.abs(volts) > 0.5;
        }
        boolean now = target instanceof BreakerDevice b && b.isTripped();
        if (now && !tripped) {
            boolean earlier = before > most;
            faultAmps = earlier ? before : most;
            faultOhms = earlier ? beforeOhms : mostOhms;
        } else if (!now && target instanceof BreakerDevice b && b.isClosed()) {
            faultAmps = faultOhms = Double.NaN;
        }
        tripped = now;
    }

    /** Whether its lead is on the line's other wire, or at least on something. */
    public boolean leadWired() {
        return leadWired;
    }

    public double volts() {
        return volts;
    }

    public double beyond() {
        return beyond;
    }

    public double watts() {
        return watts;
    }

    public boolean alternating() {
        return alternating;
    }

    public double faultAmps() {
        return faultAmps;
    }

    public double faultOhms() {
        return faultOhms;
    }

    /** What it knows of the last trip, as saved. */
    public void restore(double amps, double ohms) {
        faultAmps = amps;
        faultOhms = ohms;
    }
}
