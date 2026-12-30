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

import java.nio.ByteBuffer;

/**
 * What goes over the pair of wires between a control room and its outstations: bytes, the last of them a check of
 * the others. The first byte from the control room has two bits for what is wanted and six for whom it is for.
 */
final class Telegram {
    /** Say what is new; say everything; do this; and one for all who listen. */
    static final int POLL = 0, POLL_ALL = 1, ORDER = 2, EVERYBODY = 3;
    /** To everybody: whose line this is; who has no number yet and a serial that begins like this; you with this serial are number so. */
    static final int KEY = 0, CALL = 1, NAME = 2;

    static final int MOST_STATIONS = 60, SERIAL_BITS = 24;
    /** Bits of a serial that one call finds out, by when it is answered. */
    static final int CALL_BITS = 3;

    private Telegram() {}

    static byte[] poll(int station, boolean all) {
        return sealed(ByteBuffer.allocate(2).put((byte) ((all ? POLL_ALL : POLL) << 6 | station)));
    }

    static byte[] order(int station, Order order) {
        return sealed(ByteBuffer.allocate(5).put((byte) (ORDER << 6 | station)).put((byte) order.what().ordinal()).putShort((short) order.value()));
    }

    static byte[] key(int key) {
        return sealed(ByteBuffer.allocate(4).put((byte) (EVERYBODY << 6 | KEY)).putShort((short) key));
    }

    /** Calls those without a number whose serial has {@code prefix} in its lowest {@code bits} bits. */
    static byte[] call(int bits, int prefix) {
        return sealed(ByteBuffer.allocate(6).put((byte) (EVERYBODY << 6 | CALL)).put((byte) bits).put((byte) (prefix >> 16)).putShort((short) prefix));
    }

    static byte[] name(int serial, int station) {
        return sealed(ByteBuffer.allocate(6).put((byte) (EVERYBODY << 6 | NAME)).put((byte) (serial >> 16)).putShort((short) serial).put((byte) station));
    }

    static byte[] reply(int station, Reading r, int mask) {
        ByteBuffer b = ByteBuffer.allocate(replyLength(mask)).put((byte) station).put((byte) r.flags()).put((byte) mask);
        double[] values = {r.volts(), r.beyond(), r.amps(), r.watts(), r.hertz(), r.level()};
        for (int i = 0; i < values.length; i++) {
            if ((mask >> i & 1) != 0) {
                b.putShort(Float.floatToFloat16((float) values[i]));
            }
        }
        if ((mask & Reading.DIAL) != 0) {
            b.putShort((short) r.dial());
        }
        if ((mask & Reading.REST) != 0) {
            b.put((byte) r.kind().ordinal()).putShort((short) r.dialLast()).putShort(Float.floatToFloat16((float) r.rated()))
                .putShort(Float.floatToFloat16((float) r.faultAmps())).putShort(Float.floatToFloat16((float) r.faultOhms()));
        }
        return sealed(b);
    }

    private static int replyLength(int mask) {
        return 4 + 2 * Integer.bitCount(mask & 127) + ((mask & Reading.REST) != 0 ? 9 : 0);
    }

    /** The reading in a reply, over what was known before. */
    static Reading reading(byte[] reply, Reading before) {
        ByteBuffer b = ByteBuffer.wrap(reply);
        b.get();
        int flags = b.get() & 255, mask = b.get() & 255;
        double[] v = new double[6];
        for (int i = 0; i < v.length; i++) {
            v[i] = (mask >> i & 1) != 0 ? Float.float16ToFloat(b.getShort()) : Double.NaN;
        }
        int dial = (mask & Reading.DIAL) != 0 ? b.getShort() & 0xFFFF : 0;
        Reading r;
        if ((mask & Reading.REST) != 0) {
            Reading.Kind kind = Reading.Kind.of(b.get());
            r = new Reading(kind, flags, v[0], v[1], v[2], v[3], v[4], v[5], dial, b.getShort() & 0xFFFF, Float.float16ToFloat(b.getShort()),
                Float.float16ToFloat(b.getShort()), Float.float16ToFloat(b.getShort()));
        } else {
            r = new Reading(before.kind(), flags, v[0], v[1], v[2], v[3], v[4], v[5], dial, 0, 0, 0, 0);
        }
        return r.over(before, mask);
    }

    /** How long a telegram from the control room that begins so will be, or -1 if that can't be told yet. */
    static int lengthOfCommand(byte[] begun, int n) {
        int head = begun[0] & 255;
        return switch (head >> 6) {
            case POLL, POLL_ALL -> 2;
            case ORDER -> 5;
            default -> (head & 63) == KEY ? 4 : 6;
        };
    }

    static int lengthOfReply(byte[] begun, int n) {
        return n < 3 ? -1 : replyLength(begun[2] & 255);
    }

    private static byte[] sealed(ByteBuffer b) {
        byte[] all = b.array();
        all[all.length - 1] = check(all);
        return all;
    }

    static boolean intact(byte[] all) {
        return all.length > 1 && all[all.length - 1] == check(all);
    }

    /** Eight bits of cyclic redundancy check (x&#8312; + x&sup2; + x + 1) of all but the last byte. */
    private static byte check(byte[] all) {
        int crc = 0x5A;
        for (int i = 0; i < all.length - 1; i++) {
            crc ^= all[i] & 255;
            for (int k = 0; k < 8; k++) {
                crc = (crc & 128) != 0 ? crc << 1 ^ 7 : crc << 1;
            }
            crc &= 255;
        }
        return (byte) crc;
    }
}
