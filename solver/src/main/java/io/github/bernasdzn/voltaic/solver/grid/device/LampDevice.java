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
import io.github.bernasdzn.voltaic.solver.element.Lamp;

/**
 * An incandescent lamp (a bulb in a socket). The filament heats and cools with a thermal lag,
 * its resistance follows its temperature (a cold one draws about fourteen times its running
 * current), and its light follows the temperature. A bulb made with a {@link #LampDevice(long,
 * double, double, double, double, double, boolean) life} wears with use, much faster when run
 * hot (see {@link Lamp#LIFE_EXPONENT}), and melts open far above its rating; a burnt-out bulb or
 * an empty socket is an open circuit.
 */
public class LampDevice extends TwoTerminalDevice<Lamp> {
    /** Thermal time constant of a lamp made without one, seconds. */
    public static final double DEFAULT_TIME_CONSTANT = 0.08;

    private final double ratedVoltage;
    private final double ratedPower;
    private final double timeConstant;
    private final double ratedLife;
    private double temperature = Lamp.AMBIENT_K;
    private double brightness;
    private double wear;
    private boolean burnt;

    /** A lamp whose filament never wears out. */
    public LampDevice(long id, double ratedVoltage, double ratedPower) {
        this(id, ratedVoltage, ratedPower, DEFAULT_TIME_CONSTANT, Double.POSITIVE_INFINITY, 0, false);
    }

    /**
     * @param timeConstant seconds for the filament to approach a new temperature
     * @param ratedLife seconds of running at the rated voltage before the filament wears
     *                  through, or infinity
     * @param wear fraction of that life already used
     * @param burnt whether the filament is already open (or there is no bulb)
     */
    public LampDevice(long id, double ratedVoltage, double ratedPower, double timeConstant, double ratedLife,
                      double wear, boolean burnt) {
        super(id);
        this.ratedVoltage = ratedVoltage;
        this.ratedPower = ratedPower;
        this.timeConstant = timeConstant;
        this.ratedLife = ratedLife;
        this.wear = wear;
        this.burnt = burnt;
    }

    public double ratedVoltage() {
        return ratedVoltage;
    }

    public double ratedPower() {
        return ratedPower;
    }

    public double timeConstant() {
        return timeConstant;
    }

    /** Seconds the filament lasts at its rated voltage, or infinity. */
    public double ratedLife() {
        return ratedLife;
    }

    /** Fraction of the filament's life used up. */
    public double wear() {
        return element != null ? element.wear() : wear;
    }

    /** Sets how worn the filament is (a used bulb screwed in). */
    public void restoreWear(double wear) {
        this.wear = Math.max(0, wear);
        if (element != null) {
            element.setWear(this.wear);
        }
    }

    /** Whether the filament is open: burnt out, melted, or no bulb. */
    public boolean isBurnt() {
        return burnt;
    }

    /** Burns the filament through now (a surge did). */
    public void burnOut() {
        burnt = true;
        if (element != null) {
            element.breakFilament();
        }
    }

    /** Relative light output over the last tick, 1.0 at rated voltage. */
    public double brightness() {
        return brightness;
    }

    /** Filament temperature in kelvin. */
    public double temperature() {
        return temperature;
    }

    public void restore(double temperature) {
        this.temperature = temperature;
        if (element != null) {
            element.setTemperature(temperature);
        }
    }

    @Override
    public Domain domain() {
        return Domain.ANY;
    }

    @Override
    protected Lamp createElement(Circuit circuit, int a, int b) {
        var e = circuit.add(new Lamp(a, b, ratedVoltage, ratedPower, timeConstant));
        e.setTemperature(temperature);
        if (ratedLife < Double.POSITIVE_INFINITY) {
            e.setRatedLife(ratedLife);
        }
        e.setWear(wear);
        if (burnt) {
            e.breakFilament();
        }
        return e;
    }

    @Override
    protected void afterStep(double dt) {
        super.afterStep(dt);
        temperature = element.temperature();
        brightness = element.takeMeanBrightness();
        wear = element.wear();
        burnt = element.isBroken();
    }

    /** Nothing it does follows audio: a filament (too slow to flicker at audio). */
    @Override
    public boolean hearsSwings() {
        return false;
    }
}
