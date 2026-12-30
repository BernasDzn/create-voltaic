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

import net.minecraft.nbt.CompoundTag;

/**
 * What the positions of a knob mean that an outstation turns: position 0 is {@code least}, each further one {@code by} more.
 *
 * @param unit "V", "%" and so on; "%+" for a percentage that is an amount more or less
 */
public record Knob(double least, double by, String unit) {
    public static final Knob NONE = new Knob(0, 0, "");

    public boolean isNone() {
        return by == 0;
    }

    public double value(int position) {
        return least + by * position;
    }

    public int position(double value) {
        return (int) Math.round((value - least) / by);
    }

    public String text(int position) {
        double v = value(position);
        if (unit.equals("%+")) {
            return String.format(java.util.Locale.ROOT, "%+.0f %%", v);
        }
        String s = by >= 1 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, by >= 0.25 ? "%.1f" : "%.2f", v);
        return s + " " + unit;
    }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putDouble("Least", least);
        t.putDouble("By", by);
        t.putString("Unit", unit);
        return t;
    }

    static Knob load(CompoundTag t) {
        return t.contains("By") ? new Knob(t.getDouble("Least"), t.getDouble("By"), t.getString("Unit")) : NONE;
    }
}
