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
import io.github.bernasdzn.voltaic.solver.element.ArcGap;
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;

import java.util.Random;

/**
 * An electric arc furnace with its furnace transformer, seen from the supply: the
 * transformer's large leakage reactance in series with the arcs themselves
 * ({@link ArcGap}). An arc holds its voltage nearly flat whatever the current, goes
 * out at every current zero and strikes again, so the furnace draws a distorted,
 * lagging current (power factor around 0.75) full of harmonics; the arcs lengthen and
 * short out on the scrap from moment to moment, which is the flicker that makes lamps
 * on the same line dip and flutter. With the electrodes raised there is no arc: the
 * furnace draws next to nothing.
 */
public class ArcFurnaceDevice extends TwoTerminalDevice<ArcGap> {
    /** Arc voltage at the electrodes' working length, as a fraction of the rated RMS voltage. */
    private static final double ARC_VOLTAGE_PU = 0.83;
    /** The furnace transformer's leakage reactance, per unit of the rating. */
    private static final double REACTANCE_PU = 0.66;
    private static final double RESISTANCE_PU = 0.02;
    /** How much the arc length wanders each tick. */
    private static final double FLICKER = 0.12;
    private static final double OPEN_RESISTANCE = 1e7;

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedHz;
    private final Random random = new Random();
    private boolean arcing;
    private SeriesRl reactor;
    private int lineNode;
    private int returnNode;
    private Circuit circuit;
    private double reactorCurrent;

    public ArcFurnaceDevice(long id, double ratedVoltage, double ratedVa, double ratedHz) {
        super(id);
        this.ratedVoltage = ratedVoltage;
        this.ratedVa = ratedVa;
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

    public boolean isArcing() {
        return arcing;
    }

    /** Lowers the electrodes to strike the arcs, or raises them. */
    public void setArcing(boolean arcing) {
        this.arcing = arcing;
        apply(1);
    }

    private void apply(double wander) {
        if (element != null) {
            element.setArcVoltage(arcing ? ARC_VOLTAGE_PU * ratedVoltage * wander : 0);
        }
    }

    @Override
    protected ArcGap createElement(Circuit circuit, int a, int b) {
        double zb = ratedVoltage * ratedVoltage / ratedVa;
        int m = circuit.addNode();
        this.circuit = circuit;
        lineNode = a;
        returnNode = b;
        reactor = circuit.add(new SeriesRl(a, m, RESISTANCE_PU * zb, REACTANCE_PU * zb / (2 * Math.PI * ratedHz),
            reactorCurrent));
        ArcGap arc = circuit.add(new ArcGap(m, b, arcing ? ARC_VOLTAGE_PU * ratedVoltage : 0, 0.01 * zb,
            OPEN_RESISTANCE));
        return arc;
    }

    @Override
    protected double elementVoltage() {
        return circuit.nodeVoltage(lineNode) - circuit.nodeVoltage(returnNode);
    }

    @Override
    protected double elementCurrent() {
        return reactor.current();
    }

    @Override
    protected void beforeStep(double dt) {
        apply(1 + FLICKER * (2 * random.nextDouble() - 1));
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        reactorCurrent = reactor.current();
    }
}
