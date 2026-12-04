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
import io.github.bernasdzn.voltaic.solver.element.ResidualCurrentBreaker;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * An earth-leakage breaker (a residual current device): two poles, line and neutral,
 * through one sensing core. Terminals: line in (0), neutral in (1), line out (2), neutral
 * out (3); so port 0 is the supply side and port 1 the load side. It trips when current
 * leaks to earth anywhere downstream, through a faulty frame or a person, long before a
 * fuse could notice. See {@link ResidualCurrentBreaker}.
 */
public class EarthLeakageBreakerDevice extends Device {
    /** The sensitivities on the selector: personal protection, then fire protection. */
    public static final double[] SENSITIVITIES = {0.03, 0.1, 0.3};

    private final double ratedVolts;
    private final double sensitivity;
    private boolean closed;
    private boolean tripped;
    private boolean test;
    private double meanSquare;
    private double latch;
    private ResidualCurrentBreaker element;
    private Signal residual;
    private Signal load;
    private double residualReading;
    private double loadReading;

    public EarthLeakageBreakerDevice(long id, double ratedVolts, double sensitivity, boolean closed) {
        super(id);
        if (!(ratedVolts > 0) || !(sensitivity > 0)) {
            throw new IllegalArgumentException("bad earth leakage breaker rating");
        }
        this.ratedVolts = ratedVolts;
        this.sensitivity = sensitivity;
        this.closed = closed;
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
    public boolean hearsSwings() {
        return false;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        // the test resistor draws 2.5 times the rated residual at the rated voltage
        element = circuit.add(new ResidualCurrentBreaker(t[0], t[1], t[2], t[3], sensitivity,
            ratedVolts / (2.5 * sensitivity), closed));
        element.restore(meanSquare, latch);
        element.setTest(test);
        residual = measure(() -> element.residual());
        load = measure(element::current);
    }

    public double ratedVolts() {
        return ratedVolts;
    }

    /** Rated residual current IΔn, A. */
    public double sensitivity() {
        return sensitivity;
    }

    public boolean isClosed() {
        return closed;
    }

    public boolean isTripped() {
        return tripped;
    }

    /** Closes (resetting a trip) or opens it by hand. */
    public void setClosed(boolean c) {
        closed = c;
        if (c) {
            tripped = false;
        }
        if (element != null) {
            element.setClosed(c);
        }
    }

    /** Holds the test button in, or releases it. */
    public void setTest(boolean t) {
        test = t;
        if (element != null) {
            element.setTest(t);
        }
    }

    public boolean isTestHeld() {
        return test;
    }

    public void restore(boolean closed, boolean tripped) {
        this.closed = closed;
        this.tripped = tripped;
    }

    @Override
    protected void afterStep(double dt) {
        if (element == null) {
            return;
        }
        closed = element.isClosed();
        if (element.isTripped()) {
            tripped = true;
        }
        meanSquare = element.meanSquare();
        latch = element.latch();
        residualReading = residual.rms();
        loadReading = load.rms();
    }

    /** RMS residual current through the core over the last tick, A. */
    public double residualCurrent() {
        return residualReading;
    }

    /** RMS line current over the last tick, A. */
    public double loadCurrent() {
        return loadReading;
    }
}
