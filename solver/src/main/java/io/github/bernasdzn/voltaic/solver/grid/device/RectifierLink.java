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
import io.github.bernasdzn.voltaic.solver.ac.AcElement;
import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.ac.element.Admittance;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.VoltageSource;
import io.github.bernasdzn.voltaic.solver.grid.Device;

/**
 * A mercury-arc rectifier, which joins an AC network to a DC one. It is two
 * devices, one in each network, that exchange their operating point once a tick:
 * <ul>
 *   <li>the {@link #acSide() AC side} is a load drawing the DC side's power plus
 *   the arc losses, at a lagging power factor;</li>
 *   <li>the {@link #dcSide() DC side} is a source whose EMF follows the AC
 *   voltage, behind a valve that only lets current out of its positive terminal.</li>
 * </ul>
 * The one-tick lag is invisible in play and keeps each network's solve independent.
 * The two sides may be solved on different threads, so the exchanged values are volatile.
 */
public final class RectifierLink {
    public static final double EFFICIENCY = 0.96;
    public static final double POWER_FACTOR = 0.9;
    /** Internal resistance in per unit of the DC rating. */
    public static final double RESISTANCE_PU = 0.03;
    private static final double SMOOTHING_SECONDS = 0.25;

    private final double ratedAcVoltage;
    private final double ratedDcVoltage;
    private final double ratedWatts;
    private final AcSide acSide;
    private final DcSide dcSide;
    private volatile double acVoltage;
    private volatile double acFrequency;
    private volatile double dcPower;

    public RectifierLink(long acId, long dcId, double ratedAcVoltage, double ratedDcVoltage, double ratedWatts) {
        this.ratedAcVoltage = ratedAcVoltage;
        this.ratedDcVoltage = ratedDcVoltage;
        this.ratedWatts = ratedWatts;
        acSide = new AcSide(acId);
        dcSide = new DcSide(dcId);
    }

    public AcSide acSide() {
        return acSide;
    }

    public DcSide dcSide() {
        return dcSide;
    }

    public double ratedAcVoltage() {
        return ratedAcVoltage;
    }

    public double ratedDcVoltage() {
        return ratedDcVoltage;
    }

    public double ratedWatts() {
        return ratedWatts;
    }

    /** DC power delivered at the last step, in watts. */
    public double dcPower() {
        return dcPower;
    }

    /** Fraction of the rating in use. */
    public double loadFraction() {
        return dcPower / ratedWatts;
    }

    /** EMF of the DC side for the AC voltage last seen. No frequency means no AC: nothing to rectify. */
    double dcEmf() {
        return acFrequency > 0 ? ratedDcVoltage * acVoltage / ratedAcVoltage : 0;
    }

    /** The AC half: a constant-power load following the DC side's demand. */
    public final class AcSide extends TwoTerminalDevice<Resistor> {
        private Admittance load;
        private double demand;

        AcSide(long id) {
            super(id);
        }

        public RectifierLink link() {
            return RectifierLink.this;
        }

        @Override
        public Domain domain() {
            return Domain.AC;
        }

        @Override
        protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
            load = circuit.add(new Admittance(a, b, admittance()));
            return load;
        }

        private Complex admittance() {
            double v = acVoltage;
            if (v < 1) {
                return Complex.ZERO;
            }
            double g = demand / EFFICIENCY / (v * v);
            double b = g * Math.tan(Math.acos(POWER_FACTOR));
            return new Complex(g, -b);
        }

        @Override
        protected void afterAcStep(double dt) {
            super.afterAcStep(dt);
            acVoltage = voltage();
            acFrequency = network() == null ? 0 : network().frequency();
            demand += (Math.max(0, dcPower) - demand) * (1 - Math.exp(-dt / SMOOTHING_SECONDS));
            load.setAdmittance(admittance());
        }
    }

    /** The DC half: EMF, internal resistance and the valve. */
    public final class DcSide extends Device {
        private VoltageSource emf;
        private Diode valve;
        private double voltage;
        private double current;

        DcSide(long id) {
            super(id);
        }

        public RectifierLink link() {
            return RectifierLink.this;
        }

        @Override
        public int terminalCount() {
            return 2;
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            int x = circuit.addNode(), y = circuit.addNode();
            double r = RESISTANCE_PU * ratedDcVoltage * ratedDcVoltage / ratedWatts;
            emf = circuit.add(new VoltageSource(t[1], x, dcEmf()));
            circuit.add(new Resistor(x, y, r));
            valve = circuit.add(new Diode(y, t[0], 1e-9, 2, 0));
        }

        @Override
        protected void afterStep(double dt) {
            current = valve.current();
            voltage = network().voltage(this, 0) - network().voltage(this, 1);
            dcPower = voltage * current;
            emf.setVoltage(dcEmf());
        }

        /** Output voltage at the last step. */
        public double voltage() {
            return voltage;
        }

        /** Output current at the last step, out of the positive terminal. */
        public double current() {
            return current;
        }
    }
}
