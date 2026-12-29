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
package io.github.bernasdzn.voltaic.solver.television;

/**
 * How strong a station comes in. At 50 MHz a wave goes in straight lines, a bit round corners, and is thrown back by the
 * ground: two aerials in sight of each other do better the higher both stand, twice as high being twice as strong, and
 * lose with the square of the distance; a hill in between casts a shadow, but not a black one.
 */
public final class Propagation {
    private static final double LIGHT = 299_792_458;
    /** An aerial is never lower than this over the ground, as far as its field is concerned, blocks. */
    private static final double LOWEST = 1.5;
    /** Loss for each solid block over an aerial, dB. */
    private static final double COVER = 2.5;
    /** Gain over a dipole in front, as a ratio of volts. */
    private static final double FRONT = 1.4;
    /** Share of that sideways on, of which half as much again is left at the back. */
    private static final double SIDE = 0.75;

    /** An aerial: where its middle is, the height of the ground there, solid blocks over it, and where it points (a unit vector). */
    public record Aerial(double x, double y, double z, double ground, int cover, double dx, double dz) {
        double height() {
            return Math.max(LOWEST, y - ground);
        }

        /** Volts, against a dipole, towards or from {@code o}. */
        double towards(Aerial o) {
            double x = o.x - this.x, z = o.z - this.z, d = Math.hypot(x, z);
            return FRONT * (d < 1e-6 ? SIDE : SIDE + (1 - SIDE) * (x * dx + z * dz) / d);
        }

        double through() {
            return Math.pow(10, -COVER * Math.min(cover, 60) / 20);
        }
    }

    private Propagation() {}

    /**
     * Peak volts of the carrier that {@code to} has behind its 75 ohms, matched: half of it is left across a set.
     *
     * @param watts   radiated by {@code from}
     * @param terrain height of the ground at even distances between the two, neither end included; may be empty
     */
    public static double volts(double watts, double hz, Aerial from, Aerial to, double[] terrain) {
        double length = LIGHT / hz;
        double flat = Math.hypot(to.x - from.x, to.z - from.z), d = Math.max(length / 2, Math.hypot(flat, to.y - from.y));
        double field = Math.sqrt(30 * 1.64 * watts) / d * from.towards(to) * to.towards(from);
        // the wave off the ground arrives upside down and all but cancels the straight one, far away
        double x = 2 * Math.PI * from.height() * to.height() / (length * d);
        double sight = 2 * Math.sin(Math.min(x, Math.PI / 2));
        double volts = field * sight * length / Math.PI * Math.sqrt(2) * from.through() * to.through();
        return volts * Math.pow(10, -shadow(from, to, flat, length, terrain) / 20);
    }

    /** Loss over the hill that is most in the way, as over a knife's edge, dB. */
    public static double shadow(Aerial from, Aerial to, double flat, double length, double[] terrain) {
        double worst = -9;
        int n = terrain.length;
        for (int i = 0; i < n; i++) {
            double t = (i + 1.0) / (n + 1), d1 = t * flat, d2 = flat - d1;
            if (d1 < 1 || d2 < 1) {
                continue;
            }
            double over = terrain[i] - (from.y + (to.y - from.y) * t);
            worst = Math.max(worst, over * Math.sqrt(2 * flat / (length * d1 * d2)));
        }
        // half a wave's clearance counts already in the ground's reflection: only what is really in the way does here
        return worst <= 0 ? 0 : 20 * Math.log10(1 + 2.0 * worst + 0.6 * worst * worst);
    }
}
