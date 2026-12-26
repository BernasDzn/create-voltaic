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
package io.github.bernasdzn.voltaic.solver.rf;

/**
 * A device's instantaneous current law: the currents into its terminals for given
 * terminal voltages, with their derivatives. The same law a device uses on the
 * baseband, so {@link SampledDevice} can evaluate it across a carrier cycle.
 */
public interface Characteristic {
    /** Number of terminals. */
    int terminals();

    /**
     * Fills {@code i[t]}, the current flowing into the device at terminal t, and
     * {@code g[t * n + u] = d i[t] / d v[u]} (n = {@link #terminals()}), for terminal
     * voltages {@code v}. The currents sum to zero.
     */
    void evaluate(double[] v, double[] i, double[] g);

    /** The terminal whose volts, over the last one's, work it: a base or a gate, a valve's grid, a diode's anode. */
    default int gate() {
        return 0;
    }

    /**
     * At how many points of a carrier cycle the law must be evaluated to know its mean current and its fundamental:
     * 4, 8, 16 or 32. {@code b}, {@code i} and {@code q} are the terminals' volts: mean, in phase and in quadrature.
     *
     * <p>What n points miss are the harmonics of the current from the (n-1)th up. A law that is a straight line or a
     * square over the whole cycle has none from the third on, and 4 points are as good as any number.
     */
    default int points(double[] b, double[] i, double[] q) {
        double largest = 0;
        for (int t = 1; t < b.length; t++) {
            largest = Math.max(largest, swing(i, q, t, 0));
        }
        return forSwing(largest);
    }

    /**
     * Whether nothing of it conducts anywhere in the cycle, so that its currents follow its volts in straight lines, the
     * same ones however those move until it does. The gate of a junction FET is two diodes that never do.
     */
    default boolean shut(double[] b, double[] i, double[] q) {
        return false;
    }

    /** Peak volts of carrier between terminals {@code s} and {@code t}. */
    static double swing(double[] i, double[] q, int s, int t) {
        double di = i[s] - i[t], dq = q[s] - q[t];
        return Math.sqrt(di * di + dq * dq);
    }

    /**
     * Points for a law that bends no sharper than a junction, under {@code volts} of carrier. Its harmonics die away with
     * their power of the carrier over a junction's 50 mV (two times kT/q): at these limits those left out are under a
     * thousandth of the fundamental. What a carrier drives hard, a sender's last stage or the grid of a valve that swings,
     * conducts in short pulses and takes all 32 (with 16 of them its amplitude came out 3 % wrong); a board's detector
     * takes 16, and the transistors around it, which the carrier hardly reaches, fewer.
     */
    static int forSwing(double volts) {
        return volts < 5e-3 ? 4 : volts < 40e-3 ? 8 : volts < 0.4 ? 16 : 32;
    }
}
