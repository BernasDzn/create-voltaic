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
package io.github.bernasdzn.voltaic.sound;

import java.util.Random;

/**
 * The noise of a train of sparks: every one is a crack of the air, a push and a pull of a fraction of a millisecond with
 * some hiss after it. At a few a second one hears each by itself, at a hundred or more they run together into a rasping
 * note as high as there are sparks a second.
 */
public final class SparkSound {
    /** How long a crack and its hiss last, s. */
    private static final double CRACK = 0.00035, HISS = 0.0016;

    private final double rate;
    private final Random random = new Random();
    private double phase = random.nextDouble(), since = 1, size, low, step = 1;

    public SparkSound(double rate) {
        this.rate = rate;
    }

    /**
     * The next samples, -1 to 1.
     *
     * @param bangs a second
     * @param loud  0 to 1, how strong each is
     */
    public float[] next(int n, double bangs, double loud) {
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            phase += step * bangs / rate;
            if (phase >= 1) {
                phase -= 1;
                // no spark is quite like the last, nor quite on time
                step = 1 + 0.02 * random.nextGaussian();
                size = loud * Math.max(0.3, 1 + 0.25 * random.nextGaussian());
                since = 0;
            }
            double t = since / CRACK;
            double push = t < 6 ? (1 - t) * Math.exp(-t) : 0;
            double hiss = (random.nextDouble() * 2 - 1) * Math.exp(-since / HISS);
            double v = size * (0.75 * push + 0.45 * hiss);
            low += (v - low) * Math.min(1, 2 * Math.PI * 7000 / rate);
            since += 1 / rate;
            out[i] = (float) Math.tanh(1.3 * low);
        }
        return out;
    }

    /** How strong a coil's cracks are: by the energy of each, 1 for the forty joules of a coil at full power. */
    public static double loudness(double watts, double bangs, double length) {
        if (bangs <= 0) {
            return 0;
        }
        double joules = Math.max(2, watts / Math.max(bangs, 5));
        return Math.min(1, Math.sqrt(joules / 40)) * (length > 0.1 ? 1 : 0.35);
    }
}
