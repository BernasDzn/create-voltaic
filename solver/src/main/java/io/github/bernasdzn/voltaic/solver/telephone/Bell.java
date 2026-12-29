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
 * A telephone's bell: a polarized armature that the ringing current throws to and fro, with a hammer that hits one gong
 * going this way and the other going that way. Each gong rings on in its own few notes until they have died away, and
 * that is what one hears.
 */
final class Bell {
    /** The current that throws the hammer over, A. */
    private static final double THROWS = 2.5e-3;
    /** And the one that it hits hardest at. */
    private static final double FULL = 10e-3;
    /** Hz, seconds until down to a third, share: of the one gong, and of the other. */
    private static final double[][][] NOTES = {
        {{1046, 0.45, 1}, {2510, 0.22, 0.5}, {3730, 0.1, 0.25}},
        {{1245, 0.45, 1}, {2890, 0.22, 0.5}, {3390, 0.1, 0.25}}};
    private static final int MODES = NOTES[0].length;
    /** What two gongs struck again and again add up to stays within full scale. */
    private static final double LOUDNESS = 0.11;
    private static final double SILENT = 1e-4;

    private final double[] turn = new double[2 * MODES];
    private final double[] fade = new double[2 * MODES];
    private final double[] sound = new double[2 * MODES];
    private final double[] last = new double[2 * MODES];
    private final double[] kick = new double[2 * MODES];
    private int side;
    private double time;
    private long samples;
    private int strikes;
    private final float[] buffer = new float[Audio.RATE / 4];
    private int count;

    Bell() {
        for (int k = 0; k < 2 * MODES; k++) {
            double[] note = NOTES[k / MODES][k % MODES];
            double r = Math.exp(-1 / (note[1] * Audio.RATE));
            double w = 2 * Math.PI * note[0] / Audio.RATE;
            turn[k] = 2 * r * Math.cos(w);
            fade[k] = r * r;
            kick[k] = note[2] * Math.sin(w) * LOUDNESS;
        }
    }

    /** The coil carried {@code amps} for {@code dt}. */
    void step(double amps, double dt) {
        int to = amps > THROWS ? 1 : amps < -THROWS ? -1 : side;
        if (to != side) {
            if (side != 0) {
                strikes++;
                double hard = Math.min(1, Math.abs(amps) / FULL);
                int gong = to > 0 ? 0 : MODES;
                for (int k = gong; k < gong + MODES; k++) {
                    sound[k] += kick[k] * hard;
                }
            }
            side = to;
        }
        time += dt;
        long until = (long) (time * Audio.RATE);
        for (; samples < until; samples++) {
            double sum = 0;
            for (int k = 0; k < sound.length; k++) {
                double next = turn[k] * sound[k] - fade[k] * last[k];
                last[k] = sound[k];
                sound[k] = next;
                sum += next;
            }
            if (count < buffer.length) {
                buffer[count++] = (float) Math.tanh(sum);
            }
        }
    }

    /** What it sounded like since the last call; empty when it is still. */
    float[] take() {
        double left = 0;
        for (int k = 0; k < sound.length; k++) {
            left += Math.abs(sound[k]) + Math.abs(last[k]);
        }
        if (left < SILENT) {
            java.util.Arrays.fill(sound, 0);
            java.util.Arrays.fill(last, 0);
            if (left == 0) {
                count = 0;
            }
        }
        float[] out = java.util.Arrays.copyOf(buffer, count);
        count = 0;
        return out;
    }

    /** How often the hammer hit since the last call. */
    int takeStrikes() {
        int n = strikes;
        strikes = 0;
        return n;
    }

    /** Whether it has to be asked again before long: the hammer goes, or a gong sounds. */
    boolean isStill() {
        for (double s : sound) {
            if (s != 0) {
                return false;
            }
        }
        return true;
    }
}
