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

        Board(Circuit circuit) {
            this.circuit = circuit;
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
            // a board that only got a thread late still gets a slice of its own: else, with
            // more boards than threads, the last ones in the queue made one step a tick and
            // never caught up (an oscillator's start-up watch stuck mid-look for good)
            AdvanceResult r = circuit.advance(dt, Math.max(deadline, t0 + slice));
            lastNanos = System.nanoTime() - t0;
            last = r;
            realtimeFactor += (r.covered() / dt - realtimeFactor) * 0.3;
        }
    }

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
        beginTick();
        Board b = new Board(circuit);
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
        for (int i = 0; i < futures.length; i++) {
            Board b = boards.get(i);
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
