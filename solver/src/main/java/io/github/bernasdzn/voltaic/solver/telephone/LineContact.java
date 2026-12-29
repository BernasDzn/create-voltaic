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

import io.github.bernasdzn.voltaic.solver.element.Switch;

/**
 * What a telephone tells the exchange everything with: its hook closes the line's loop and its dial, running back,
 * breaks it, once for a 1 and ten times for a 0. A governor sees to ten breaks a second, each two thirds of its tenth.
 */
final class LineContact extends Switch {
    private final Dial dial;
    private boolean offHook;

    LineContact(int a, int b, Dial dial, boolean offHook) {
        super(a, b, offHook && !dial.breaks(), 0.05, DEFAULT_OFF_RESISTANCE);
        this.dial = dial;
        this.offHook = offHook;
    }

    void setOffHook(boolean offHook) {
        this.offHook = offHook;
        follow();
    }

    private void follow() {
        boolean to = offHook && !dial.breaks();
        if (to != isClosed()) {
            setClosed(to);
        }
    }

    @Override
    protected void stepFinished(double dt) {
        super.stepFinished(dt);
        dial.turn(dt);
        follow();
    }

    @Override
    protected double nextBreakpoint(double time) {
        return time + dial.untilEdge();
    }
}
