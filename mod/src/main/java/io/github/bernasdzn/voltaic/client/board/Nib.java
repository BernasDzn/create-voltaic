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
package io.github.bernasdzn.voltaic.client.board;

import net.minecraft.client.gui.GuiGraphics;

/**
 * The pen that draws a board on paper. It is given places in the sheet's own pixels, a whole
 * number being the middle of one, and draws in halves of them, so that a bend, a pad and a
 * slanting line come out round and even. Widths are in those halves, and even ones lie
 * squarely on their middle.
 */
final class Nib {
    private Nib() {}

    /** A box in half pixels. */
    private static void box(GuiGraphics g, int x0, int y0, int x1, int y1, int colour) {
        g.fill(x0, y0, x1, y1, colour);
    }

    private static void fine(GuiGraphics g, Runnable draw) {
        g.pose().pushPose();
        g.pose().scale(0.5f, 0.5f, 1);
        draw.run();
        g.pose().popPose();
    }

    /** A straight run of copper from the middle of one point to the middle of another, {@code w} wide, its ends cut square. */
    static void strip(GuiGraphics g, int ax, int ay, int bx, int by, int w, int colour) {
        strip(g, ax, ay, bx, by, w, 0, colour);
    }

    /** The same, moved {@code off} halves down and to the right. */
    static void strip(GuiGraphics g, int ax, int ay, int bx, int by, int w, int off, int colour) {
        int x0 = 2 * Math.min(ax, bx) + 1 + off, y0 = 2 * Math.min(ay, by) + 1 + off;
        int x1 = 2 * Math.max(ax, bx) + 1 + off, y1 = 2 * Math.max(ay, by) + 1 + off;
        int h = w / 2;
        fine(g, () -> {
            if (ay == by) {
                box(g, x0, y0 - h, x1, y0 + h, colour);
            } else {
                box(g, x0 - h, y0, x0 + h, y1, colour);
            }
        });
    }

    static void disc(GuiGraphics g, double x, double y, int d, int colour) {
        disc(g, x, y, d, 0, colour);
    }

    /** A filled circle {@code d} halves across. */
    static void disc(GuiGraphics g, double x, double y, int d, int off, int colour) {
        fine(g, () -> rows(g, 2 * x + 1 + off, 2 * y + 1 + off, d / 2.0, 0, colour));
    }

    /** A circle of radius {@code r} pixels drawn with a pen {@code pen} halves wide. */
    static void circle(GuiGraphics g, double x, double y, double r, int pen, int colour) {
        fine(g, () -> rows(g, 2 * x + 1, 2 * y + 1, 2 * r + pen / 2.0, 2 * r - pen / 2.0, colour));
    }

    /** The rows of a disc of radius {@code r} with a hole of radius {@code in}; equal rows go down as one box. */
    private static void rows(GuiGraphics g, double cx, double cy, double r, double in, int colour) {
        int from = (int) Math.round(cy - r), to = (int) Math.round(cy + r), start = from;
        int[] last = null;
        for (int j = from; j <= to; j++) {
            int[] now = null;
            if (j < to) {
                double dy = j + 0.5 - cy, half = Math.sqrt(Math.max(0, r * r - dy * dy));
                double hole = in > Math.abs(dy) ? Math.sqrt(in * in - dy * dy) : 0;
                now = new int[] {(int) Math.round(cx - half), (int) Math.round(cx + half), (int) Math.round(cx - hole), (int) Math.round(cx + hole)};
            }
            if (last != null && !java.util.Arrays.equals(last, now)) {
                if (last[2] < last[3]) {
                    box(g, last[0], start, last[2], j, colour);
                    box(g, last[3], start, last[1], j, colour);
                } else {
                    box(g, last[0], start, last[1], j, colour);
                }
                start = j;
            }
            last = now;
        }
    }

    /** A pen stroke between the middles of two pixels, both of them covered. */
    static void line(GuiGraphics g, double ax, double ay, double bx, double by, int w, int colour) {
        double h = w / 2.0, dx = bx - ax, dy = by - ay, l = Math.hypot(dx, dy);
        double x0 = 2 * ax + 1, y0 = 2 * ay + 1, x1 = 2 * bx + 1, y1 = 2 * by + 1;
        if (Math.abs(dx) < 1e-6 || Math.abs(dy) < 1e-6) {
            fine(g, () -> box(g, (int) Math.round(Math.min(x0, x1) - h), (int) Math.round(Math.min(y0, y1) - h),
                (int) Math.round(Math.max(x0, x1) + h), (int) Math.round(Math.max(y0, y1) + h), colour));
            return;
        }
        double ex = dx / l * h, ey = dy / l * h; // half the width, along the stroke
        polygon(g, colour, x0 - ex - ey, y0 - ey + ex, x1 + ex - ey, y1 + ey + ex, x1 + ex + ey, y1 + ey - ex, x0 - ex + ey, y0 - ey - ex);
    }

    /** An arrow's head with its point at (x, y), coming from the direction of (fromX, fromY). */
    static void head(GuiGraphics g, double x, double y, double fromX, double fromY, double length, int colour) {
        double dx = x - fromX, dy = y - fromY, l = Math.max(1e-6, Math.hypot(dx, dy)), ux = dx / l * 2, uy = dy / l * 2;
        double px = 2 * x + 1 + ux * 0.5, py = 2 * y + 1 + uy * 0.5, bx = px - ux * (length + 0.5), by = py - uy * (length + 0.5), half = length * 0.62;
        polygon(g, colour, px, py, bx - uy * half, by + ux * half, bx + uy * half, by - ux * half);
    }

    /** A filled shape of straight sides, bulging outwards everywhere, its corners in halves. */
    private static void polygon(GuiGraphics g, int colour, double... p) {
        double top = Double.MAX_VALUE, bottom = -Double.MAX_VALUE;
        for (int i = 1; i < p.length; i += 2) {
            top = Math.min(top, p[i]);
            bottom = Math.max(bottom, p[i]);
        }
        int from = (int) Math.floor(top), to = (int) Math.ceil(bottom);
        fine(g, () -> {
            for (int j = from; j < to; j++) {
                double y = j + 0.5, lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
                for (int i = 0; i < p.length; i += 2) {
                    int n = (i + 2) % p.length;
                    double y0 = p[i + 1], y1 = p[n + 1];
                    if (y0 <= y != y1 <= y) {
                        double x = p[i] + (p[n] - p[i]) * (y - y0) / (y1 - y0);
                        lo = Math.min(lo, x);
                        hi = Math.max(hi, x);
                    }
                }
                int a = (int) Math.round(lo), b = (int) Math.round(hi);
                if (lo <= hi) {
                    box(g, a, j, Math.max(a + 1, b), j + 1, colour);
                }
            }
        });
    }

    /** A filled shape of straight sides that bulges outwards along the rows, its corners at the middles of pixels. */
    static void shape(GuiGraphics g, int colour, double... p) {
        double[] halves = new double[p.length];
        for (int i = 0; i < p.length; i++) {
            halves[i] = 2 * p[i] + 1;
        }
        polygon(g, colour, halves);
    }

    /** A box in the sheet's pixels with its corners taken off, {@code hx} and {@code hy} each way from its middle one, less {@code in} halves all round. */
    static void plate(GuiGraphics g, int x, int y, int hx, int hy, int in, int colour) {
        fine(g, () -> {
            int x0 = 2 * (x - hx) + in, y0 = 2 * (y - hy) + in, x1 = 2 * (x + hx + 1) - in, y1 = 2 * (y + hy + 1) - in;
            box(g, x0 + 1, y0, x1 - 1, y0 + 1, colour);
            box(g, x0, y0 + 1, x1, y1 - 1, colour);
            box(g, x0 + 1, y1 - 1, x1 - 1, y1, colour);
        });
    }

    /** The fillet inside a bend: two copper runs {@code w} wide leave the point (x, y) towards {@code sx} and {@code sy}. */
    static void fillet(GuiGraphics g, int x, int y, int sx, int sy, int w, int off, int colour) {
        int cx = 2 * x + 1 + off, cy = 2 * y + 1 + off, h = w / 2;
        fine(g, () -> {
            for (int i = 0; i < 2; i++) {
                int x0 = sx > 0 ? cx + h : cx - h - (2 - i), y0 = sy > 0 ? cy + h + i : cy - h - i - 1;
                box(g, x0, y0, x0 + 2 - i, y0 + 1, colour);
            }
        });
    }
}
