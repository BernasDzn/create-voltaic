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
package io.github.bernasdzn.voltaic.content.challenge;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** What was seen of each circuit so far, for steps that come one after another. Forgotten when the circuit is gone. */
public final class Memory {
    /** Ticks after which what nobody asked for is dropped. */
    private static final int KEPT = 200;

    private static final class Slot {
        Object value;
        long used;
    }

    private final Map<Object, Slot> slots = new HashMap<>();
    private long now;

    void begin(long now) {
        this.now = now;
        slots.values().removeIf(s -> now - s.used > KEPT || now < s.used);
    }

    /** What is remembered of {@code key}, or {@code fresh} the first time. */
    @SuppressWarnings("unchecked")
    <T> T of(Object key, Supplier<T> fresh) {
        Slot s = slots.computeIfAbsent(key, k -> new Slot());
        if (s.value == null) {
            s.value = fresh.get();
        }
        s.used = now;
        return (T) s.value;
    }
}
