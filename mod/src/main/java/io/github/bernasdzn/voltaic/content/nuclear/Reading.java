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
package io.github.bernasdzn.voltaic.content.nuclear;

import io.github.bernasdzn.voltaic.content.nuclear.ReactorVesselBlockEntity.View;
import io.github.bernasdzn.voltaic.solver.reactor.Vessel;
import io.github.bernasdzn.voltaic.util.Units;
import java.util.Locale;
import java.util.function.ToDoubleFunction;

/** What a gauge on a reactor can show, and where its scale starts and ends. */
public enum Reading {
    /** Heat, in the game's watts. */
    HEAT(0, 1.25e6, v -> v.watts / Vessel.SCALE),
    /** Decades of the neutrons, from a source's few to more than it stands: ten of them. */
    NEUTRONS(0, 10, v -> Math.log10(Math.max(1, v.neutrons))),
    /** Decades a minute. */
    RATE(-1, 3, v -> v.decades),
    WATER(0, 350, v -> v.hot),
    TUBES(0, 1500, v -> v.tube),
    PRESSURE(0, 100, v -> v.bars),
    LEVEL(0, 1, v -> v.full),
    /** How far the rods themselves are out, all banks together, wherever their drives are. */
    RODS(0, 1, v -> {
        double sum = 0;
        for (float r : v.rods) {
            sum += r;
        }
        return sum / v.rods.length;
    });

    final double from, to;
    private final ToDoubleFunction<View> of;

    Reading(double from, double to, ToDoubleFunction<View> of) {
        this.from = from;
        this.to = to;
        this.of = of;
    }

    public double value(View v) {
        return of.applyAsDouble(v);
    }

    /** Along the scale, 0 to 1. */
    public double along(View v) {
        return Math.max(0, Math.min(1, (value(v) - from) / (to - from)));
    }

    public String key() {
        return "voltaic.reactor.reading." + name().toLowerCase(Locale.ROOT);
    }

    public String text(double value) {
        return switch (this) {
            case HEAT -> Units.si(value, "W");
            // counted as heat: the whole of the scale, in a reactor's own watts
            case NEUTRONS -> value < 0.05 ? "0" : Units.si(Math.pow(10, value) / Vessel.SCALE, "W");
            // (next to nothing either way is steady, not a sign that flickers)
            case RATE -> Math.abs(value) < 0.05 ? "0.0 dec/min" : String.format(Locale.ROOT, "%+.1f dec/min", value);
            case WATER, TUBES -> Math.round(value) + " \u00b0C";
            case PRESSURE -> String.format(Locale.ROOT, "%.1f bar", value);
            case LEVEL, RODS -> Math.round(100 * value) + " %";
        };
    }
}
