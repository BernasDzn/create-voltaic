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
import io.github.bernasdzn.voltaic.solver.element.DcMachine;
import io.github.bernasdzn.voltaic.solver.element.FieldWinding;
import io.github.bernasdzn.voltaic.solver.element.Magnetization;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.SynchronousMachine;
import io.github.bernasdzn.voltaic.solver.element.WoundDcMachine;

/**
 * An alternator: a single-phase synchronous machine driven by a Create shaft. Its
 * EMF is a real sine from the rotor angle, so the network carries actual 50&nbsp;Hz
 * waves; see {@link SynchronousMachine} for the electrical and mechanical model.
 * Terminal 0 is the line (positive), 1 the return; 2 and 3 are the rotor's field winding
 * (F+, F-), on the slip rings.
 *
 * <p>The EMF comes from a real field: a winding with its own resistance and saturating
 * inductance, whose current sets the flux. While nothing is wired to the field terminals
 * the machine's own shaft-mounted exciter feeds it: a small self-excited shunt dynamo,
 * through the field rheostat that {@link #setExcitation} turns. Wire the field out and the
 * exciter's connection is off; the field then takes whatever DC the player feeds it, for
 * instance through a voltage regulator from a separate exciter.
 *
 * <p>The shaft acts as the governor's set point: at no load the rotor turns at the
 * shaft's speed; under load it slows by up to {@link #DROOP} (4&nbsp;% at full load),
 * which is how machines in parallel share load.
 */
public class AlternatorDevice extends TwoTerminalDevice<SynchronousMachine> {
    /** Field power at rated excitation, as a share of the rating. */
    public static final double FIELD_POWER = 0.015;
    /** Voltage of the shaft exciter, and what the field rheostat is marked for. */
    public static final double EXCITER_VOLTS = 125;
    /** Share of the exciter's voltage the main field winding takes at rated excitation (the rest is rheostat). */
    public static final double FIELD_WINDING_SHARE = 0.6;
    /** The rotor field's own time constant below the knee, seconds. */
    public static final double FIELD_SECONDS = 1.0;
    public static final double EXCITER_FIELD_SECONDS = 0.3;
    /** Synchronous reactance in per unit: stiff enough to hold voltage, soft enough to share load. */
    public static final double SYNCHRONOUS_REACTANCE_PU = 0.3;
    /** Transient reactance in per unit: what a sudden fault or an out-of-phase closure first meets. */
    public static final double TRANSIENT_REACTANCE_PU = 0.15;
    public static final double TRANSIENT_SECONDS = 0.8;
    public static final double ARMATURE_RESISTANCE_PU = 0.01;
    /** Inertia constant: stored energy at rated speed over the rating. */
    public static final double INERTIA_SECONDS = 3;
    /** Speed drop at rated torque. */
    public static final double DROOP = 0.04;

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedRpm;
    private final double ratedHz;
    private double rpm;
    private boolean coasting;
    private double excitation = 1;
    private final SynchronousMachine.State state = new SynchronousMachine.State();
    private final FieldWinding.State fieldState = new FieldWinding.State();
    private final WoundDcMachine.State exciterState = new WoundDcMachine.State();
    private final Magnetization curve = Magnetization.typical();
    private final WoundDcMachineDevice.Rating exciterRating;
    private boolean selfExcited = true;
    private FieldWinding field;
    private WoundDcMachine exciter;
    private Resistor rheostat;
    private double outputPower;
    private double fieldFlux;
    private double fieldCurrent;

    public AlternatorDevice(long id, double ratedVoltage, double ratedVa, double ratedRpm, double ratedHz) {
        super(id, false, 1);
        if (!(ratedVoltage > 0) || !(ratedVa > 0) || !(ratedRpm > 0) || !(ratedHz > 0)) {
            throw new IllegalArgumentException("bad alternator rating");
        }
        this.ratedVoltage = ratedVoltage;
        this.ratedVa = ratedVa;
        this.ratedRpm = ratedRpm;
        this.ratedHz = ratedHz;
        this.exciterRating = new WoundDcMachineDevice.Rating(EXCITER_VOLTS, ratedRpm, 2 * ratedFieldCurrent(), 0.05,
            0.04, EXCITER_FIELD_SECONDS, true);
    }

    /** Main field current at rated excitation, amps. */
    public double ratedFieldCurrent() {
        return FIELD_POWER * ratedVa / EXCITER_VOLTS;
    }

    /** Resistance of the rotor's field winding, ohms. */
    public double fieldResistance() {
        return FIELD_WINDING_SHARE * EXCITER_VOLTS / ratedFieldCurrent();
    }

    /** Whether its shaft exciter fed the field at the last network build (nothing wired to F+/F-). */
    public boolean isSelfExcited() {
        return selfExcited;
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

    public double ratedRpm() {
        return ratedRpm;
    }

    public double ratedHz() {
        return ratedHz;
    }

    /** Shaft speed (the governor's set point). */
    public double rpm() {
        return rpm;
    }

    /** Shaft speed; its sign doesn't matter (an alternator works either way round). */
    public void setRpm(double rpm) {
        this.rpm = Math.abs(rpm);
        coasting = false;
        if (element != null) {
            element.setCoasting(false);
            element.setShaftOmega(shaftOmega());
        }
        if (exciter != null) {
            exciter.setAngularVelocity(DcMachine.rpmToRadPerSec(this.rpm));
        }
    }

    /**
     * Lets go of the shaft: nothing drives or holds the rotor any more (its block is in an
     * unloaded chunk). Alone it slows as the load takes its energy; beside other machines it
     * floats in step with them. The next {@link #setRpm} takes hold again.
     */
    public void releaseShaft() {
        coasting = true;
        if (element != null) {
            element.setCoasting(true);
        }
    }

    public boolean isCoasting() {
        return coasting;
    }

    private double shaftOmega() {
        return 2 * Math.PI * ratedHz * rpm / ratedRpm;
    }

    /** Rotor speed in shaft rpm: a little under the shaft's set point under load. */
    public double rotorRpm() {
        return sourceFrequency() / ratedHz * ratedRpm;
    }

    public double excitation() {
        return excitation;
    }

    /**
     * The field rheostat between the shaft exciter and the field, marked in the excitation it
     * gives (1.0 for rated EMF at rated speed). Raising it pushes reactive power out.
     */
    public void setExcitation(double excitation) {
        this.excitation = Math.max(0, excitation);
        if (rheostat != null) {
            rheostat.setResistance(rheostatResistance());
        }
    }

    double rheostatResistance() {
        double x = curve.fieldFor(excitation);
        return Math.max(0.01, EXCITER_VOLTS / (Math.max(x, 1e-3) * ratedFieldCurrent()) - fieldResistance());
    }

    /**
     * The exciter's own shunt rheostat, set so that it gives {@link #EXCITER_VOLTS} at rated
     * speed while feeding the field its rated current (its armature drops a little under that).
     */
    double exciterRheostat() {
        WoundDcMachineDevice.Rating r = exciterRating;
        double fieldAmps = 0.5 * r.ratedFieldCurrent();
        for (int k = 0; k < 20; k++) {
            double emf = EXCITER_VOLTS + r.armatureResistance() * (ratedFieldCurrent() + fieldAmps);
            fieldAmps = curve.fieldFor(emf / r.volts()) * r.ratedFieldCurrent();
        }
        return Math.max(0.01, EXCITER_VOLTS / fieldAmps - r.fieldWindingResistance());
    }

    /**
     * Sets the field (and the exciter's) to the currents they settle at with the rheostat as
     * it is, as if the machine had been running a while: for tests and scenes that start
     * with the shaft already at speed. A new machine in the world builds up on its own.
     */
    public void excite() {
        WoundDcMachineDevice.Rating r = exciterRating;
        double main = EXCITER_VOLTS / (fieldResistance() + rheostatResistance());
        fieldState.current = main;
        fieldState.residual = 1;
        exciterState.fieldCurrent = EXCITER_VOLTS / (exciterRheostat() + r.fieldWindingResistance());
        exciterState.armatureCurrent = selfExcited ? main + exciterState.fieldCurrent : 0;
        exciterState.residual = 1;
        fieldFlux = curve.flux(fieldState.current / ratedFieldCurrent(), 1);
    }

    /** Flux the field makes, per unit of rated, at the end of the last tick. */
    public double fieldFlux() {
        return fieldFlux;
    }

    /** Field current, amps, at the end of the last tick. */
    public double fieldCurrent() {
        return fieldCurrent;
    }

    public FieldWinding.State fieldState() {
        return fieldState;
    }

    public WoundDcMachine.State exciterState() {
        return exciterState;
    }

    /** Rotor electrical angle, radians. */
    public double angle() {
        return state.angle;
    }

    /** Turns the rotor to an electrical angle (for setting up tests and scenes). */
    public void setAngle(double angle) {
        double a = angle % (2 * Math.PI);
        state.angle = a < 0 ? a + 2 * Math.PI : a;
    }

    /** The rotor's electrical frequency, hertz. */
    @Override
    public double sourceFrequency() {
        double w = state.omega;
        return Double.isNaN(w) ? shaftOmega() / (2 * Math.PI) : w / (2 * Math.PI);
    }

    @Override
    public double frequencyWeight() {
        return ratedVa;
    }

    /** Open-circuit EMF magnitude, RMS: proportional to rotor speed and field. */
    public double emf() {
        return ratedVoltage * (sourceFrequency() / ratedHz) * Math.abs(fieldFlux);
    }

    @Override
    protected SynchronousMachine createElement(Circuit circuit, int a, int b) {
        SynchronousMachine m = circuit.add(new SynchronousMachine(b, a, ratedVoltage, ratedVa, ratedHz,
            ARMATURE_RESISTANCE_PU, TRANSIENT_REACTANCE_PU, SYNCHRONOUS_REACTANCE_PU, TRANSIENT_SECONDS,
            INERTIA_SECONDS, DROOP, state));
        m.setShaftOmega(shaftOmega());
        m.setCoasting(coasting);
        int[] t = terminalNodes;
        field = circuit.add(new FieldWinding(t[2], t[3], fieldResistance(), ratedFieldCurrent(), FIELD_SECONDS, curve,
            fieldState));
        m.setField(field);
        selfExcited = !wired(2, 3);
        if (selfExcited) {
            // shaft exciter: a shunt dynamo whose armature feeds the field through the rheostat
            WoundDcMachineDevice.Rating r = exciterRating;
            int ex = circuit.addNode();
            int exField = circuit.addNode();
            int exFieldReturn = circuit.addNode();
            exciter = circuit.add(new WoundDcMachine(ex, t[3], exField, exFieldReturn, r.armatureResistance(),
                r.armatureInductance(), r.k(), r.fieldWindingResistance(), r.ratedFieldCurrent(), r.fieldSeconds(),
                curve, exciterState));
            exciter.setAngularVelocity(DcMachine.rpmToRadPerSec(rpm));
            circuit.add(new Resistor(ex, exField, exciterRheostat()));
            circuit.add(new Resistor(exFieldReturn, t[3], WoundDcMachineDevice.LINK_RESISTANCE));
            rheostat = circuit.add(new Resistor(ex, t[2], rheostatResistance()));
        } else {
            exciter = null;
            rheostat = null;
        }
        return m;
    }

    @Override
    protected double elementCurrent() {
        return -element.current(); // into the positive terminal, so delivering reads negative power
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        outputPower = -power();
        fieldFlux = field.fluxPu();
        fieldCurrent = field.current();
        if (coasting) {
            rpm = rotorRpm();
            if (exciter != null) {
                exciter.setAngularVelocity(DcMachine.rpmToRadPerSec(rpm));
            }
        }
    }

    /** Electrical power delivered to the network over the last tick, watts. */
    public double outputPower() {
        return outputPower;
    }

    /** Power the shaft supplied at the last step, watts (the Create network must carry it). */
    public double shaftPower() {
        return state.shaftPower;
    }

    public SynchronousMachine.State machineState() {
        return state;
    }

    /** Fraction of the rating in use (apparent power), for heating and the goggles. */
    public double loadFraction() {
        return Math.hypot(power(), reactivePower()) / ratedVa;
    }

    static double wrap(double a) {
        a %= 2 * Math.PI;
        if (a > Math.PI) {
            a -= 2 * Math.PI;
        } else if (a <= -Math.PI) {
            a += 2 * Math.PI;
        }
        return a;
    }
}
