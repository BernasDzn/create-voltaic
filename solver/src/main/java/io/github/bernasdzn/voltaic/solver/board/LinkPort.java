/*
 * Create: Voltaic - realistic electricity for Create
 * Copyright (C) 2026 BernasDzn and contributors
 *
 * Portions derived from CircuitJS1, Copyright (C) Paul Falstad and Iain Sharp,
 * https://github.com/sharpie7/circuitjs1, licensed GPL-2.0-or-later.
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
package io.github.bernasdzn.voltaic.solver.board;

/**
 * Sixteen channels of redstone each way, for a processor from $9900 on: bytes 0 to 15 are the strengths that come in, 16 to 31 those
 * that go out.
 */
public final class LinkPort extends BusPort {
    public static final int CHANNELS = 16;

    private final int[] in = new int[CHANNELS], had = new int[CHANNELS], out = new int[CHANNELS];

    public LinkPort() {
        super(1);
    }

    /** What comes in on channel {@code n} (from 0): a strength from 0 to 15. */
    public void hear(int n, int strength) {
        in[n] = strength;
    }

    /** The strength that is sent on channel {@code n}. */
    public int sent(int n) {
        return isOn() ? out[n] : isHeld() ? Math.min(15, get(CHANNELS + n)) : 0;
    }

    @Override
    void started(boolean goesOn) {
        for (int n = 0; n < CHANNELS; n++) {
            had[n] = goesOn ? in[n] = get(n) & 15 : -1;
            if (!goesOn) {
                out[n] = 0;
                put(CHANNELS + n, 0); // (as its cells happen to fall, some would be on)
            }
        }
    }

    @Override
    void work() {
        boolean settled = settled();
        for (int n = 0; n < CHANNELS; n++) {
            if (settled) {
                out[n] = Math.min(15, get(CHANNELS + n));
            }
            if (had[n] != in[n]) {
                put(n, had[n] = in[n]);
            }
        }
    }
}
