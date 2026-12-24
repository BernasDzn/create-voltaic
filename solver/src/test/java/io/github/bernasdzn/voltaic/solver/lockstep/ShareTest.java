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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;

/** The order in which circuits get the time that a tick has for all of them. */
class ShareTest {
    private static final long TICK = 40_000_000;

    private record Circuit(String name, Share share) {
        /** One that has run whole ticks of so many milliseconds for a while. */
        static Circuit of(String name, double millis) {
            Circuit c = new Circuit(name, new Share());
            for (int i = 0; i < 50; i++) {
                c.share.took((long) (millis * 1e6), 1);
            }
            return c;
        }
    }

    private static List<String> order(int threads, Circuit... all) {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Circuit> order = new ArrayList<>(List.of(all));
            Share.inTurn(order, Circuit::share, TICK, pool);
            return order.stream().map(Circuit::name).toList();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void theDearestGetAThreadEachFromTheStart() {
        assertEquals(List.of("dear", "big", "lamp", "clock", "middling"), order(3, Circuit.of("clock", 2),
            Circuit.of("middling", 12), Circuit.of("lamp", 1), Circuit.of("big", 20), Circuit.of("dear", 30)));
    }

    @Test
    void oneThatWasLeftOutGoesBeforeThoseThatWereNot() {
        Circuit out = Circuit.of("out", 12);
        for (int i = 0; i < 3; i++) {
            out.share.none();
        }
        assertEquals("out", order(3, Circuit.of("big", 20), Circuit.of("dear", 30), out).get(0));
    }

    /** With more to do than there is time for, the small ones all run, and the big ones wait for what they leave. */
    @Test
    void theSmallOnesComeFirstWhenThereIsNotEnoughForAll() {
        List<Circuit> all = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            all.add(Circuit.of("big", 38));
        }
        for (int i = 0; i < 30; i++) {
            all.add(Circuit.of("small", 0.5));
        }
        List<String> order = order(3, all.toArray(Circuit[]::new));
        assertTrue(order.subList(0, 30).stream().allMatch("small"::equals), order.toString());
    }

    /** What a circuit was stopped in the middle of tells what it needs, not what it got. */
    @Test
    void oneThatGotHalfOfWhatItNeedsCountsWhole() {
        Circuit half = new Circuit("half", new Share());
        for (int i = 0; i < 50; i++) {
            half.share.took(20_000_000, 0.5);
        }
        // 40 + 40 + 1 ms on two threads of 40 is more than there is
        assertEquals("small", order(2, half, Circuit.of("full", 39), Circuit.of("small", 2)).get(0));
    }
}
