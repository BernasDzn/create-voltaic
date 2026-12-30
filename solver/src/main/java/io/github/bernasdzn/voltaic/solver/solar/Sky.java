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
package io.github.bernasdzn.voltaic.solver.solar;

/**
 * The light of the sky at one moment: where the sun stands, what comes straight from it, and what the rest of the sky gives.
 * Directions are the game's: x to the east, y up, z to the south. The sun goes from east to west straight overhead.
 *
 * @param x       the way to the sun, a unit vector (its z is always 0)
 * @param y       the sine of its height
 * @param direct  W/m&sup2; on a face turned to the sun
 * @param diffuse W/m&sup2; from the whole sky on a level face
 */
public record Sky(double x, double y, double direct, double diffuse) {
    /** No sky at all: a cave, the Nether. */
    public static final Sky NONE = new Sky(0, -1, 0, 0);

    /** What is left of the light above the air after one thickness of it, W/m&sup2;: gives 900 straight from the sun at noon. */
    private static final double ABOVE = 1286, CLEARNESS = 0.7;
    /** What a clear sky gives at noon without the sun. */
    private static final double BLUE = 100;
    /** What gets through rain clouds and through a thunderstorm, of all that comes in above them. */
    private static final double RAIN = 0.2, THUNDER = 0.07;
    /** The sky goes on giving light until the sun is this far down (sine). */
    private static final double DUSK = 0.12;
    /** Of the light that falls on the ground, what it throws back. */
    private static final double GROUND = 0.2;

    /**
     * @param angle   of the sun, radians: 0 at noon, a quarter turn at dusk, three quarters at dawn
     * @param rain    0 to 1
     * @param thunder 0 to 1
     */
    public static Sky of(double angle, double rain, double thunder) {
        double up = Math.cos(angle);
        double direct = 0, diffuse = 0;
        if (up > 0) {
            double degrees = Math.toDegrees(Math.asin(Math.min(1, up)));
            // how much air the light goes through (Kasten and Young), and what that leaves of it (Meinel)
            double air = 1 / (up + 0.50572 * Math.pow(degrees + 6.07995, -1.6364));
            direct = ABOVE * Math.pow(CLEARNESS, Math.pow(air, 0.678));
            diffuse = BLUE * Math.pow(up, 0.6);
        }
        if (up > -DUSK) {
            diffuse += 4 * Math.min(1, 1 + up / DUSK) * Math.max(0, 1 - Math.max(0, up));
        }
        double wet = Math.max(0, Math.min(1, rain)), storm = wet * Math.max(0, Math.min(1, thunder));
        double all = direct * Math.max(0, up) + diffuse, through = RAIN + (THUNDER - RAIN) * storm;
        return new Sky(-Math.sin(angle), up, direct * (1 - wet), diffuse * (1 - wet) + all * through * wet);
    }

    /**
     * What a flat face gets, W/m&sup2;.
     *
     * @param nx  the way it faces, a unit vector
     * @param sun how much of the sun's own light reaches it past what stands in the way, 0 to 1
     * @param open how much of the sky it sees, 0 to 1
     */
    public double on(double nx, double ny, double nz, double sun, double open) {
        double facing = Math.max(0, nx * x + ny * y);
        // glass throws light back that comes in flat
        double enters = facing <= 0 ? 0 : Math.max(0, 1 - 0.05 * (1 / facing - 1));
        double level = direct * Math.max(0, y) + diffuse;
        return direct * facing * enters * sun + diffuse * open * (1 + ny) / 2 + GROUND * level * open * (1 - ny) / 2;
    }

    /** What falls on level ground in the open, W/m&sup2;: 1000 at noon on a clear day. */
    public double level() {
        return on(0, 1, 0, 1, 1);
    }
}
