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
package io.github.bernasdzn.voltaic.solver.element;

/**
 * What a battery is built as.
 *
 * @param chemistry what its cells are made of
 * @param cells     cells in series
 * @param ampHours  capacity of each, Ah, taken out slowly
 * @param ohms      resistance of all its plates, straps and electrolyte at 25 &deg;C. The voltage the
 *                  chemistry itself takes comes on top.
 * @param waterMl   water in all its cells filled to the mark, ml. A quarter of it just covers the plates.
 */
public record BatteryRating(Chemistry chemistry, int cells, double ampHours, double ohms, double waterMl) {
    public BatteryRating {
        if (cells < 1 || !(ampHours > 0) || !(ohms > 0) || !(waterMl > 0)) {
            throw new IllegalArgumentException("bad battery rating");
        }
    }

    /** A lead-acid battery of about {@code volts}. */
    public static BatteryRating leadAcid(double volts, double ampHours, double ohms) {
        Chemistry c = Chemistry.LEAD_ACID;
        if (!(volts >= c.nominalVolts)) {
            throw new IllegalArgumentException("bad battery rating");
        }
        int cells = (int) Math.round(volts / c.nominalVolts);
        return new BatteryRating(c, cells, ampHours, ohms, c.water * ampHours * cells);
    }

    public double nominalVolts() {
        return cells * chemistry.nominalVolts;
    }

    /** Heat capacity, J/K. */
    double heatCapacity() {
        return chemistry.heatCapacity * nominalVolts() * ampHours;
    }
}
