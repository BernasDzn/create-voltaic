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
import io.github.bernasdzn.voltaic.solver.element.IdealTransformer;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SaturableInductor;
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

/**
 * A power transformer, solved as what it is: two windings coupled through an iron
 * core. Terminals: primary (0, 1), secondary (2, 3).
 *
 * <p>The model is the classic T: each winding's resistance and leakage inductance in
 * series, an ideal transformer between them, and on the primary side the core: an
 * iron-loss resistance and a magnetizing inductance that saturates. So a loaded
 * transformer drops a few percent and warms with I&sup2;R; an idle one draws a little
 * lagging magnetizing current; one switched on at a voltage zero can draw an inrush
 * several times its rating for a few cycles; and one fed DC saturates and takes a
 * current only its winding resistance limits.
 */
public class TransformerDevice extends Device {
    public static final double TAP_STEP = 0.05;
    public static final int MAX_TAP = 2;
    /** Each winding's resistance, per unit. */
    public static final double WINDING_RESISTANCE_PU = 0.005;
    /** Each winding's leakage reactance, per unit (5 % impedance in all). */
    public static final double LEAKAGE_REACTANCE_PU = 0.025;
    /** Magnetizing current at rated voltage, per unit (below the knee). */
    public static final double MAGNETIZING_PU = 0.015;
    /** Iron losses at rated voltage, per unit. */
    public static final double IRON_LOSS_PU = 0.004;
    /** Peak flux at the saturation knee over the peak flux at rated voltage. */
    public static final double KNEE = 1.2;
    public static final double SATURATION_EXPONENT = 10;

    private final double primaryVoltage;
    private final double secondaryVoltage;
    private final double ratedVa;
    private final double ratedHz;
    private int tap;
    private IdealTransformer ideal;
    private SeriesRl primary;
    private SeriesRl secondary;
    private SaturableInductor core;
    private PowerMeter primaryMeter;
    private PowerMeter secondaryMeter;
    // state kept across rebuilds
    private double primaryWindingCurrent;
    private double secondaryWindingCurrent;
    private double flux;
    // readouts
    private double primaryReading;
    private double secondaryReading;
    private double primaryCurrent;
    private double secondaryCurrent;
    private double throughPower;
    private double losses;
    private double saturation;

    public TransformerDevice(long id, double primaryVoltage, double secondaryVoltage, double ratedVa, double ratedHz) {
        super(id);
        if (!(primaryVoltage > 0) || !(secondaryVoltage > 0) || !(ratedVa > 0) || !(ratedHz > 0)) {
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
    protected void build(Circuit circuit, int[] t) {
        double w = 2 * Math.PI * ratedHz;
        double zp = primaryVoltage * primaryVoltage / ratedVa;
        double zs = secondaryVoltage * secondaryVoltage / ratedVa;
        int m = circuit.addNode();
        int x = circuit.addNode();
        primary = circuit.add(new SeriesRl(t[0], m, WINDING_RESISTANCE_PU * zp, LEAKAGE_REACTANCE_PU * zp / w,
            primaryWindingCurrent));
        double lm = zp / MAGNETIZING_PU / w;
        double kneeFlux = KNEE * Math.sqrt(2) * primaryVoltage / w;
        core = circuit.add(new SaturableInductor(m, t[1], lm, kneeFlux, SATURATION_EXPONENT, flux));
        circuit.add(new Resistor(m, t[1], zp / IRON_LOSS_PU));
        ideal = circuit.add(new IdealTransformer(m, t[1], x, t[3], ratio()));
        secondary = circuit.add(new SeriesRl(x, t[2], WINDING_RESISTANCE_PU * zs, LEAKAGE_REACTANCE_PU * zs / w,
            secondaryWindingCurrent));
        primaryMeter = measurePower(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]), primary::current);
        secondaryMeter = measurePower(() -> circuit.nodeVoltage(t[2]) - circuit.nodeVoltage(t[3]),
            secondary::current);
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
        if (ideal != null) {
            ideal.setRatio(ratio());
        }
    }

    private double ratio() {
        return primaryVoltage / (secondaryVoltage * (1 + TAP_STEP * tap));
    }

    @Override
    protected void afterStep(double dt) {
        primaryWindingCurrent = primary.current();
        secondaryWindingCurrent = secondary.current();
        flux = core.flux();
        primaryReading = primaryMeter.voltage().reading();
        secondaryReading = secondaryMeter.voltage().reading();
        primaryCurrent = primaryMeter.current().reading();
        secondaryCurrent = secondaryMeter.current().reading();
        throughPower = secondaryMeter.power(); // the secondary current flows out of its + terminal
        losses = primaryMeter.power() - throughPower;
        saturation = core.saturation();
    }

    /** RMS voltage across the primary over the last tick. */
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

    /** Copper and iron losses, in watts: they heat the transformer. */
    public double losses() {
        return losses;
    }

    /** Core flux over the saturation knee at the end of the last tick: past 1 it saturates. */
    public double saturation() {
        return saturation;
    }

    /** Secondary current as a fraction of rated. */
    public double loadFraction() {
        return Math.abs(secondaryCurrent) * secondaryVoltage / ratedVa;
    }
}
