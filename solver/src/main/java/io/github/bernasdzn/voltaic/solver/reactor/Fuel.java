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
package io.github.bernasdzn.voltaic.solver.reactor;

/**
 * What is in one fuel assembly: 640 steel tubes, three metres long, with pellets of uranium dioxide in them. Burning it splits
 * uranium 235, breeds plutonium out of uranium 238, and leaves the ashes. Amounts are atoms in 10<sup>-24</sup> cm&sup3; of pellet,
 * so that times a cross section in barns they give 1/cm.
 */
public final class Fuel {
    /** Radii of a pellet and of the tube round it, inside and out, and the distance from tube to tube, cm. */
    static final double PELLET = 0.43, TUBE_IN = 0.437, TUBE_OUT = 0.475, PITCH = 1.26;
    /** Side of an assembly, cm: three of them to a block. */
    public static final double SIDE = 100 / 3.0;
    /** Length of the pellets' column, cm. */
    public static final double LENGTH = 300;
    /** Of the places in an assembly, those with a fuel rod in them. The others are for the control rods. */
    static final double FILLED = 0.92;
    static final int RODS = (int) Math.round(FILLED * SIDE * SIDE / (PITCH * PITCH));
    /** Pellet density, g/cm&sup3;, and with it the atoms of uranium. */
    static final double DENSITY = 10.3;
    static final double URANIUM = DENSITY * 0.6022 / 270;
    /** Tonnes of uranium in an assembly. */
    public static final double TONNES = RODS * Math.PI * PELLET * PELLET * LENGTH * DENSITY * 1e-6 * 238 / 270;
    /** Uranium 235 in fresh fuel; natural uranium has 0.71 %. */
    public static final double ENRICHMENT = 0.015;

    double u235, u238, pu239, pu240, pu241;
    /** Fissions so far: each leaves two atoms of ash. */
    double ash;
    double iodine, xenon;
    /** Heat that the ashes of each sort still give, as a share of the power that made them, watts. */
    final double[] afterglow = new double[Afterglow.SORTS];
    /** Megawatt-days so far for each tonne. */
    double burnup;
    /** Of its tubes, those that have burst or melted, 0 to 1. */
    double broken;

    private Fuel() {}

    public static Fuel fresh() {
        return enriched(ENRICHMENT);
    }

    static Fuel enriched(double share) {
        Fuel f = new Fuel();
        f.u235 = share * URANIUM;
        f.u238 = (1 - share) * URANIUM;
        return f;
    }

    /** Megawatt-days that a tonne of it has given. */
    public double burnup() {
        return burnup;
    }

    /** What a tonne gives in a full core before that no longer runs, megawatt-days. */
    public static final double LASTS = 11_500;

    /** Of what fuel in the shape of {@link #save} can give, what is still in it, 0 to 1. */
    public static double left(double burnup) {
        return Math.max(0, Math.min(1, 1 - burnup / LASTS));
    }

    /** Where {@link #save} puts the burn-up. */
    public static final int BURNUP = 8;

    /** Of uranium 235 and plutonium together, what is left in it, as a share of all the uranium there was. */
    public double fissile() {
        return (u235 + pu239 + pu241) / URANIUM;
    }

    public double broken() {
        return broken;
    }

    /** Whether it has been in a running reactor. */
    public boolean isSpent() {
        return ash > 0;
    }

    /** Watts it gives by itself, long after the last fission too. */
    public double glow() {
        double sum = 0;
        for (double a : afterglow) {
            sum += a;
        }
        return sum;
    }

    /** Lets it lie for a while out of the core. */
    public void lie(double seconds) {
        Afterglow.decay(afterglow, 0, seconds);
        double slow = seconds * Core.HASTE;
        double i = iodine * Math.exp(-Core.IODINE_DECAY * slow);
        xenon = xenon * Math.exp(-Core.XENON_DECAY * slow)
            + Core.IODINE_DECAY * iodine / (Core.XENON_DECAY - Core.IODINE_DECAY) * (Math.exp(-Core.IODINE_DECAY * slow) - Math.exp(-Core.XENON_DECAY * slow));
        iodine = i;
    }

    public double[] save() {
        double[] d = new double[10 + afterglow.length];
        d[0] = u235;
        d[1] = u238;
        d[2] = pu239;
        d[3] = pu240;
        d[4] = pu241;
        d[5] = ash;
        d[6] = iodine;
        d[7] = xenon;
        d[8] = burnup;
        d[9] = broken;
        System.arraycopy(afterglow, 0, d, 10, afterglow.length);
        return d;
    }

    /** What {@link #save} gave, or fresh fuel if it is of another length. */
    public static Fuel load(double[] d) {
        Fuel f = fresh();
        if (d.length == 10 + f.afterglow.length) {
            f.u235 = d[0];
            f.u238 = d[1];
            f.pu239 = d[2];
            f.pu240 = d[3];
            f.pu241 = d[4];
            f.ash = d[5];
            f.iodine = d[6];
            f.xenon = d[7];
            f.burnup = d[8];
            f.broken = d[9];
            System.arraycopy(d, 10, f.afterglow, 0, f.afterglow.length);
        }
        return f;
    }
}
