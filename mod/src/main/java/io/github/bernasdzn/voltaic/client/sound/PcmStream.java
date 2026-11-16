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
package io.github.bernasdzn.voltaic.client.sound;

import io.github.bernasdzn.voltaic.solver.board.Audio;
import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

/**
 * Samples arriving from the server, handed to the sound engine as they come: a mono 16-bit
 * stream at {@link Audio#RATE}. The engine keeps a few buffers queued and asks for another
 * each time one has played; each holds what has arrived since (at least a short stretch,
 * padded with silence, so the queue never runs dry while the source is still sending).
 * After a second with nothing new the stream ends.
 */
final class PcmStream implements AudioStream {
    static final AudioFormat FORMAT = new AudioFormat(Audio.RATE, 16, 1, true, false);
    /** The shortest buffer handed over: 20 ms. */
    private static final int MIN_SAMPLES = Audio.RATE / 50;
    /** The longest: 200 ms. */
    private static final int MAX_SAMPLES = Audio.RATE / 5;
    /** More than this waiting (300 ms) and the oldest are dropped, so the delay can't grow. */
    private static final int MAX_WAITING = Audio.RATE * 3 / 10;
    /** Silence handed over after the last samples before the stream ends: one second. */
    private static final int TAIL = Audio.RATE;

    private short[] queue = new short[MAX_WAITING * 2];
    private int count;
    private int silent;
    private volatile boolean closed;

    synchronized void push(short[] samples) {
        if (count + samples.length > queue.length) {
            queue = java.util.Arrays.copyOf(queue, Math.max(queue.length * 2, count + samples.length));
        }
        System.arraycopy(samples, 0, queue, count, samples.length);
        count += samples.length;
        if (count > MAX_WAITING) {
            int drop = count - MAX_WAITING;
            System.arraycopy(queue, drop, queue, 0, MAX_WAITING);
            count = MAX_WAITING;
        }
        silent = 0;
    }

    boolean ended() {
        return closed;
    }

    @Override
    public AudioFormat getFormat() {
        return FORMAT;
    }

    @Override
    public synchronized ByteBuffer read(int size) {
        if (closed) {
            return null;
        }
        if (count == 0 && silent >= TAIL) {
            closed = true;
            return null;
        }
        int take = Math.min(count, Math.min(MAX_SAMPLES, Math.max(MIN_SAMPLES, size / 2)));
        int n = Math.max(take, MIN_SAMPLES);
        ByteBuffer out = BufferUtils.createByteBuffer(n * 2);
        for (int i = 0; i < take; i++) {
            out.putShort(queue[i]);
        }
        for (int i = take; i < n; i++) {
            out.putShort((short) 0);
        }
        System.arraycopy(queue, take, queue, 0, count - take);
        count -= take;
        silent = take > 0 ? 0 : silent + n;
        out.flip();
        return out;
    }

    @Override
    public void close() {
        closed = true;
    }
}
