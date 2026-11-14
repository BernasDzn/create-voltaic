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
package io.github.bernasdzn.voltaic.client.scope;

/** Trace and panel colours of the oscilloscope, shared by the screen and the block face. */
public final class ScopeColors {
    /** CH1 amber, CH2 cyan, CH3 rose, CH4 green, math cream: the classic scope colours, softened. */
    private static final int[] TRACES = {0xFFF7CB6C, 0xFF6FD6E0, 0xFFE58AB8, 0xFF8FE07A, 0xFFF3E9C6};
    public static final int GRID = 0x5530705A;
    public static final int GRID_MAJOR = 0x8840907A;
    public static final int SCREEN = 0xFF0E1A16;

    private ScopeColors() {}

    public static int trace(int src) {
        return TRACES[Math.max(0, Math.min(TRACES.length - 1, src))];
    }
}
