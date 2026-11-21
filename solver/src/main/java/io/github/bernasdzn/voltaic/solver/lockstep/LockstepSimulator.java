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

import io.github.bernasdzn.voltaic.solver.AdvanceResult;
import io.github.bernasdzn.voltaic.solver.Circuit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Runs self-contained circuits (logic boards, ICs) off the game thread, each covering
 * exactly one tick of simulated time per game tick in as many adaptive sub-steps as it
 * needs ({@link Circuit#advance}). The game only sees a board at tick boundaries:
 *
 * <pre>
 *   sim.beginTick();               // wait for the boards to finish the last tick
 *   ...read outputs, set inputs, add or remove boards...
 *   sim.endTick(dt, executor);     // each board covers the next dt on a worker thread
 * </pre>
 *
 * <p>So a board's own clock can run far faster than the game's 20&nbsp;Hz: a 100&nbsp;Hz
 * counter counts five times a tick, and the game reads where it got to.
 *
 * <p>A board that can't cover a tick within its {@linkplain #setBudgetNanos budget}
 * stops where it got to and carries on from there next tick: it runs in slow motion
 * ({@link Board#realtimeFactor()} below 1) rather than holding the game up.
 */
public final class LockstepSimulator {
    private final List<Board> boards = new ArrayList<>();
    // half a tick of wall time; tests lift it (voltaic.board.budgetNanos) so results don't
    // depend on how fast the machine is
    private long budgetNanos = Long.getLong("voltaic.board.budgetNanos", 25_000_000L);
    private CompletableFuture<Void> inFlight;

    /** One circuit under simulation and how it kept up. */
    public static final class Board {
        private final Circuit circuit;
        private volatile AdvanceResult last;
        private volatile long lastNanos;
        private volatile double realtimeFactor = 1;

        private final boolean catchUp;
        /** Board time the shared clock asks of it on the next tick, s (NaN: none, its own way). */
        private volatile double ask = Double.NaN;

        Board(Circuit circuit, boolean catchUp) {
            this.circuit = circuit;
            this.catchUp = catchUp;
        }

        public Circuit circuit() {
            return circuit;
        }

        /** The last tick's sub-steps, or null before the first. */
        public AdvanceResult lastAdvance() {
            return last;
        }

        /** Wall time the last tick took, in nanoseconds. */
        public long lastNanos() {
            return lastNanos;
        }

        /**
         * Simulated time covered per game time, smoothed over a few ticks: 1 when the
         * board keeps up, below 1 when it runs in slow motion.
         */
        public double realtimeFactor() {
            return realtimeFactor;
        }

        /**
         * From the next tick on, runs exactly {@code seconds} of board time a tick (as far as
         * the budget allows) instead of a tick and what it fell behind: the shared clock of
         * the boards and networks it is linked to (see {@code BoardHost}). NaN: its own way.
         */
        public void setAsk(double seconds) {
            ask = seconds;
        }

        /** Whether it may make up lost time (nothing on it streams sound or a carrier). */
        public boolean catchesUp() {
            return catchUp;
        }

        /**
         * What stopped the board for good, or null: its circuit threw (a part's law gone
         * non-finite). The board stands still from then on instead of taking the server down.
         */
        public RuntimeException fault() {
            return fault;
        }

        private volatile RuntimeException fault;

        void run(double dt, long deadline, long slice) {
            if (fault != null) {
                return;
            }
            try {
                advance(dt, deadline, slice);
            } catch (RuntimeException e) {
                fault = e;
            }
        }

        private void advance(double dt, long deadline, long slice) {
            long t0 = System.nanoTime();
            // what it fell behind before, it makes up on ticks with budget to spare, up to a
            // tick's worth at a time: a logic board's clock edges each cost more than a tick's
            // budget and the ticks between them almost nothing, and without making up the time
            // its clock ran slow against the real-time bits it was reading (a data receiver
            // read every word wrong at 30 % speed)
            double asked = ask;
            double want = asked >= 0 ? asked : dt + (catchUp ? Math.min(behind, dt) : 0);
            // a board that only got a thread late still gets a slice of its own: else, with
            // more boards than threads, the last ones in the queue made one step a tick and
            // never caught up (an oscillator's start-up watch stuck mid-look for good)
            AdvanceResult r = circuit.advance(want, Math.max(deadline, t0 + slice));
            lastNanos = System.nanoTime() - t0;
            last = r;
            // past a few ticks behind it runs in slow motion instead: chasing a lost second
            // would play the world's inputs to it far out of time
            behind = asked >= 0 ? 0
                : catchUp ? Math.max(0, Math.min(MAX_BEHIND, behind + dt - r.covered())) : Math.max(0, dt - r.covered());
            realtimeFactor += (Math.min(1, r.covered() / dt) - realtimeFactor) * 0.3;
        }

        /**
         * Simulated time the board is behind the game, which it makes up when it can; for a
         * board that doesn't catch up, how much of the last tick it missed.
         */
        private volatile double behind;
    }

    /** How far behind the game a board may fall and still make the time up, in seconds. */
    public static final double MAX_BEHIND = 0.25;

    /** A board that starts after the shared deadline still gets this part of the budget. */
    private static final int MIN_SLICE_PARTS = 8;

    /** Wall time each board may spend on one tick before it falls behind. Default 25 ms. */
    public void setBudgetNanos(long budgetNanos) {
        this.budgetNanos = budgetNanos;
    }

    public long budgetNanos() {
        return budgetNanos;
    }

    /** Adds a circuit. It must not be touched by anything else except between ticks. */
    public Board add(Circuit circuit) {
        return add(circuit, false);
    }

    /**
     * Adds a circuit that, with {@code catchUp}, makes up time it fell behind on ticks with
     * budget to spare (nothing on it streams sound or a carrier tick by tick).
     */
    public Board add(Circuit circuit, boolean catchUp) {
        beginTick();
        Board b = new Board(circuit, catchUp);
        boards.add(b);
        return b;
    }

    public void remove(Board board) {
        beginTick();
        boards.remove(board);
    }

    public List<Board> boards() {
        return Collections.unmodifiableList(boards);
    }

    /** Waits for the boards started by {@link #endTick}. Safe to call when none are running. */
    public void beginTick() {
        CompletableFuture<Void> f = inFlight;
        if (f != null) {
            inFlight = null;
            f.join();
        }
    }

    /** Starts every board on its next {@code dt} seconds, each as its own task on {@code executor}. */
    public void endTick(double dt, Executor executor) {
        beginTick();
        long deadline = System.nanoTime() + budgetNanos;
        CompletableFuture<?>[] futures = new CompletableFuture<?>[boards.size()];
        // with more boards than threads the last in the queue start after the deadline and
        // get only a slice: those that fell furthest behind go first, then the dearest, so
        // a short machine slows every board a little, not the same few (a radio receiver's
        // tone detector and data receiver, last placed, ran at half speed every tick)
        List<Board> order = new ArrayList<>(boards);
        order.sort(Comparator.comparingDouble((Board b) -> b.behind).thenComparingLong(b -> b.lastNanos).reversed());
        for (int i = 0; i < futures.length; i++) {
            Board b = order.get(i);
            futures[i] = CompletableFuture.runAsync(() -> b.run(dt, deadline, budgetNanos / MIN_SLICE_PARTS), executor);
        }
        inFlight = CompletableFuture.allOf(futures);
    }

    /** Runs every board for {@code dt} on the calling thread, for tests and simple use. */
    public void tick(double dt) {
        beginTick();
        long deadline = System.nanoTime() + budgetNanos;
        for (Board b : boards) {
            b.run(dt, deadline, budgetNanos / MIN_SLICE_PARTS);
        }
    }

    public boolean isRunning() {
        return inFlight != null && !inFlight.isDone();
    }
}
