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

import java.util.List;

/**
 * A television set from its aerial socket to its picture tube, a field at a time: tuner, detector and automatic gain, the
 * sound's own receiver, the sync separator, the two sweeps and the beam.
 *
 * <p>Nothing tells it where a picture begins. Two oscillators sweep the beam across the tube and down it, each a little
 * slower than it should go, and what the sync separator makes of the signal sets them off early: a line pulse the one, the
 * long field pulse, which charges a capacitor, the other. So the picture stands while the pulses can be told from the noise,
 * tears at the edges and then rolls as a station fades, and without one the beam writes the receiver's own noise. The
 * two hold knobs set how slow the oscillators go by themselves.
 *
 * <p>Its supply matters too: with less of it the sweeps don't reach the edges, the beam is slower and there is less of it,
 * and the ripple of a rectifier shows as a dark bar that wanders up the picture.
 */
public final class Receiver {
    /** The noise of the first valve and of the sky together, as volts behind the aerial's 75 ohms over the bandwidth. */
    public static final double NOISE_VOLTS = 1.9e-6;
    /** How far the gain goes: this much at the aerial, the peak of the carrier, still makes a full signal at the detector. */
    private static final double FAINTEST = 5e-6;

    /** What reaches the set on its aerial: a station's carrier, or another on the same channel. */
    public record Carrier(float[] amplitude, double volts, double offsetHz, long station) {}

    /** What the beam draws in one sweep across the tube. */
    public static final class Line {
        /** Where the sweep is on the tube: 0 at the left edge and the top, 1 at the right and the bottom. */
        public float left, right, y;
        /** The light of {@link Standard#COLUMNS} equal parts of it, 1 being white. */
        public final float[] light = new float[Standard.COLUMNS];
    }

    // knobs
    private double contrast = 1, brightness = 0, lineHold = 0.5, fieldHold = 0.5;

    private final Hiss hiss;
    private double agc = 1;
    private final Trap trap = new Trap();
    private double smooth;
    private double tip = 0, syncLow, integrated;
    private boolean below, tripped;
    // the sweeps: how long since each beam last flew back, in samples
    private double lineClock, fieldClock;
    private int sinceLine;
    private final float[] sum = new float[Standard.COLUMNS];
    private final int[] count = new int[Standard.COLUMNS];
    // sound
    private double soundI, soundQ, lowI, lowQ, lastI, lastQ, deaf;
    private int soundStep;
    private double audio, audioSum;
    private int audioCount;
    private final float[] heard = new float[Standard.FIELD / 40];
    // the supply
    private double tubeVolts, warmth;
    private Line[] lines = new Line[0];
    private int drawn;
    // how well it does
    private int linePulses, inTime, fieldPulses;
    private double steady, strength;

    private static final double[] COS = new double[16], SIN = new double[16];

    static {
        for (int i = 0; i < 16; i++) { // the sound's carrier goes round 7 times in 16 samples
            COS[i] = Math.cos(2 * Math.PI * 7 * i / 16);
            SIN[i] = Math.sin(2 * Math.PI * 7 * i / 16);
        }
    }

    public Receiver(long seed) {
        hiss = new Hiss(seed);
        lineClock = Math.floorMod(seed * 31, Standard.LINE);
        fieldClock = Math.floorMod(seed * 7919, Standard.FIELD);
    }

    /** Contrast from 0 to 2, brightness from -1 to 1, both holds from 0 to 1. */
    public void setKnobs(double contrast, double brightness, double lineHold, double fieldHold) {
        this.contrast = contrast;
        this.brightness = brightness;
        this.lineHold = lineHold;
        this.fieldHold = fieldHold;
    }

    /**
     * One field from its aerial socket.
     *
     * @param supply the set's direct voltage over the field, of its rated one, evenly spaced; 0 is off
     * @param heat   how hot its cathodes are, 0 to 1 (they give nothing below a half)
     */
    public void fromAerial(List<Carrier> carriers, float[] supply, double heat) {
        int n = Standard.FIELD;
        float[] v = work;
        double sigma = NOISE_VOLTS, peak = 0;
        int k = carriers.size();
        double[] cos = new double[k], sin = new double[k], dc = new double[k], ds = new double[k];
        for (int j = 0; j < k; j++) {
            Carrier c = carriers.get(j);
            double turn = 2 * Math.PI * c.offsetHz() / Standard.RATE, at = phase(c.station());
            cos[j] = Math.cos(at) * c.volts();
            sin[j] = Math.sin(at) * c.volts();
            dc[j] = Math.cos(turn);
            ds[j] = Math.sin(turn);
            phases.put(c.station(), (at + turn * n) % (2 * Math.PI));
            peak = Math.max(peak, c.volts());
        }
        strength = peak;
        phases.keySet().removeIf(s -> carriers.stream().noneMatch(c -> c.station() == s));
        double least = 1 / 60.0, most = 1 / FAINTEST;
        double gain = agc < least || agc > most ? most : agc;
        boolean clean = peak > 2000 * sigma && k == 1;
        for (int i = 0; i < n; i++) {
            double re = 0, im = 0;
            for (int j = 0; j < k; j++) {
                double a = carriers.get(j).amplitude()[i], c = cos[j], s = sin[j];
                re += a * c;
                im += a * s;
                if (!clean) {
                    cos[j] = c * dc[j] - s * ds[j];
                    sin[j] = c * ds[j] + s * dc[j];
                }
            }
            double level;
            if (clean) {
                level = gain * carriers.get(0).amplitude()[i] * peak;
            } else {
                re += sigma * hiss.next();
                im += sigma * hiss.next();
                level = gain * Math.sqrt(re * re + im * im);
            }
            // the sync pulses are the strongest there is: the gain follows them, down at once and up slowly
            gain *= level > 1 ? 1 - 0.02 * Math.min(level - 1, 1) : 1 + 6e-5;
            gain = Math.max(least, Math.min(most, gain));
            v[i] = (float) ((1 - level) / Transmitter.DEPTH);
        }
        agc = gain;
        receive(v, supply, heat);
    }

    private final java.util.HashMap<Long, Double> phases = new java.util.HashMap<>();
    private final float[] work = new float[Standard.FIELD];

    private double phase(long station) {
        return phases.computeIfAbsent(station, s -> (s * 0.618033988749895) % 1 * 2 * Math.PI);
    }

    /** One field from its line socket: volts across it, or null for nothing plugged in there. */
    public void fromLine(float[] volts, float[] supply, double heat) {
        strength = 0;
        for (int i = 0; i < Standard.FIELD; i++) {
            work[i] = (float) (lineGain * ((volts == null ? 0 : volts[i]) + 0.002f * hiss.next()));
        }
        receive(work, supply, heat);
        // several sets on one line share its volts: the depth of the sync pulses, always the same at the camera, tells how much is left
        lineGain = Math.max(0.6, Math.min(4, lineGain * (1 + 0.3 * (porch < 0.02 ? 0 : Math.max(-0.5, Math.min(0.5, 0.3 / porch - 1))))));
    }

    /** The gain for the line socket; and how far the pulses go down from the black that follows them, V. */
    private double lineGain = 1, porch;

    private void receive(float[] v, float[] supply, double heat) {
        warmth = Math.max(0, Math.min(1, 2 * heat - 1));
        drawn = 0;
        linePulses = inTime = fieldPulses = 0;
        int heardAt = 0;
        double lineOwn = Standard.LINE * (0.985 + 0.13 * lineHold), fieldOwn = Standard.FIELD * (0.985 + 0.17 * fieldHold);
        double high = 0, width = 0, drive = 0, light = 0;
        for (int i = 0; i < Standard.FIELD; i++) {
            double in = v[i];
            if ((i & 31) == 0) {
                high = supply[Math.min(supply.length - 1, i * supply.length / Standard.FIELD)];
                // the beam's own volts come from the line sweep, and stay on the tube for a while
                tubeVolts += (high - tubeVolts) * (high > tubeVolts ? 32.0 / Standard.RATE / 0.4 : 32.0 / Standard.RATE / 1.5);
                width = tubeVolts < 0.02 ? 0 : Math.min(1.6, high / Math.sqrt(tubeVolts));
                drive = contrast * Math.min(1.2, high);
                light = warmth * tubeVolts * tubeVolts;
            }

            // ---- the picture without the sound's carrier, and that carrier: mixed with one like it, its swing is left
            double seen = trap.pass(in), carrier = in - seen;
            soundI += carrier * COS[soundStep & 15];
            soundQ -= carrier * SIN[soundStep & 15];
            soundStep++;
            if ((soundStep & 7) == 0) {
                lowI += (soundI / 8 - lowI) * 0.75;
                lowQ += (soundQ / 8 - lowQ) * 0.75;
                soundI = soundQ = 0;
                double size = lowI * lowI + lowQ * lowQ + lastI * lastI + lastQ * lastQ;
                // the ratio detector: how far the carrier has turned since, whatever its strength
                double turned = size < 1e-9 ? 0 : Math.atan2(lowQ * lastI - lowI * lastQ, lowI * lastI + lowQ * lastQ);
                double full = 2 * Math.PI * Standard.SOUND_SWING * 8 / Standard.RATE;
                double limited = Math.min(1, size / 2e-4);
                lastI = lowI;
                lastQ = lowQ;
                audio += (Math.max(-1.6, Math.min(1.6, turned / full)) * limited - audio) * 0.4;
                audioSum += audio;
                if (++audioCount == 5) {
                    if (heardAt < heard.length) {
                        deaf += (audioSum / 5 - deaf) * 0.01; // the coupling capacitor
                        heard[heardAt++] = (float) ((audioSum / 5 - deaf) * warmth * Math.min(1, high));
                    }
                    audioSum = 0;
                    audioCount = 0;
                }
            }

            // ---- picture without the sound's carrier
            // ---- sync separator: whatever is lowest
            smooth += (seen - smooth) * 0.35;
            tip += (smooth - tip) * (smooth < tip ? 0.06 : 2e-4);
            boolean low = smooth < tip + 0.13;
            boolean edge = low && !below;
            below = low ? true : smooth > tip + 0.17 ? false : below;
            integrated += ((low ? 1 : 0) - integrated) / 45;

            // ---- line sweep: runs out by itself, or is set off by a pulse when it nearly has
            lineClock++;
            sinceLine++;
            if (edge) {
                linePulses++;
            }
            if (lineClock >= lineOwn || edge && lineClock > 0.84 * lineOwn) {
                if (edge) {
                    inTime++;
                }
                endLine(width, light);
                lineClock = 0;
            }

            if (lineClock == Standard.SYNC + Standard.BACK - 4) {
                porch += (smooth - tip - porch) * 0.02;
            }

            // ---- field sweep, by the pulse that lasts
            fieldClock++;
            boolean trip = integrated > 0.62;
            if (fieldClock >= fieldOwn || trip && !tripped && fieldClock > 0.8 * fieldOwn) {
                if (trip) {
                    fieldPulses++;
                }
                fieldClock = 0;
            }
            tripped = trip || tripped && integrated > 0.4;

            // ---- the beam
            double column = (lineClock - Standard.SYNC - Standard.BACK + EDGE) / PER_COLUMN;
            if (column >= 0 && column < Standard.COLUMNS) {
                double grid = drive * (seen - tip - Standard.BLACK) / (Standard.WHITE - Standard.BLACK) + 0.35 * brightness;
                int c = (int) column;
                if (grid > 0) {
                    sum[c] += (float) current(grid);
                }
                count[c]++;
            }
        }
        // how much of the time the pulses came when they were due
        double held = Math.min(1, inTime / 60.0) * (fieldPulses > 0 ? 1 : 0.4);
        steady += 0.15 * (held - steady);
    }

    /** Samples of the picture hidden behind each edge of the mask; and samples to a column. */
    private static final double EDGE = -4, PER_COLUMN = (Standard.ACTIVE + 2 * EDGE) / Standard.COLUMNS;
    /** Lines from where the field sweep is set off to the first of the picture, and how many there are from top to bottom. */
    private static final double TOP = 5.4, DOWN = 55.5;

    /** The current of a cathode against its grid's volts. */
    private static double current(double grid) {
        double g = Math.min(grid, 1.6);
        return g * g * (0.65 + 0.35 * g * Math.sqrt(g)); // near enough g to the 2.3th
    }

    private void endLine(double width, double light) {
        // it draws while it goes: where the field sweep was half way through
        double down = ((fieldClock - 0.5 * lineClock) / Standard.LINE - TOP) / DOWN;
        double y = 0.5 + (down - 0.5) * width;
        boolean anything = width > 0 && light > 0.001 && y > -0.02 && y < 1.02;
        if (anything) {
            if (drawn == lines.length) {
                lines = java.util.Arrays.copyOf(lines, drawn + 16);
                for (int i = drawn; i < lines.length; i++) {
                    lines[i] = new Line();
                }
            }
            Line l = lines[drawn++];
            l.y = (float) y;
            l.left = (float) (0.5 - 0.5 * width);
            l.right = (float) (0.5 + 0.5 * width);
            // the same current on less glass is brighter
            float k = (float) (light / Math.max(0.02, width * width));
            float last = 0;
            for (int c = 0; c < Standard.COLUMNS; c++) {
                last = count[c] == 0 ? last : sum[c] / count[c] * k;
                l.light[c] = last;
            }
        }
        java.util.Arrays.fill(sum, 0);
        java.util.Arrays.fill(count, 0);
    }

    // ---- what comes of it ---------------------------------------------------------

    /** What the beam drew in the last field: {@link #lineCount} of these, good until the next. */
    public Line[] lines() {
        return lines;
    }

    public int lineCount() {
        return drawn;
    }

    /** What its loudspeaker gets, -1 to 1, 8,000 samples a second; good until the next field. */
    public float[] sound() {
        return heard;
    }

    /** How well the picture stands, 0 to 1. */
    public double steadiness() {
        return steady;
    }

    /** The strongest carrier at its aerial socket, V. */
    public double strength() {
        return strength;
    }
}
