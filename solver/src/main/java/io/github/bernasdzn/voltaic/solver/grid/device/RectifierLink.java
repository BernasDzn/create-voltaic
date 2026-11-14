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
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.IdealTransformer;
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.PowerMeter;

import java.util.function.DoubleSupplier;

/**
 * A mercury-arc rectifier set: its transformer, four valves in a bridge and a
 * smoothing reactor, joining an AC side and a DC side that share one network.
 *
 * <p>Nothing here is a rule about power: the valves are real one-way conductors with a
 * steady arc drop of about {@link #ARC_DROP} volts, the transformer's leakage makes
 * the valves overlap as they hand over (commutation), and the reactor smooths the
 * pulsing output. So the DC voltage falls as the load rises, the AC side draws a
 * squarish, lagging current full of harmonics, and nothing flows back from DC to AC.
 *
 * <p>The block is two devices, {@link AcSide} (terminals: line, return) and
 * {@link DcSide} (terminals: +, -), linked so they always share a network.
 */
public final class RectifierLink {
    /** Arc drop of each valve at rated current. */
    public static final double ARC_DROP = 18;
    /** Leakage reactance of the rectifier transformer, per unit. */
    public static final double LEAKAGE_PU = 0.06;
    /** Resistance of the transformer and reactor, per unit of the DC rating. */
    public static final double RESISTANCE_PU = 0.02;
    /** Smoothing reactor: its reactance at the supply frequency over the rated load resistance. */
    public static final double REACTOR_PU = 1.0;
    private static final double RATED_HZ = 50;

    private final double ratedAcVoltage;
    private final double ratedDcVoltage;
    private final double ratedWatts;
    private final AcSide acSide;
    private final DcSide dcSide;
    private volatile double dcPower;
    private PowerMeter acMeter;
    private PowerMeter dcMeter;
    private SeriesRl reactor;
    private SeriesRl leakage;
    private double reactorCurrent;
    private double leakageCurrent;

    public RectifierLink(long acId, long dcId, double ratedAcVoltage, double ratedDcVoltage, double ratedWatts) {
        if (!(ratedAcVoltage > 0) || !(ratedDcVoltage > 0) || !(ratedWatts > 0)) {
            throw new IllegalArgumentException("bad rectifier rating");
        }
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

    /** DC power delivered over the last tick, in watts. */
    public double dcPower() {
        return dcPower;
    }

    /** Fraction of the rating in use. */
    public double loadFraction() {
        return dcPower / ratedWatts;
    }

    /** Builds the whole set, from the DC side, once both halves have their nodes. */
    private void buildSet(Circuit circuit, int[] ac, int[] dc) {
        double ratedCurrent = ratedWatts / ratedDcVoltage;
        double rLoad = ratedDcVoltage / ratedCurrent;
        double w = 2 * Math.PI * RATED_HZ;
        // secondary voltage for rated DC at rated load: a bridge gives 0.9 V rms, less
        // two arc drops, the commutation overlap and the resistance
        double secondary = (ratedDcVoltage * (1 + RESISTANCE_PU + LEAKAGE_PU * 0.9) + 2 * ARC_DROP) / 0.9;
        double zs = secondary * secondary / (ratedWatts * 1.11);
        int p = circuit.addNode(), q = circuit.addNode(), plus = circuit.addNode();
        IdealTransformer transformer = circuit.add(new IdealTransformer(ac[0], ac[1], p, q,
            ratedAcVoltage / secondary));
        int pl = circuit.addNode();
        leakage = circuit.add(new SeriesRl(p, pl, 0.5 * RESISTANCE_PU * rLoad, LEAKAGE_PU * zs / w, leakageCurrent));
        // the valves: arc drop ~ARC_DROP volts at rated current, next to nothing backward
        double n = 30;
        double is = ratedCurrent / Math.exp(ARC_DROP / (n * Diode.VT));
        circuit.add(new Diode(pl, plus, is, n, 0));
        circuit.add(new Diode(q, plus, is, n, 0));
        circuit.add(new Diode(dc[1], pl, is, n, 0));
        circuit.add(new Diode(dc[1], q, is, n, 0));
        reactor = circuit.add(new SeriesRl(plus, dc[0], 0.5 * RESISTANCE_PU * rLoad, REACTOR_PU * rLoad / w,
            reactorCurrent));
        acMeter = acSide.measurePowerHere(() -> circuit.nodeVoltage(ac[0]) - circuit.nodeVoltage(ac[1]),
            transformer::current);
        dcMeter = dcSide.measurePowerHere(() -> circuit.nodeVoltage(dc[0]) - circuit.nodeVoltage(dc[1]),
            reactor::current);
    }

    /** The AC half: the rectifier transformer's primary. */
    public final class AcSide extends Device {
        private double voltage;
        private double current;
        private double power;
        private double powerFactor = 1;

        AcSide(long id) {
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
        public Domain domain() {
            return Domain.AC;
        }

        @Override
        public Device[] linkedDevices() {
            return new Device[] {dcSide};
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            // the DC side builds the set
        }

        PowerMeter measurePowerHere(DoubleSupplier v, DoubleSupplier i) {
            return measurePower(v, i);
        }

        @Override
        protected void afterStep(double dt) {
            voltage = acMeter.voltage().rms();
            current = acMeter.current().rms();
            power = acMeter.power();
            powerFactor = acMeter.powerFactor();
        }

        /** RMS supply voltage over the last tick. */
        public double voltage() {
            return voltage;
        }

        /** RMS current drawn from the supply over the last tick. */
        public double current() {
            return current;
        }

        /** Real power drawn from the supply, watts. */
        public double power() {
            return power;
        }

        /** True power factor at the supply (harmonics lower it too). */
        public double powerFactor() {
            return powerFactor;
        }
    }

    /** The DC half: valves, reactor and output. */
    public final class DcSide extends Device {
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
        public Domain domain() {
            return Domain.DC;
        }

        @Override
        public Device[] linkedDevices() {
            return new Device[] {acSide};
        }

        PowerMeter measurePowerHere(DoubleSupplier v, DoubleSupplier i) {
            return measurePower(v, i);
        }

        @Override
        protected void build(Circuit circuit, int[] t) {
            buildSet(circuit, terminalNodesOf(acSide), t);
        }

        @Override
        protected void afterStep(double dt) {
            reactorCurrent = reactor.current();
            leakageCurrent = leakage.current();
            voltage = dcMeter.voltage().mean();
            current = dcMeter.current().mean();
            dcPower = dcMeter.power();
        }

        /** Mean output voltage over the last tick. */
        public double voltage() {
            return voltage;
        }

        /** Mean output current over the last tick, out of the positive terminal. */
        public double current() {
            return current;
        }
    }
}
