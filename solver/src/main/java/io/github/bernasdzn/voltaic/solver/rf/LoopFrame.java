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
package io.github.bernasdzn.voltaic.solver.rf;

import java.util.ArrayList;
import java.util.List;

/**
 * The wire of the loop aerial block's frame: four turns wound as a flat spiral on a
 * wooden frame two blocks tall, turning about the block's vertical axis. The turns are
 * where the block's model draws them (pixels, frame-local, loop in the frame's x-y plane at
 * z = 8), so what the player sees is what the field couples to.
 *
 * <p>The frame's bearing is the compass bearing of its null: at bearing 0 the loop lies in
 * the east-west plane and hears nothing from due north or south; turning it clockwise (seen
 * from above) by some angle turns the null by the same.
 */
public final class LoopFrame {
    private LoopFrame() {}

    /** Turns of wire on the frame, outermost first: {x0, x1, y0, y1} wire centrelines, px. */
    static final double[][] TURNS = {
        {3.55, 12.45, 8.55, 27.95},
        {4.65, 11.35, 9.65, 26.85},
        {5.75, 10.25, 10.75, 25.75},
        {6.85, 9.15, 11.85, 24.65},
    };
    /** The two leads up the spindle, px (frame-local x; z = 6.85). */
    static final double LEAD_IN = 7.4, LEAD_OUT = 8.6, LEAD_Z = 6.85, SPINDLE_FOOT = 3;
    /** Copper of the turns, m. */
    public static final double WIRE_RADIUS = 0.6e-3;

    /**
     * The loop's wire, in metres, from the {@code plus} post round every turn to the
     * {@code minus} post and back across to the first, for a frame on the block whose lower north-west corner is
     * (ox, oy, oz) and whose null is at {@code bearing} radians.
     */
    public static List<double[]> path(double[] plus, double[] minus, double ox, double oy, double oz, double bearing) {
        double cb = Math.cos(bearing), sb = Math.sin(bearing);
        double cx = ox + 0.5, cz = oz + 0.5;
        List<double[]> pts = new ArrayList<>();
        pts.add(plus.clone());
        // frame-local px: x across the loop, y up, z through it; world: x' along (cos b, 0, sin b),
        // z' along (-sin b, 0, cos b)
        double[][] local = localPath();
        for (double[] p : local) {
            double lx = (p[0] - 8) / 16, ly = p[1] / 16, lz = (p[2] - 8) / 16;
            pts.add(new double[] {cx + lx * cb - lz * sb, oy + ly, cz + lx * sb + lz * cb});
        }
        pts.add(minus.clone());
        // and home: the pair of wires from the posts to the board carry the current out and
        // back side by side, so their fields cancel but for the step between the posts
        pts.add(plus.clone());
        return pts;
    }

    /** The wire's path on the frame, px, frame-local (lead in, the spiral, lead out). */
    static double[][] localPath() {
        List<double[]> p = new ArrayList<>();
        double z = 8;
        p.add(new double[] {LEAD_IN, SPINDLE_FOOT, LEAD_Z});
        p.add(new double[] {LEAD_IN, TURNS[0][2], z});
        for (int t = 0; t < TURNS.length; t++) {
            double[] r = TURNS[t];
            double nextX0 = t + 1 < TURNS.length ? TURNS[t + 1][0] : LEAD_OUT;
            double nextY0 = t + 1 < TURNS.length ? TURNS[t + 1][2] : r[2];
            // round anticlockwise seen from the south: west along the bottom, up, east, down
            p.add(new double[] {r[0], r[2], z});
            p.add(new double[] {r[0], r[3], z});
            p.add(new double[] {r[1], r[3], z});
            p.add(new double[] {r[1], r[2], z});
            // back along the bottom to below the start, stepping in to the next turn
            p.add(new double[] {t + 1 < TURNS.length ? LEAD_IN : LEAD_OUT, r[2], z});
            if (t + 1 < TURNS.length) {
                p.add(new double[] {LEAD_IN, nextY0, z});
            }
        }
        p.add(new double[] {LEAD_OUT, TURNS[0][2], LEAD_Z});
        p.add(new double[] {LEAD_OUT, SPINDLE_FOOT, LEAD_Z});
        return p.toArray(new double[0][]);
    }
}
