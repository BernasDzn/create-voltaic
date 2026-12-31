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
package io.github.bernasdzn.voltaic.solver.tesla;

/**
 * A second coil that stands in the field of the first and is tuned to the same note: what one top pushes through the
 * air reaches the other, wave upon wave. At its foot a few turns and a rectifier take the current off at the volts of
 * what it feeds. The one that sends it knows it only by this.
 */
public final class Catcher {
    /** Past this the pick-up lets go: what it feeds has enough. */
    public static final double FULL_VOLTS = 132;

    final double henries, farads, ohms;
    /** Farads through the air to the sender's top. */
    final double through;
    /** DC volts of what it feeds, and volts at the foot of the winding for each of them. */
    final double volts, ratio;
    /** Charge that went out on the DC side, coulombs. */
    private double coulombs;
    /** The most it had on top. */
    private double peak;

    double v, i;

    public Catcher(double henries, double farads, double ohms, double through, double volts, double ratio) {
        this.henries = henries;
        this.farads = farads;
        this.ohms = ohms;
        this.through = through;
        this.volts = Math.max(0, volts);
        this.ratio = ratio;
    }

    void caught(double charge) {
        coulombs += charge * ratio;
    }

    void top(double volts) {
        peak = Math.max(peak, volts);
    }

    public double coulombs() {
        return coulombs;
    }

    /** Energy that it gave to what it feeds, joules. */
    public double joules() {
        return coulombs * volts;
    }

    public double peak() {
        return peak;
    }
}
