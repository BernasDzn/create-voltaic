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

import io.github.bernasdzn.voltaic.solver.ac.AcCircuit;
import io.github.bernasdzn.voltaic.solver.ac.AcElement;
import io.github.bernasdzn.voltaic.solver.ac.element.RlcBranch;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import java.util.Random;

/**
 * An electric arc furnace with its furnace transformer, seen from the supply:
 * the arc is a resistance that wanders from moment to moment as the arcs
 * lengthen and short out on the scrap, behind the transformer's large leakage
 * reactance. That gives the poor power factor (about 0.75) and the flicker
 * that arc furnaces are notorious for: lamps on the same line dip and flutter.
 * With the electrodes raised it draws only the transformer's magnetising current.
 */
public class ArcFurnaceDevice extends TwoTerminalDevice<Resistor> {
    /** Arc resistance and furnace reactance at full power, per unit of the rating. */
    private static final double ARC_R_PU = 0.75;
    private static final double REACTANCE_PU = 0.66;
    /** How much the arc resistance wanders each tick. */
    private static final double FLICKER = 0.12;
    private static final double IDLE_RESISTANCE = 1e5;

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedHz;
    private final Random random = new Random();
    private boolean arcing;
    private RlcBranch load;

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

    private double baseImpedance() {
        return ratedVoltage * ratedVoltage / ratedVa;
    }

    private void apply(double wander) {
        if (load == null) {
            return;
        }
        double zb = baseImpedance();
        load.setResistance(arcing ? ARC_R_PU * zb * wander : IDLE_RESISTANCE);
        load.setInductance(REACTANCE_PU * zb / (2 * Math.PI * ratedHz));
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        load = circuit.add(new RlcBranch(a, b, IDLE_RESISTANCE, 0, 0));
        apply(1);
        return load;
    }

    @Override
    protected void afterAcStep(double dt) {
        super.afterAcStep(dt);
        apply(1 + FLICKER * (2 * random.nextDouble() - 1));
    }
}
