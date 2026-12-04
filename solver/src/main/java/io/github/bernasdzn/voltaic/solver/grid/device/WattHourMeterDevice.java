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
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Signal;

/**
 * A recording watt-hour meter of the Thomson kind: a small motor with no iron. Two heavy series
 * coils carry the load current and make the field; a light armature on the disc's spindle sits in
 * that field and takes a current from the line through a high resistance, so the torque on the
 * spindle is proportional to the line voltage times the load current, sample by sample. A copper
 * disc on the same spindle turns between two permanent magnets, whose eddy currents brake it in
 * proportion to its speed. At balance the disc turns at a speed proportional to the true power, so
 * every turn of the disc is the same energy ({@link #WH_PER_REV}, the meter constant), and the
 * gear train behind the dials counts turns. It reads DC, AC at any power factor and distorted
 * waveforms alike, because nothing in it depends on frequency; when power flows back from the
 * load side the disc turns backwards and the dials run down.
 *
 * <p>What is simulated: the series coils and the voltage (shunt) circuit are real resistors in
 * the network, so the meter drops a little voltage and burns its own couple of watts like a real
 * one. The driving torque is line voltage times load current at every sub-step of the solve, and the
 * disc integrates exactly that.
 * The disc has inertia (it spins up and runs down over about a second) and pivot friction, so a
 * very small load (under {@link #STARTING_WATTS}) does not start it, as with real meters, and it
 * stops dead on no load instead of creeping.
 *
 * <p>Terminals: 0 line +, 1 line −, 2 load +, 3 load −. The current coils sit in the + conductor;
 * the − conductor passes straight through; the voltage circuit is across the line side, so the
 * meter does not register its own consumption.
 */
public class WattHourMeterDevice extends TwoTerminalDevice<Resistor> {
    /** Meter constant: watt-hours per turn of the disc. */
    public static final double WH_PER_REV = 4;
    /** Resistance of the two series (current) coils. */
    public static final double COIL_RESISTANCE = 1.5e-3;
    /** Armature and its multiplier resistance: about 2 W of own consumption at 240 V. */
    public static final double SHUNT_RESISTANCE = 30_000;
    /** Disc inertia over the brake magnets' drag: how fast the disc follows a change of load. */
    public static final double TIME_CONSTANT = 0.8;
    /** Static friction of the pivot and brushes, as the power it takes to start the disc. */
    public static final double STARTING_WATTS = 12;
    /**
     * Running friction left over once the disc turns, as watts. A compensating coil in the
     * armature circuit cancels most of it (the light-load adjustment), so the meter is accurate
     * well below its rating, without creeping round on no load.
     */
    public static final double RUNNING_FRICTION_WATTS = 0.5;

    private Resistor shunt;
    /** Instantaneous line voltage times load current: the torque on the spindle, sample by sample. */
    private Signal torque;
    private double meanPower;
    /** Turns of the disc since the dials last read zero; negative after running backwards. */
    private double revolutions;
    /** Disc speed, turns per second (negative backwards). */
    private double speed;
    private double shuntLoss;

    public WattHourMeterDevice(long id) {
        this(id, 0, 0);
    }

    public WattHourMeterDevice(long id, double revolutions, double speed) {
        super(id, true);
        this.revolutions = revolutions;
        this.speed = speed;
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    /** The disc and dials don't follow audio: a sub-tick ripple only shakes the disc. */
    @Override
    public boolean hearsSwings() {
        return false;
    }

    @Override
    protected Resistor createElement(Circuit circuit, int a, int b) {
        return circuit.add(new Resistor(a, b, COIL_RESISTANCE));
    }

    @Override
    protected void builtExtra(Circuit circuit, int[] t) {
        shunt = circuit.add(new Resistor(t[0], t[1], SHUNT_RESISTANCE));
        Resistor sh = shunt;
        Resistor coil = element;
        torque = measure(() -> sh.voltageDiff() * coil.current());
    }

    /** The wattmeter's voltage is the line voltage across the shunt circuit, not the coils' small drop. */
    @Override
    protected double elementVoltage() {
        Resistor s = shunt;
        return s == null ? 0 : s.voltageDiff();
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        double v = voltage();
        shuntLoss = v * v / SHUNT_RESISTANCE;
        // the disc integrates the instantaneous product itself, not a per-cycle estimate of it
        Signal t = torque;
        meanPower = t == null ? 0 : t.timeMean();
        advanceDisc(meanPower, dt);
    }

    /**
     * Turns the disc on for {@code dt} seconds under a driving power of {@code watts}: torque from
     * the coils, drag from the magnets (proportional to speed) and pivot friction. Exact for a
     * drive held steady over the step, so the turns counted are the energy over the meter constant
     * whatever the step length.
     */
    public void advanceDisc(double watts, double dt) {
        if (!(dt > 0) || !Double.isFinite(watts)) {
            return;
        }
        double perWatt = 1 / (WH_PER_REV * 3600);   // turns per second, per watt, at balance
        double drive = watts * perWatt;
        double stiction = STARTING_WATTS * perWatt;
        double friction = RUNNING_FRICTION_WATTS * perWatt;
        if (speed == 0 && Math.abs(drive) <= stiction) {
            return;                                   // static friction holds the disc
        }
        double dir = speed != 0 ? Math.signum(speed) : Math.signum(drive);
        double target = drive - friction * dir;       // where the speed would settle
        double decay = Math.exp(-dt / TIME_CONSTANT);
        double next = target + (speed - target) * decay;
        if (Math.signum(next) != dir && next != 0) {
            // friction stops the disc rather than turning it back: find when it stopped
            double tStop = -TIME_CONSTANT * Math.log(target / (target - speed));
            tStop = Math.max(0, Math.min(dt, tStop));
            revolutions += target * tStop + (speed - target) * TIME_CONSTANT * (1 - Math.exp(-tStop / TIME_CONSTANT));
            speed = 0;
            // what's left of the step: start the other way if the drive overcomes friction
            if (Math.abs(drive) > stiction && dt - tStop > 0) {
                advanceDisc(watts, dt - tStop);
            }
            return;
        }
        revolutions += target * dt + (speed - target) * TIME_CONSTANT * (1 - decay);
        speed = next;
    }

    /** Energy through the meter over the last tick divided by its length: the mean power, watts. */
    public double meanPower() {
        return meanPower;
    }

    /** Turns of the disc on the register, negative if it has run back past zero. */
    public double revolutions() {
        return revolutions;
    }

    /** Disc speed now, turns per second. */
    public double speed() {
        return speed;
    }

    /** Energy on the register, kilowatt-hours (the dials show it modulo 10 000). */
    public double registerKwh() {
        return revolutions * WH_PER_REV / 1000;
    }

    /** The power a meter reader would work out by timing the disc, watts. */
    public double discPower() {
        return speed * WH_PER_REV * 3600;
    }

    /** Power the voltage circuit draws from the line, watts. */
    public double ownConsumption() {
        return shuntLoss;
    }
}
