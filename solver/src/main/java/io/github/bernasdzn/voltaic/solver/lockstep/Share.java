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
package io.github.bernasdzn.voltaic.solver.lockstep;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * What one circuit takes of the wall time that a tick has for all of them, and the order in
 * which they get it. However many circuits there are, the tick ends on time: those that find
 * it spent sit it out, and go first in the next.
 *
 * <p>Those that had the least of the ticks before go first. So a hundred small circuits
 * keep up with the game whatever the big one beside them costs, and those that ask for more
 * than their share take turns at the rest. But a board that takes 25 of a tick's 40 ms can't start
 * after 20: while there is time for all, the dearest get a thread each from the start, as long as one is
 * left for the others.
 */
public final class Share {
    private static final double SMOOTH = 0.2;
    /** A circuit that takes this part of the time there is had better start early. */
    private static final double LONG = 0.2;

    /** What a whole tick costs at its worst of late, in nanoseconds. */
    private volatile double wants;
    /** What it got of a tick, on average. */
    private volatile double had;
    /** Part of its ticks that it lately didn't get done. */
    private volatile double missed;

    /** The circuit ran for {@code nanos}, and covered {@code part} (0 to 1) of the time it was to. */
    public void took(long nanos, double part) {
        double done = Math.min(1, part);
        had += (nanos - had) * SMOOTH;
        missed += (1 - done - missed) * SMOOTH;
        // (one that was stopped as it had just begun, in the small steps after a change, tells little of the rest)
        double whole = nanos / Math.max(0.1, done);
        // a rise counts at once: a circuit that has just come to life needs its place now
        wants = whole > wants ? whole : wants + (whole - wants) * SMOOTH;
    }

    /** The circuit sat a tick out. */
    public void none() {
        had -= had * SMOOTH;
        missed += (1 - missed) * SMOOTH;
    }

    /** What a whole tick costs, on average: what it got for what it did. */
    private double needs() {
        return had / Math.max(0.05, 1 - missed);
    }

    /** How short of time it went, in tenths: less than half a tenth is nothing to hurry for. */
    private long shortage() {
        return Math.round(10 * missed);
    }

    /** Puts {@code all} in the order they should start, with {@code nanos} of wall time on {@code executor}'s threads. */
    public static <T> void inTurn(List<T> all, java.util.function.Function<T, Share> share, long nanos, Executor executor) {
        int threads = executor instanceof ThreadPoolExecutor p ? p.getMaximumPoolSize() : 1;
        double sum = 0;
        for (T t : all) {
            sum += Math.min(nanos, share.apply(t).needs()); // (one circuit never has more than one thread)
        }
        // (the figures stand still here: nothing runs while the order is made)
        all.sort(Comparator.comparingDouble(t -> share.apply(t).had));
        if (sum <= (double) nanos * threads) {
            List<T> dear = all.stream().filter(t -> share.apply(t).wants > LONG * nanos)
                .sorted(Comparator.comparingLong((T t) -> -share.apply(t).shortage()).thenComparingDouble(t -> -share.apply(t).wants))
                .limit(threads - 1).toList();
            all.removeAll(dear);
            all.addAll(0, dear);
        }
    }
}
