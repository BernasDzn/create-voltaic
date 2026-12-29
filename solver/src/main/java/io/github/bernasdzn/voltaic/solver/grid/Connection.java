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
package io.github.bernasdzn.voltaic.solver.grid;

import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.element.Wire;

/** A wire run between two terminals. Its temperature survives network rebuilds. */
public final class Connection {
    private final Terminal a;
    private final Terminal b;
    private final Wire.Gauge gauge;
    private final double length;
    double temperatureC = Wire.AMBIENT_C;
    private double flaw;
    double current;
    /** The wire's current over the last tick, measured sub-step by sub-step. */
    Signal signal;
    Wire element;
    /** The network that {@link #element} is in. */
    Network network;

    Connection(Terminal a, Terminal b, Wire.Gauge gauge, double length) {
        this.a = a;
        this.b = b;
        this.gauge = gauge;
        this.length = length;
    }

    public Terminal a() {
        return a;
    }

    public Terminal b() {
        return b;
    }

    public Wire.Gauge gauge() {
        return gauge;
    }

    public double length() {
        return length;
    }

    /**
     * Current from {@link #a()} to {@link #b()} over the last tick as a multimeter reads
     * it: the signed mean when it is steady, the true RMS when it alternates.
     */
    public double current() {
        return current;
    }

    /** What the wire turned into heat over the last tick, watts. */
    public double loss() {
        return element == null ? 0 : current * current * element.resistance();
    }

    /** Current from {@link #a()} to {@link #b()} at the end of the last sub-step. */
    public double instantCurrent() {
        Wire w = element;
        return w == null ? 0 : w.current();
    }

    /** The full measurement of the wire's current over the last tick, or null before the first. */
    public Signal signal() {
        return signal;
    }

    /**
     * Current from {@link #a()} to {@link #b()} as a phasor: the fundamental (RMS, at the
     * network's reference phase) on AC, the mean as a real number on DC.
     */
    public Complex currentPhasor() {
        Signal s = signal;
        if (s == null) {
            return Complex.ZERO;
        }
        return s.measuredAc() ? s.fundamental() : Complex.real(s.mean());
    }

    /** Whether it is laid out in {@code network} as that stands. */
    public boolean isIn(Network network) {
        return element != null && this.network == network;
    }

    /** Its element in the network it is in, or null before the first tick. */
    public Wire wire() {
        return element;
    }

    public double temperatureC() {
        return temperatureC;
    }

    /** Restores saved temperature (e.g. when loading a world). */
    public void setTemperatureC(double temperatureC) {
        this.temperatureC = temperatureC;
    }

    /**
     * Heats the wire at once by a current too short for it to lose any of it, whose square summed
     * over time is {@code i2t} (A&sup2;s): a surge. Copper resists more the hotter it gets, so the
     * last kelvins come faster than the first. Between ticks only.
     */
    public void heat(double i2t) {
        double perSquare = gauge.resistivity / (COPPER_HEAT * Math.pow(gauge.crossSectionMm2 * 1e-6, 2));
        double alpha = Wire.TEMPERATURE_COEFFICIENT;
        double before = 1 + alpha * (temperatureC - Wire.AMBIENT_C);
        double after = before * Math.exp(Math.min(20, alpha * perSquare * i2t));
        temperatureC = Math.min(HOTTEST, Wire.AMBIENT_C + (after - 1) / alpha);
        if (element != null) {
            element.setTemperatureC(temperatureC);
        }
    }

    /** Joules that warm a cubic metre of copper by a kelvin. */
    private static final double COPPER_HEAT = 3.45e6;
    /** Copper has gone off as vapour by then, &deg;C. */
    private static final double HOTTEST = 2562;

    /** What a corroded lug or a break inside the insulation adds to the copper's own resistance, ohms: 0 for a sound wire. */
    public double flaw() {
        return flaw;
    }

    /** Between ticks only. */
    public void setFlaw(double ohms) {
        if (!(ohms >= 0) || Double.isInfinite(ohms)) {
            throw new IllegalArgumentException("ohms must be finite and not negative");
        }
        flaw = ohms;
        if (element != null) {
            element.setFlaw(ohms);
        }
    }

    public boolean isOverheated() {
        return temperatureC > gauge.maxTemperatureC;
    }

    public boolean touches(long device) {
        return a.device() == device || b.device() == device;
    }
}
