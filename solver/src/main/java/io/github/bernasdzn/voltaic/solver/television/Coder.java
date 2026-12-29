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
 * Puts a picture and a sound together into the signal of the {@link Standard}: sync pulses, blanking, and the sound on its
 * own carrier. Its counters are the station's clock. One field a call.
 */
public final class Coder {
    private static final int SINE = 4096;
    private static final float[] SINES = new float[SINE + 1];

    static {
        for (int i = 0; i <= SINE; i++) {
            SINES[i] = (float) Math.sin(2 * Math.PI * i / SINE);
        }
    }

    private boolean second;
    private double phase;
    private float heard;
    private final Trap first = new Trap(), middle = new Trap(), last = new Trap();

    /** Whether the field that {@link #code} makes next is the second of a picture, whose rows lie below the first's. */
    public boolean second() {
        return second;
    }

    /**
     * @param picture {@link Standard#ROWS} rows of {@link Standard#COLUMNS} from black, 0, to white, 1
     * @param sound   a tick of sound, -1 to 1, at any rate, or null for silence
     * @param emf     where the field goes, {@link Standard#FIELD} volts, as across a matched line
     */
    public void code(float[] picture, float[] sound, float[] emf) {
        int half = Standard.LINE / 2, start = second ? half : 0;
        // the second field starts in the middle of a line
        for (int i = 0; i < Standard.FIELD; i++) {
            int halfLine = i / half, inHalf = i % half, inLine = (i + start) % Standard.LINE;
            boolean low = halfLine < Standard.BROAD ? inHalf < half - Standard.NOTCH : inLine < Standard.SYNC;
            emf[i] = (float) (low ? Standard.TIP : Standard.BLACK);
        }
        double step = (double) Standard.COLUMNS / Standard.ACTIVE;
        for (int row = 0; row < Standard.ROWS; row++) {
            int at = (row + Standard.FIRST_ROW) * Standard.LINE + start + Standard.SYNC + Standard.BACK, from = row * Standard.COLUMNS;
            for (int i = 0; i < Standard.ACTIVE && at + i < Standard.FIELD; i++) {
                double x = Math.max(0, Math.min(Standard.COLUMNS - 1.001, (i + 0.5) * step - 0.5));
                int c = (int) x;
                float f = (float) (x - c), p = picture[from + c] * (1 - f) + picture[from + c + 1] * f;
                emf[at + i] += (float) (Standard.WHITE - Standard.BLACK) * Math.max(-0.05f, Math.min(1.1f, p));
            }
        }
        second = !second;
        // nothing of the picture may reach the sound's carrier
        for (int i = 0; i < Standard.FIELD; i++) {
            emf[i] = (float) last.pass(middle.pass(first.pass(emf[i])));
        }
        int n = sound == null ? 0 : sound.length;
        for (int i = 0; i < Standard.FIELD; i++) {
            if (n > 0) {
                double x = (double) i * n / Standard.FIELD;
                int k = (int) x;
                float before = k == 0 ? heard : sound[k - 1];
                double s = before + (sound[k] - before) * (x - k);
                phase += (Standard.SOUND_HZ + Standard.SOUND_SWING * Math.max(-1, Math.min(1, s))) / Standard.RATE;
            } else {
                phase += Standard.SOUND_HZ / Standard.RATE;
            }
            phase -= Math.floor(phase);
            emf[i] += (float) Standard.SOUND_VOLTS * SINES[(int) (phase * SINE)];
        }
        heard = n > 0 ? sound[n - 1] : 0;
    }
}
