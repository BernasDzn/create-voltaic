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
package io.github.bernasdzn.voltaic.solver.telecontrol;

import java.util.Arrays;

/**
 * Bytes as they go over a line: a start bit, eight bits from the lowest up, one that makes the ones even, and a stop bit,
 * one after another. The line rests at <em>mark</em>; a 0 is a <em>space</em>. Time is told in whole bits: both ends take
 * their beat from the line, and look at each bit once or more.
 */
final class LineCode {
    /** Seconds a bit: 1280 a second, 64 in a tick of the game. */
    static final double BIT = 0.05 / 64;
    private static final int BITS_A_BYTE = 11;

    private LineCode() {}

    /** The bit that {@code time} is in: whole multiples of {@link #BIT} are in the middle of one. */
    static long bitAt(double time) {
        return (long) Math.floor(time / BIT + 0.5);
    }

    /** Something being sent: which bits of it are spaces. */
    static final class Sending {
        private final boolean[] space;
        private final long start;

        Sending(byte[] bytes, long start) {
            this.start = start;
            space = new boolean[bytes.length * BITS_A_BYTE];
            for (int i = 0; i < bytes.length; i++) {
                int at = i * BITS_A_BYTE, b = bytes[i] & 255;
                space[at] = true;
                for (int k = 0; k < 8; k++) {
                    space[at + 1 + k] = (b >> k & 1) == 0;
                }
                space[at + 9] = Integer.bitCount(b) % 2 == 0;
            }
        }

        boolean space(long bit) {
            return bit >= start && bit < end() && space[(int) (bit - start)];
        }

        /** The first bit after it. */
        long end() {
            return start + space.length;
        }
    }

    /** Puts bytes together from what is seen on the line. */
    static final class Listening {
        private final Length length;
        private final byte[] bytes = new byte[32];
        private int count;
        /** The bit looked at last, and what it was. */
        private long bit = Long.MIN_VALUE;
        private boolean space;
        /** Bits of the byte under way, or -1 between bytes. */
        private int inByte = -1;
        private int data;
        private int rest;
        private boolean spoilt;

        interface Length {
            int of(byte[] begun, int n);
        }

        Listening(Length length) {
            this.length = length;
        }

        void clear() {
            count = 0;
            bit = Long.MIN_VALUE;
            inByte = -1;
            rest = 0;
            spoilt = false;
        }

        /**
         * What the line is at now. Returns a telegram when this ended one: all of it, or an empty one for one that was spoilt.
         */
        byte[] hear(long at, boolean nowSpace) {
            if (at == bit) {
                space = nowSpace; // (a later look at the same bit is the better one: the edge is further off)
                return null;
            }
            byte[] done = null;
            if (bit != Long.MIN_VALUE) {
                done = take(space);
                if (at != bit + 1) {
                    spoilt |= inByte >= 0; // bits went by unseen
                    rest += (int) Math.min(100, at - bit - 1);
                }
            }
            bit = at;
            space = nowSpace;
            return done;
        }

        private byte[] take(boolean s) {
            if (inByte < 0) {
                if (s) {
                    inByte = 0;
                    data = 0;
                    rest = 0;
                    return null;
                }
                return ++rest >= 3 && (count > 0 || spoilt) ? finish(false) : null;
            }
            inByte++;
            if (inByte <= 8) {
                data |= s ? 0 : 1 << inByte - 1;
            } else if (inByte == 9) {
                spoilt |= s != (Integer.bitCount(data) % 2 == 0);
            } else {
                spoilt |= s;
                inByte = -1;
                if (count < bytes.length) {
                    bytes[count++] = (byte) data;
                } else {
                    spoilt = true;
                }
                if (!spoilt && length.of(bytes, count) == count) {
                    return finish(true);
                }
            }
            return null;
        }

        private byte[] finish(boolean whole) {
            byte[] all = whole ? Arrays.copyOf(bytes, count) : new byte[0];
            count = 0;
            spoilt = false;
            rest = 0;
            return whole && !Telegram.intact(all) ? new byte[0] : all;
        }
    }
}
