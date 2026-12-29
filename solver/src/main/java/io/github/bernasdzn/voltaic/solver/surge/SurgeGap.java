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
package io.github.bernasdzn.voltaic.solver.surge;

import io.github.bernasdzn.voltaic.solver.element.Resistor;

/**
 * Something that insulates until the voltage across it is too much, and is an arc from then
 * until its current stops: the air between a terminal and a casing, a winding's insulation,
 * the crystal of a transistor.
 *
 * <p>Insulation takes a moment to break down, less the further it is overstressed (the volt-time
 * curve of every insulator). It breaks once the excess over its strength, summed over time,
 * reaches {@link #LAG}. That moment is what lets an arrester, which answers at once, save it.
 */
final class SurgeGap extends Resistor {
    /** What broke down decides what is left of it afterwards. */
    enum Kind {
        /** Air, or the surface of porcelain: it flashes, and is as good as before. */
        AIR,
        /** Varnish, paper or mica round a winding: it carbonizes, and may be a hole for good. */
        SOLID,
        /** A filament's leads, or a fine coil: what the arc's heat melts. */
        FINE,
        /** A semiconductor. */
        JUNCTION
    }

    private static final double OPEN = 1e9;
    /** Seconds at twice its strength before it breaks. */
    private static final double LAG = 1e-7;
    /** An arc drops this whatever it carries, volts, and this much more per amp, ohms. */
    private static final double ARC_VOLTS = 40, ARC_OHMS = 0.02;
    /** What a spark measures as it begins, ohms, and the time constant with which it becomes an arc, seconds. */
    private static final double SPARK_OHMS = 1000, FORMING = 3e-7;
    /** Below this it goes out, amps. */
    private static final double HOLD = 0.2;
    private static final double SHORTEST_ARC = 5e-7;

    final Kind kind;
    final double strength;
    private double excess;
    private double burning;
    private boolean arcing;
    private int flashes;
    double joules;
    double peakAmps;
    double peakVolts;
    /** When it first broke down, seconds; NaN if it held. */
    double when = Double.NaN;
    private double clock;

    SurgeGap(int a, int b, Kind kind, double strength) {
        super(a, b, OPEN);
        this.kind = kind;
        this.strength = strength;
    }

    boolean flashed() {
        return flashes > 0;
    }

    @Override
    protected void stepFinished(double dt) {
        clock += dt;
        double v = Math.abs(voltageDiff()), i = Math.abs(current());
        peakVolts = Math.max(peakVolts, v);
        if (!arcing) {
            excess = v > strength ? excess + (v / strength - 1) * dt : 0;
            if (excess >= LAG) {
                arcing = true;
                flashes++;
                burning = 0;
                excess = 0;
                if (Double.isNaN(when)) {
                    when = clock;
                }
                setResistance(SPARK_OHMS);
            }
            return;
        }
        burning += dt;
        joules += v * i * dt;
        peakAmps = Math.max(peakAmps, i);
        if (i < HOLD && burning > SHORTEST_ARC) {
            arcing = false;
            setResistance(OPEN);
            return;
        }
        // (the channel takes its time to grow hot and wide)
        double r = Math.max(Math.min(100, ARC_VOLTS / Math.max(i, HOLD) + ARC_OHMS), SPARK_OHMS * Math.exp(-burning / FORMING));
        if (r > 1.5 * resistance() || r < resistance() / 1.5) {
            setResistance(r);
        }
    }
}
