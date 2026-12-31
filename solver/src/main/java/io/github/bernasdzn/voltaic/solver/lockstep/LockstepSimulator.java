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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
 * ({@link Board#realtimeFactor()} below 1) rather than holding the game up. Boards that
 * work together as one machine fall behind together (see {@link Team}).
 */
public final class LockstepSimulator {
    private final List<Board> boards = new ArrayList<>();
    private final List<Team> teams = new ArrayList<>();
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
        private final Runnable settled;
        /** The boards it keeps in step with, or null: it runs by itself. */
        private Team team;
        /** What it has yet to cover before it hears from the world: of its team's round, of its mains, or of {@link #LEAST_PARTS}. */
        private volatile double left;

        Board(Circuit circuit, boolean catchUp, Runnable settled) {
            this.circuit = circuit;
            this.catchUp = catchUp;
            this.settled = settled;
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
            return team == null ? realtimeFactor : team.speed;
        }

        /**
         * Whether its team is still at work on a round: until all of its boards have covered
         * it, none of them may hear from the world or from another, or start on the next. A board
         * by itself has to get somewhere too before it hears from the world.
         */
        public boolean inRound() {
            return team != null ? !team.over : left > 0;
        }

        /** Whether it runs in rounds with other boards. */
        public boolean keepsStep() {
            return team != null;
        }

        /** The boards it runs in rounds with, itself among them. */
        public Set<Board> inStep() {
            return team == null ? Set.of(this) : team.members;
        }

        /**
         * What stopped the board for good, or null: its circuit threw (a part's law gone
         * non-finite). The board stands still from then on instead of taking the server down.
         */
        public RuntimeException fault() {
            return fault;
        }

        private volatile RuntimeException fault;

        /** The mains it was given to run on, seconds, and its frequency; infinite when it runs on none. */
        private volatile double mains = Double.POSITIVE_INFINITY;
        private volatile double hertz;

        /**
         * Gives the board {@code seconds} of alternating current to run on, at {@code hertz}, until this is called
         * again: it runs through all of it before it hears from the world, and no further. On a busy
         * server either side may fall behind the other. A board that ran on past the wave it had, or was
         * given the next before it had come to its end, saw the current broken off in the middle of a cycle; to
         * a transformer that is direct current, which draws hundreds of watts. None at all makes it
         * wait; infinite, it doesn't live on mains.
         */
        public void setMains(double seconds, double hertz) {
            mains = seconds;
            this.hertz = hertz;
        }

        /**
         * The part of its mains that it runs on when it is to go {@code most} seconds at most. It leaves out
         * whole cycles only: the next piece goes on where this one ends.
         */
        private double piece(double most) {
            if (mains <= most * (1 + 1e-9)) {
                return mains;
            }
            if (!(hertz * most > 1)) {
                return most;
            }
            return mains - Math.ceil((mains - most) * hertz - 1e-6) / hertz;
        }

        private final Share share = new Share();

        void run(double dt, long deadline, long slice) {
            if (fault != null) {
                return;
            }
            if (System.nanoTime() - deadline >= 0 && (team == null || left > 0)) {
                sitOut(dt);
                return;
            }
            try {
                if (team == null) {
                    advance(dt, deadline, slice);
                    if (left <= 0) {
                        settled.run();
                    }
                } else if (left > 0) {
                    finishRound(deadline, slice);
                    if (left <= 0) {
                        settled.run();
                    }
                } else {
                    lastNanos = 0;
                    share.took(0, 1);
                }
            } catch (RuntimeException e) {
                fault = e;
            }
        }

        /** Before a tick of {@code dt}: a board by itself on mains takes on what it was given of it, any other its least. */
        private void begin(double dt) {
            if (team == null && left <= 0) {
                left = mains < Double.POSITIVE_INFINITY ? piece(dt) : dt / LEAST_PARTS;
            }
        }

        private void advance(double dt, long deadline, long slice) {
            long t0 = System.nanoTime();
            // what it fell behind before, it makes up on ticks with budget to spare, up to a
            // tick's worth at a time: a logic board's clock edges each cost more than a tick's
            // budget and the ticks between them almost nothing, and without making up the time
            // its clock ran slow against the real-time bits it was reading (a data receiver
            // read every word wrong at 30 % speed)
            boolean onMains = mains < Double.POSITIVE_INFINITY;
            double want = onMains ? left : dt + (catchUp ? Math.min(behind, dt) : 0);
            if (!(want > 0)) {
                standStill(dt);
                share.took(0, 1); // it had no use for the time
                return;
            }
            // one that got a thread just before the deadline still gets a slice of its own, not
            // a single step
            AdvanceResult r = circuit.advance(want, Math.max(deadline, t0 + slice));
            lastNanos = System.nanoTime() - t0;
            share.took(lastNanos, r.covered() / want);
            last = r;
            left = rest(left, r);
            // past a few ticks behind it runs in slow motion instead: chasing a lost second
            // would play the world's inputs to it far out of time
            behind = catchUp ? Math.max(0, Math.min(MAX_BEHIND, behind + dt - r.covered())) : Math.max(0, dt - r.covered());
            realtimeFactor += (Math.min(1, r.covered() / dt) - realtimeFactor) * 0.3;
        }

        /** The tick's time was spent before its turn came. */
        private void sitOut(double dt) {
            standStill(dt);
            share.none();
        }

        private void standStill(double dt) {
            lastNanos = 0;
            if (team == null) {
                last = new AdvanceResult(0, 0, 0, 0, true);
                behind = catchUp ? Math.min(MAX_BEHIND, behind + dt) : dt;
                realtimeFactor -= realtimeFactor * 0.3;
            }
        }

        /** Works on what is left of the team's round, with the world at its pins as the round found it. */
        private void finishRound(long deadline, long slice) {
            long t0 = System.nanoTime();
            AdvanceResult r = circuit.advance(left, Math.max(deadline, t0 + slice));
            lastNanos = System.nanoTime() - t0;
            share.took(lastNanos, r.covered() / left);
            last = r;
            left = rest(left, r);
        }

        /**
         * A board by itself covers at least one part in so many of a tick before it hears from the
         * world again. Whatever changes at its pins makes it start over with steps of nanoseconds,
         * and on a busy server a tick's budget may be gone before those have grown. A power supply's
         * regulators that heard of the next change every tick went on for a second without getting
         * past a microsecond, and what they told the network of themselves in the middle of that
         * drove their supply to twice its volts.
         */
        private static final int LEAST_PARTS = 4;

        /**
         * What is left of {@code want} seconds. Nothing if the circuit found no way on at all: with
         * the same world at its pins it would find none the next time either, and stand still for
         * good; so the world gets to change first.
         */
        private static double rest(double want, AdvanceResult r) {
            boolean stuck = !r.ok() && !(r.covered() > 0);
            return stuck || r.covered() >= want * (1 - 1e-9) ? 0 : want - r.covered();
        }

        /** How far behind the game it is, to put those that need it most first. */
        private double lag() {
            return team == null ? behind : team.behind;
        }

        /**
         * Simulated time the board is behind the game, which it makes up when it can; for a
         * board that doesn't catch up, how much of the last tick it missed.
         */
        private volatile double behind;
    }

    /**
     * Boards that work each other through their pins: the parts of one machine. They run in
     * rounds. All of them cover the same stretch of time, and only when the last has does any
     * of them see what the others came to; those that are done early wait. So a signal takes as
     * long from board to board on a busy server as on an idle one, by the boards' own clocks,
     * and the machine as a whole runs slower but works the same. Left to themselves, each
     * would cover what it could: a calculator's sequencer, on a tick that was over before its
     * clock edge was worked out, fell a beat behind the registers it clocks, and got sums wrong.
     */
    public static final class Team {
        /** Ticks a team waits for its slowest board; one that needs more is left behind. */
        private static final int LONGEST_ROUND = 100;

        private final Set<Board> members;
        private final double stretch;
        private double behind;
        private double round;
        private int ticks;
        private volatile boolean over = true;
        private volatile double speed = 1;

        /**
         * {@code stretch} is how much longer than a tick its rounds may be, as a part of a tick,
         * to make up time it fell behind. The world keeps the time that a machine listens to, but
         * boards that signal each other at the ends of rounds see each other's signals later by
         * that much.
         */
        public Team(Set<Board> members, double stretch) {
            this.members = Set.copyOf(members);
            this.stretch = stretch;
        }

        public Set<Board> members() {
            return members;
        }

        /** Takes over from what its boards were in: one that was in the middle of a round finishes it. */
        private void form() {
            for (Board b : members) {
                behind = Math.max(behind, b.lag());
                speed = Math.min(speed, b.realtimeFactor());
            }
            for (Board b : members) {
                b.team = this;
            }
            look();
        }

        /** With no board running: sees whether the round is over. */
        private void look() {
            boolean done = true;
            for (Board b : members) {
                done &= b.left <= 0 || b.fault != null;
            }
            over = done || ticks >= LONGEST_ROUND;
        }

        /** Another {@code dt} of the game goes by: on with the round, or with the next if it is over. */
        private void tick(double dt) {
            if (!over) {
                behind = Math.min(MAX_BEHIND, behind + dt);
                ticks++;
                return;
            }
            if (ticks > 0 && round > 0) {
                speed += (Math.min(1, round / (ticks * dt)) - speed) * 0.3;
            }
            double most = dt + Math.min(behind, stretch * dt);
            round = most;
            for (Board b : members) {
                round = Math.min(round, b.piece(most));
            }
            if (!(round > 0)) {
                behind = Math.min(MAX_BEHIND, behind + dt);
                speed -= speed * 0.3;
                ticks = 0;
                return;
            }
            // (time that won't be made up is nothing to hurry for)
            behind = stretch > 0 ? Math.min(MAX_BEHIND, Math.max(0, behind + dt - round)) : 0;
            ticks = 1;
            over = false;
            for (Board b : members) {
                b.left = round;
            }
        }
    }

    /** Sorts the boards into teams. Those in none run by themselves; a team that is there already carries on. */
    public void setTeams(List<Team> wanted) {
        beginTick();
        List<Team> now = new ArrayList<>();
        for (Team w : wanted) {
            Team same = null;
            for (Team t : teams) {
                if (t.stretch == w.stretch && t.members.equals(w.members)) {
                    same = t;
                }
            }
            now.add(same == null ? w : same);
        }
        Set<Board> placed = new HashSet<>();
        for (Team t : now) {
            placed.addAll(t.members);
            if (!teams.contains(t)) {
                t.form();
            }
        }
        for (Board b : boards) {
            if (b.team != null && !placed.contains(b)) {
                b.behind = b.catchUp ? b.team.behind : 0;
                b.realtimeFactor = b.team.speed;
                b.team = null;
                b.left = 0;
            }
        }
        teams.clear();
        teams.addAll(now);
    }

    /** How far behind the game a board may fall and still make the time up, in seconds. */
    static final double MAX_BEHIND = 0.25;

    /** A board that starts just before the shared deadline still gets this part of the budget. */
    private static final int MIN_SLICE_PARTS = 8;

    /**
     * Wall time the boards may take for one tick before they fall behind, however busy the
     * server is (see {@link #endTick(double, Executor, long)}). Default 25 ms.
     */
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
        return add(circuit, catchUp, () -> {});
    }

    /** The same, with {@code settled} run each time the circuit has come to where it will be read, on the thread it ran on. */
    public Board add(Circuit circuit, boolean catchUp, Runnable settled) {
        beginTick();
        Board b = new Board(circuit, catchUp, settled);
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
            teams.forEach(Team::look);
        }
    }

    /** {@link #endTick(double, Executor, long)} with nothing to spare beyond the budget. */
    public void endTick(double dt, Executor executor) {
        endTick(dt, executor, 0);
    }

    /**
     * Starts every board on its next {@code dt} seconds, each as its own task on
     * {@code executor}. {@code spareNanos} is the wall time from now that nobody is waiting
     * for the boards (the rest of a game tick the server has finished early): they may use
     * all of it when it is more than their {@linkplain #setBudgetNanos budget}. That is for all
     * of them together: those that find it spent sit the tick out (see {@link Share}).
     */
    public void endTick(double dt, Executor executor, long spareNanos) {
        beginTick();
        long nanos = Math.max(budgetNanos, spareNanos);
        long deadline = System.nanoTime() + nanos;
        CompletableFuture<?>[] futures = new CompletableFuture<?>[boards.size()];
        teams.forEach(t -> t.tick(dt));
        boards.forEach(b -> b.begin(dt));
        List<Board> order = new ArrayList<>(boards);
        Share.inTurn(order, b -> b.share, nanos, executor);
        for (int i = 0; i < futures.length; i++) {
            Board b = order.get(i);
            futures[i] = CompletableFuture.runAsync(() -> b.run(dt, deadline, budgetNanos / MIN_SLICE_PARTS), executor);
        }
        inFlight = CompletableFuture.allOf(futures);
    }

    /** Runs every board for {@code dt} on the calling thread, for tests and simple use. */
    public void tick(double dt) {
        beginTick();
        teams.forEach(t -> t.tick(dt));
        boards.forEach(b -> b.begin(dt));
        long deadline = System.nanoTime() + budgetNanos;
        for (Board b : boards) {
            b.run(dt, deadline, budgetNanos / MIN_SLICE_PARTS);
        }
        teams.forEach(Team::look);
    }

    public boolean isRunning() {
        return inFlight != null && !inFlight.isDone();
    }
}
