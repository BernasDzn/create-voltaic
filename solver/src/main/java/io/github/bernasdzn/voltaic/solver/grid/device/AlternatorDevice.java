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
import io.github.bernasdzn.voltaic.solver.ac.Complex;
import io.github.bernasdzn.voltaic.solver.ac.element.AcSource;
import io.github.bernasdzn.voltaic.solver.element.Resistor;
import io.github.bernasdzn.voltaic.solver.grid.Network;

/**
 * A synchronous alternator: an EMF behind its synchronous reactance. The
 * frequency follows the shaft, {@code f = rpm / ratedRpm * ratedHz}, and the EMF
 * follows speed and field excitation.
 *
 * <p><b>Paralleling.</b> Each alternator keeps a rotor angle relative to its
 * network's reference, which turns at the network frequency (the rating-weighted
 * mean of its alternators). A machine at a different speed drifts in angle, so
 * two machines turning at different speeds beat against each other and drive
 * large circulating currents through whatever joins them. Machines at the same
 * frequency pull into step: their angles settle to the reference within a few
 * seconds and they share load in proportion to their ratings. The game shaft
 * can't slip, so the rule a player learns is the real one simplified: run
 * paralleled alternators at the same speed and close the breaker when the
 * synchroscope sits at twelve o'clock.
 */
public class AlternatorDevice extends TwoTerminalDevice<Resistor> {
    /** Synchronous reactance in per unit: stiff enough to hold voltage, soft enough to share load. */
    public static final double SYNCHRONOUS_REACTANCE_PU = 0.3;
    /**
     * Transient reactance in per unit. A sudden fault or an out-of-phase closure
     * first meets only this, so the first cycles of a short carry several times
     * the steady short-circuit current; the armature reaction then builds up
     * over {@link #TRANSIENT_SECONDS} and the machine settles behind its full
     * synchronous reactance.
     */
    public static final double TRANSIENT_REACTANCE_PU = 0.15;
    public static final double TRANSIENT_SECONDS = 0.8;
    public static final double ARMATURE_RESISTANCE_PU = 0.01;
    /** Frequencies closer than this pull into step. */
    public static final double LOCK_HZ = 0.05;
    /** Time constant of pulling into step, in seconds. */
    public static final double LOCK_SECONDS = 2;

    private final double ratedVoltage;
    private final double ratedVa;
    private final double ratedRpm;
    private final double ratedHz;
    private double rpm;
    private double excitation = 1;
    private double angle;
    /** Armature-reaction drop E - E' in the rotor's frame, which lags the current. */
    private Complex reaction = Complex.ZERO;
    private AcSource source;

    public AlternatorDevice(long id, double ratedVoltage, double ratedVa, double ratedRpm, double ratedHz) {
        super(id);
        if (!(ratedVoltage > 0) || !(ratedVa > 0) || !(ratedRpm > 0) || !(ratedHz > 0)) {
            throw new IllegalArgumentException("bad alternator rating");
        }
        this.ratedVoltage = ratedVoltage;
        this.ratedVa = ratedVa;
        this.ratedRpm = ratedRpm;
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

    public double ratedRpm() {
        return ratedRpm;
    }

    public double ratedHz() {
        return ratedHz;
    }

    public double rpm() {
        return rpm;
    }

    /** Shaft speed; its sign doesn't matter (an alternator works either way round). */
    public void setRpm(double rpm) {
        this.rpm = Math.abs(rpm);
        updateEmf();
    }

    public double excitation() {
        return excitation;
    }

    /** Field excitation, 1.0 for rated EMF at rated speed. Raising it pushes reactive power out. */
    public void setExcitation(double excitation) {
        this.excitation = Math.max(0, excitation);
        updateEmf();
    }

    /** Rotor angle relative to the network reference, in radians. */
    public double angle() {
        return angle;
    }

    public void setAngle(double angle) {
        this.angle = wrap(angle);
        updateEmf();
    }

    @Override
    public double sourceFrequency() {
        return rpm / ratedRpm * ratedHz;
    }

    @Override
    public double frequencyWeight() {
        return ratedVa;
    }

    /** EMF magnitude: proportional to speed and field. */
    public double emf() {
        return ratedVoltage * (rpm / ratedRpm) * excitation;
    }

    /** EMF behind the transient reactance, in the network frame. */
    private Complex transientEmf() {
        return Complex.real(emf()).minus(reaction).times(Complex.polar(1, angle));
    }

    private void updateEmf() {
        if (source != null) {
            source.setEmf(transientEmf());
        }
    }

    @Override
    protected AcElement createAcElement(AcCircuit circuit, int a, int b) {
        double zb = ratedVoltage * ratedVoltage / ratedVa;
        double w = 2 * Math.PI * ratedHz;
        source = circuit.add(new AcSource(a, b, transientEmf(),
            ARMATURE_RESISTANCE_PU * zb, TRANSIENT_REACTANCE_PU * zb / w));
        return source;
    }

    @Override
    protected void afterAcStep(double dt) {
        super.afterAcStep(dt);
        Network n = network();
        double f = n == null ? 0 : n.frequency();
        // steady state behind Xs equals E' behind X'' when E - E' = j (Xs - X'') I (I delivered)
        double zb = ratedVoltage * ratedVoltage / ratedVa;
        double x = (SYNCHRONOUS_REACTANCE_PU - TRANSIENT_REACTANCE_PU) * zb * f / ratedHz;
        Complex delivered = source.current().negate();
        Complex target = new Complex(0, x).times(delivered).times(Complex.polar(1, -angle));
        reaction = reaction.plus(target.minus(reaction).times(1 - Math.exp(-dt / TRANSIENT_SECONDS)));
        double slipHz = n == null ? 0 : sourceFrequency() - f;
        if (Math.abs(slipHz) < LOCK_HZ) {
            angle = wrap(angle) * Math.exp(-dt / LOCK_SECONDS);
        } else {
            angle = wrap(angle + 2 * Math.PI * slipHz * dt);
        }
        updateEmf();
    }

    /** Electrical power delivered to the network, in watts (the shaft must supply it plus losses). */
    public double outputPower() {
        return -power();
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
