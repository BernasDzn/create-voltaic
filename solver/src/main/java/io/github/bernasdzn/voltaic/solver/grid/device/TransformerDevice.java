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
import io.github.bernasdzn.voltaic.solver.ac.element.AcTransformer;
import io.github.bernasdzn.voltaic.solver.grid.Device;

/**
 * A two-winding transformer. Port 0 (terminals 0, 1) is the primary, port 1
 * (terminals 2, 3) the secondary; the windings are isolated. Transformers only
 * work on AC: a DC network wired to one is a mixed-domain fault.
 *
 * <p>The tap changer shifts the secondary voltage in 5% steps, up to 10% either way.
 */
public class TransformerDevice extends Device {
    public static final double TAP_STEP = 0.05;
    public static final int MAX_TAP = 2;

    private final double primaryVoltage;
    private final double secondaryVoltage;
    private final double ratedVa;
    private final double ratedHz;
    private int tap;
    private AcTransformer element;
    private double primaryReading;
    private double secondaryReading;
    private double primaryCurrent;
    private double secondaryCurrent;
    private double throughPower;
    private double losses;

    public TransformerDevice(long id, double primaryVoltage, double secondaryVoltage, double ratedVa, double ratedHz) {
        super(id);
        if (!(primaryVoltage > 0) || !(secondaryVoltage > 0) || !(ratedVa > 0)) {
            throw new IllegalArgumentException("bad transformer rating");
        }
        this.primaryVoltage = primaryVoltage;
        this.secondaryVoltage = secondaryVoltage;
        this.ratedVa = ratedVa;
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
    protected void build(Circuit circuit, int[] terminalNodes) {
        throw new UnsupportedOperationException("transformers only work on AC");
    }

    @Override
    protected void buildAc(AcCircuit circuit, int[] t) {
        element = circuit.add(AcTransformer.rated(t[0], t[1], t[2], t[3],
            primaryVoltage, secondaryVoltage, ratedVa, ratedHz));
        element.setRatio(ratio());
    }

    public double primaryVoltage() {
        return primaryVoltage;
    }

    public double secondaryVoltage() {
        return secondaryVoltage;
    }

    public double ratedVa() {
        return ratedVa;
    }

    public double ratedHz() {
        return ratedHz;
    }

    public int tap() {
        return tap;
    }

    /** Tap position from -{@link #MAX_TAP} to +{@link #MAX_TAP}; positive raises the secondary voltage. */
    public void setTap(int tap) {
        this.tap = Math.max(-MAX_TAP, Math.min(MAX_TAP, tap));
        if (element != null) {
            element.setRatio(ratio());
        }
    }

    private double ratio() {
        return primaryVoltage / (secondaryVoltage * (1 + TAP_STEP * tap));
    }

    @Override
    protected void afterAcStep(double dt) {
        primaryReading = element.primaryVoltage().abs();
        secondaryReading = element.secondaryVoltage().abs();
        primaryCurrent = element.primaryCurrent().abs();
        secondaryCurrent = element.secondaryCurrent().abs();
        throughPower = element.secondaryVoltage().times(element.secondaryCurrent().conj()).re();
        losses = element.power().re();
    }

    /** RMS voltage across the primary at the last solve. */
    public double primaryReading() {
        return primaryReading;
    }

    public double secondaryReading() {
        return secondaryReading;
    }

    public double primaryCurrent() {
        return primaryCurrent;
    }

    public double secondaryCurrent() {
        return secondaryCurrent;
    }

    /** Real power delivered by the secondary, in watts. */
    public double throughPower() {
        return throughPower;
    }

    /** Copper losses, in watts: they heat the transformer. */
    public double losses() {
        return losses;
    }

    /** Secondary current as a fraction of rated. */
    public double loadFraction() {
        return secondaryCurrent * secondaryVoltage / ratedVa;
    }
}
