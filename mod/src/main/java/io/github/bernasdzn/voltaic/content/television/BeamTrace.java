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
package io.github.bernasdzn.voltaic.content.television;

import io.github.bernasdzn.voltaic.solver.television.Receiver;
import io.github.bernasdzn.voltaic.solver.television.Standard;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A tick of a tube's beam as it goes over the network: for each sweep where it ran and how bright, 32 steps by the eye's
 * measure, as differences along the line, packed. Around 2 kB for a picture, 5 for snow.
 */
public final class BeamTrace {
    private static final int HEAD = 4;
    /** Most sweeps in a tick, and the step in which positions are sent. */
    private static final int MOST = 80;
    private static final double STEP = 1 / 160.0, LEFTMOST = -0.3;
    private static final int LEVELS = 31;
    /** The brightest that is told from white, as light. */
    public static final float BRIGHTEST = 1.6f;
    private static final byte[] LEVEL = new byte[1024];
    private static final float[] LIGHT = new float[LEVELS + 1];

    static {
        for (int i = 0; i < LEVEL.length; i++) {
            LEVEL[i] = (byte) Math.round(LEVELS * Math.pow(i / 1023.0, 1 / 2.2));
        }
        for (int i = 0; i <= LEVELS; i++) {
            LIGHT[i] = (float) (BRIGHTEST * Math.pow(i / (double) LEVELS, 2.2));
        }
    }

    private BeamTrace() {}

    public static byte[] pack(Receiver set) {
        int n = Math.min(MOST, set.lineCount()), wide = Standard.COLUMNS;
        byte[] raw = new byte[n * (HEAD + wide)];
        // what is alike goes side by side: first where the sweeps are, then their light
        for (int i = 0; i < n; i++) {
            Receiver.Line l = set.lines()[i];
            int y = (int) Math.round(l.y * 4096) + 1024;
            raw[i] = (byte) (y >> 8);
            raw[n + i] = (byte) y;
            raw[2 * n + i] = side(l.left);
            raw[3 * n + i] = side(l.right);
            int before = 0, at = HEAD * n + i * wide;
            for (int c = 0; c < wide; c++) {
                int level = LEVEL[(int) Math.min(1023, l.light[c] * (1023 / BRIGHTEST))];
                raw[at + c] = (byte) (level - before);
                before = level;
            }
        }
        Deflater d = new Deflater(3, true);
        d.setInput(raw);
        d.finish();
        byte[] out = new byte[raw.length + 64];
        out[0] = (byte) n;
        int size = 1 + d.deflate(out, 1, out.length - 1);
        d.end();
        return java.util.Arrays.copyOf(out, size);
    }

    private static byte side(float x) {
        return (byte) Math.max(0, Math.min(255, Math.round((x - LEFTMOST) / STEP)));
    }

    /** The sweeps in {@code packed}; none if it can't be read. */
    public static Receiver.Line[] unpack(byte[] packed) {
        int n = packed.length == 0 ? 0 : Math.min(MOST, packed[0] & 255), wide = Standard.COLUMNS;
        byte[] raw = new byte[n * (HEAD + wide)];
        Inflater inflater = new Inflater(true);
        try {
            inflater.setInput(packed, Math.min(1, packed.length), Math.max(0, packed.length - 1));
            if (n > 0 && inflater.inflate(raw) != raw.length) {
                n = 0;
            }
        } catch (DataFormatException e) {
            n = 0;
        } finally {
            inflater.end();
        }
        Receiver.Line[] lines = new Receiver.Line[n];
        for (int i = 0; i < n; i++) {
            Receiver.Line l = lines[i] = new Receiver.Line();
            l.y = (((raw[i] & 255) << 8 | raw[n + i] & 255) - 1024) / 4096f;
            l.left = (float) (LEFTMOST + STEP * (raw[2 * n + i] & 255));
            l.right = (float) (LEFTMOST + STEP * (raw[3 * n + i] & 255));
            int level = 0, at = HEAD * n + i * wide;
            for (int c = 0; c < wide; c++) {
                level += raw[at + c];
                l.light[c] = LIGHT[level & LEVELS];
            }
        }
        return lines;
    }
}
