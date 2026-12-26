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

import io.github.bernasdzn.voltaic.solver.element.CarbonMicrophone;
import org.jetbrains.annotations.Nullable;

/**
 * Sound on its way from one clock to another: samples at {@link CarbonMicrophone#RATE} come in as they come,
 * and a tick's worth goes out each tick.
 */
final class Cushion {
    static final int BLOCK = CarbonMicrophone.RATE / 20;
    /** Blocks in hand before a sound starts, so that what comes late leaves no gap: 100 ms, and more once it has. */
    private static final int LEAST = 2, MOST = 5;
    /** More than this many samples waiting and the server is too slow for the sound: what is oldest goes. */
    private static final int OVERDUE = 9 * BLOCK;
    /** Ticks without a sound after which one that never ended is given up. */
    private static final int PATIENCE = 40;

    private float[] waiting = new float[OVERDUE + BLOCK];
    private int count;
    private int ready = LEAST;
    private boolean running;
    private boolean ended;
    private int idle;

    synchronized void add(float sample) {
        ended = false;
        idle = 0;
        if (count >= OVERDUE) {
            drop(count - ready * BLOCK);
        }
        waiting[count++] = sample;
    }

    /** That was all: what is here is still to be heard to the end. */
    synchronized void end() {
        ended = true;
    }

    private void drop(int n) {
        System.arraycopy(waiting, n, waiting, 0, count - n);
        count -= n;
    }

    /** The next tick's worth, or null while there is nothing to hear. */
    @Nullable
    synchronized float[] next() {
        idle++;
        if (!running && count < ready * BLOCK && !ended) {
            return null;
        }
        if (running && count < BLOCK && !ended) {
            ready = Math.min(ready + 1, MOST);
        }
        running = count >= BLOCK;
        if (count == 0) {
            return null;
        }
        float[] out = new float[BLOCK];
        int n = Math.min(count, BLOCK);
        System.arraycopy(waiting, 0, out, 0, n);
        drop(n);
        return out;
    }

    synchronized boolean isOver() {
        return ended && count == 0 || idle > PATIENCE;
    }
}
