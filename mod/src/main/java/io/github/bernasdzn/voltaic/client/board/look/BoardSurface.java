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
package io.github.bernasdzn.voltaic.client.board.look;

import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import java.util.List;
import java.util.function.Predicate;

/**
 * Paints the face of a circuit board: solder mask, traces standing up under it, tinned pads and
 * the shadows of what stands on it, as one small picture of {@value #SIZE} texels a side, a
 * quarter of a model pixel each. It reads like the drafting table's drawing: column 0 left, row 0
 * at the top, the light from the top left.
 *
 * <p>Knows nothing of the game, so that art/tools/board can draw boards without it.
 */
public final class BoardSurface {
    private BoardSurface() {}

    /** Texels along a side of the picture: four to a grid step. */
    public static final int SIZE = BoardDesign.WIDTH * 4;
    /** Model pixels along a side of the board. */
    public static final int WIDE = BoardDesign.WIDTH;

    // solder mask over bare laminate, from light to dark, and over copper
    private static final int MASK_LIGHT = 0x3B7258, MASK = 0x2F604B, MASK_DARK = 0x295643, MASK_DEEP = 0x1D3F35;
    private static final int TRACE_LIGHT = 0x7DB573, TRACE = 0x5A965E, TRACE_DARK = 0x417957;
    // a pad: solder in a ring of gilded copper
    private static final int SOLDER_LIGHT = 0xF0EFE2, SOLDER = 0xC9CCC6, RING_LIGHT = 0xD9AE62, RING = 0xA67A46, HOLE = 0x241F1E;
    private static final int CHAR = 0x1E1A1B, SOOT = 0x2E2927, EMBER = 0x6B3A28;

    /** Something standing on the board: where it does, in grid steps from the picture's top left corner, and how high it is. */
    public record Shade(double x0, double y0, double x1, double y1, double high) {}

    /**
     * The upper face, as {@code SIZE * SIZE} colours (0xAARRGGBB), row by row.
     *
     * @param melted which traces and leads have melted open
     */
    public static int[] top(BoardDesign d, Predicate<Part> melted, boolean burnt, List<Shade> shades) {
        int last = d.layers() - 1;
        int[] im = mask();
        if (last > 0) { // copper on the underside just shows through
            blend(im, copper(d, last, melted), TRACE, 0.2);
        }
        emboss(im, copper(d, 0, melted), TRACE_LIGHT, TRACE, TRACE_DARK, MASK_DEEP);
        pads(im, d);
        shade(im, shades);
        for (Part p : d.parts()) {
            if (melted.test(p) && (p.kind() != Kind.WIRE || p.layer() == 0 || p.layer() == last)) {
                int[][] t = p.terminals();
                scorch(im, 2 * (t[0][0] + t[t.length - 1][0]) + 2, 2 * (t[0][1] + t[t.length - 1][1]) + 2, 2.2);
            }
        }
        if (burnt) {
            scorch(im, 27, 35, 13);
            scorch(im, 42, 24, 7);
        }
        return im;
    }

    /** Bare board: blotches as large as the texels of the blocks round it, and a bevelled edge. */
    public static int[] mask() {
        int[] im = new int[SIZE * SIZE];
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int bx = x / 4, by = y / 4;
                int s = (bx * 7 + by * 11 + bx * by % 7 + by * by % 5) % 9;
                int c = s == 0 || s == 4 ? mix(MASK, MASK_LIGHT, 0.4) : s == 2 || s == 7 ? MASK_DARK : MASK;
                int near = Math.min(x, y), far = Math.min(SIZE - 1 - x, SIZE - 1 - y);
                if (far == 0) {
                    c = MASK_DEEP;
                } else if (near == 0) {
                    c = MASK_LIGHT;
                }
                im[y * SIZE + x] = 0xFF000000 | c;
            }
        }
        return im;
    }

    /** Where a layer has traces: two texels wide, their bends cut across the corner. */
    private static boolean[] copper(BoardDesign d, int layer, Predicate<Part> melted) {
        boolean[] on = new boolean[SIZE * SIZE];
        int[] arms = new int[BoardDesign.WIDTH * BoardDesign.HEIGHT]; // right 1, down 2, left 4, up 8
        for (Part p : d.parts()) {
            if (p.kind() != Kind.WIRE || p.layer() != layer || melted.test(p)) {
                continue;
            }
            int[][] t = p.terminals();
            int x0 = Math.min(t[0][0], t[1][0]), x1 = Math.max(t[0][0], t[1][0]);
            int y0 = Math.min(t[0][1], t[1][1]), y1 = Math.max(t[0][1], t[1][1]);
            for (int y = 4 * y0 + 1; y <= 4 * y1 + 2; y++) {
                for (int x = 4 * x0 + 1; x <= 4 * x1 + 2; x++) {
                    set(on, x, y);
                }
            }
            arm(arms, x0, y0, x1 > x0 ? 1 : 2);
            arm(arms, x1, y1, x1 > x0 ? 4 : 8);
        }
        boolean[] pads = padPoints(d);
        for (int i = 0; i < arms.length; i++) {
            int x = 4 * (i % BoardDesign.WIDTH), y = 4 * (i / BoardDesign.WIDTH);
            if (!pads[i]) {
                switch (arms[i]) { // a bend: off with its outer corner, a fillet on the inner one
                    case 1 | 2 -> bend(on, x + 1, y + 1, x + 3, y + 3);
                    case 2 | 4 -> bend(on, x + 2, y + 1, x, y + 3);
                    case 4 | 8 -> bend(on, x + 2, y + 2, x, y);
                    case 8 | 1 -> bend(on, x + 1, y + 2, x + 3, y);
                    default -> {}
                }
            }
        }
        return on;
    }

    private static void arm(int[] arms, int x, int y, int side) {
        int i = y * BoardDesign.WIDTH + x;
        if (x >= 0 && y >= 0 && x < BoardDesign.WIDTH && y < BoardDesign.HEIGHT) {
            arms[i] |= side;
        }
    }

    private static void bend(boolean[] on, int outX, int outY, int inX, int inY) {
        on[outY * SIZE + outX] = false;
        set(on, inX, inY);
    }

    private static void set(boolean[] on, int x, int y) {
        if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) {
            on[y * SIZE + x] = true;
        }
    }

    private static boolean on(boolean[] on, int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE && on[y * SIZE + x];
    }

    /** Lays copper on: lit along its upper left edges, dark along the lower right ones, a shadow beyond them. */
    private static void emboss(int[] im, boolean[] on, int light, int plain, int dark, int shadow) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (on(on, x, y)) {
                    boolean lit = !on(on, x - 1, y) || !on(on, x, y - 1), low = !on(on, x + 1, y) || !on(on, x, y + 1);
                    im[y * SIZE + x] = 0xFF000000 | (lit && low ? plain : lit ? light : low ? dark : plain);
                } else if (on(on, x, y - 1) || on(on, x - 1, y)) {
                    im[y * SIZE + x] = 0xFF000000 | mix(im[y * SIZE + x], shadow, 0.6);
                }
            }
        }
    }

    private static void blend(int[] im, boolean[] on, int colour, double f) {
        for (int i = 0; i < im.length; i++) {
            if (on[i]) {
                im[i] = 0xFF000000 | mix(im[i], colour, f);
            }
        }
    }

    /** The grid points with a lead, a pin or a plated hole through them. */
    private static boolean[] padPoints(BoardDesign d) {
        boolean[] at = new boolean[BoardDesign.WIDTH * BoardDesign.HEIGHT];
        for (Part p : d.parts()) {
            if (p.kind() != Kind.WIRE) {
                for (int[] t : p.terminals()) {
                    mark(at, t[0], t[1]);
                }
            }
        }
        for (Pin p : d.pins()) {
            mark(at, p.x(), p.y());
        }
        return at;
    }

    private static void mark(boolean[] at, int x, int y) {
        if (x >= 0 && y >= 0 && x < BoardDesign.WIDTH && y < BoardDesign.HEIGHT) {
            at[y * BoardDesign.WIDTH + x] = true;
        }
    }

    private static void pads(int[] im, BoardDesign d) {
        boolean[] at = padPoints(d);
        int w = BoardDesign.WIDTH;
        for (int i = 0; i < at.length; i++) {
            if (!at[i]) {
                continue;
            }
            int gx = i % w, gy = i / w, x = 4 * gx, y = 4 * gy;
            // a ring round the solder, open towards the pad next door
            boolean left = gx > 0 && at[i - 1], right = gx < w - 1 && at[i + 1];
            boolean up = gy > 0 && at[i - w], down = gy < BoardDesign.HEIGHT - 1 && at[i + w];
            for (int k = 1; k <= 2; k++) {
                if (!up) {
                    im[y * SIZE + x + k] = 0xFF000000 | RING_LIGHT;
                }
                if (!left) {
                    im[(y + k) * SIZE + x] = 0xFF000000 | RING_LIGHT;
                }
                if (!down) {
                    im[(y + 3) * SIZE + x + k] = 0xFF000000 | RING;
                }
                if (!right) {
                    im[(y + k) * SIZE + x + 3] = 0xFF000000 | RING;
                }
            }
            im[(y + 1) * SIZE + x + 1] = 0xFF000000 | SOLDER_LIGHT;
            im[(y + 1) * SIZE + x + 2] = im[(y + 2) * SIZE + x + 1] = 0xFF000000 | SOLDER;
            im[(y + 2) * SIZE + x + 2] = 0xFF000000 | mix(SOLDER, RING, 0.4);
        }
        for (Part p : d.parts()) { // a plated hole shows its hole
            if ((p.kind() == Kind.VIA || p.kind() == Kind.TIE) && p.x() >= 0 && p.y() >= 0 && p.x() < w && p.y() < BoardDesign.HEIGHT) {
                int x = 4 * p.x() + 1, y = 4 * p.y() + 1;
                im[y * SIZE + x] = im[y * SIZE + x + 1] = im[(y + 1) * SIZE + x] = 0xFF000000 | HOLE;
                im[(y + 1) * SIZE + x + 1] = 0xFF000000 | mix(HOLE, RING, 0.45);
            }
        }
    }

    /** Dark under what stands on the board and to the lower right of it, further the higher it is. */
    private static void shade(int[] im, List<Shade> shades) {
        float[] dark = new float[im.length];
        for (Shade s : shades) {
            int x0 = (int) Math.round(s.x0 * 4), y0 = (int) Math.round(s.y0 * 4);
            int x1 = (int) Math.round(s.x1 * 4) - 1, y1 = (int) Math.round(s.y1 * 4) - 1;
            int far = (int) Math.max(1, Math.min(3, Math.round(s.high)));
            for (int k = 0; k <= far; k++) {
                float f = k == 0 ? 0.5f : 0.42f - 0.09f * (k - 1);
                for (int y = Math.max(0, y0 + k); y <= Math.min(SIZE - 1, y1 + k); y++) {
                    for (int x = Math.max(0, x0 + k); x <= Math.min(SIZE - 1, x1 + k); x++) {
                        dark[y * SIZE + x] = Math.max(dark[y * SIZE + x], f);
                    }
                }
            }
        }
        for (int i = 0; i < im.length; i++) {
            if (dark[i] > 0) {
                im[i] = 0xFF000000 | mix(im[i], 0x10201F, dark[i]);
            }
        }
    }

    /** A burnt patch round texel (cx, cy), ragged at its edge. */
    private static void scorch(int[] im, int cx, int cy, double r) {
        int reach = (int) Math.ceil(r * 1.4);
        for (int y = Math.max(0, cy - reach); y <= Math.min(SIZE - 1, cy + reach); y++) {
            for (int x = Math.max(0, cx - reach); x <= Math.min(SIZE - 1, cx + reach); x++) {
                double ragged = ((x * 13 + y * 7 + x * y % 11) % 7 - 3) * 0.06 * r;
                double at = (Math.hypot(x + 0.5 - cx, y + 0.5 - cy) + ragged) / r;
                if (at < 0.45) {
                    im[y * SIZE + x] = 0xFF000000 | CHAR;
                } else if (at < 0.8) {
                    im[y * SIZE + x] = 0xFF000000 | mix(im[y * SIZE + x], SOOT, 0.88);
                } else if (at < 1.05) {
                    im[y * SIZE + x] = 0xFF000000 | mix(im[y * SIZE + x], EMBER, 0.55);
                } else if (at < 1.35) {
                    im[y * SIZE + x] = 0xFF000000 | mix(im[y * SIZE + x], SOOT, 0.35);
                }
            }
        }
    }

    static int mix(int a, int b, double f) {
        int r = 0;
        for (int s = 0; s <= 16; s += 8) {
            int p = a >> s & 255, q = b >> s & 255;
            r |= (int) Math.round(p + (q - p) * f) << s;
        }
        return r;
    }
}
