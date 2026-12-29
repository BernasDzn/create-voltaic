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
package io.github.bernasdzn.voltaic.solver.telephone;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Line selectors that stand together: they share the battery, and the bank, which has every one's line on the same
 * contact of all of them.
 */
public final class Exchange {
    private List<LineSelectorDevice> selectors = List.of();
    /** Goes up when anything one selector can tell of another changes. */
    int news;

    private Exchange() {}

    /** Puts them together to one exchange. Of two with the same number the later one gets a free one. The networks they
     * are in have to be made anew after it (see {@link io.github.bernasdzn.voltaic.solver.grid.ElectricalGrid#relink}). */
    public static Exchange of(Collection<LineSelectorDevice> selectors) {
        Exchange exchange = new Exchange();
        exchange.selectors = new ArrayList<>();
        for (LineSelectorDevice s : selectors) {
            if (exchange.line(s.number()) != null) {
                s.setNumber(exchange.freeNumber());
            }
            exchange.selectors.add(s);
        }
        exchange.selectors.sort(java.util.Comparator.comparingLong(LineSelectorDevice::id));
        for (LineSelectorDevice s : exchange.selectors) {
            s.exchange = exchange;
        }
        return exchange;
    }

    public List<LineSelectorDevice> selectors() {
        return java.util.Collections.unmodifiableList(selectors);
    }

    /** Whose line has this number, or null. */
    public LineSelectorDevice line(int number) {
        for (LineSelectorDevice s : selectors) {
            if (s.number() == number) {
                return s;
            }
        }
        return null;
    }

    /** Whether some selector other than {@code but} has switched itself to {@code line}, or is about to. */
    boolean isHeld(LineSelectorDevice line, LineSelectorDevice but) {
        for (LineSelectorDevice s : selectors) {
            if (s != but && s.holds() == line) {
                return true;
            }
        }
        return false;
    }

    /** The first number from 11 on that no line has. */
    public int freeNumber() {
        for (int n = 11; n < 111; n++) {
            if (line(n % 100) == null) {
                return n % 100;
            }
        }
        return 11;
    }
}
