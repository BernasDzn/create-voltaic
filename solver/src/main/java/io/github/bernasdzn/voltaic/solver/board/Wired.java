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
package io.github.bernasdzn.voltaic.solver.board;

import io.github.bernasdzn.voltaic.solver.grid.Connection;
import io.github.bernasdzn.voltaic.solver.grid.Device;
import io.github.bernasdzn.voltaic.solver.grid.Network;
import io.github.bernasdzn.voltaic.solver.grid.Terminal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Boards of a network that signal each other, directly or through others: the parts of one machine.
 *
 * @param live whether one of them listens to a board that doesn't keep step, a radio or an amplifier
 */
record Wired(List<BoardDevice> boards, boolean live) {
    /** The groups of two and more among {@code boards}, all of them on {@code n}. */
    static List<Wired> in(Network n, List<BoardDevice> boards) {
        Joined<Terminal> nets = new Joined<>();
        for (Connection c : n.connections()) {
            nets.join(c.a(), c.b());
        }
        for (Device d : n.devices()) {
            if (BoardDevice.onlyJoins(d)) {
                for (int i = 1; i < d.terminalCount(); i++) {
                    nets.join(d.terminal(0), d.terminal(i));
                }
            }
        }
        // a net that feeds a board is a supply, whatever else is tied to it
        Set<Terminal> supplies = new HashSet<>();
        for (BoardDevice b : boards) {
            List<BoardDesign.Pin> pins = b.design().pins();
            for (int i = 0; i < pins.size(); i++) {
                int tie = b.board().pinTie(i);
                if (tie >= 0) {
                    nets.join(b.terminal(i), b.terminal(tie));
                }
            }
        }
        for (BoardDevice b : boards) {
            List<BoardDesign.Pin> pins = b.design().pins();
            for (int i = 0; i < pins.size(); i++) {
                BoardDesign.PinKind k = pins.get(i).kind();
                if (k != BoardDesign.PinKind.IN && k != BoardDesign.PinKind.OUT) {
                    supplies.add(nets.of(b.terminal(i)));
                }
            }
        }
        Map<Terminal, List<BoardDevice>> on = new LinkedHashMap<>();
        Set<Terminal> worked = new HashSet<>(), live = new HashSet<>();
        for (BoardDevice b : boards) {
            boolean keeps = b.keepsStep();
            List<BoardDesign.Pin> pins = b.design().pins();
            for (int i = 0; i < pins.size(); i++) {
                Terminal net = nets.of(b.terminal(i));
                if (supplies.contains(net)) {
                    continue;
                }
                if (keeps) {
                    on.computeIfAbsent(net, k -> new ArrayList<>()).add(b);
                }
                if (pins.get(i).kind() == BoardDesign.PinKind.OUT) {
                    (keeps ? worked : live).add(net);
                }
            }
        }
        Joined<BoardDevice> machines = new Joined<>();
        on.forEach((net, there) -> {
            if (worked.contains(net)) {
                there.forEach(b -> machines.join(there.get(0), b));
            }
        });
        Map<BoardDevice, Wired> found = new LinkedHashMap<>();
        Set<BoardDevice> listening = new HashSet<>();
        on.forEach((net, there) -> {
            for (BoardDevice b : there) {
                Wired w = found.computeIfAbsent(machines.of(b), k -> new Wired(new ArrayList<>(), false));
                if (!w.boards.contains(b)) {
                    w.boards.add(b);
                }
                if (live.contains(net)) {
                    listening.add(machines.of(b));
                }
            }
        });
        List<Wired> out = new ArrayList<>();
        found.forEach((first, w) -> {
            if (w.boards.size() > 1) {
                out.add(new Wired(w.boards, listening.contains(first)));
            }
        });
        return out;
    }

    /** Things joined pair by pair into sets, each set known by one of its members. */
    private static final class Joined<T> {
        private final Map<T, T> to = new HashMap<>();

        T of(T x) {
            T at = x;
            for (T next = to.get(at); next != null; next = to.get(at)) {
                at = next;
            }
            if (!at.equals(x)) {
                to.put(x, at);
            }
            return at;
        }

        void join(T a, T b) {
            T x = of(a), y = of(b);
            if (!x.equals(y)) {
                to.put(y, x);
            }
        }
    }
}
