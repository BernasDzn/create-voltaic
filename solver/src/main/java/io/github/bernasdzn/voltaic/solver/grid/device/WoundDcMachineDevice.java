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
import io.github.bernasdzn.voltaic.solver.element.Magnetization;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.element.WoundDcMachine;

/**
 * A wound-field DC dynamo or motor on a Create shaft. Terminals: armature + (0) and
 * - (1), field F+ (2) and F- (3).
 *
 * <p>Like a real machine's terminal board, it comes with the shunt links fitted: while
 * nothing is wired to the field terminals, the field sits
 * across the armature through the machine's own field rheostat, so a dynamo excites
 * itself from its residual magnetism and a motor's field follows its supply. With the
 * field wired out the links are off, and the field takes whatever the player feeds it:
 * a voltage regulator, a field controller, a separate exciter.
 */
public class WoundDcMachineDevice extends TwoTerminalDevice<WoundDcMachine> implements DcDrive {
    /** Field rheostat settings, as fractions of rated (voltage for a dynamo, flux for a motor). */
    public static final double[] RHEOSTAT_SETTINGS = {0.8, 0.9, 1.0, 1.1, 1.2};
    /** Share of the shunt circuit's resistance at rated field that is the winding itself. */
    public static final double WINDING_SHARE = 0.75;
    /** Energy in the rotor at rated speed over the rated power, seconds: how long it coasts. */
    private static final double INERTIA_SECONDS = 2;
    /** The same for a rotor on a slipping belt: light, so that it finds its speed within seconds even on a small wheel. */
    private static final double BELT_INERTIA_SECONDS = 0.25;
    /** Bearing and brush friction at rated speed, as a share of the rated torque. */
    private static final double FRICTION = 0.04;
    /** The links joining the field to the armature, ohms. */
    public static final double LINK_RESISTANCE = 1e-3;

    /**
     * A machine's nameplate.
     *
     * @param volts rated voltage, generated at rated speed and field with no load
     * @param rpm rated speed
     * @param amps rated armature current
     * @param copperLoss share of the rated voltage the armature drops at rated current
     * @param fieldPower shunt field power at rated voltage, as a share of the rated output
     * @param fieldSeconds the field winding's own time constant below the knee
     * @param generator whether its rheostat is marked in volts (a dynamo) or in flux (a motor)
     */
    public record Rating(double volts, double rpm, double amps, double copperLoss, double fieldPower,
                         double fieldSeconds, boolean generator) {
        public double k() {
            return volts / DcMachine.rpmToRadPerSec(rpm);
        }

        public double armatureResistance() {
            return copperLoss * volts / amps;
        }

        /** Armature L/R: a few tens of milliseconds. */
        public double armatureInductance() {
            return 0.02 * armatureResistance();
        }

        public double ratedFieldCurrent() {
            return fieldPower * volts * amps / volts;
        }

        public double fieldWindingResistance() {
            return WINDING_SHARE * volts / ratedFieldCurrent();
        }
    }

    private final Rating rating;
    private final Magnetization curve = Magnetization.typical();
    private final WoundDcMachine.State state = new WoundDcMachine.State();
    private double rpm;
    private boolean coasting;
    /** Speed of the shaft that drives the rotor, and the most torque it can give or hold. */
    private double shaftRpm;
    private double shaftTorque = Double.POSITIVE_INFINITY;
    private boolean shuntLinked = true;
    private double rheostat = 1;
    private Resistor rheostatElement;
    // readouts
    private double fieldCurrent;
    private double flux;
    private double torque;
    private double emf;

    public WoundDcMachineDevice(long id, Rating rating) {
        super(id, false, 1);
        this.rating = rating;
    }

    public Rating rating() {
        return rating;
    }

    public WoundDcMachine.State machineState() {
        return state;
    }

    public double rpm() {
        return rpm;
    }

    /** The shaft turns at {@code rpm}, whatever that takes. */
    public void setRpm(double rpm) {
        coasting = false;
        shaftRpm = rpm;
        shaftTorque = Double.POSITIVE_INFINITY;
        turn(rpm);
    }

    /**
     * The shaft turns at {@code rpm} and can put no more than {@code maxTorque} N&middot;m on the rotor. Asked for
     * more, the belt slips: the rotor slows down until the load takes what the shaft has, as a small water wheel
     * would. It slips the other way too, when a battery drives the machine harder than the shaft can hold it.
     */
    public void drive(double rpm, double maxTorque) {
        coasting = false;
        shaftTorque = Math.max(0, maxTorque);
        // a rotor in step with its shaft stays in step while the shaft has torque to spare
        boolean inStep = this.rpm == shaftRpm && shaftRpm != 0 && rpm != 0 && Math.abs(torque) <= shaftTorque;
        shaftRpm = rpm;
        if (inStep) {
            turn(rpm);
        }
    }

    /** Whether the rotor lags or outruns its shaft (see {@link #drive}). */
    public boolean isSlipping() {
        return !coasting && rpm != shaftRpm;
    }

    /** Torque the machine takes from its shaft, N&middot;m: none while something electrical drives it. */
    public double shaftLoad() {
        if (coasting) {
            return 0;
        }
        return isSlipping() ? Math.abs(rpm) < Math.abs(shaftRpm) ? shaftTorque : 0
            : Math.min(shaftTorque, Math.max(0, -torque * Math.signum(rpm)));
    }

    /**
     * Lets go of the shaft: nothing drives or holds the rotor any more (its block is in an
     * unloaded chunk). It runs on by its own inertia: a dynamo gives up its speed to the load
     * or floats on the supply, a motor runs light. The next {@link #setRpm} takes hold again.
     */
    public void releaseShaft() {
        coasting = true;
    }

    public boolean isCoasting() {
        return coasting;
    }

    /**
     * How fast a rotor that nothing drives slows down from {@code rpm}, RPM a second: by what its current brakes it with,
     * by friction, and by a load of {@code loadFraction} of the rated torque.
     */
    public double runDown(double rpm, double loadFraction) {
        double braking = Math.abs(torque) / (rating.k() * rating.amps()) + FRICTION * Math.abs(rpm) / rating.rpm() + loadFraction;
        return rating.rpm() * braking / (2 * INERTIA_SECONDS);
    }

    private void turn(double rpm) {
        this.rpm = rpm;
        if (element != null) {
            element.setAngularVelocity(DcMachine.rpmToRadPerSec(rpm));
        }
    }

    /** Whether the shunt links were in at the last network build (the field terminals were free). */
    public boolean isShuntLinked() {
        return shuntLinked;
    }


    public double rheostat() {
        return rheostat;
    }

    /** The built-in field rheostat's setting (see {@link #RHEOSTAT_SETTINGS}); only used while linked. */
    public void setRheostat(double setting) {
        this.rheostat = Math.max(0.2, Math.min(1.5, setting));
        if (rheostatElement != null) {
            rheostatElement.setResistance(rheostatResistance());
        }
    }

    /**
     * Ohms of the built-in rheostat for its setting. It is marked by what it gives at rated
     * speed and no load: for a dynamo, the voltage it builds up to; for a motor on its rated
     * voltage, the flux.
     */
    public double rheostatResistance() {
        double x = curve.fieldFor(rheostat);
        double total = (rating.generator() ? rheostat : 1) * rating.volts() / (x * rating.ratedFieldCurrent());
        return Math.max(0.01, total - rating.fieldWindingResistance());
    }

    /** Its windings take tens of milliseconds to follow anything, and its shaft the longer: only a tick's mean counts. */
    @Override
    public boolean hearsSwings() {
        return false;
    }

    @Override
    protected WoundDcMachine createElement(Circuit circuit, int a, int b) {
        int[] t = terminalNodes;
        WoundDcMachine m = circuit.add(new WoundDcMachine(a, b, t[2], t[3], rating.armatureResistance(),
            rating.armatureInductance(), rating.k(), rating.fieldWindingResistance(), rating.ratedFieldCurrent(),
            rating.fieldSeconds(), curve, state));
        m.setAngularVelocity(DcMachine.rpmToRadPerSec(rpm));
        shuntLinked = !wired(2, 3);
        if (shuntLinked) {
            rheostatElement = circuit.add(new Resistor(a, t[2], rheostatResistance()));
            circuit.add(new Resistor(t[3], b, LINK_RESISTANCE));
        } else {
            rheostatElement = null;
        }
        return m;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        fieldCurrent = element.fieldCurrent();
        flux = element.fluxPu();
        torque = element.torque();
        emf = element.emf();
        if (coasting) {
            double speed = rpm / rating.rpm();
            double accelerating = torque / (rating.k() * rating.amps()) - FRICTION * speed;
            turn(rpm + rating.rpm() * dt * accelerating / (2 * INERTIA_SECONDS));
        } else if (rpm != shaftRpm || Math.abs(torque) > shaftTorque) {
            slip(dt);
        }
    }

    /** One step of a rotor whose belt slips, at the torque the shaft has. */
    private void slip(double dt) {
        double ratedTorque = rating.k() * rating.amps();
        double pull = Math.min(shaftTorque, 10 * ratedTorque) / ratedTorque;
        double gap = shaftRpm - rpm;
        // (friction is left out while the shaft leads, as it is when they turn in step)
        double own = torque / ratedTorque - (Math.abs(rpm) > Math.abs(shaftRpm) ? FRICTION * rpm / rating.rpm() : 0);
        double belt = gap != 0 ? Math.signum(gap) * pull : -Math.signum(own) * pull;
        // the machine's own torque falls steeply with speed: reckoned with, or a long step overshoots
        double steep = flux * flux / rating.copperLoss();
        double next = rpm + rating.rpm() * dt * (own + belt) / (2 * BELT_INERTIA_SECONDS + dt * steep);
        boolean caughtUp = gap != 0 && (shaftRpm - next) * gap <= 0;
        turn(caughtUp ? shaftRpm : next);
    }

    /** Field current at the end of the last tick, amps. */
    public double fieldCurrent() {
        return fieldCurrent;
    }

    /** Flux per unit of rated at the end of the last tick. */
    @Override
    public double fluxPu() {
        return flux;
    }

    /** Electromagnetic torque, N&middot;m: positive drives the shaft, negative brakes it. */
    public double torque() {
        return torque;
    }

    public double emf() {
        return emf;
    }

    @Override
    public double drivingVoltage() {
        return emf + armatureResistance() * current();
    }

    public double torqueConstant() {
        return rating.k();
    }

    public double armatureResistance() {
        return rating.armatureResistance();
    }

    @Override
    public double steadyRpm(double terminalVoltage, double current) {
        double magnitude = Math.abs(terminalVoltage) - armatureResistance() * Math.abs(current);
        double kphi = rating.k() * Math.abs(flux);
        if (magnitude <= 0 || kphi < 1e-6) {
            return 0;
        }
        // reversing the field reverses the motor as surely as reversing the armature
        double sign = Math.signum(terminalVoltage) * (flux < 0 ? -1 : 1);
        return sign * magnitude / kphi * 60 / (2 * Math.PI);
    }
}
