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
package io.github.bernasdzn.voltaic.solver.telephone;

import io.github.bernasdzn.voltaic.solver.board.Audio;

/**
 * What is heard of a telephone's receiver, but for what its own microphone puts into it. In a real one the speaker hears
 * that at once and thinks nothing of it; a game plays it half a second late, and nobody can speak against their own
 * echo. So a filter learns, from what the microphone hears, how much of it comes through, and takes just that away.
 */
final class Earpiece {
    private static final int TAPS = 64;
    /** How much of its error the filter puts right with each sample: little, so that it doesn't chase the other's voice. */
    private static final double LEARNS = 0.03;
    /** Sum of the squares of what the microphone heard over the filter's length below which there is nothing to learn from, Pa². */
    private static final double FAINT = TAPS * 1e-6;
    /** Far beyond anything it carries, in loudest sounds and in pascals. */
    private static final double RANGE = 1000;

    private final Audio coil, microphone = new Audio(RANGE), ear = new Audio(1, true);
    private final double[] filter = new double[TAPS];
    private final double[] said = new double[TAPS];
    private int at;

    Earpiece(double loudAmps) {
        coil = new Audio(RANGE * loudAmps);
    }

    void sample(double dt, double amps, double pascals) {
        coil.sample(dt, amps);
        microphone.sample(dt, pascals);
    }

    float[] take() {
        float[] sound = coil.take(), own = microphone.take();
        for (int k = 0; k < sound.length; k++) {
            at = (at + TAPS - 1) % TAPS;
            said[at] = own[k] * RANGE;
            double echo = 0, power = 0;
            for (int i = 0; i < TAPS; i++) {
                double x = said[(at + i) % TAPS];
                echo += filter[i] * x;
                power += x * x;
            }
            double rest = sound[k] * RANGE - echo;
            if (power > FAINT) {
                double step = LEARNS * Math.max(-1, Math.min(1, rest)) / power;
                for (int i = 0; i < TAPS; i++) {
                    filter[i] += step * said[(at + i) % TAPS];
                }
            }
            sound[k] = ear.limit(rest);
        }
        return sound;
    }
}
