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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.bernasdzn.voltaic.solver.element.Wire;
import io.github.bernasdzn.voltaic.solver.grid.device.BatteryDevice;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Only the networks that a change touches are taken apart; the outcome is what a fresh look would find. */
class RegroupTest {
    @Test
    void whateverIsDoneTheGroupsAreRight() {
        Random random = new Random(7);
        ElectricalGrid g = new ElectricalGrid();
        List<Long> ids = new ArrayList<>();
        long next = 1;
        for (int round = 0; round < 400; round++) {
            for (int k = random.nextInt(4); k >= 0; k--) {
                double what = random.nextDouble();
                if (what < 0.35 || ids.size() < 3) {
                    g.addDevice(new BatteryDevice(next, 12, 10, 0.01, 1));
                    ids.add(next++);
                } else if (what < 0.7) {
                    long a = ids.get(random.nextInt(ids.size())), b = ids.get(random.nextInt(ids.size()));
                    if (a != b) {
                        g.connect(new Terminal(a, random.nextInt(2)), new Terminal(b, random.nextInt(2)), Wire.Gauge.LIGHT, 1);
                    }
                } else if (what < 0.85 && !g.connections().isEmpty()) {
                    g.disconnect(g.connections().get(random.nextInt(g.connections().size())));
                } else if (what < 0.92) {
                    g.replaceDevice(new BatteryDevice(ids.get(random.nextInt(ids.size())), 12, 10, 0.01, 0.5));
                } else {
                    g.removeDevice(ids.remove(random.nextInt(ids.size())));
                }
            }
            Set<Set<Long>> groups = new HashSet<>();
            int wires = 0;
            for (Network n : g.networks()) {
                Set<Long> members = new HashSet<>();
                n.devices().forEach(d -> {
                    members.add(d.id());
                    assertSame(g.device(d.id()), d, "no device of the past");
                    assertSame(n, d.network());
                });
                assertTrue(groups.add(members));
                wires += n.connections().size();
            }
            assertEquals(fresh(ids, g.connections()), groups, "round " + round);
            assertEquals(g.connections().size(), wires);
        }
    }

    private static Set<Set<Long>> fresh(List<Long> ids, Collection<Connection> wires) {
        List<Set<Long>> groups = new ArrayList<>();
        ids.forEach(id -> groups.add(new HashSet<>(Set.of(id))));
        for (Connection c : wires) {
            Set<Long> a = groups.stream().filter(s -> s.contains(c.a().device())).findFirst().orElseThrow();
            Set<Long> b = groups.stream().filter(s -> s.contains(c.b().device())).findFirst().orElseThrow();
            if (a != b) {
                a.addAll(b);
                groups.removeIf(s -> s == b);
            }
        }
        return new HashSet<>(groups);
    }

    @Test
    void theOtherNetworksAreLeftAlone() {
        ElectricalGrid g = new ElectricalGrid();
        for (long id = 1; id <= 40; id++) {
            g.addDevice(new BatteryDevice(id, 12, 10, 0.01, 1));
            if (id % 2 == 0) {
                g.connect(new Terminal(id - 1, 0), new Terminal(id, 0), Wire.Gauge.LIGHT, 1);
            }
        }
        Set<Network> before = Collections.newSetFromMap(new IdentityHashMap<>());
        before.addAll(g.networks());
        assertEquals(20, before.size());
        g.connect(new Terminal(1, 1), new Terminal(3, 1), Wire.Gauge.LIGHT, 1);
        assertEquals(19, g.networks().size());
        assertEquals(18, g.networks().stream().filter(before::contains).count());
    }
}
