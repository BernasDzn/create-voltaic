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
 * The motor of a maglev train, laid out flat: a three-phase winding along the whole guideway, a section of it switched
 * on under the train, and the train's magnets for a rotor. Current makes a field that travels along the guideway
 * and takes the magnets with it, two poles for every cycle, so the inverter that feeds it always runs at the train's own
 * pace. In coordinates that ride along with the magnets everything is steady, and that is how it is worked out
 * here: the current at right angles to the magnets' field makes all the push.
 *
 * <p>Volts are phase peaks, amps peaks of the phase current.
 */
public final class LongStator {
    /** From one pole of the magnets to the next, metres. */
    public static final double POLE_PITCH = 0.5;
    /** The section under the train: ohms and henries a phase. 64 m of 120 mm&sup2;, three times as long as the way for going to and fro. */
    public static final double SECTION_OHMS = 0.028, SECTION_HENRIES = 0.13e-3;
    /** The cable in the guideway from the station to it, 300 mm&sup2;, a metre. */
    public static final double CABLE_OHMS = 0.057e-3, CABLE_HENRIES = 0.25e-6;
    /** What the magnets of one bogey make, newtons per ampere. */
    public static final double BOGEY_NEWTONS_PER_AMP = 1.8;

    private final double k;
    private final double ohms;
    private final double reactance;
    private final double emf;
    private final double speed;

    /**
     * @param bogeys   with magnets, on the train
     * @param distance from the station to the train, metres of guideway
     * @param speed    the train's, m/s
     */
    public LongStator(int bogeys, double distance, double speed) {
        this.k = bogeys * BOGEY_NEWTONS_PER_AMP;
        this.speed = Math.abs(speed);
        this.ohms = SECTION_OHMS + CABLE_OHMS * distance;
        this.reactance = Math.PI * this.speed / POLE_PITCH * (SECTION_HENRIES + CABLE_HENRIES * distance);
        this.emf = k * this.speed * 2 / 3;
    }

    public double newtonsPerAmp() {
        return k;
    }

    /** Volts that the magnets make in the winding as they pass. */
    public double emf() {
        return emf;
    }

    /** Watts to push with {@code amps}; negative where braking with {@code amps} below 0 brings some in. */
    public double watts(double amps) {
        return k * amps * speed + 1.5 * ohms * amps * amps;
    }

    /** What the winding takes for itself. */
    public double copperLoss(double amps) {
        return 1.5 * ohms * amps * amps;
    }

    /** The most current, pushing, that {@code volts} drive through it at this speed. */
    public double mostAmps(double volts) {
        // (e + R i)² + (X i)² = V²
        return root(ohms * ohms + reactance * reactance, 2 * emf * ohms, emf * emf - volts * volts);
    }

    /** The most current, braking, at which {@code volts} still hold it. */
    public double mostBrakingAmps(double volts) {
        return root(ohms * ohms + reactance * reactance, -2 * emf * ohms, emf * emf - volts * volts);
    }

    /** The current that takes {@code watts}. */
    public double ampsFor(double watts) {
        return root(1.5 * ohms, k * speed, -watts);
    }

    /** The current that brakes with the most coming back. */
    public double bestBrakingAmps() {
        return k * speed / (3 * ohms);
    }

    /** The greater x with a x² + b x + c = 0, at least 0; 0 if there is none. */
    private static double root(double a, double b, double c) {
        double d = b * b - 4 * a * c;
        return d <= 0 ? 0 : Math.max(0, (-b + Math.sqrt(d)) / (2 * a));
    }
}
