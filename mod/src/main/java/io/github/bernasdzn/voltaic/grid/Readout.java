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
package io.github.bernasdzn.voltaic.grid;

/**
 * What an electrical block entity last measured at its terminals, for Create's Display
 * Links and other readers. Values are the server-side figures the goggles show; NaN means
 * the block doesn't measure that quantity.
 */
public interface Readout {
    /** Volts across the block (RMS for AC). */
    float readoutVoltage();

    /** Amps through the block (RMS for AC). */
    default float readoutCurrent() {
        return Float.NaN;
    }

    /** Watts the block takes (positive) or gives out (negative magnitude is still reported as positive). */
    default float readoutPower() {
        float v = readoutVoltage();
        float i = readoutCurrent();
        return Float.isNaN(v) || Float.isNaN(i) ? Float.NaN : Math.abs(v * i);
    }

    /** Hertz, for AC blocks. */
    default float readoutFrequency() {
        return Float.NaN;
    }
}
