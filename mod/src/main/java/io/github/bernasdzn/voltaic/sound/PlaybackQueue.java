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
package io.github.bernasdzn.voltaic.sound;

import io.github.bernasdzn.voltaic.solver.board.Audio;
import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Samples on their way from the server to the sound engine. They come a tick's worth at a
 * time and never quite evenly, and the engine, which keeps {@link #BUFFERS} buffers queued,
 * looks only once a tick whether some have played and asks for as many again. So some sound
 * is always kept ahead of what is being heard: silence once, before the first sample, and
 * again only if it has been used up. Whenever the engine asks for a buffer while nothing
 * waits and enough is ahead, it gets a single sample; a stretch of silence there would be a
 * hole in the middle of a word.
 */
public final class PlaybackQueue {
    /** The buffers the engine keeps queued: it asks for this many before it starts. */
    public static final int BUFFERS = 4;
    /** Silence is put in to get this far ahead: 200 ms. */
    private static final int AHEAD = Audio.RATE / 5;
    /** With less than this ahead (25 ms) the next buffer would come too late. */
    private static final int LOW = Audio.RATE / 40;
    /** Further ahead than this (400 ms) and the oldest are dropped, so that the delay can't grow. */
    private static final int FAR = Audio.RATE * 2 / 5;
    /**
     * A buffer's length, a tick, unless much waits. Longer ones would leave the engine none
     * that has played when it looks, and then nothing new gets in before all have.
     */
    private static final int CHUNK = Audio.RATE / 20;
    /** Silence handed over after the last samples before the stream ends: one second. */
    private static final int TAIL = Audio.RATE;
    /** Buffers asked for this close together (ns) are asked for in one go. */
    private static final long ONE_GO = 5_000_000;

    private short[] queue = new short[FAR * 2];
    private int count;
    /** Silence still to hand over before what waits. */
    private int quiet;
    private short last;
    /** Handed over since the last sample came. */
    private int silent;
    /** How long each buffer is that the engine holds, oldest first. */
    private final ArrayDeque<Integer> held = new ArrayDeque<>();
    /** What the engine holds and hasn't played yet, reckoned at {@link #asked}. */
    private double ahead;
    private long asked;

    public synchronized void push(short[] samples) {
        if (count + samples.length > queue.length) {
            queue = Arrays.copyOf(queue, Math.max(queue.length * 2, count + samples.length));
        }
        System.arraycopy(samples, 0, queue, count, samples.length);
        count += samples.length;
        drop(count - FAR);
        silent = 0;
    }

    /** The next buffer for the engine, which asks for it at {@code now} (ns); null at the stream's end. */
    public synchronized short[] read(long now) {
        if (count == 0 && silent >= TAIL) {
            return null;
        }
        reckon(now);
        if (ahead + count > FAR) {
            drop((int) Math.min(count, ahead + count - AHEAD));
        }
        if (ahead < LOW) {
            quiet = Math.max(0, AHEAD - (int) ahead - count);
        }
        short[] out;
        if (quiet > 0) {
            out = new short[Math.min(quiet, CHUNK)];
            quiet -= out.length;
            last = 0;
        } else if (count > 0) {
            out = Arrays.copyOf(queue, Math.min(count, Math.max(CHUNK, count / 2)));
            last = out[out.length - 1];
            drop(out.length);
        } else {
            out = new short[] {last};
        }
        silent += out.length;
        held.addLast(out.length);
        ahead += out.length;
        asked = now;
        return out;
    }

    /** Takes off what has played: the engine asks again only once its oldest buffer has. */
    private void reckon(long now) {
        if (held.size() < BUFFERS) {
            return;
        }
        int rest = -held.peekFirst();
        for (int n : held) {
            rest += n;
        }
        held.removeFirst();
        if (now - asked > ONE_GO) {
            // when it had asked last, it was still playing the first of them at most; the
            // clock alone would count a paused game as played
            ahead = Math.max(ahead, rest);
        }
        ahead = Math.clamp(ahead - (now - asked) * 1e-9 * Audio.RATE, 0, rest);
    }

    private void drop(int n) {
        if (n > 0) {
            System.arraycopy(queue, n, queue, 0, count - n);
            count -= n;
        }
    }
}
