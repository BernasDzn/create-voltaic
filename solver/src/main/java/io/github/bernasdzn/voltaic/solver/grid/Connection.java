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
    double current;
    /** The wire's current over the last tick, measured sub-step by sub-step. */
    Signal signal;
    Wire element;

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

    public double temperatureC() {
        return temperatureC;
    }

    /** Restores saved temperature (e.g. when loading a world). */
    public void setTemperatureC(double temperatureC) {
        this.temperatureC = temperatureC;
    }

    public boolean isOverheated() {
        return temperatureC > gauge.maxTemperatureC;
    }

    public boolean touches(long device) {
        return a.device() == device || b.device() == device;
    }
}
