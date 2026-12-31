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
 * A Tesla coil by its measures: a flat spiral of copper tube round the foot of a tall winding of thin wire, with a
 * toroid of sheet metal on top. What the coils have in henries and the top in farads follows from those, by the
 * formulas coil builders use, and with them the note the coil rings at: a taller winding rings lower.
 *
 * <p>One block is one metre. The primary's tap says how many turns of the spiral are in use.
 */
public final class CoilShape {
    private static final double MU0 = 4e-7 * Math.PI, EPS0 = 8.854e-12, INCH = 0.0254;

    /** The spiral: radius of its first turn and what each turn adds, radius of its tube, metres. */
    public static final double PRIMARY_INNER = 0.62, PRIMARY_PITCH = 0.07, TUBE_RADIUS = 0.012;
    public static final double LEAST_TURNS = 1, MOST_TURNS = 11;
    /** The winding: its radius, and turns on a block of it. */
    public static final double WINDING_RADIUS = 0.3, TURNS_PER_BLOCK = 300;
    /** The enamelled wire, metres, and how much more than its skin the turns beside each other cost. */
    private static final double WIRE_DIAMETER = 0.002, CROWDING = 3, COPPER = 1.72e-8;
    /** The toroid, over all and through its tube. */
    public static final double TOROID_ACROSS = 2, TOROID_TUBE = 0.5;
    /** The ball on the breakout point. */
    public static final double POINT_RADIUS = 0.04;
    /** What dry air stands, V/m. */
    public static final double AIR = 3e6;

    /** Blocks of winding that a coil may have. */
    public static final int MOST_BLOCKS = 6;

    /** From the ground to the foot of the winding, and from its top to the middle of the toroid. */
    private static final double FOOT = 1, NECK = 0.5;
    /** The spiral lies this much below the foot of the winding. */
    private static final double SPIRAL_BELOW = 0.1;

    private CoilShape() {}

    // ---- primary -------------------------------------------------------------------------

    /** Henries of the spiral with {@code turns} in use: every turn with itself and with every other. */
    public static double primaryHenries(double turns) {
        int n = (int) Math.ceil(turns - 1e-9);
        double l = 0;
        for (int a = 0; a < n; a++) {
            double ra = PRIMARY_INNER + a * PRIMARY_PITCH, wa = Math.min(1, turns - a);
            l += wa * wa * MU0 * ra * (Math.log(8 * ra / TUBE_RADIUS) - 2);
            for (int b = 0; b < a; b++) {
                l += 2 * wa * mutualOfRings(ra, PRIMARY_INNER + b * PRIMARY_PITCH, 0);
            }
        }
        return l;
    }

    /** Maxwell's formula for two rings on one axis, {@code apart} metres from each other along it. */
    static double mutualOfRings(double a, double b, double apart) {
        double s = (a + b) * (a + b) + apart * apart, k2 = 4 * a * b / s, k = Math.sqrt(k2);
        // complete elliptic integrals by the arithmetic-geometric mean
        double x = 1, g = Math.sqrt(1 - k2), sum = k2 / 2, pow = 0.5;
        for (int i = 0; i < 8; i++) {
            double c = (x - g) / 2, m = (x + g) / 2;
            g = Math.sqrt(x * g);
            x = m;
            pow *= 2;
            sum += pow * c * c;
        }
        double kk = Math.PI / (2 * x), ee = kk * (1 - sum);
        return MU0 * Math.sqrt(a * b) * ((2 / k - k) * kk - 2 / k * ee);
    }

    // ---- secondary -----------------------------------------------------------------------

    public static double windingTurns(int blocks) {
        return TURNS_PER_BLOCK * blocks;
    }

    /** Wheeler's formula for a single layer. */
    public static double windingHenries(int blocks) {
        double n = windingTurns(blocks), r = WINDING_RADIUS;
        return MU0 * n * n * Math.PI * r * r / (blocks + 0.9 * r);
    }

    /** Between the spiral and the winding. */
    public static double mutualHenries(double turns, int blocks) {
        int n = (int) Math.ceil(turns - 1e-9), slices = 16 * blocks;
        double m = 0, each = windingTurns(blocks) / slices;
        for (int a = 0; a < n; a++) {
            double ra = PRIMARY_INNER + a * PRIMARY_PITCH, wa = Math.min(1, turns - a);
            for (int k = 0; k < slices; k++) {
                m += wa * each * mutualOfRings(ra, WINDING_RADIUS, SPIRAL_BELOW + (k + 0.5) * blocks / slices);
            }
        }
        return m;
    }

    /** Farads of the winding by itself: Medhurst's measurements. */
    public static double windingFarads(int blocks) {
        double h = blocks / INCH, r = WINDING_RADIUS / INCH;
        return (0.29 * h + 0.41 * r + 1.94 * Math.sqrt(r * r * r / h)) * 1e-12;
    }

    /** Farads of the toroid. */
    public static double toroidFarads() {
        double d = TOROID_ACROSS / INCH, t = TOROID_TUBE / INCH;
        return 2.8 * (1.2781 - t / d) * Math.sqrt(Math.PI * (d - t) * t / 4) * 1e-12;
    }

    public static double topFarads(int blocks, boolean toroid) {
        return windingFarads(blocks) + (toroid ? toroidFarads() : 0);
    }

    /** Ohms of the winding's wire at {@code hertz}, where the current keeps to the wire's skin. */
    public static double windingOhms(int blocks, double hertz) {
        double skin = Math.sqrt(COPPER / (Math.PI * hertz * MU0));
        double length = windingTurns(blocks) * 2 * Math.PI * WINDING_RADIUS;
        return CROWDING * COPPER * length / (Math.PI * WIRE_DIAMETER * skin);
    }

    /** What the winding rings at by itself, hertz. */
    public static double windingHertz(int blocks, boolean toroid) {
        return hertz(windingHenries(blocks), topFarads(blocks, toroid));
    }

    public static double hertz(double henries, double farads) {
        return 1 / (2 * Math.PI * Math.sqrt(henries * farads));
    }

    // ---- the top ---------------------------------------------------------------------------

    /** Height of the toroid's middle over the ground the coil stands on. */
    public static double topHeight(int blocks) {
        return FOOT + blocks + NECK;
    }

    /** From the toroid down to the spiral's strike rail: a spark longer than this can go home. */
    public static double toRail(int blocks) {
        return blocks + NECK;
    }

    /**
     * Volts on top at which the air gives way: soon at a small ball that sticks out, late on the smooth round of the
     * toroid, and at once on the bare end of a winding.
     */
    public static double breakoutVolts(boolean toroid, boolean point) {
        if (!toroid) {
            return AIR * 0.015;
        }
        if (point) {
            return AIR * POINT_RADIUS;
        }
        // the field on the rim of a toroid is its volts over its tube's radius, less what the hole spares it
        double r = TOROID_TUBE / 2, ring = (TOROID_ACROSS - TOROID_TUBE) / 2;
        double share = Math.log(8 * ring / r) / (1 + r / (2 * ring) * Math.log(8 * ring / r)) ;
        return AIR * r * share;
    }

    /**
     * Farads through the air between the tops of two coils {@code apart} metres from each other, with the
     * ground under both.
     */
    public static double farThrough(double farads1, double height1, double farads2, double height2, double apart) {
        double up = height1 - height2, both = height1 + height2;
        double real = Math.sqrt(apart * apart + up * up), image = Math.sqrt(apart * apart + both * both);
        return farads1 * farads2 / (4 * Math.PI * EPS0) * (1 / real - 1 / image);
    }

    /**
     * The electric field, V/m for each volt on a top of {@code farads} at {@code height}: at a point {@code x} metres to
     * the side and {@code y} over the ground.
     */
    public static double fieldPerVolt(double farads, double height, double x, double y) {
        double q = farads / (4 * Math.PI * EPS0);
        double dy = y - height, my = y + height;
        double r = Math.max(0.5, Math.sqrt(x * x + dy * dy)), m = Math.sqrt(x * x + my * my);
        double ex = q * (x / (r * r * r) - x / (m * m * m)), ey = q * (dy / (r * r * r) - my / (m * m * m));
        return Math.sqrt(ex * ex + ey * ey);
    }
}
