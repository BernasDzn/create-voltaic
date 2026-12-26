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
import io.github.bernasdzn.voltaic.sound.PlaybackQueue;
import java.nio.ByteBuffer;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;
import org.lwjgl.BufferUtils;

/**
 * Samples arriving from the server, handed to the sound engine as they come: a mono 16-bit
 * stream at {@link Audio#RATE}. {@link PlaybackQueue} says how much at a time, so that the
 * engine's buffers don't run dry between ticks. After a second with nothing new the stream ends.
 */
final class PcmStream implements AudioStream {
    static final AudioFormat FORMAT = new AudioFormat(Audio.RATE, 16, 1, true, false);

    private final PlaybackQueue queue = new PlaybackQueue();
    private volatile boolean closed;

    void push(short[] samples) {
        queue.push(samples);
    }

    boolean ended() {
        return closed;
    }

    @Override
    public AudioFormat getFormat() {
        return FORMAT;
    }

    @Override
    public ByteBuffer read(int size) {
        short[] samples = closed ? null : queue.read(System.nanoTime());
        if (samples == null) {
            closed = true;
            return null;
        }
        ByteBuffer out = BufferUtils.createByteBuffer(samples.length * 2);
        for (short s : samples) {
            out.putShort(s);
        }
        out.flip();
        return out;
    }

    @Override
    public void close() {
        closed = true;
    }
}
