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
 * The heat that a reactor goes on making once its chain reaction has stopped, because what the split atoms left is
 * radioactive: 7 % of its power a second after, 2 % after a quarter of an hour. Eleven sorts of ash, each with a pace of its own,
 * add up to the measured curve (American Nuclear Society, standard of 1973, for uranium 235).
 *
 * <p>The sorts that last for days go by those of the game, 72 times as fast as ours, but none is made to last less than an hour.
 */
final class Afterglow {
    /** Of the reactor's power, what each sort comes to after a long time at it. */
    private static final double[] SHARE = {0.00299, 0.00825, 0.01550, 0.01935, 0.01165, 0.00645, 0.00231, 0.00164, 0.00085, 0.00043, 0.00057};
    /** What decays of it, 1/s. */
    private static final double[] PACE = {1.772, 0.5774, 6.743e-2, 6.214e-3, 4.739e-4, 4.810e-5, 5.344e-6, 5.716e-7, 1.036e-7, 2.959e-8, 7.585e-10};
    static final int SORTS = SHARE.length;
    /** All of it, as a share of the power. */
    static final double MOST;

    static {
        double sum = 0;
        for (int j = 0; j < SORTS; j++) {
            sum += SHARE[j];
            PACE[j] = Math.min(PACE[j] * Core.HASTE, Math.max(PACE[j], Math.log(2) / 3600));
        }
        MOST = sum;
    }

    private Afterglow() {}

    /** {@code dt} seconds on, with {@code watts} from fission all the while. */
    static void decay(double[] glow, double watts, double dt) {
        for (int j = 0; j < SORTS; j++) {
            double full = SHARE[j] * watts;
            glow[j] = full + (glow[j] - full) * Math.exp(-PACE[j] * dt);
        }
    }
}
