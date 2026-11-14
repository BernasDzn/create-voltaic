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
package io.github.bernasdzn.voltaic.content.scope;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/** The front-panel settings of an oscilloscope. Mutable; saved with the block and synced to clients. */
public final class ScopeSettings {
    public static final int CHANNELS = ScopeHistory.CHANNELS;
    /** Volts (or amps, watts) per division, 1-2-5 steps from 1 m to 50 k. */
    public static final int SCALE_COUNT = 24;
    /** Seconds per division. Ten divisions across, so the slowest shows the whole history. */
    public static final double[] TIMEBASES = {
        0.001, 0.002, 0.005, 0.01, 0.02, 0.05, 0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 30};
    public static final int DIVS_X = 10;
    public static final int DIVS_Y = 8;
    /** Vertical position is set in quarter divisions within the screen. */
    public static final int OFFSET_LIMIT = 16;

    public enum TriggerMode {
        /** Lock to the trigger when it is found, otherwise roll. */
        AUTO,
        /** Only redraw on a trigger: the last captured event stays up. */
        NORMAL,
        /** Capture one trigger, then stop. */
        SINGLE
    }

    /** Math trace: off, or the product of a channel pair (volts times amps is power). */
    public enum MathMode {
        OFF(-1, -1), CH1_X_CH2(0, 1), CH3_X_CH4(2, 3);

        public final int a;
        public final int b;

        MathMode(int a, int b) {
            this.a = a;
            this.b = b;
        }
    }

    public final boolean[] on = {true, true, true, true};
    public final int[] scale = {12, 12, 12, 12};
    public final int[] offset = new int[CHANNELS];
    public int timebase = 4;
    /** Trigger source channel, or -1 for free-running. */
    public int trigSource = 0;
    public boolean trigFalling;
    public double trigLevel;
    public TriggerMode trigMode = TriggerMode.AUTO;
    /** True: instantaneous waveforms. False: DC values and AC RMS, like a chart recorder. */
    public boolean wave = true;
    public MathMode math = MathMode.OFF;
    public int mathScale = 15;
    public boolean running = true;

    public static double scaleValue(int index) {
        int i = Mth.clamp(index, 0, SCALE_COUNT - 1);
        return new double[] {1, 2, 5}[i % 3] * Math.pow(10, i / 3 - 3);
    }

    /** The smallest scale index whose eight divisions span {@code peakToPeak} with a little room. */
    public static int fitScale(double peakToPeak) {
        for (int i = 0; i < SCALE_COUNT; i++) {
            if (scaleValue(i) * (DIVS_Y - 1.5) >= peakToPeak) {
                return i;
            }
        }
        return SCALE_COUNT - 1;
    }

    public double secondsPerDiv() {
        return TIMEBASES[Mth.clamp(timebase, 0, TIMEBASES.length - 1)];
    }

    public double window() {
        return secondsPerDiv() * DIVS_X;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        for (int c = 0; c < CHANNELS; c++) {
            t.putBoolean("On" + c, on[c]);
            t.putInt("Scale" + c, scale[c]);
            t.putInt("Offset" + c, offset[c]);
        }
        t.putInt("Timebase", timebase);
        t.putInt("TrigSource", trigSource);
        t.putBoolean("TrigFalling", trigFalling);
        t.putDouble("TrigLevel", trigLevel);
        t.putString("TrigMode", trigMode.name());
        t.putBoolean("Wave", wave);
        t.putString("Math", math.name());
        t.putInt("MathScale", mathScale);
        t.putBoolean("Running", running);
        return t;
    }

    /** Reads settings, clamping every value: this also validates settings a client sends. */
    public void load(CompoundTag t) {
        for (int c = 0; c < CHANNELS; c++) {
            on[c] = !t.contains("On" + c) || t.getBoolean("On" + c);
            scale[c] = Mth.clamp(t.contains("Scale" + c) ? t.getInt("Scale" + c) : 12, 0, SCALE_COUNT - 1);
            offset[c] = Mth.clamp(t.getInt("Offset" + c), -OFFSET_LIMIT, OFFSET_LIMIT);
        }
        timebase = Mth.clamp(t.contains("Timebase") ? t.getInt("Timebase") : 4, 0, TIMEBASES.length - 1);
        trigSource = Mth.clamp(t.contains("TrigSource") ? t.getInt("TrigSource") : 0, -1, CHANNELS - 1);
        trigFalling = t.getBoolean("TrigFalling");
        double level = t.getDouble("TrigLevel");
        trigLevel = Double.isFinite(level) ? Mth.clamp(level, -1e6, 1e6) : 0;
        trigMode = parse(TriggerMode.class, t.getString("TrigMode"), TriggerMode.AUTO);
        wave = !t.contains("Wave") || t.getBoolean("Wave");
        math = parse(MathMode.class, t.getString("Math"), MathMode.OFF);
        mathScale = Mth.clamp(t.contains("MathScale") ? t.getInt("MathScale") : 15, 0, SCALE_COUNT - 1);
        running = !t.contains("Running") || t.getBoolean("Running");
    }

    public ScopeSettings copy() {
        ScopeSettings s = new ScopeSettings();
        s.load(save());
        return s;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
        try {
            return name.isEmpty() ? fallback : Enum.valueOf(type, name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
