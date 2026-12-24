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
package io.github.bernasdzn.voltaic.content.lamp;

import net.minecraft.util.StringRepresentable;

/** What the filament in a lamp socket looks like, for the model. */
public enum Filament implements StringRepresentable {
    /** Dark, or too cool to see. */
    COLD("cold"),
    /** An orange glow: well under its voltage, or warming up or cooling down. */
    DIM("dim"),
    /** Near or above its rated light. */
    LIT("lit"),
    /** Open: worn through or melted. */
    BURNT("burnt");

    /** Relative light output at which a filament shows an orange glow (about 1400 K). */
    static final double GLOW = 0.004;
    /** Relative light output above which it looks fully lit (about 2400 K). */
    static final double FULL = 0.3;

    private final String name;

    Filament(String name) {
        this.name = name;
    }

    public static Filament of(double brightness) {
        return brightness < GLOW ? COLD : brightness < FULL ? DIM : LIT;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
