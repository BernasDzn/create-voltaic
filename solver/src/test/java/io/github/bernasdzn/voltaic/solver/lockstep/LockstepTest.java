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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.Circuit;
import io.github.bernasdzn.voltaic.solver.element.ClockSource;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

class LockstepTest {
    static final double TICK = 0.05;

    /** A counter of transistor-level flip-flops, clocked at {@code hz}. */
    static Cmos counter(int bits, double hz) {
        Cmos cmos = new Cmos(10e-9);
        int clk = cmos.node();
        // edges well inside the tick, so each tick holds exactly hz * TICK rising edges
        cmos.circuit.add(new ClockSource(Circuit.GROUND, clk, 0, Cmos.VDD, hz, 10e-6, 0.25 / hz));
        cmos.counterBits = cmos.rippleCounter(clk, bits);
        return cmos;
    }

    @Test
    void transistorCounterCountsAt100Hz() {
        Cmos cmos = counter(4, 100);
        LockstepSimulator sim = new LockstepSimulator();
        sim.setBudgetNanos(Long.MAX_VALUE / 4);
        LockstepSimulator.Board board = sim.add(cmos.circuit);
        sim.tick(TICK); // power-up settles into some count
        int last = cmos.read(cmos.counterBits);
        for (int t = 0; t < 8; t++) {
            sim.tick(TICK);
            int now = cmos.read(cmos.counterBits);
            assertEquals((last + 5) & 15, now, "tick " + t + ": 5 clock edges per tick");
            last = now;
            assertTrue(board.lastAdvance().ok());
            assertEquals(TICK, board.lastAdvance().covered(), 1e-12);
        }
        assertEquals(1, board.realtimeFactor(), 1e-9);
    }

    @Test
    void boardsRunOnWorkerThreads() {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            LockstepSimulator sim = new LockstepSimulator();
            sim.setBudgetNanos(Long.MAX_VALUE / 4);
            Cmos[] boards = new Cmos[4];
            for (int i = 0; i < boards.length; i++) {
                boards[i] = counter(3, 100);
                sim.add(boards[i].circuit);
            }
            sim.endTick(TICK, pool);
            sim.beginTick();
            int[] last = new int[boards.length];
            for (int i = 0; i < boards.length; i++) {
                last[i] = boards[i].read(boards[i].counterBits);
            }
            for (int t = 0; t < 4; t++) {
                sim.endTick(TICK, pool);
                sim.beginTick();
                for (int i = 0; i < boards.length; i++) {
                    int now = boards[i].read(boards[i].counterBits);
                    assertEquals((last[i] + 5) & 7, now);
                    last[i] = now;
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void overloadedBoardRunsInSlowMotion() {
        Cmos cmos = counter(4, 100);
        LockstepSimulator sim = new LockstepSimulator();
        sim.setBudgetNanos(0); // one sub-step a tick at most
        LockstepSimulator.Board board = sim.add(cmos.circuit);
        for (int t = 0; t < 10; t++) {
            sim.tick(TICK);
        }
        assertTrue(board.realtimeFactor() < 0.5, "factor " + board.realtimeFactor());
        assertTrue(cmos.circuit.time() < 10 * TICK);
    }

    @Test
    void aBoardOverItsBudgetMayUseTheTimeTheServerHasToSpare() {
        Cmos cmos = counter(4, 100);
        LockstepSimulator sim = new LockstepSimulator();
        sim.setBudgetNanos(0); // one sub-step a tick at most, unless there is time to spare
        LockstepSimulator.Board board = sim.add(cmos.circuit);
        sim.endTick(TICK, Runnable::run);
        sim.beginTick();
        assertTrue(board.lastAdvance().covered() < TICK, "a busy server: cut short");
        for (int t = 0; t < 3; t++) {
            sim.endTick(TICK, Runnable::run, Long.MAX_VALUE / 4);
            sim.beginTick();
            assertEquals(TICK, board.lastAdvance().covered(), 1e-12, "time to spare: the whole tick");
        }
        sim.setBudgetNanos(Long.MAX_VALUE / 4);
        sim.endTick(TICK, Runnable::run, 0);
        sim.beginTick();
        assertEquals(TICK, board.lastAdvance().covered(), 1e-12, "nothing to spare takes nothing from the budget");
    }

    @Test
    void restingPartsAreSkippedWithoutChangingTheResult() {
        Cmos fast = counter(8, 100);
        Cmos full = counter(8, 100);
        full.circuit.setLatencyEnabled(false);
        int maxResting = 0;
        for (int t = 0; t < 6; t++) {
            fast.circuit.advance(TICK, Long.MAX_VALUE);
            full.circuit.advance(TICK, Long.MAX_VALUE);
            maxResting = Math.max(maxResting, fast.circuit.restingNodes());
            assertEquals(full.read(full.counterBits), fast.read(fast.counterBits), "tick " + t);
            for (int b : fast.counterBits) {
                assertEquals(full.circuit.nodeVoltage(b), fast.circuit.nodeVoltage(b), 0.05);
            }
        }
        // between clock edges almost the whole board rests
        assertTrue(maxResting > fast.circuit.nodeCount() / 2, "resting " + maxResting);
        assertTrue(fast.circuit.bypassedEvaluations() > 0);
        assertEquals(0, full.circuit.bypassedEvaluations());
    }

    /** A circuit that throws mid-tick stops for good, and the tick still completes. */
    @Test
    void aBoardWhoseCircuitThrowsStopsWithoutTakingTheOthersDown() {
        Circuit bad = new Circuit();
        int n = bad.addNode();
        bad.add(new io.github.bernasdzn.voltaic.solver.element.Resistor(n, Circuit.GROUND, 1));
        bad.add(new io.github.bernasdzn.voltaic.solver.Element(n, Circuit.GROUND) {
            @Override
            public boolean isNonLinear() {
                return true;
            }

            @Override
            protected void doStep(io.github.bernasdzn.voltaic.solver.Stamper s, io.github.bernasdzn.voltaic.solver.Iteration it) {
                s.stampConductance(node(0), node(1), Double.NaN);
            }

            @Override
            public double current() {
                return 0;
            }
        });
        Circuit good = new Circuit();
        int m = good.addNode();
        good.add(new io.github.bernasdzn.voltaic.solver.element.Resistor(m, Circuit.GROUND, 1));
        LockstepSimulator sim = new LockstepSimulator();
        LockstepSimulator.Board b = sim.add(bad), ok = sim.add(good);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            sim.endTick(0.05, pool);
            sim.beginTick();
            sim.endTick(0.05, pool);
            sim.beginTick();
        } finally {
            pool.shutdown();
        }
        assertTrue(b.fault() != null, "the throwing board is marked faulted");
        assertTrue(ok.fault() == null && good.time() > 0.09, "the other board ran on: " + good.time());
    }

    /**
     * A board on mains runs through all of the wave it was given before it hears from the world.
     * One that finds no way on with that wave must hear it all the same, or it never gets away.
     */
    @Test
    void aBoardThatFindsNoWayOnHearsFromTheWorldAgain() {
        boolean[] hopeless = {false};
        Circuit c = new Circuit();
        int n = c.addNode();
        c.add(new io.github.bernasdzn.voltaic.solver.element.Resistor(n, Circuit.GROUND, 1));
        c.add(new io.github.bernasdzn.voltaic.solver.Element(n, Circuit.GROUND) {
            @Override
            public boolean isNonLinear() {
                return true;
            }

            @Override
            protected void doStep(io.github.bernasdzn.voltaic.solver.Stamper s, io.github.bernasdzn.voltaic.solver.Iteration it) {
                if (hopeless[0]) {
                    it.notConverged();
                }
            }

            @Override
            public double current() {
                return 0;
            }
        });
        LockstepSimulator sim = new LockstepSimulator();
        sim.setBudgetNanos(Long.MAX_VALUE / 4);
        LockstepSimulator.Board b = sim.add(c);
        b.setMains(TICK, 50);
        sim.tick(TICK);
        assertTrue(b.lastAdvance().ok() && !b.inRound(), "it ran through what it had");
        hopeless[0] = true;
        b.setMains(TICK, 50);
        sim.tick(TICK);
        assertTrue(!b.lastAdvance().ok() && b.lastAdvance().covered() == 0, "no way on");
        assertTrue(!b.inRound(), "so it may hear from the world");
        hopeless[0] = false;
        b.setMains(TICK, 50);
        sim.tick(TICK);
        assertEquals(TICK, b.lastAdvance().covered(), 1e-12, "and runs on");
    }

    /**
     * What changes at a board's pins makes it start over with the smallest steps. On a busy server
     * a power supply's regulators heard of the next change before those had grown, tick after tick:
     * they stood still in the middle of a jump, and what they said of themselves there burnt them.
     */
    @Test
    void aBoardThatFallsBehindGetsSomewhereBeforeItHearsFromTheWorld() {
        Cmos cmos = counter(4, 100);
        LockstepSimulator sim = new LockstepSimulator();
        sim.setBudgetNanos(100_000);
        LockstepSimulator.Board b = sim.add(cmos.circuit);
        double heard = 0;
        int times = 0, waited = 0;
        for (int t = 0; t < 20_000 && times < 5; t++) {
            sim.tick(TICK);
            double since = cmos.circuit.time() - heard;
            if (b.inRound()) {
                assertTrue(since < TICK / 4, "it hears as soon as it has come so far: " + since);
                waited++;
            } else {
                assertTrue(since > TICK / 4 * (1 - 1e-6), "covered " + since);
                heard = cmos.circuit.time();
                times++;
            }
        }
        assertEquals(5, times, "it does hear");
        assertTrue(waited > 0, "the budget was to be too short for a quarter of a tick");
    }
}
