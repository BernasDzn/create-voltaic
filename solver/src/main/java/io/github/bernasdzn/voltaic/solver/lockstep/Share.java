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
 * <p>While there is time for all, the dearest go first, as then the last is done soonest. When
 * there isn't, those that had the least of the ticks before do. So a hundred small circuits
 * keep up with the game whatever the big one beside them costs, and those that ask for more
 * than their share take turns at the rest.
 */
public final class Share {
    private static final double SMOOTH = 0.2;
    /** Part of the threads' time that counts as enough for all. */
    private static final double ROOM = 0.8;

    private volatile double wants;
    private volatile double had;

    /** The circuit ran for {@code nanos}, and covered {@code part} (0 to 1) of the time it was to. */
    public void took(long nanos, double part) {
        had += (nanos - had) * SMOOTH;
        double whole = nanos / Math.max(0.01, Math.min(1, part));
        // a rise counts at once: a circuit that has just come to life needs its place now
        wants = whole > wants ? whole : wants + (whole - wants) * SMOOTH;
    }

    /** The circuit sat a tick out. */
    public void none() {
        had -= had * SMOOTH;
    }

    /** Puts {@code all} in the order they should start, with {@code nanos} of wall time on {@code executor}'s threads. */
    public static <T> void inTurn(List<T> all, java.util.function.Function<T, Share> share, long nanos, Executor executor,
                                  Comparator<T> withTimeForAll) {
        int threads = executor instanceof ThreadPoolExecutor p ? p.getMaximumPoolSize() : 1;
        double sum = 0;
        for (T t : all) {
            sum += share.apply(t).wants;
        }
        if (sum <= ROOM * nanos * threads) {
            all.sort(withTimeForAll);
        } else {
            // (the figures stand still here: nothing runs while the order is made)
            all.sort(Comparator.comparingDouble(t -> share.apply(t).had));
        }
    }

    /** The dearest first. */
    public static <T> Comparator<T> dearest(java.util.function.Function<T, Share> share) {
        return Comparator.comparingDouble((T t) -> share.apply(t).wants).reversed();
    }
}
