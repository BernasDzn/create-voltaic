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
package io.github.bernasdzn.voltaic.solver.grid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Item;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Place;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Role;
import io.github.bernasdzn.voltaic.solver.telecontrol.SingleLine.Way;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class SingleLineTest {
    private static Item source(int net) {
        return new Item(Role.SOURCE, net, -1);
    }

    private static Item load(int net) {
        return new Item(Role.LOAD, net, -1);
    }

    private static Item through(int a, int b) {
        return new Item(Role.THROUGH, a, b);
    }

    private static Place place(SingleLine s, int item) {
        return s.places().stream().filter(p -> p.item() == item).findFirst().orElseThrow();
    }

    /** Everything is drawn once, nothing on top of anything else, and every line ends at its bar or at another line of its net. */
    private static void check(SingleLine s) {
        assertEquals(s.items().size(), s.places().size());
        for (Place p : s.places()) {
            assertTrue(p.x() >= 0 && p.y() >= 0 && p.x() <= s.width() && p.y() <= s.height());
            for (Place q : s.places()) {
                assertTrue(p == q || Math.abs(p.x() - q.x()) >= SingleLine.WIDE / 2 || Math.abs(p.y() - q.y()) >= 36, p + " on " + q);
            }
        }
        for (int i = 0; i < s.items().size(); i++) {
            int item = i;
            Item it = s.items().get(i);
            boolean loose = it.role() == Role.LOOSE || it.role() == Role.THROUGH && it.a() == it.b();
            int ends = loose ? 0 : it.role() == Role.THROUGH ? 2 : 1;
            assertEquals(ends, s.ways().stream().filter(w -> w.item() == item).count());
        }
        for (Way w : s.ways()) {
            int[] p = w.points();
            for (int k = 0; k + 3 < p.length; k += 2) {
                assertTrue(p[k] == p[k + 2] || p[k + 1] == p[k + 3], "a slanting line");
            }
            int x = p[p.length - 2], y = p[p.length - 1];
            boolean met = s.ways().stream().filter(o -> o.net() == w.net()).count() == 1 || s.bars().stream().anyMatch(b -> b.net() == w.net() && b.y() == y && x >= b.x0() && x <= b.x1())
                || s.ends().stream().anyMatch(e -> e.x() == x && e.y() == y)
                || s.ways().stream().anyMatch(o -> o != w && o.net() == w.net() && o.points()[o.points().length - 2] == x && o.points()[o.points().length - 1] == y);
            assertTrue(met, "a line that ends in the air: " + w);
        }
    }

    /** Lines of a stray way that go through a symbol. */
    private static long struck(SingleLine s) {
        return s.ways().stream().filter(w -> {
            int[] p = w.points();
            for (int k = 0; k + 3 < p.length; k += 2) {
                for (Place q : s.places()) {
                    if (q.item() != w.item() && !q.flat() && Math.min(p[k], p[k + 2]) < q.x() + 7 && Math.max(p[k], p[k + 2]) > q.x() - 7
                        && Math.min(p[k + 1], p[k + 3]) < q.y() + 7 && Math.max(p[k + 1], p[k + 3]) > q.y() - 7) {
                        return true;
                    }
                }
            }
            return false;
        }).count();
    }

    /** Two dynamos behind breakers of their own, a battery, three districts. */
    @Test
    void aPowerStation() {
        SingleLine s = new SingleLine(List.of(source(1), source(2), through(1, 0), through(2, 0), new Item(Role.STORE, 0, -1),
            through(0, 5), through(0, 6), through(0, -1), load(5), new Item(Role.LOOSE, -1, -1)));
        check(s);
        assertEquals(1, s.bars().size(), "only where more than two meet");
        int bar = s.bars().get(0).y();
        assertTrue(place(s, 0).y() < place(s, 2).y() && place(s, 2).y() < bar);
        assertTrue(place(s, 5).y() > bar && place(s, 8).y() > place(s, 5).y());
        assertEquals(2, s.ends().size());
        assertEquals(5, s.at(place(s, 5).x() + 20, place(s, 5).y()));
    }

    /** Two stations, each with machines and customers, and a line between them. */
    @Test
    void twoStationsStandSideBySide() {
        SingleLine s = new SingleLine(List.of(source(0), through(0, 3), through(0, 4), through(0, 1), source(1), through(1, 5), through(1, 6)));
        check(s);
        assertEquals(2, s.bars().size());
        assertEquals(s.bars().get(0).y(), s.bars().get(1).y());
        assertTrue(place(s, 3).flat());
    }

    /** A ring: the last way has to go round. */
    @Test
    void aRingIsClosedRoundTheRest() {
        SingleLine s = new SingleLine(List.of(source(0), through(0, 1), through(0, 2), through(0, 3), load(1), load(2), load(3), through(1, 3)));
        check(s);
        assertEquals(0, struck(s));
        SingleLine two = new SingleLine(List.of(source(0), through(0, 1), through(1, 0), load(1)));
        check(two);
        assertEquals(place(two, 1).y(), place(two, 2).y());
    }

    @Test
    void anythingAtAll() {
        Random r = new Random(5);
        long struck = 0, longest = 0;
        for (int n = 0; n < 400; n++) {
            List<Item> items = new ArrayList<>();
            int nets = 1 + r.nextInt(20), count = r.nextInt(61);
            for (int i = 0; i < count; i++) {
                int a = r.nextInt(nets + 1) - 1, b = r.nextInt(nets + 1) - 1;
                items.add(switch (r.nextInt(6)) {
                    case 0 -> a < 0 ? new Item(Role.LOOSE, -1, -1) : source(a);
                    case 1 -> a < 0 ? new Item(Role.LOOSE, -1, -1) : load(a);
                    case 2 -> new Item(Role.LOOSE, -1, -1);
                    default -> a < 0 && b < 0 ? new Item(Role.LOOSE, -1, -1) : through(a, b);
                });
            }
            long t = System.nanoTime();
            SingleLine s = new SingleLine(items);
            longest = Math.max(longest, System.nanoTime() - t);
            check(s);
            struck += struck(s);
        }
        System.out.println("struck " + struck + ", longest " + longest / 1e6 + " ms");
        assertTrue(struck < 20);
    }
}
