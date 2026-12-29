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

/**
 * A run of copper wire, lumped into one resistor, with a simple thermal model:
 * the conductor heats with I&sup2;R and cools towards ambient. It reports when it
 * exceeds the temperature its insulation (or the bare metal) can take. Copper resists more
 * as it warms, so a line run at its limit drops about a quarter more voltage than a cold one.
 */
public class Wire extends Resistor {
    /** Resistivity of annealed copper at 20&deg;C, in ohm-metres. */
    public static final double COPPER_RESISTIVITY = 1.68e-8;
    public static final double AMBIENT_C = 20;
    /** How much copper's resistance rises per kelvin, as a fraction of its value at 20&deg;C. */
    public static final double TEMPERATURE_COEFFICIENT = 0.00393;
    private static final double COPPER_MELTS_C = 1085;

    private final Gauge gauge;
    private final double length;
    private final double coldResistance;
    /** What a bad joint or a broken strand adds, ohms. */
    private double flaw;
    private double temperatureC = AMBIENT_C;
    private double lastSquare; // the current squared at the end of the last finished step

    /**
     * Wire sizes. Ampacity is the continuous current at which the conductor
     * settles at its maximum temperature.
     */
    public enum Gauge {
        LIGHT(1.5, 16, 90),
        MEDIUM(6, 40, 90),
        HEAVY(25, 100, 90);

        public final double crossSectionMm2;
        public final double ampacity;
        public final double maxTemperatureC;

        Gauge(double crossSectionMm2, double ampacity, double maxTemperatureC) {
            this.crossSectionMm2 = crossSectionMm2;
            this.ampacity = ampacity;
            this.maxTemperatureC = maxTemperatureC;
        }

        public double resistancePerMetre() {
            return COPPER_RESISTIVITY / (crossSectionMm2 * 1e-6);
        }
    }

    public Wire(int a, int b, Gauge gauge, double lengthMetres) {
        super(a, b, Math.max(1e-6, gauge.resistancePerMetre() * lengthMetres));
        this.gauge = gauge;
        this.length = lengthMetres;
        this.coldResistance = resistance();
    }

    public Gauge gauge() {
        return gauge;
    }

    public double length() {
        return length;
    }

    public double temperatureC() {
        return temperatureC;
    }

    /** Gives the wire a bad joint of this many ohms, or none. Between ticks only. */
    public void setFlaw(double ohms) {
        flaw = ohms;
        setResistance(coldResistance * (1 + TEMPERATURE_COEFFICIENT * (temperatureC - AMBIENT_C)) + flaw);
    }

    /** Restores the conductor temperature, e.g. after the network was rebuilt. */
    public void setTemperatureC(double celsius) {
        this.temperatureC = celsius;
        followTemperature();
    }

    /**
     * Brings the resistance in line with the conductor's temperature once it is off by more
     * than two percent (some five kelvin). Called between ticks: every change restamps.
     */
    public void followTemperature() {
        double t = Math.max(-50, Math.min(COPPER_MELTS_C, temperatureC));
        double r = coldResistance * (1 + TEMPERATURE_COEFFICIENT * (t - AMBIENT_C)) + flaw;
        if (Math.abs(r - resistance()) > 0.02 * resistance()) {
            setResistance(r);
        }
    }

    public boolean isOverheated() {
        return temperatureC > gauge.maxTemperatureC;
    }

    /** Heat capacity per metre is about 3.45 J/(K·cm³) for copper. Time constant ~ minutes in reality; we use 20 s. */
    private static final double THERMAL_TIME_CONSTANT = 20;

    @Override
    protected void stepFinished(double dt) {
        // steady-state rise scales with I^2 and reaches (max - ambient) at the ampacity (a
        // hotter wire makes more heat, but it also sheds more: the two are taken to cancel)
        double i = current();
        double square = stepMean(lastSquare, i * i);
        lastSquare = i * i;
        double steady = AMBIENT_C
            + square / (gauge.ampacity * gauge.ampacity) * (gauge.maxTemperatureC - AMBIENT_C);
        if (dt != lastDt) {
            lastDt = dt; // (a town has thousands of wires, and its steps are mostly alike)
            settles = 1 - Math.exp(-dt / THERMAL_TIME_CONSTANT);
        }
        temperatureC += (steady - temperatureC) * settles;
    }

    private double lastDt;
    /** The part of the way to its steady temperature that the wire goes in a step of {@link #lastDt}. */
    private double settles;
}
