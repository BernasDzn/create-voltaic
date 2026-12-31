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
 * What neutrons meet in a piece of the core: fuel rods with water between them, spread out into one even stuff. Two sorts of
 * neutrons are told apart, fast ones as fission makes them and slow ones in step with the heat of the water. All follows from what
 * atoms are there and from their measured cross sections:
 * <ul>
 *   <li>water slows neutrons down; thin or boiling water does it badly, so more get lost on the way;</li>
 *   <li>uranium 238 catches them while they slow down, the more the hotter it is, because its atoms' own motion blurs the narrow
 *   bands it catches in (Doppler). This is what stops a reactor that runs away;</li>
 *   <li>of the slow ones, some split uranium 235 or plutonium, the rest end in steel, water, ashes, xenon or a control rod.</li>
 * </ul>
 * Lengths in cm, cross sections in 1/cm.
 */
final class Lattice {
    /** How freely fast and slow neutrons wander, cm. */
    double d1, d2;
    /** Fast ones that are caught, and that slow down. */
    double a1, slow;
    /** Slow ones that are caught. */
    double a2;
    /** Neutrons set free, for each that is fast or slow. */
    double nf1, nf2;
    /** Fissions. */
    double f1, f2;
    /** Caught by uranium 238 while slowing down, which makes plutonium of it. */
    double breed;
    /** Flux of slow neutrons in the pellets, as a share of the mean over everything, and the factor for their speed. */
    double inFuel, pace;

    // of what a cell is made up
    private static final double FUEL = Fuel.FILLED * Math.PI * Fuel.PELLET * Fuel.PELLET / (Fuel.PITCH * Fuel.PITCH);
    private static final double STEEL = Fuel.FILLED * Math.PI * (Fuel.TUBE_OUT * Fuel.TUBE_OUT - Fuel.TUBE_IN * Fuel.TUBE_IN) / (Fuel.PITCH * Fuel.PITCH) + 0.008;
    static final double WATER = 1 - Fuel.FILLED * Math.PI * Fuel.TUBE_OUT * Fuel.TUBE_OUT / (Fuel.PITCH * Fuel.PITCH) - 0.008;

    /** Barns at 2200 m/s: caught, split; neutrons for each split. */
    static final double U5_A = 680.9, U5_F = 582.6, U5_NU = 2.425;
    static final double U8_A = 2.68;
    static final double P9_A = 1017.3, P9_F = 748.1, P9_NU = 2.874;
    static final double P0_A = 289.5;
    static final double P1_A = 1373, P1_F = 1011, P1_NU = 2.93;
    static final double XENON = 2.65e6;
    /** For two atoms of ash. */
    static final double ASH = 45;
    private static final double STEEL_A = 0.255, WATER_A = 0.0222;

    /** Barns caught and split on the way down, by an atom alone. */
    private static final double U5_RA = 419, U5_RF = 275, P9_RA = 480, P9_RF = 300, P0_RA = 700, P1_RA = 730, P1_RF = 570;
    /** Of those, what is left where atoms stand in each other's light. */
    private static final double SHADED = 0.55, P0_SHADED = 0.12;
    /** Water's power to slow neutrons down, 1/cm at 1 g/cm&sup3;. */
    private static final double SLOWING = 1.38;

    /** Control rods of boron carbide in the free places of an assembly: rods to a cm&sup2;, and their girth, cm. */
    private static final double RODS = 0.075 / (Fuel.PITCH * Fuel.PITCH), GIRTH = 2 * Math.PI * 0.44;

    /**
     * @param f    the fuel, or null for water alone
     * @param fuel temperature of its pellets, &deg;C
     * @param water temperature of the water, &deg;C
     * @param rho  g/cm&sup3; of water between the rods, with its bubbles
     * @param rods of a control rod's length here, what is in, 0 to 1
     */
    void set(Fuel f, double xenon, double fuel, double water, double rho, double rods) {
        rho = Math.max(0.01, rho);
        if (f == null) {
            plain(rho, water);
            return;
        }
        double wet = WATER * rho;
        // --- slowing down
        d1 = 1 / (3 * (0.295 * wet + 0.30 * FUEL + 0.35 * STEEL));
        double down = 0.0419 * wet + 0.003 * FUEL;
        double reach = SLOWING * wet;
        // uranium 238 in rods: Hellstrand's formula, with the shadow that the neighbours throw
        double shadow = Math.exp(-0.62 * rho * 2 * (Fuel.PITCH - 2 * Fuel.TUBE_OUT) * 1.9);
        double dancoff = 0.55 * shadow + 0.06;
        double sm = 4 / (2 * Fuel.PELLET * Fuel.DENSITY) * (1 - dancoff);
        double blur = 1 + (0.0061 + 0.0047 * sm) * (Math.sqrt(fuel + 273.15) - Math.sqrt(300));
        double i8 = (4.15 + 26.6 * Math.sqrt(sm)) * blur;
        double x8 = f.u238 * i8 * FUEL / reach;
        double x5a = SHADED * f.u235 * U5_RA, x5f = SHADED * f.u235 * U5_RF;
        double x9a = SHADED * (f.pu239 * P9_RA + f.pu241 * P1_RA) + P0_SHADED * f.pu240 * P0_RA, x9f9 = SHADED * f.pu239 * P9_RF, x9f1 = SHADED * f.pu241 * P1_RF;
        double small = FUEL / reach;
        double all = x8 + (x5a + x9a) * small + 0.012 * STEEL / Math.max(0.05, wet);
        double rodded = rods * RODS * GIRTH * 0.045 / down;
        double through = Math.exp(-all);
        // what is caught on the way, shared out by who caught it
        double caught = down * (1 / through - 1);
        double each = caught / all;
        slow = down;
        a1 = caught + rodded * down;
        breed = each * x8;
        // fast neutrons also split a little uranium 238
        double fast = 0.0042 * FUEL * f.u238 / Fuel.URANIUM;
        f1 = each * small * (x5f + x9f9 + x9f1) + fast;
        nf1 = each * small * (x5f * U5_NU + x9f9 * P9_NU + x9f1 * P1_NU) + fast * 2.8;
        // --- slow neutrons
        d2 = 1 / (3 * (2.08 * wet + 0.42 * FUEL + 0.9 * STEEL));
        double t = water + 273.15;
        pace = 0.8862 * Math.sqrt(293 / t);
        double hot = 1 - 0.00012 * (t - 293), plutonium = 1.05 + 0.0011 * (t - 293);
        double s5 = f.u235 * pace * hot, s9 = f.pu239 * pace * plutonium, s1 = f.pu241 * pace * 1.05;
        double split = s5 * U5_F + s9 * P9_F + s1 * P1_F;
        double inPellet = s5 * U5_A + s9 * P9_A + s1 * P1_A + pace * (f.u238 * U8_A + f.pu240 * P0_A + f.ash * ASH + xenon * XENON * 1.15);
        double outside = pace * (STEEL_A * STEEL + WATER_A * wet);
        // slow neutrons come from the water and are fewer inside the pellets
        double depth = inPellet * Fuel.PELLET;
        double thinner = 1 / (1 + 0.36 * depth);
        double mean = FUEL * thinner + (1 - FUEL);
        inFuel = thinner / mean;
        double w = 1 / mean;
        // a control rod takes nearly every slow neutron that meets it
        double rod = rods * RODS * GIRTH * 0.33;
        a2 = FUEL * inPellet * inFuel + outside * w + rod;
        f2 = FUEL * split * inFuel;
        nf2 = FUEL * inFuel * (s5 * U5_F * U5_NU + s9 * P9_F * P9_NU + s1 * P1_F * P1_NU);
    }

    /** Water round the core, with some steel in it. */
    private void plain(double rho, double water) {
        double wet = 0.9 * rho;
        d1 = 1 / (3 * (0.295 * wet + 0.035));
        slow = 0.0419 * wet + 0.0002;
        a1 = 0.0004;
        d2 = 1 / (3 * (2.08 * wet + 0.09));
        a2 = 0.8862 * Math.sqrt(293 / (water + 273.15)) * (WATER_A * wet + STEEL_A * 0.1);
        nf1 = nf2 = f1 = f2 = breed = 0;
        inFuel = 1;
        pace = 1;
    }

    /** Neutrons that come of one, if none left at the edges. */
    double endless() {
        return (nf1 + nf2 * slow / a2) / (a1 + slow);
    }

    /** How far neutrons get, squared: cm&sup2;. */
    double wander() {
        return d1 / (a1 + slow) + d2 / a2;
    }
}
