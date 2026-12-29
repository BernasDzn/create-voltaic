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

/**
 * A telephone's dial. A finger takes it round to the stop, further for a higher digit; let go, it runs back at the speed
 * its governor allows, and that is when it speaks to the exchange.
 */
public final class Dial {
    /** Seconds from one pulse to the next, and how much of that the line is open. */
    public static final double PULSE = 0.1, BREAK = 2 / 3.0 * PULSE;
    /** Seconds a finger takes to the stop: for any digit, and more for each hole further. */
    private static final double REACH = 0.22, PER_HOLE = 0.04;
    /** Digits that wait their turn. */
    static final int WAITING = 16;
    private static final double SOON = 1e-9;

    private final java.util.ArrayDeque<Integer> next = new java.util.ArrayDeque<>();
    private int holes;
    private double clock;

    /** Has a digit (0 to 9) dialled once those before it are. Whether there was room for it. */
    boolean dial(int digit) {
        if (next.size() >= WAITING) {
            return false;
        }
        next.add(digit == 0 ? 10 : digit);
        begin();
        return true;
    }

    private void begin() {
        if (holes == 0 && !next.isEmpty()) {
            holes = next.remove();
            clock = 0;
        }
    }

    void rest() {
        next.clear();
        holes = 0;
        clock = 0;
    }

    /** How long it is away from rest for so many holes, s. */
    public static double seconds(int holes) {
        return winding(holes) + (holes + 1) * PULSE;
    }

    /** How long of that it is wound up, s. */
    public static double winding(int holes) {
        return REACH + PER_HOLE * holes;
    }

    /** How far round it is after {@code clock} seconds, in holes: up to {@code holes + 1} at the stop. */
    public static double place(int holes, double clock) {
        double wound = winding(holes);
        if (holes == 0 || clock <= 0 || clock >= seconds(holes)) {
            return 0;
        }
        return clock < wound ? (holes + 1) * Math.sin(clock / wound * Math.PI / 2) : holes + 1 - (clock - wound) / PULSE;
    }

    /** Holes it was turned by for the digit under way, 0 at rest. */
    int holes() {
        return holes;
    }

    double clock() {
        return clock;
    }

    boolean breaks() {
        double t = clock - winding(holes) + SOON;
        return holes > 0 && t >= 0 && t < holes * PULSE && t - Math.floor(t / PULSE) * PULSE < BREAK;
    }

    double untilEdge() {
        if (holes == 0) {
            return Double.POSITIVE_INFINITY;
        }
        double t = clock - winding(holes) + SOON;
        if (t < 0) {
            return -t + SOON;
        }
        if (t < holes * PULSE) {
            double in = t - Math.floor(t / PULSE) * PULSE;
            return (in < BREAK ? BREAK : PULSE) - in + SOON;
        }
        return seconds(holes) - clock + SOON;
    }

    void turn(double dt) {
        if (holes > 0) {
            clock += dt;
            if (clock >= seconds(holes) - SOON) {
                holes = 0;
                begin();
            }
        }
    }
}
