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
package io.github.bernasdzn.voltaic.solver.element;

import io.github.bernasdzn.voltaic.solver.Element;
import io.github.bernasdzn.voltaic.solver.Iteration;
import io.github.bernasdzn.voltaic.solver.Stamper;

/**
 * A barretter: a fine iron wire in a bulb of hydrogen, used to hold a current steady.
 * Over its working range iron's resistance rises in step with how far it is heated, and
 * the wire heats in proportion to the power it takes, so when the voltage across it
 * rises the wire warms until it takes nearly the same current again. That falls out of
 * the heat balance here: no current is set anywhere.
 *
 * <pre>
 *   C dT/dt = I^2 R - T / Rth        R = c (T + T0)
 * </pre>
 * with {@code T} the wire's rise above ambient. In steady state
 * {@code I^2 = T / (c Rth (T + T0))}, which approaches {@code 1 / (c Rth)}, the regulated
 * current, as the wire heats. The wire glows from a dull red near the top of its range
 * and melts at {@link #MELT_RISE}.
 */
public class Barretter extends Element {
    /** Thermal resistance from wire to surroundings, K/W. */
    public static final double THERMAL_RESISTANCE = 70;
    /** Seconds to settle. */
    public static final double TIME_CONSTANT = 1.5;
    /** Offset of the resistance law, in kelvin of rise: sets the cold resistance. */
    private static final double OFFSET = 50;
    /** Rise at which the wire melts open. */
    public static final double MELT_RISE = 950;
    private static final double OPEN = 1e9;

    private final double perKelvin;
    private double rise;
    private double lastPower;
    private double resistance;
    private boolean open;

    public Barretter(int a, int b, double regulatedCurrent) {
        super(a, b);
        if (!(regulatedCurrent > 0)) {
            throw new IllegalArgumentException("bad barretter");
        }
        this.perKelvin = 1 / (regulatedCurrent * regulatedCurrent * THERMAL_RESISTANCE);
        this.resistance = perKelvin * OFFSET;
    }

    /** The wire's temperature rise above its surroundings, in kelvin. */
    private double carrierPower;

    /** Power a radio-frequency current puts into the wire beside what the baseband does (watts). */
    public void setCarrierPower(double watts) {
        carrierPower = Math.max(0, watts);
    }

    /** Present resistance. */
    public double resistance() {
        return open ? OPEN : resistance;
    }

    public double rise() {
        return rise;
    }

    public void setRise(double rise) {
        this.rise = Math.max(0, rise);
        resistance = perKelvin * (this.rise + OFFSET);
    }

    public boolean isOpen() {
        return open;
    }

    /** Melts the wire open for good. */
    public void melt() {
        open = true;
        requestRestamp();
    }

    /** How brightly it glows, 0 (below a dull red) to 1 (near melting). */
    public double glow() {
        return open ? 0 : Math.max(0, Math.min(1, (rise - 450) / 450));
    }

    @Override
    public boolean isNonLinear() {
        return true; // its resistance changes every step
    }

    @Override
    protected boolean fixedInStep() {
        return true;
    }

    @Override
    protected void startIteration(double dt) {
        resistance = perKelvin * (rise + OFFSET);
    }

    @Override
    protected void doStep(Stamper s, Iteration it) {
        s.stampResistor(node(0), node(1), open ? OPEN : resistance);
    }

    @Override
    protected void stepFinished(double dt) {
        double now = open ? 0 : Math.max(0, power()) + carrierPower;
        double p = 0.5 * (now + lastPower);
        lastPower = now;
        double k = dt / TIME_CONSTANT;
        rise = (rise + k * p * THERMAL_RESISTANCE) / (1 + k);
        if (rise > MELT_RISE) {
            open = true;
        }
    }

    @Override
    public double current() {
        return voltageDiff() / (open ? OPEN : resistance);
    }
}
