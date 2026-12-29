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
 * A vidicon camera tube and its amplifier. The lens throws the scene on a photoconductor; wherever light falls it leaks
 * charge until the electron beam comes by, line by line, and puts it back, and the current of that is the picture.
 *
 * <p>What makes it look as it does: the current goes with the 0.65th power of the light, which is the other way round from a
 * picture tube, so the two together come out right; the beam doesn't quite recharge a spot in one go, so something bright
 * that moves drags a tail; and the current is a tenth of a microampere at best, so in the dark the amplifier's noise shows. An
 * automatic target control turns the tube up as the scene gets darker, as far as it goes.
 */
public final class CameraTube {
    private static final double GAMMA = 0.65;
    /** Share of a spot's charge that one pass of the beam leaves, in good light and in the dark. */
    private static final double LAG = 0.12, DARK_LAG = 0.45;
    /** The amplifier's noise beside the signal of a white wall in daylight. */
    private static final double NOISE = 0.004;
    /** How far the target control goes either way, and how fast (of the way there, a field). */
    private static final double MOST = 14, LEAST = 0.7, HASTE = 0.08;
    /** How bright, as signal, it wants the brighter parts of the scene. */
    private static final double WANTED = 0.8;

    private final float[] charge = new float[2 * Standard.ROWS * Standard.COLUMNS];
    private final float[] picture = new float[Standard.ROWS * Standard.COLUMNS];
    private final Hiss hiss;
    private double gain = 1;

    public CameraTube(long seed) {
        hiss = new Hiss(seed);
    }

    /**
     * One field of what the lens throws on it.
     *
     * @param light  rows of the field, {@link Standard#ROWS} by {@link Standard#COLUMNS}; 1 is a white wall in the sun
     * @param second whether they are those of the second field
     * @param power  how well its supply and its heater do, 0 to 1
     * @return the picture from black to white, good until the next call
     */
    public float[] scan(float[] light, boolean second, double power) {
        int n = picture.length, from = second ? n : 0;
        float g = (float) (gain * power), noise = (float) (NOISE * gain * power);
        double sum = 0;
        for (int i = 0; i < n; i++) {
            float seen = Math.max(0, light[i]);
            float current = seen <= 0 ? 0 : (float) Math.pow(seen, GAMMA);
            float held = charge[from + i], keep = (float) (LAG + (DARK_LAG - LAG) * Math.max(0, 1 - 4 * current));
            held = held * keep + current * (1 - keep);
            charge[from + i] = held;
            sum += held * held;
            float out = held * g;
            // the beam has only so much current: highlights are rounded off
            out = out < 0.85f ? out : 0.85f + 0.2f * (float) Math.tanh((out - 0.85f) / 0.2f);
            picture[i] = out + noise * hiss.next();
        }
        double level = Math.sqrt(sum / n) * 1.35; // about where the brighter parts are
        double to = Math.max(LEAST, Math.min(MOST, WANTED / Math.max(level, 1e-4)));
        gain *= Math.pow(to / gain, HASTE);
        return picture;
    }

    /** How far the target control has turned it up. */
    public double gain() {
        return gain;
    }
}
