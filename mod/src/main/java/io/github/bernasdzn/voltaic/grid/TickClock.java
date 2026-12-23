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
package io.github.bernasdzn.voltaic.grid;

import net.minecraft.server.MinecraftServer;

/**
 * How much of the running server tick is still free once a level's work is done.
 *
 * <p>The solves run between the end of one level tick and the start of the next. A server
 * whose tick takes 12 ms then sleeps for 38, and a radio board in the middle of its key-down
 * or a logic board on a clock edge may need more than its fixed budget: stopped short, it
 * runs in slow motion for that tick, and a radio data link loses bits. So the solves may go
 * on until just before the next tick is due.
 */
final class TickClock {
    private TickClock() {}

    /** Left free before the next tick is due, so its start never waits for a solve to notice. */
    private static final long MARGIN_NANOS = 4_000_000L;

    private static long start;
    private static long previous;

    /** On the server thread, first thing in every tick. */
    static void tickStarted(MinecraftServer server) {
        previous = start;
        start = System.nanoTime();
    }

    /**
     * The wall time left before the next tick is due, in nanoseconds; 0 when the server is
     * running ticks back to back (catching up after a stall, or sprinting), as there the next
     * tick waits for the solves and time given to them is time lost.
     */
    static long spareNanos(MinecraftServer server) {
        long tick = server.tickRateManager().nanosecondsPerTick();
        if (server.tickRateManager().isSprinting() || start - previous < tick * 9 / 10) {
            return 0;
        }
        return Math.max(0, start + tick - MARGIN_NANOS - System.nanoTime());
    }
}
