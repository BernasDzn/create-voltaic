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
 * The vision transmitter's modulator and its output valve. The picture makes the carrier weaker the brighter it is: full
 * power goes out in the sync pulses, a seventh of the amplitude in white. So the sync comes through longest as a station
 * fades, and a receiver can tell from the pulses how strong the station is whatever the picture shows.
 */
public final class Transmitter {
    /** Power into a matched aerial in the sync pulses, at the rated supply, W. */
    public static final double WATTS = 1;
    /** Amplitude, of full, for each volt of picture signal. */
    static final double DEPTH = 0.85;
    /** A line with less of a signal than this has none, and the station sends its test card. */
    private static final double SILENT = 0.06;
    /** Fields without a signal before it does. */
    private static final int PATIENCE = 5;

    private final Coder coder = new Coder();
    private final TestCard card;
    private final Trap trap = new Trap();
    private final float[] clean = new float[Standard.FIELD];
    private final float[] own = new float[Standard.FIELD];
    private double gain = 1;
    private boolean ownCard = true;
    private int quiet = PATIENCE + 1;

    public Transmitter(String name) {
        card = new TestCard(name);
    }

    /**
     * One field.
     *
     * @param volts what the line brings across 75 ohms, or null
     * @param out   the carrier's amplitude, 1 in the sync pulses at full power
     */
    public void send(float[] volts, float[] out) {
        double tip = 0;
        boolean signal = false;
        if (volts != null) {
            double low = 9, high = -9;
            for (int i = 0; i < volts.length; i++) {
                float v = clean[i] = (float) trap.pass(volts[i]);
                if (i > 16) {
                    low = Math.min(low, v);
                    high = Math.max(high, v);
                }
            }
            double pulse = high - low > SILENT ? pulse(clean, low, high) : 0;
            if (pulse > 0) {
                // the sync pulses are known to be 0.3 V high: it goes by them
                double to = Math.max(0.3, Math.min(6, Standard.BLACK / pulse));
                gain = ownCard ? to : gain + 0.2 * (to - gain);
                signal = true;
                tip = low;
            }
        }
        quiet = signal ? 0 : quiet + 1;
        ownCard = quiet > PATIENCE;
        float[] from = signal ? volts : null;
        if (ownCard) {
            coder.code(card.next(coder.second()), null, own);
            from = own;
        }
        double g = ownCard ? 1 : gain;
        for (int i = 0; i < out.length; i++) {
            double v = from == null ? 0 : (from[i] - tip) * g;
            double a = 1 - DEPTH * v;
            out[i] = (float) Math.max(0.03, a);
        }
    }

    /** How high the sync pulses stand: from their bottom to the pause at black after them; 0 if there are none. */
    private static double pulse(float[] volts, double low, double high) {
        double slice = low + 0.14 * (high - low), sum = 0;
        int run = 0, found = 0;
        for (int i = 0; i < volts.length - 8; i++) {
            if (volts[i] < slice) {
                run++;
            } else if (run > 0) {
                if (run >= Standard.SYNC * 0.6 && run <= Standard.SYNC * 1.4) {
                    double mean = 0;
                    for (int k = 2; k < 8; k++) {
                        mean += volts[i + k] / 6;
                    }
                    sum += mean - low;
                    found++;
                }
                run = 0;
            }
        }
        return found < Standard.ROWS / 2 ? 0 : sum / found;
    }

    /** Whether it sends its own test card, for want of anything else. */
    public boolean sendsCard() {
        return ownCard;
    }
}
