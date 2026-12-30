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
package io.github.bernasdzn.voltaic.content.control;

import io.github.bernasdzn.voltaic.grid.LevelGrid;
import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import io.github.bernasdzn.voltaic.solver.grid.device.AlternatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.EarthLeakageBreakerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.FieldControllerDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.TwoTerminalDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.VoltageRegulatorDevice;
import io.github.bernasdzn.voltaic.solver.grid.device.WoundDcMachineDevice;
import io.github.bernasdzn.voltaic.solver.telecontrol.Reading.Kind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.jetbrains.annotations.Nullable;

/**
 * Follows the wires from every machine that has an outstation, through connectors, fuses and whatever else has none, and so finds out
 * which of them are joined. That is all a control room needs to draw its network by itself.
 */
final class Survey {
    /** A net that is in no machine's circuit. */
    static final int NONE = -1;

    /**
     * How one station is joined to the others.
     *
     * @param a      the net of its live side, or the one it takes from
     * @param b      the net on its other side, if it stands between two
     * @param ohms   of a metre of the wire that goes on from it
     * @param hand   the number of the station whose knob works this machine, or 0
     */
    record Joint(boolean between, int a, int b, double ohms, int hand) {
        static final Joint LOOSE = new Joint(false, NONE, NONE, Double.NaN, 0);
    }

    private final LevelGrid grid;
    private final Map<Long, List<Connection>> wires = new HashMap<>();
    /** Devices with a station of their own: the wires end there. */
    private final Set<Long> known = new HashSet<>();
    private final Map<Terminal, Integer> nets = new HashMap<>();
    private final List<double[]> copper = new ArrayList<>();

    private Survey(LevelGrid grid) {
        this.grid = grid;
        for (Connection c : grid.grid().connections()) {
            wires.computeIfAbsent(c.a().device(), k -> new ArrayList<>()).add(c);
            if (c.b().device() != c.a().device()) {
                wires.computeIfAbsent(c.b().device(), k -> new ArrayList<>()).add(c);
            }
        }
    }

    /** @param posts the stations by their numbers */
    static Map<Integer, Joint> of(LevelGrid grid, Map<Integer, Outpost> posts) {
        return new Survey(grid).look(new TreeMap<>(posts));
    }

    private Map<Integer, Joint> look(TreeMap<Integer, Outpost> posts) {
        Map<Integer, Instruments.Ends> ends = new TreeMap<>();
        Map<Integer, Kind> kinds = new TreeMap<>();
        posts.forEach((n, post) -> {
            Device d = grid.device(post.target());
            kinds.put(n, Instruments.kind(post.block(), d));
            Instruments.Ends e = Instruments.ends(grid, post.target(), d);
            if (e != null) {
                ends.put(n, e);
                known.add(e.a().device());
                if (e.b() != null) {
                    known.add(e.b().device());
                }
            }
        });
        // the wires that everything goes back by: not a side of anything
        Set<Integer> returns = new HashSet<>();
        Map<Integer, Integer> behind = new HashMap<>();
        ends.forEach((n, e) -> {
            Kind k = kinds.get(n);
            if (e.an() != null && (k == Kind.SOURCE || k == Kind.STORE || k == Kind.CONVERTER || e.b() != null)) {
                for (Terminal t : new Terminal[] {e.an(), e.bn()}) {
                    if (t != null && !wiresAt(t).isEmpty()) {
                        returns.add(net(t));
                    }
                }
                if (e.b() == null) {
                    behind.putIfAbsent(net(e.an()), n);
                }
            }
        });
        Map<Integer, Joint> out = new TreeMap<>();
        ends.forEach((n, e) -> {
            if (e.b() != null) {
                int a = wiresAt(e.a()).isEmpty() ? NONE : net(e.a()), b = wiresAt(e.b()).isEmpty() ? NONE : net(e.b());
                double[] c = b == NONE ? null : copper.get(b);
                out.put(n, new Joint(true, a, b, c == null || c[1] == 0 ? Double.NaN : c[0] / c[1], hand(n, posts)));
            } else {
                out.put(n, new Joint(false, live(e, returns, behind, ends, 0), NONE, Double.NaN, hand(n, posts)));
            }
        });
        posts.keySet().forEach(n -> out.putIfAbsent(n, Joint.LOOSE));
        return out;
    }

    /** The live side of something with two poles; of batteries in a row, the live side of the whole row. */
    private int live(Instruments.Ends e, Set<Integer> returns, Map<Integer, Integer> behind, Map<Integer, Instruments.Ends> ends, int depth) {
        if (wiresAt(e.a()).isEmpty()) {
            return NONE;
        }
        int a = net(e.a());
        if (!returns.contains(a)) {
            return a;
        }
        int n = e.an() == null || wiresAt(e.an()).isEmpty() ? NONE : net(e.an());
        if (n != NONE && !returns.contains(n)) {
            return n; // it is wired the other way round
        }
        Integer before = behind.get(a);
        return before != null && ends.get(before) != e && depth < 16 ? live(ends.get(before), returns, behind, ends, depth + 1) : a;
    }

    private List<Connection> wiresAt(Terminal t) {
        return wires.getOrDefault(t.device(), List.of()).stream().filter(c -> c.a().equals(t) || c.b().equals(t)).toList();
    }

    /** The number of the net that a terminal is in, followed as far as it goes the first time. */
    private int net(Terminal from) {
        Integer found = nets.get(from);
        if (found != null) {
            return found;
        }
        int net = copper.size();
        double[] metres = new double[2];
        copper.add(metres);
        Deque<Terminal> next = new ArrayDeque<>(List.of(from));
        nets.put(from, net);
        while (!next.isEmpty()) {
            Terminal t = next.remove();
            for (Connection c : wires.getOrDefault(t.device(), List.of())) {
                boolean a = c.a().equals(t);
                if (!a && !c.b().equals(t)) {
                    continue;
                }
                Terminal there = a ? c.b() : c.a();
                if (nets.putIfAbsent(there, net) == null) {
                    metres[0] += c.gauge().resistancePerMetre() * c.length();
                    metres[1] += c.length();
                    next.add(there);
                }
            }
            Terminal through = through(t);
            if (through != null && nets.putIfAbsent(through, net) == null) {
                next.add(through);
            }
        }
        return net;
    }

    /** Where it goes on inside a fuse, a meter or a switch that has no outstation. */
    @Nullable
    private Terminal through(Terminal t) {
        if (known.contains(t.device())) {
            return null;
        }
        Device d = grid.grid().device(t.device());
        boolean passes = d instanceof TwoTerminalDevice<?> two && two.isInline() || d instanceof EarthLeakageBreakerDevice;
        return passes && t.index() < 4 ? d.terminal(t.index() ^ 2) : null;
    }

    // ---- who works whose field -----------------------------------------------------------------

    private int hand(int station, TreeMap<Integer, Outpost> posts) {
        Outpost post = posts.get(station);
        if (post.hand() != null) {
            for (var e : posts.entrySet()) {
                if (e.getValue().pos().equals(post.hand())) {
                    return e.getKey();
                }
            }
        }
        Device machine = grid.device(post.target());
        if (!(machine instanceof WoundDcMachineDevice || machine instanceof AlternatorDevice) || !fieldWired(machine)) {
            return 0;
        }
        for (var e : posts.entrySet()) {
            Device d = grid.device(e.getValue().target());
            if (d instanceof VoltageRegulatorDevice || d instanceof FieldControllerDevice) {
                for (int i = 2; i < 4; i++) {
                    for (int k = 2; k < 4; k++) {
                        if (wiresAt(d.terminal(k)).isEmpty() || wiresAt(machine.terminal(i)).isEmpty()) {
                            continue;
                        }
                        int field = net(machine.terminal(i));
                        if (net(d.terminal(k)) == field && net(machine.terminal(0)) != field && net(machine.terminal(1)) != field) {
                            return e.getKey();
                        }
                    }
                }
            }
        }
        return 0;
    }

    private boolean fieldWired(Device machine) {
        return !wiresAt(machine.terminal(2)).isEmpty() || !wiresAt(machine.terminal(3)).isEmpty();
    }
}
