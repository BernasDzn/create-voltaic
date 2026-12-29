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
package io.github.bernasdzn.voltaic.client;

import io.github.bernasdzn.voltaic.grid.WireGeometry;
import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Client-side copy of the cables in the current dimension. Holds plain data only. */
public final class ClientCables {
    private static volatile List<CableSyncPayload.Entry> cables = List.of();
    private static volatile List<WireGeometry.Span> spans = List.of();

    private ClientCables() {}

    /** Conductor temperatures of the wires that are hot, °C. */
    private static volatile Map<CableSyncPayload.Entry, Short> hot = Map.of();

    public static void set(List<CableSyncPayload.Entry> list) {
        cables = List.copyOf(list);
        spans = cables.stream().map(ClientCables::span).toList();
        hot = Map.of();
    }

    /** Some wires went up, others came down. */
    public static void change(List<CableSyncPayload.Entry> up, List<CableSyncPayload.Entry> down) {
        Set<CableSyncPayload.Entry> out = new HashSet<>(down);
        out.addAll(up); // one that is there already hangs only once
        List<CableSyncPayload.Entry> wires = new ArrayList<>(cables.size() + up.size());
        List<WireGeometry.Span> ends = new ArrayList<>(cables.size() + up.size());
        for (int i = 0; i < cables.size(); i++) {
            if (!out.contains(cables.get(i))) {
                wires.add(cables.get(i));
                ends.add(spans.get(i));
            }
        }
        for (CableSyncPayload.Entry e : up) {
            wires.add(e);
            ends.add(span(e));
        }
        cables = Collections.unmodifiableList(wires);
        spans = Collections.unmodifiableList(ends);
    }

    private static WireGeometry.Span span(CableSyncPayload.Entry e) {
        return new WireGeometry.Span(e.a(), e.termA(), e.b(), e.termB(),
            e.gauge() == io.github.bernasdzn.voltaic.solver.element.Wire.Gauge.CONTACT.ordinal());
    }

    public static void setHot(Map<CableSyncPayload.Entry, Short> wires) {
        hot = wires;
    }

    /** A wire's conductor temperature in °C: ambient when it isn't hot. */
    public static float temperature(CableSyncPayload.Entry wire) {
        Map<CableSyncPayload.Entry, Short> h = hot;
        return h.isEmpty() ? 20 : h.getOrDefault(wire, (short) 20);
    }

    public static List<CableSyncPayload.Entry> get() {
        return cables;
    }

    /** The same wires as {@link #get()}, in the same order, as plain spans. */
    public static List<WireGeometry.Span> spans() {
        return spans;
    }
}
