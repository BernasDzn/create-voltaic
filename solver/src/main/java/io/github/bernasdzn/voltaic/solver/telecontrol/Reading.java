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
package io.github.bernasdzn.voltaic.solver.telecontrol;

/**
 * What an outstation tells of the thing it stands at. What it can't tell is NaN.
 *
 * @param kind      what sort of thing it is
 * @param flags     bits: {@link #CLOSED} and the like
 * @param volts     between its two poles, or for a thing in one wire of a line, that line's volts on the supply's side
 * @param beyond    the line's volts on the far side of a switch or breaker
 * @param amps      what goes through it, as a multimeter shows it; negative the other way
 * @param watts     what goes on through it to the far side, what a source gives, or what a load takes
 * @param level     how full a battery is, 0 to 1
 * @param dial      where its knob stands, 0 to {@code dialLast}
 * @param dialLast  0 if it has no knob
 * @param rated     the amps it is made for, or set to trip at
 * @param faultAmps the most that went through a breaker as it last tripped
 * @param faultOhms and the resistance of what was beyond it at that moment, there and back
 */
public record Reading(Kind kind, int flags, double volts, double beyond, double amps, double watts, double hertz, double level,
                      int dial, int dialLast, double rated, double faultAmps, double faultOhms) {
    public enum Kind {
        /** Nothing is there any more. */
        NOTHING,
        /** In one wire of a line, and opens and closes it. */
        SWITCH,
        /** In a line, and only looks at it. */
        METER,
        SOURCE,
        STORE,
        LOAD,
        /** Moves something else: a regulator, a shaft's speed. */
        KNOB,
        /** Makes one kind of current out of another: {@code volts} on the side it takes them from, {@code beyond} on the other. */
        CONVERTER;

        static Kind of(int ordinal) {
            Kind[] all = values();
            return ordinal >= 0 && ordinal < all.length ? all[ordinal] : NOTHING;
        }
    }

    /** It lets current through. */
    public static final int CLOSED = 1;
    /** It opened by itself, for too much current. */
    public static final int TRIPPED = 2;
    /** It opens and closes when it is told to. */
    public static final int WORKS = 4;
    /** Nobody is near it, and its network stands still: these are its last readings. */
    public static final int ASLEEP = 8;
    /** Blown, burnt or welded: it wants somebody with a spanner. */
    public static final int BROKEN = 16;
    /** Its volts and amps alternate. */
    public static final int ALTERNATING = 32;

    public static final Reading NONE = new Reading(Kind.NOTHING, 0, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN, 0, 0,
        Double.NaN, Double.NaN, Double.NaN);

    public boolean is(int flag) {
        return (flags & flag) != 0;
    }

    /** How hard it works, 1 at what it is made for, or NaN. */
    public double load() {
        return rated > 0 ? Math.abs(amps) / rated : Double.NaN;
    }

    // ---- as fields of a telegram --------------------------------------------------------

    /** Bits of a telegram's mask: one for each of the first seven fields, and one for what hardly ever changes. */
    static final int VOLTS = 1, BEYOND = 2, AMPS = 4, WATTS = 8, HERTZ = 16, LEVEL = 32, DIAL = 64, REST = 128, ALL = 255;

    /** Which fields a listener who has {@code told} would want to hear again. */
    int changed(Reading told) {
        int m = 0;
        m |= differ(volts, told.volts, 0.1) ? VOLTS : 0;
        m |= differ(beyond, told.beyond, 0.1) ? BEYOND : 0;
        m |= differ(amps, told.amps, 0.02) ? AMPS : 0;
        m |= differ(watts, told.watts, 1) ? WATTS : 0;
        m |= differ(hertz, told.hertz, 0.02) ? HERTZ : 0;
        m |= differ(level, told.level, 0.002) ? LEVEL : 0;
        m |= dial != told.dial ? DIAL : 0;
        m |= kind != told.kind || dialLast != told.dialLast || differ(rated, told.rated, 0) || differ(faultAmps, told.faultAmps, 0)
            || differ(faultOhms, told.faultOhms, 0) ? REST : 0;
        return m;
    }

    private static boolean differ(double a, double b, double least) {
        return Double.isNaN(a) != Double.isNaN(b) || Math.abs(a - b) > Math.max(least, 0.005 * Math.max(Math.abs(a), Math.abs(b)));
    }

    /** This one, but the fields not in {@code mask} as in {@code old}. */
    Reading over(Reading old, int mask) {
        boolean rest = (mask & REST) != 0;
        return new Reading(rest ? kind : old.kind, flags, (mask & VOLTS) != 0 ? volts : old.volts, (mask & BEYOND) != 0 ? beyond : old.beyond,
            (mask & AMPS) != 0 ? amps : old.amps, (mask & WATTS) != 0 ? watts : old.watts, (mask & HERTZ) != 0 ? hertz : old.hertz,
            (mask & LEVEL) != 0 ? level : old.level, (mask & DIAL) != 0 ? dial : old.dial, rest ? dialLast : old.dialLast,
            rest ? rated : old.rated, rest ? faultAmps : old.faultAmps, rest ? faultOhms : old.faultOhms);
    }
}
