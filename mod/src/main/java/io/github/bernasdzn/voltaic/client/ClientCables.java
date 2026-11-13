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

import io.github.bernasdzn.voltaic.network.CableSyncPayload;
import java.util.List;

/** Client-side copy of the cables in the current dimension. Holds plain data only. */
public final class ClientCables {
    private static volatile List<CableSyncPayload.Entry> cables = List.of();

    private ClientCables() {}

    private static volatile short[] temperatures = new short[0];

    public static void set(List<CableSyncPayload.Entry> list) {
        cables = List.copyOf(list);
        temperatures = new short[0];
    }

    public static void setTemperatures(short[] temps) {
        temperatures = temps;
    }

    /** Conductor temperature of cable {@code index} in °C, or ambient when unknown. */
    public static float temperature(int index) {
        short[] t = temperatures;
        return t.length == cables.size() && index < t.length ? t[index] : 20;
    }

    public static List<CableSyncPayload.Entry> get() {
        return cables;
    }
}
