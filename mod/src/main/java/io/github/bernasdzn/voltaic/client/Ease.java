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
package io.github.bernasdzn.voltaic.client;

import net.minecraft.Util;
import net.minecraft.util.Mth;

/** Easing for things that are drawn every frame, by the time that passed and not by the number of frames. */
final class Ease {
    private Ease() {}

    /** Tells how long the last frame took. */
    static final class Clock {
        private long last;

        /** Seconds since the last call, no more than a tenth: after a pause things go on where they were. */
        float step() {
            long now = Util.getNanos();
            float dt = (float) Math.clamp((now - last) / 1e9, 0, 0.1);
            last = now;
            return dt;
        }
    }

    /** How much of the way to go in {@code dt} seconds for something that starts quickly and settles gently. */
    static float part(float perSecond, float dt) {
        return 1 - (float) Math.exp(-perSecond * dt);
    }

    /** Moves a value between 0 and 1 to either end, in {@code seconds} for the whole way. */
    static float turn(float at, boolean on, float seconds, float dt) {
        return Mth.clamp(at + (on ? dt : -dt) / seconds, 0, 1);
    }

    /** Slow at both ends. */
    static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    /** A colour that fades into another one. */
    static final class Colour {
        private float r, g, b;

        void set(int rgb) {
            toward(rgb, 1);
        }

        void toward(int rgb, float part) {
            r = Mth.lerp(part, r, rgb >> 16 & 255);
            g = Mth.lerp(part, g, rgb >> 8 & 255);
            b = Mth.lerp(part, b, rgb & 255);
        }

        /** As 0xAARRGGBB, {@code alpha} from 0 to 1. */
        int argb(float alpha) {
            return Math.round(alpha * 255) << 24 | Math.round(r) << 16 | Math.round(g) << 8 | Math.round(b);
        }
    }
}
