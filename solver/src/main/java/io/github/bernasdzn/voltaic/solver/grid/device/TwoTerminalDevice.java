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
import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

/**
 * Base for devices backed by one two-terminal solver element. Keeps the last
 * voltage, current and power so they can be read after a rebuild.
 *
 * <p>A normal device has one port: terminal 0 positive, terminal 1 negative,
 * with the element between them. An <em>inline</em> device (switch, fuse,
 * ammeter) has two ports, (0, 1) and (2, 3): the element sits in the positive
 * line between terminals 0 and 2, and the negative line passes straight
 * through from 1 to 3.
 *
 * <p>Readings cover the last tick, measured every sub-step: {@link #voltage()} and
 * {@link #current()} are what a multimeter on auto shows (the signed mean of a steady
 * quantity, the true RMS of an alternating one), {@link #power()} the true mean power
 * and {@link #reactivePower()} the fundamental's.
 */
public abstract class TwoTerminalDevice<E extends Element> extends Device {
    /** Resistance of the pass-through negative conductor of an inline device. */
    public static final double RETURN_RESISTANCE = 1e-4;

    private final boolean inline;
    private final int extraPorts;
    /** Circuit nodes of every terminal, set by {@link #build} before {@link #createElement}. */
    protected int[] terminalNodes;
    protected E element;
    protected PowerMeter meter;
    private double voltage;
    private double current;
    private double power;
    private double reactivePower;
    private double meanCurrent;
    private double peakCurrent;
    private boolean alternating;
    private double powerFactor = 1;

    protected TwoTerminalDevice(long id) {
        this(id, false);
    }

    protected TwoTerminalDevice(long id, boolean inline) {
        this(id, inline, 0);
    }

    /**
     * A device with {@code extraPorts} more ports after its main one (a machine's field
     * winding). Their terminals follow the main ones; subclasses wire them in
     * {@link #createElement} or {@link #builtExtra} through {@link #terminalNodes}.
     */
    protected TwoTerminalDevice(long id, boolean inline, int extraPorts) {
        super(id);
        this.inline = inline;
        this.extraPorts = extraPorts;
    }

    public final boolean isInline() {
        return inline;
    }

    @Override
    public final int terminalCount() {
        return (inline ? 4 : 2) + 2 * extraPorts;
    }

    /** Creates the element between nodes a (positive) and b. */
    protected abstract E createElement(Circuit circuit, int a, int b);

    @Override
    protected final void build(Circuit circuit, int[] t) {
        terminalNodes = t;
        if (inline) {
            element = createElement(circuit, t[0], t[2]);
            circuit.add(new Resistor(t[1], t[3], RETURN_RESISTANCE));
        } else {
            element = createElement(circuit, t[0], t[1]);
        }
        meter = measurePower(this::elementVoltage, this::elementCurrent);
        builtExtra(circuit, t);
    }

    /** Voltage across the element (positive terminal over negative), for the meter. */
    protected double elementVoltage() {
        return element.voltageDiff();
    }

    /** Current through the element from the positive terminal, for the meter. */
    protected double elementCurrent() {
        return element.current();
    }

    /** The current through it at the end of the sub-step just solved, for what measures it from outside. */
    public final double currentNow() {
        return element == null ? 0 : elementCurrent();
    }

    /** Hook for subclasses that add more elements or measurements after the main one. */
    protected void builtExtra(Circuit circuit, int[] t) {}

    @Override
    protected void afterStep(double dt) {
        PowerMeter m = meter;
        voltage = m.voltage().reading();
        current = m.current().reading();
        power = m.power();
        reactivePower = m.reactivePower();
        meanCurrent = m.current().mean();
        peakCurrent = m.current().peak();
        alternating = m.current().isAlternating() || m.voltage().isAlternating();
        powerFactor = m.powerFactor();
    }

    /** Voltage across the device over the last tick: signed mean if steady, true RMS if alternating. */
    public double voltage() {
        return voltage;
    }

    /** Current through the device over the last tick: signed mean if steady, true RMS if alternating. */
    public double current() {
        return current;
    }

    /** The current's signed mean over the last tick, alternating or not: the charge that passed. */
    public double meanCurrent() {
        return meanCurrent;
    }

    /** Largest instantaneous current during the last tick. */
    public double peakCurrent() {
        return peakCurrent;
    }

    /** Whether the readings are RMS values of something alternating. */
    public boolean isAlternating() {
        return alternating;
    }

    /** Mean power absorbed over the last tick, watts (negative when delivering). */
    public double power() {
        return power;
    }

    /** Reactive power of the fundamental, vars: positive when the current lags. */
    public double reactivePower() {
        return reactivePower;
    }

    /** The full measurement, or null before the first solve. */
    public PowerMeter meter() {
        return meter;
    }

    /** True power factor: mean power over RMS volts times RMS amps (harmonics lower it too). */
    public double powerFactor() {
        return powerFactor;
    }
}
