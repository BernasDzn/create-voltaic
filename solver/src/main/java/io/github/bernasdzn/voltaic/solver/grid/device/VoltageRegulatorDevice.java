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
import io.github.bernasdzn.voltaic.solver.element.CarbonPile;
import io.github.bernasdzn.voltaic.solver.element.Diode;
import io.github.bernasdzn.voltaic.solver.element.Inductor;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * A carbon-pile automatic voltage regulator. Terminals: sense + (0) and - (1), wired
 * across the voltage to hold; pile (2, 3), wired in series with the machine's field.
 *
 * <p>The sense circuit is a trimming resistor, a bridge of four metal rectifiers and the
 * regulator's coil, wound for the voltage it is set to hold. The coil pulls its armature
 * against the spring with a force that goes with the square of its current, so the
 * armature balances at one voltage. The rectifier makes the coil's current one-way, and
 * the coil's own inductance smooths it, so on AC the pull doesn't pulse at twice the
 * frequency (it would shake the pile); on DC it makes the sense terminals' polarity not
 * matter. Like any rectifier instrument it responds to the mean of the rectified wave, so
 * its scale has an AC calibration as well as a DC one ({@link #SINE_FORM_FACTOR}); it uses
 * whichever matches what it sensed. The armature works the {@link CarbonPile} (see there).
 *
 * <p>It holds a dynamo or alternator within about &plusmn;2 % of its setting from no load
 * to full load and across shaft speeds, as long as the pile's range of resistance is
 * enough to move the field that far: a pile fully squeezed still has {@link #PILE_MIN}
 * ohms, fully released {@link #PILE_MAX}.
 */
public class VoltageRegulatorDevice extends Device {
    /** Coil current at which the armature balances at mid travel, amps. */
    public static final double PULL_AMPS = 0.025;
    /** Share of the sense circuit's resistance that is the coil; the rest is the trimmer. */
    public static final double COIL_SHARE = 0.85;
    /** The coil's L/R: a coil wound for a voltage has many turns, so a long one. */
    public static final double COIL_SECONDS = 0.06;
    /** Forward drop of the two rectifiers in the bridge's path, volts. */
    public static final double BRIDGE_DROP = 1.4;
    /** Mean of a rectified sine over its RMS: an AC setting is calibrated by it. */
    public static final double SINE_FORM_FACTOR = 2 * Math.sqrt(2) / Math.PI;
    /** Spring rise over the full stroke, as a share of the balancing pull: &plusmn;2 % in volts. */
    public static final double SPRING_RISE = 0.08;
    public static final double NATURAL_HZ = 20;
    public static final double DAMPING = 0.7;
    public static final double PILE_MIN = 4;
    public static final double PILE_MAX = 240;
    public static final double MIN_SETPOINT = 20;
    public static final double MAX_SETPOINT = 3000;

    private final CarbonPile.State pileState = new CarbonPile.State();
    private double setpoint;
    private Resistor setResistor;
    private Resistor coilResistance;
    private Inductor coil;
    private CarbonPile pile;
    private Signal pileCurrent;
    private double heldCoilCurrent;
    private boolean acScale;
    private Signal senseSignal;
    // readouts
    private double sensed;
    private double pileOhms = PILE_MIN;
    private double pileAmps;
    private double travel;

    public VoltageRegulatorDevice(long id, double setpoint) {
        super(id);
        this.setpoint = clamp(setpoint);
    }

    private static double clamp(double v) {
        return Math.max(MIN_SETPOINT, Math.min(MAX_SETPOINT, v));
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

    public double setpoint() {
        return setpoint;
    }

    /** The voltage it holds, volts (DC, or RMS on AC). */
    public void setSetpoint(double volts) {
        this.setpoint = clamp(volts);
        if (setResistor != null) {
            setResistor.setResistance(senseOhms() * (1 - COIL_SHARE));
            coilResistance.setResistance(senseOhms() * COIL_SHARE);
            coil.setInductance(senseOhms() * COIL_SHARE * COIL_SECONDS);
        }
    }

    /** Resistance of the whole sense circuit: the setting, less the bridge's drop, over the pull current. */
    private double senseOhms() {
        double meanVolts = acScale ? setpoint * SINE_FORM_FACTOR : setpoint;
        return Math.max(10, (meanVolts - BRIDGE_DROP) / PULL_AMPS);
    }

    /** Whether it is reading on its AC scale. */
    public boolean acScale() {
        return acScale;
    }

    public void setAcScale(boolean ac) {
        if (ac != acScale) {
            acScale = ac;
            setSetpoint(setpoint);
        }
    }

    public CarbonPile.State pileState() {
        return pileState;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        // trimmer from sense +, bridge between its far end and sense -, coil across the bridge's DC side
        int ac = circuit.addNode();
        int dcPos = circuit.addNode();
        int dcNeg = circuit.addNode();
        int mid = circuit.addNode();
        double ohms = senseOhms();
        setResistor = circuit.add(new Resistor(t[0], ac, ohms * (1 - COIL_SHARE)));
        circuit.add(Diode.rectifier(ac, dcPos));
        circuit.add(Diode.rectifier(t[1], dcPos));
        circuit.add(Diode.rectifier(dcNeg, ac));
        circuit.add(Diode.rectifier(dcNeg, t[1]));
        coilResistance = circuit.add(new Resistor(dcPos, mid, ohms * COIL_SHARE));
        coil = circuit.add(new Inductor(mid, dcNeg, ohms * COIL_SHARE * COIL_SECONDS, heldCoilCurrent, false));
        pile = circuit.add(new CarbonPile(t[2], t[3], PILE_MIN, PILE_MAX, coil, PULL_AMPS, SPRING_RISE, NATURAL_HZ,
            DAMPING, pileState));
        pileCurrent = measure(pile::current);
        senseSignal = measure(() -> circuit.nodeVoltage(t[0]) - circuit.nodeVoltage(t[1]));
    }

    @Override
    protected void afterStep(double dt) {
        heldCoilCurrent = coil.current();
        sensed = network().voltageBetween(this, 0, 1);
        if (senseSignal.rms() > 5) {
            setAcScale(senseSignal.isAlternating());
        }
        pileOhms = pile.resistance();
        travel = pile.travel();
        pileAmps = pileCurrent.reading();
    }

    /** Voltage across the sense terminals over the last tick. */
    public double sensedVoltage() {
        return sensed;
    }

    public double pileResistance() {
        return pileOhms;
    }

    /** Field current through the pile over the last tick. */
    public double pileCurrent() {
        return pileAmps;
    }

    /** Armature travel: 0 pile squeezed (full field), 1 released (field weakened). */
    public double travel() {
        return travel;
    }
}
