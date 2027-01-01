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
import io.github.bernasdzn.voltaic.solver.element.SeriesRl;
import io.github.bernasdzn.voltaic.solver.element.Switch;
import io.github.bernasdzn.voltaic.solver.element.Varistor;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * What moves a control rod of a reactor. A motor turns a screw, and on the screw rides a carriage with a magnet that holds the
 * rod: the motor one way draws it out, the other way lets it down, and with no current it stays where it is, for a screw doesn't
 * turn back by itself. But a magnet without current lets go, and then the rod drops into the core in a second. The
 * carriage has to go down after it to fetch it again.
 *
 * <p>Terminals: 0 and 1 the magnet (either way round), 2 and 3 the motor, which draws the rod out when 2 is the positive one.
 * Limit switches stop the motor at the ends, for the one way only, and one under the magnet keeps it from going up without the rod.
 */
public class RodDriveDevice extends Device {
    public static final double VOLTS = 120;
    /** The magnet's winding: 60 W. */
    public static final double MAGNET_OHMS = 240, MAGNET_HENRIES = 24;
    /** It holds down to this, and catches from this on, amps. */
    public static final double HOLDS = 0.2, CATCHES = 0.33;
    private static final double MOTOR_OHMS = 40, FRICTION_AMPS = 0.12, SPIN_UP = 0.3;
    /** From one end to the other at the rated voltage, seconds. */
    public static final double TRAVEL = 90;
    private static final double RATED = VOLTS - MOTOR_OHMS * FRICTION_AMPS;
    /** The rod falls through water: as shares of its way, 1/s&sup2;, and at most 1/s. */
    private static final double FALLS = 1.8, FASTEST = 1.1;

    private double carriage, rod, falling, omega;
    private boolean holds;
    private double heldAmps;

    private SeriesRl magnet;
    private DcMachine motor;
    private Switch limit;
    private Signal magnetAmps, motorAmps, magnetVolts, motorVolts;
    private double iMagnet, iMotor, vMagnet, vMotor;

    public RodDriveDevice(long id) {
        super(id);
    }

    @Override
    public int terminalCount() {
        return 4;
    }

    @Override
    protected void build(Circuit circuit, int[] t) {
        magnet = circuit.add(new SeriesRl(t[0], t[1], MAGNET_OHMS, MAGNET_HENRIES, heldAmps, true));
        Varistor clamp = circuit.add(new Varistor(t[0], t[1], 3 * VOLTS));
        int mid = circuit.addNode();
        limit = circuit.add(new Switch(t[2], mid, true, 0.01, 1e7));
        motor = circuit.add(new DcMachine(mid, t[3], MOTOR_OHMS, 1));
        motor.setAngularVelocity(omega);
        SeriesRl m = magnet;
        DcMachine d = motor;
        Switch s = limit;
        magnetAmps = measure(m::current);
        magnetVolts = measure(clamp::voltageDiff);
        motorAmps = measure(d::current);
        motorVolts = measure(() -> d.voltageDiff() + s.voltageDiff());
    }

    @Override
    protected void afterStep(double dt) {
        heldAmps = magnet.current();
        iMagnet = magnetAmps.reading();
        vMagnet = magnetVolts.reading();
        iMotor = motorAmps.timeMean();
        vMotor = motorVolts.reading();

        // the motor: a pull of an amp's worth against the friction of the screw
        double push = iMotor;
        double pull = push - FRICTION_AMPS * (omega != 0 ? Math.signum(omega) : Math.max(-1, Math.min(1, push / FRICTION_AMPS)));
        double next = omega + dt * pull * MOTOR_OHMS / SPIN_UP;
        if (Math.abs(push) < 0.1) {
            // no current lifts its brake
            next = Math.abs(omega) < 5 ? 0 : omega * Math.exp(-dt / 0.08);
        }
        omega = omega != 0 && next * omega < 0 && Math.abs(push) < FRICTION_AMPS ? 0 : next;
        double way = vMotor;
        carriage += omega / RATED / TRAVEL * dt;
        boolean end = (carriage >= 1 || !holds) && way > 0 || carriage <= 0 && way < 0;
        if (carriage >= 1 || carriage <= 0) {
            carriage = Math.max(0, Math.min(1, carriage));
            if (carriage > 0 == omega > 0) {
                omega = 0;
            }
        }
        limit.setClosed(!end);
        motor.setAngularVelocity(omega);

        // the magnet
        double amps = magnetAmps.rms();
        if (holds) {
            holds = amps > HOLDS;
        } else if (amps > CATCHES && carriage <= rod + 0.004) {
            holds = true;
        }
        if (holds) {
            rod = carriage;
            falling = 0;
        } else {
            falling = Math.min(FASTEST, falling + FALLS * dt);
            // it comes to rest on the carriage, or at the bottom
            rod = Math.max(0, rod - falling * dt);
            if (rod == 0) {
                falling = 0;
            }
        }
    }

    @Override
    public boolean hearsSwings() {
        return false;
    }

    /** What it was saved with. */
    public void restore(double carriage, double rod, boolean holds, double amps) {
        this.carriage = carriage;
        this.rod = rod;
        this.holds = holds;
        heldAmps = amps;
    }

    /** How far the rod is drawn out: 0 all the way in, 1 all the way out. */
    public double rod() {
        return rod;
    }

    /** Where the carriage is on the screw. */
    public double carriage() {
        return carriage;
    }

    public boolean holds() {
        return holds;
    }

    public double heldAmps() {
        return heldAmps;
    }

    public double magnetAmps() {
        return iMagnet;
    }

    public double magnetVolts() {
        return vMagnet;
    }

    public double motorAmps() {
        return iMotor;
    }

    public double motorVolts() {
        return vMotor;
    }

    /** Which way it runs now, 1 for out. */
    public int running() {
        return Math.abs(omega) < 0.5 ? 0 : omega > 0 ? 1 : -1;
    }

    /** All it takes, watts. */
    public double power() {
        return Math.abs(iMagnet * vMagnet) + Math.abs(iMotor * vMotor);
    }
}
