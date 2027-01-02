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

import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.util.Units;
import net.minecraft.network.chat.Component;
import java.util.function.IntBinaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;

/**
 * Schematic symbols on the drafting table for part kinds the screen doesn't draw itself.
 * {@link #draw} goes first for every part and returns false for kinds it leaves to the
 * screen; a kind nobody draws shows through {@link #drawGeneric} as a labelled body with a
 * lead to each terminal, so a new kind is always visible and clickable.
 *
 * <p>Grid point (i, j) is at screen (x0 + cell / 2 + i * cell, y0 + cell / 2 + j * cell).
 */
public final class PartSymbols {
    private PartSymbols() {}

    private static final int LEAD = 0xFFD9A67C;
    private static final int BODY = 0xFF3A4A58;
    private static final int EDGE = 0xFFE8DCC0;

    /**
     * Draws part {@code p} (part {@code index} of the design) if this class has a symbol for
     * its kind. {@code live} is the running preview or null; {@code pointColor} gives a grid
     * point's net colour. Returns whether it drew the part.
     */
    public static boolean draw(GuiGraphics g, Part p, int index, @Nullable Board live, int x0, int y0, int cell,
                               IntBinaryOperator pointColor, double animTime) {
        Kind k = p.kind();
        if (k.ordinal() < Kind.LED.ordinal()) {
            return false;
        }
        Sym s = new Sym(g, p, x0, y0, cell, pointColor);
        float a = live == null ? 0 : live.lastIndicator(index, 0);
        float b = live == null ? 0 : live.lastIndicator(index, 1);
        boolean failed = live != null && live.partFailed(index);
        switch (k) {
            case LED -> {
                int col = LED_COLOURS[(int) Math.max(0, Math.min(4, Math.round(p.value()) - 1))];
                s.leads(3);
                s.diode(col);
                int[] m = s.mid();
                s.light(m[0], m[1], false, col);
                if (failed) {
                    s.cross(m[0], m[1], BAD);
                } else if (a > 0.02) {
                    s.glow(m[0], m[1], 5, col, a);
                }
            }
            case NPN, PNP -> s.bipolar(k == Kind.NPN);
            case VFET -> s.vfet();
            case TRIODE, PENTODE, THYRATRON -> {
                s.tube(k);
                int[] c = s.at(p.x(), p.y());
                if (failed) {
                    s.cross(c[0], c[1], BAD);
                } else {
                    if (a > 0.05) {
                        s.glow(c[0], c[1] + s.cell / 3, 2, HEAT, Math.min(1, a));
                    }
                    if (b > 0.05) {
                        s.glow(c[0], c[1], s.cell - 2, k == Kind.THYRATRON ? VIOLET : HEAT, 0.5 * Math.min(1, b));
                    }
                }
            }
            case NEON, REGULATOR -> {
                s.leads(4);
                int[] m = s.mid();
                s.ring(m[0], m[1], 4, GLASS);
                for (int e = -1; e <= 1; e += 2) {
                    double ex = m[0] + 1.5 * e * s.vx, ey = m[1] + 1.5 * e * s.vy;
                    Nib.line(g, ex - 2 * Math.abs(s.vy), ey - 2 * Math.abs(s.vx), ex + 2 * Math.abs(s.vy), ey + 2 * Math.abs(s.vx), 2, EDGE);
                }
                int glow = k == Kind.NEON ? NEON : VIOLET;
                if (failed) {
                    s.cross(m[0], m[1], BAD);
                } else {
                    if (a > 0.01) {
                        s.glow(m[0] + s.vx * 2, m[1] + s.vy * 2, 2, glow, Math.min(1, a));
                    }
                    if (b > 0.01) {
                        s.glow(m[0] - s.vx * 2, m[1] - s.vy * 2, 2, glow, Math.min(1, b));
                    }
                }
            }
            case BUZZER -> {
                // a sounder: a round body, sound arcs when it buzzes
                s.leads(5);
                int[] m = s.mid();
                s.ring(m[0], m[1], 5, EDGE);
                s.dot(m[0], m[1], failed ? BAD : EDGE);
                if (failed) {
                    s.cross(m[0], m[1], BAD);
                } else if (a > 0.02) {
                    int al = (int) Math.round(255 * Math.min(1, 0.3 + a)) << 24;
                    int phase = (int) (System.currentTimeMillis() / 90 % 3);
                    for (int r = 0; r < 2; r++) {
                        int d = 7 + 2 * ((r + phase) % 3);
                        s.line(m[0] + s.vy * d - s.vx * 2, m[1] - s.vx * d - s.vy * 2, m[0] + s.vy * d + s.vx * 2,
                            m[1] - s.vx * d + s.vy * 2, al | WARM & 0xFFFFFF);
                    }
                }
            }
            case BARRETTER, BULB -> {
                s.leads(5);
                int[] m = s.mid();
                s.ring(m[0], m[1], 5, GLASS);
                // the filament: a loop across the bulb
                s.line(m[0] - s.vx * 3, m[1] - s.vy * 3, m[0] + s.vx * 3, m[1] + s.vy * 3, k == Kind.BULB ? EDGE : HEAT);
                if (failed) {
                    s.cross(m[0], m[1], BAD);
                } else if (a > 0.02) {
                    s.glow(m[0], m[1], 4, k == Kind.BULB ? WARM : HEAT, Math.min(1, a));
                }
            }
            case VARISTOR -> {
                s.leads(4);
                int[] m = s.mid();
                s.box(m[0], m[1], 4, 2, failed ? BAD : MOV);
                s.line(m[0] - 4 * s.vx - 2 * s.vy, m[1] - 4 * s.vy + 2 * s.vx, m[0] + 4 * s.vx + 2 * s.vy,
                    m[1] + 4 * s.vy - 2 * s.vx, EDGE);
            }
            case FUSE -> {
                s.leads(6);
                int[] m = s.mid();
                s.outline(m[0], m[1], 6, 2, GLASS);
                if (failed) {
                    s.line(m[0] - 6 * s.vx, m[1] - 6 * s.vy, m[0] - 2 * s.vx, m[1] - 2 * s.vy, EDGE);
                    s.line(m[0] + 2 * s.vx, m[1] + 2 * s.vy, m[0] + 6 * s.vx, m[1] + 6 * s.vy, EDGE);
                    s.dot(m[0], m[1], BAD);
                } else {
                    s.line(m[0] - 6 * s.vx, m[1] - 6 * s.vy, m[0] + 6 * s.vx, m[1] + 6 * s.vy, EDGE);
                }
            }
            case RELAY, RELAY_DPDT -> s.relay(k == Kind.RELAY ? 1 : 2, a > 0.5, failed);
            case REDSTONE_RELAY -> s.reed(live != null && live.redstone());
            case VOLTMETER, AMMETER -> {
                s.leads(5);
                int[] m = s.mid();
                s.ring(m[0], m[1], 6, EDGE);
                Nib.disc(g, m[0], m[1], 24, DIAL);
                double angle = Math.toRadians(-50 + 100 * Math.max(-0.05, Math.min(1.08, a)));
                int nx = (int) Math.round(Math.sin(angle) * 5), ny = (int) Math.round(-Math.cos(angle) * 5);
                s.line(m[0], m[1] + 3, m[0] + nx, m[1] + 3 + ny, failed ? BAD : NEEDLE);
                s.text(k == Kind.VOLTMETER ? "V" : "A", m[0], m[1] - 1, NEEDLE);
            }
            case DISPLAY -> {
                int[][] t = p.terminals();
                int[] c = s.at(p.x(), p.y());
                for (int[] pt : t) {
                    int[] q = s.at(pt[0], pt[1]);
                    s.line(q[0], q[1], (q[0] + c[0]) / 2, (q[1] + c[1]) / 2, pointColor.applyAsInt(pt[0], pt[1]));
                }
                int half = cell * 2 / 3;
                g.fill(c[0] - half, c[1] - half, c[0] + half + 1, c[1] + half + 1, EDGE);
                g.fill(c[0] - half + 1, c[1] - half + 1, c[0] + half, c[1] + half, BODY);
                g.fill(c[0] - 3, c[1] - 4, c[0] + 4, c[1] + 5, failed ? BAD : DIAL);
                int digit = live == null ? 0 : Math.floorMod(Math.round(a), 10);
                s.text(String.valueOf(digit), c[0], c[1], NEEDLE);
            }
            case VARCAP -> {
                // two plates with the arrow of a variable part through them
                s.leads(2);
                int[] m = s.mid();
                for (int e = -1; e <= 1; e += 2) {
                    int px = m[0] + e * s.vx * 2, py = m[1] + e * s.vy * 2;
                    s.line(px - s.vy * 4, py - s.vx * 4, px + s.vy * 4, py + s.vx * 4, EDGE);
                }
                s.line(m[0] - 5 * s.vx + 5 * s.vy, m[1] - 5 * s.vy + 5 * s.vx, m[0] + 5 * s.vx - 5 * s.vy,
                    m[1] + 5 * s.vy - 5 * s.vx, COIL);
                s.dot(m[0] + 5 * s.vx - 5 * s.vy, m[1] + 5 * s.vy - 5 * s.vx, COIL);
            }
            case COIL -> {
                s.leads(7);
                int[] m = s.mid();
                for (int q = -1; q <= 1; q++) {
                    s.ring(m[0] + q * 4 * s.vx, m[1] + q * 4 * s.vy, 2, COIL);
                }
                // the slider
                s.line(m[0] - 6 * s.vx - 4 * s.vy, m[1] - 6 * s.vy - 4 * s.vx, m[0] + 6 * s.vx - 4 * s.vy,
                    m[1] + 6 * s.vy - 4 * s.vx, EDGE);
            }
            case COUPLER -> {
                int[][] t = p.terminals();
                for (int c = 0; c < 2; c++) {
                    int[] e0 = s.at(t[2 * c][0], t[2 * c][1]), e1 = s.at(t[2 * c + 1][0], t[2 * c + 1][1]);
                    int mx = (e0[0] + e1[0]) / 2, my = (e0[1] + e1[1]) / 2;
                    s.line(e0[0], e0[1], mx - 6 * s.vx, my - 6 * s.vy, pointColor.applyAsInt(t[2 * c][0], t[2 * c][1]));
                    s.line(mx + 6 * s.vx, my + 6 * s.vy, e1[0], e1[1], pointColor.applyAsInt(t[2 * c + 1][0], t[2 * c + 1][1]));
                    for (int q = -1; q <= 1; q++) {
                        s.ring(mx + q * 4 * s.vx, my + q * 4 * s.vy, 2, COIL);
                    }
                }
                int[] c0 = s.at(t[0][0], t[0][1]), c3 = s.at(t[3][0], t[3][1]);
                int cx = (c0[0] + c3[0]) / 2, cy = (c0[1] + c3[1]) / 2;
                s.line(cx - 4, cy + 3, cx + 4, cy - 3, EDGE);
                s.dot(cx + 4, cy - 3, EDGE);
            }
            case CRYSTAL -> {
                s.leads(3);
                s.diode(GLASS);
                int[] m = s.mid();
                s.line(m[0] - s.vy * 6 - s.vx * 3, m[1] - s.vx * 6 - s.vy * 3, m[0] - s.vy * 2, m[1] - s.vx * 2, EDGE);
            }
            case HEADPHONES, SPEAKER -> {
                s.leads(5);
                int[] m = s.mid();
                if (k == Kind.HEADPHONES) {
                    s.ring(m[0] - 3 * s.vx, m[1] - 3 * s.vy, 2, EDGE);
                    s.ring(m[0] + 3 * s.vx, m[1] + 3 * s.vy, 2, EDGE);
                    s.line(m[0] - 3 * s.vx - 3 * s.vy, m[1] - 3 * s.vy - 3 * s.vx, m[0] + 3 * s.vx - 3 * s.vy,
                        m[1] + 3 * s.vy - 3 * s.vx, EDGE);
                } else {
                    s.line(m[0] - 5 * s.vx, m[1] - 5 * s.vy, m[0] + 5 * s.vx, m[1] + 5 * s.vy, EDGE);
                    s.box(m[0], m[1], 2, 2, EDGE);
                    s.line(m[0] - 2 * s.vx - 3 * s.vy, m[1] - 2 * s.vy - 3 * s.vx, m[0] - 4 * s.vx - 6 * s.vy,
                        m[1] - 4 * s.vy - 6 * s.vx, EDGE);
                    s.line(m[0] + 2 * s.vx - 3 * s.vy, m[1] + 2 * s.vy - 3 * s.vx, m[0] + 4 * s.vx - 6 * s.vy,
                        m[1] + 4 * s.vy - 6 * s.vx, EDGE);
                }
                if (failed) {
                    s.cross(m[0], m[1], BAD);
                } else if (a > 0.02) {
                    int al = (int) Math.round(255 * Math.min(1, 0.3 + a)) << 24;
                    int phase = (int) (System.currentTimeMillis() / 90 % 3);
                    for (int r = 0; r < 2; r++) {
                        int d = 8 + 2 * ((r + phase) % 3);
                        s.line(m[0] - s.vy * d - s.vx * 2, m[1] - s.vx * d - s.vy * 2, m[0] - s.vy * d + s.vx * 2,
                            m[1] - s.vx * d + s.vy * 2, al | WARM & 0xFFFFFF);
                    }
                }
            }
            case RF_AMMETER -> {
                s.leads(5);
                int[] m = s.mid();
                s.ring(m[0], m[1], 6, EDGE);
                Nib.disc(g, m[0], m[1], 24, DIAL);
                double angle = Math.toRadians(-50 + 100 * Math.max(-0.05, Math.min(1.08, a)));
                int nx = (int) Math.round(Math.sin(angle) * 5), ny = (int) Math.round(-Math.cos(angle) * 5);
                s.line(m[0], m[1] + 3, m[0] + nx, m[1] + 3 + ny, failed ? BAD : NEEDLE);
                s.text("RF", m[0], m[1] - 1, BAD);
            }
            case KEY -> {
                boolean closed = live != null && live.control(index) >= 0.5;
                s.leads(3);
                int[] m = s.mid();
                s.blade(closed);
                int kx = m[0] + 3 * s.vx + (closed ? 0 : -3 * s.vy), ky = m[1] + 3 * s.vy + (closed ? 0 : -3 * s.vx);
                s.dot(kx - 2 * s.vy, ky - 2 * s.vx, OCHRE);
            }
            case SPARK_GAP -> {
                s.leads(3);
                int[] m = s.mid();
                s.dot(m[0] - 2 * s.vx, m[1] - 2 * s.vy, EDGE);
                s.dot(m[0] + 2 * s.vx, m[1] + 2 * s.vy, EDGE);
                if (a > 0.02) {
                    s.glow(m[0], m[1], 2, VIOLET, Math.min(1, a));
                }
            }
            case THERMISTOR, PHOTOCELL -> {
                // a resistor box; a slash for temperature, two arrows of light coming in
                s.leads(4);
                int[] m = s.mid();
                s.outline(m[0], m[1], 4, 2, failed ? BAD : EDGE);
                if (k == Kind.THERMISTOR) {
                    s.line(m[0] - 5 * s.vx - 4 * s.vy, m[1] - 5 * s.vy + 4 * s.vx, m[0] + 5 * s.vx + 4 * s.vy,
                        m[1] + 5 * s.vy - 4 * s.vx, HEAT);
                    s.line(m[0] + 5 * s.vx + 4 * s.vy, m[1] + 5 * s.vy - 4 * s.vx, m[0] + 5 * s.vx + 4 * s.vy - s.vx * 3,
                        m[1] + 5 * s.vy - 4 * s.vx - s.vy * 3, HEAT);
                } else {
                    s.light(m[0], m[1], true, WARM);
                }
            }
            case PHOTODIODE -> {
                s.leads(3);
                s.diode(failed ? BAD : EDGE);
                s.light(s.mid()[0], s.mid()[1], true, WARM);
            }
            case MICROPHONE -> {
                // a capsule: a circle with the diaphragm bar across its middle
                s.leads(5);
                int[] m = s.mid();
                s.ring(m[0], m[1], 5, EDGE);
                s.line(m[0] - s.vy * 3 - s.vx, m[1] + s.vx * 3 - s.vy, m[0] + s.vy * 3 - s.vx, m[1] - s.vx * 3 - s.vy, EDGE);
                s.line(m[0] - s.vy * 3 + s.vx, m[1] + s.vx * 3 + s.vy, m[0] + s.vy * 3 + s.vx, m[1] - s.vx * 3 + s.vy, EDGE);
                if (a > 0.02) {
                    s.glow(m[0], m[1], 2, WARM, Math.min(1, a * 20));
                }
            }
            case SEARCH_COIL -> {
                // four loops in a row
                s.leads(7);
                int[] m = s.mid();
                for (int e = -3; e <= 3; e += 2) {
                    int cx2 = m[0] + e * s.vx * 2, cy2 = m[1] + e * s.vy * 2;
                    s.ring(cx2, cy2, 3, failed ? BAD : COIL);
                }
            }
            case ELECTROLYTIC -> {
                // a straight plate marked + and a curved one
                s.leads(2);
                int[] m = s.mid();
                int ax = Math.abs(s.vy), ay = Math.abs(s.vx);
                s.line(m[0] - 2 * s.vx - 4 * ax, m[1] - 2 * s.vy - 4 * ay, m[0] - 2 * s.vx + 4 * ax, m[1] - 2 * s.vy + 4 * ay,
                    failed ? BAD : EDGE);
                s.line(m[0] + s.vx - 2 * ax, m[1] + s.vy - 2 * ay, m[0] + s.vx + 2 * ax, m[1] + s.vy + 2 * ay,
                    failed ? BAD : EDGE);
                for (int e = -1; e <= 1; e += 2) {
                    s.line(m[0] + 2 * s.vx + 3 * e * ax, m[1] + 2 * s.vy + 3 * e * ay, m[0] + 2 * s.vx + 4 * e * ax,
                        m[1] + 2 * s.vy + 4 * e * ay, failed ? BAD : EDGE);
                }
                int px = m[0] - 4 * s.vx - 4 * ax, py = m[1] - 4 * s.vy - 4 * ay;
                s.line(px - 1, py, px + 1, py, 0xFFE06050);
                s.line(px, py - 1, px, py + 1, 0xFFE06050);
            }
            case RESISTOR_NETWORK -> {
                // one body along the row, its common lead marked, a little resistor over each of the others
                int[][] t = p.terminals();
                int[] m = s.middle();
                s.outline(m[0], m[1], cell * 4 + 4, 4, failed ? BAD : EDGE);
                for (int i = 0; i + 1 < t.length; i++) {
                    int[] q = s.at(t[i][0], t[i][1]), r = s.at(t[i + 1][0], t[i + 1][1]);
                    s.outline((q[0] + r[0]) / 2, (q[1] + r[1]) / 2, 3, 1, OCHRE);
                }
            }
            case FERRITE -> {
                s.leads(3);
                int[] m = s.mid();
                s.box(m[0], m[1], 3, 2, failed ? BAD : 0xFF70747C);
                s.outline(m[0], m[1], 3, 2, EDGE);
            }
            case TRANSFORMER -> {
                // two windings either side of an iron core, a dot at the start of each
                int[][] t = p.terminals();
                int[] m = s.middle();
                for (int w = 0; w < 2; w++) {
                    int[] e0 = s.at(t[2 * w][0], t[2 * w][1]), e1 = s.at(t[2 * w + 1][0], t[2 * w + 1][1]);
                    int side = w == 0 ? -1 : 1;
                    int wx = m[0] + side * s.vx * 6, wy = m[1] + side * s.vy * 6;
                    int tx = Integer.signum(e1[0] - e0[0]), ty = Integer.signum(e1[1] - e0[1]);
                    s.line(e0[0], e0[1], wx - tx * 9, wy - ty * 9, pointColor.applyAsInt(t[2 * w][0], t[2 * w][1]));
                    s.line(e1[0], e1[1], wx + tx * 9, wy + ty * 9, pointColor.applyAsInt(t[2 * w + 1][0], t[2 * w + 1][1]));
                    for (int q = -1; q <= 1; q++) {
                        s.ring(wx + tx * q * 6, wy + ty * q * 6, 3, failed ? BAD : COIL);
                    }
                    s.dot(wx - tx * 9 + side * s.vx * 4, wy - ty * 9 + side * s.vy * 4, EDGE);
                    s.line(m[0] + side * s.vx - tx * 9, m[1] + side * s.vy - ty * 9, m[0] + side * s.vx + tx * 9,
                        m[1] + side * s.vy + ty * 9, EDGE);
                }
            }
            case QUARTZ -> {
                // the crystal between its two plates
                s.leads(4);
                int[] m = s.mid();
                for (int e = -1; e <= 1; e += 2) {
                    int px = m[0] + e * s.vx * 4, py = m[1] + e * s.vy * 4;
                    s.line(px - s.vy * 4, py - s.vx * 4, px + s.vy * 4, py + s.vx * 4, EDGE);
                }
                s.outline(m[0], m[1], 2, 5, failed ? BAD : GLASS);
            }
            case SCHOTTKY -> {
                // a diode whose bar is bent into an S
                s.leads(3);
                s.diode(failed ? BAD : 0xFF7CA0D0);
                int[] m = s.mid();
                int ax = Math.abs(s.vy), ay = Math.abs(s.vx);
                int bx = m[0] + 2 * s.vx, by = m[1] + 2 * s.vy;
                s.line(bx - 3 * ax, by - 3 * ay, bx - 3 * ax - 2 * s.vx, by - 3 * ay - 2 * s.vy, EDGE);
                s.line(bx + 3 * ax, by + 3 * ay, bx + 3 * ax + 2 * s.vx, by + 3 * ay + 2 * s.vy, EDGE);
            }
            case TVS -> {
                // two Zeners nose to nose
                s.leads(4);
                int[] m = s.mid();
                for (int q = 0; q < 4; q++) {
                    int half = q;
                    for (int e = -1; e <= 1; e += 2) {
                        int px = m[0] + e * (q + 1) * s.vx, py = m[1] + e * (q + 1) * s.vy;
                        g.fill(px - half * Math.abs(s.vy), py - half * Math.abs(s.vx), px + half * Math.abs(s.vy) + 1,
                            py + half * Math.abs(s.vx) + 1, failed ? BAD : 0xFF7CA0D0);
                    }
                }
                int ax = Math.abs(s.vy), ay = Math.abs(s.vx);
                s.line(m[0] - 4 * ax - s.vx, m[1] - 4 * ay - s.vy, m[0] + 4 * ax + s.vx, m[1] + 4 * ay + s.vy, EDGE);
            }
            case BRIDGE -> {
                int[] m = s.middle();
                s.body(m, 10, 10, "", failed);
                // the diamond of four diodes, and what each corner is
                s.line(m[0] - 5, m[1], m[0], m[1] - 5, GLASS);
                s.line(m[0], m[1] - 5, m[0] + 5, m[1], GLASS);
                s.line(m[0] + 5, m[1], m[0], m[1] + 5, GLASS);
                s.line(m[0], m[1] + 5, m[0] - 5, m[1], GLASS);
                String[] names = {"+", "~", "~", "-"};
                int[][] t = p.terminals();
                for (int i = 0; i < 4; i++) {
                    int[] q = s.at(t[i][0], t[i][1]);
                    s.text(names[i], (q[0] * 3 + m[0] * 2) / 5, (q[1] * 3 + m[1] * 2) / 5, EDGE);
                }
            }
            case JFET -> s.vfet();
            case DARLINGTON -> {
                s.bipolar(true);
                int[] c = s.at(p.x(), p.y());
                s.dot(c[0] + s.vx * 3, c[1] + s.vy * 3, COIL); // the second transistor inside
            }
            case IGBT -> {
                s.bipolar(true);
                int[] c = s.at(p.x(), p.y());
                int px = c[0] - s.vx * 4, py = c[1] - s.vy * 4; // the gate, its plate off the body
                s.line(px - 4 * Math.abs(s.vy), py - 4 * Math.abs(s.vx), px + 4 * Math.abs(s.vy), py + 4 * Math.abs(s.vx), EDGE);
            }
            case SCR, TRIAC -> {
                // a diode from the anode down to the cathode with a gate at its foot; both ways for a triac
                int[][] t = p.terminals();
                int[] c = s.at(p.x(), p.y());
                for (int i = 0; i < 3; i++) {
                    int[] q = s.at(t[i][0], t[i][1]);
                    s.line(q[0], q[1], c[0] + (q[0] - c[0]) / 4, c[1] + (q[1] - c[1]) / 4, pointColor.applyAsInt(t[i][0], t[i][1]));
                }
                int[] an = s.at(t[1][0], t[1][1]);
                int tx = Integer.signum(c[0] - an[0]), ty = Integer.signum(c[1] - an[1]);
                int col = failed ? BAD : EDGE;
                boolean both = k == Kind.TRIAC;
                double wide = both ? 5 : 3.5, side = both ? 2.5 : 0;
                Nib.head(g, c[0] + 2 * tx - side * ty, c[1] + 2 * ty - side * tx, c[0] - 5 * tx - side * ty, c[1] - 5 * ty - side * tx, 4.5, col);
                if (both) {
                    Nib.head(g, c[0] - 2 * tx + side * ty, c[1] - 2 * ty + side * tx, c[0] + 5 * tx + side * ty, c[1] + 5 * ty + side * tx, 4.5, col);
                    Nib.line(g, c[0] - 3 * tx - wide * ty, c[1] - 3 * ty - wide * tx, c[0] - 3 * tx + wide * ty, c[1] - 3 * ty + wide * tx, 2, col);
                }
                Nib.line(g, c[0] + 3 * tx - wide * ty, c[1] + 3 * ty - wide * tx, c[0] + 3 * tx + wide * ty, c[1] + 3 * ty + wide * tx, 2, col);
                s.ring(c[0], c[1], cell / 2 + 1, 0xFF8C8A7C);
            }
            case POLYFUSE -> {
                // a fuse's box with the bent stroke of a part whose resistance climbs with heat
                s.leads(4);
                int[] m = s.mid();
                s.outline(m[0], m[1], 4, 2, failed ? BAD : a > 0.5 ? HEAT : OCHRE);
                s.line(m[0] - 4 * s.vx - 4 * s.vy, m[1] - 4 * s.vy + 4 * s.vx, m[0] + 4 * s.vx + 4 * s.vy,
                    m[1] + 4 * s.vy - 4 * s.vx, EDGE);
                if (!failed && a > 0.5) {
                    s.glow(m[0], m[1], 3, HEAT, 0.6);
                }
            }
            case PHOTOTRANSISTOR -> {
                s.leads(5);
                int[] m = s.mid();
                s.ring(m[0], m[1], 5, failed ? BAD : EDGE);
                int ax = Math.abs(s.vy), ay = Math.abs(s.vx);
                s.line(m[0] - 3 * ax, m[1] - 3 * ay, m[0] + 3 * ax, m[1] + 3 * ay, EDGE);
                s.dot(m[0] + 3 * s.vx, m[1] + 3 * s.vy, 0xFF60A0F0); // the emitter
                s.light(m[0], m[1], true, WARM);
            }
            case RGB_LED -> {
                int[] m = s.middle();
                int packed = Math.round(a);
                s.body(m, cell * 3 / 2 + 5, 5, "", failed);
                for (int i = 0; i < 3; i++) {
                    int[] pt = p.terminals()[i == 0 ? 0 : i + 1];
                    int[] q = s.at(pt[0], pt[1]);
                    int lit = packed >> 8 * i & 255;
                    int col = RGB[i];
                    s.dot(q[0], q[1], 0xFF000000 | (col >> 2 & 0x3F3F3F));
                    if (lit > 0 && !failed) {
                        s.glow(q[0], q[1], 3, col, 0.3 + 0.7 * lit / 255.0);
                    }
                }
                if (packed > 0 && !failed) {
                    int top = Math.max(1, Math.max(packed & 255, Math.max(packed >> 8 & 255, packed >> 16 & 255)));
                    int col = (packed & 255) * 255 / top << 16 | (packed >> 8 & 255) * 255 / top << 8
                        | (packed >> 16 & 255) * 255 / top;
                    int[] n = s.at(p.point(1, 0)[0], p.point(1, 0)[1]); // over the common lead: what they add up to
                    s.glow(n[0], n[1], 3, col, 0.4 + 0.6 * top / 255.0);
                }
            }
            case SEVEN_SEGMENT -> s.digit(Math.round(a), LED_COLOURS[(int) Math.max(0, Math.min(4, Math.round(p.value()) - 1))],
                failed);
            case SLIDE_SWITCH -> {
                boolean second = live != null && live.control(index) >= 0.5;
                int[][] t = p.terminals();
                int[] com = s.at(t[1][0], t[1][1]);
                // the blade arches from COM over to the lead it meets
                int[] to = s.at(t[second ? 2 : 0][0], t[second ? 2 : 0][1]);
                int ox = -s.vy * 4, oy = s.vx * 4;
                s.line(com[0], com[1], (com[0] + to[0]) / 2 + ox, (com[1] + to[1]) / 2 + oy, EDGE);
                s.line((com[0] + to[0]) / 2 + ox, (com[1] + to[1]) / 2 + oy, to[0], to[1], EDGE);
                s.outline(com[0], com[1], cell + 4, 5, 0x80E8DCC0);
            }
            case COIN_CELL -> {
                // the long plate is +
                s.leads(2);
                int[] m = s.mid();
                int ax = Math.abs(s.vy), ay = Math.abs(s.vx);
                s.line(m[0] - 2 * s.vx - 6 * ax, m[1] - 2 * s.vy - 6 * ay, m[0] - 2 * s.vx + 6 * ax, m[1] - 2 * s.vy + 6 * ay, EDGE);
                s.line(m[0] + 2 * s.vx - 3 * ax, m[1] + 2 * s.vy - 3 * ay, m[0] + 2 * s.vx + 3 * ax, m[1] + 2 * s.vy + 3 * ay, EDGE);
                s.text("3V", m[0] + 6 * s.vx + 6 * ax, m[1] + 6 * s.vy + 6 * ay, a < 0.1 && live != null ? BAD : EDGE);
            }
            case TEMP_SENSOR, SHUNT_REFERENCE, REGULATOR_5V, REGULATOR_12V, REGULATOR_NEG5V, REGULATOR_ADJ, REGULATOR_3V3 -> {
                // a three-lead package: its body beside the row, a stub to each lead
                int[][] t = p.terminals();
                int[] m = s.middle();
                int ox = -s.vy * 5, oy = s.vx * 5;
                for (int[] pt : t) {
                    int[] q = s.at(pt[0], pt[1]);
                    s.line(q[0], q[1], q[0] - ox, q[1] - oy, pointColor.applyAsInt(pt[0], pt[1]));
                }
                s.body(new int[] {m[0] - ox, m[1] - oy}, cell + 4, 4, k.marking().substring(2), failed);
                if (!failed && k.isRegulator() && a > 0.7) {
                    s.glow(m[0] - ox, m[1] - oy, 3, HEAT, Math.min(0.7, a - 0.6)); // running hot
                }
            }
            case OPTOCOUPLER -> s.chip("OPTO", "", failed);
            case OPAMP -> s.chip("358", role(k), failed);
            case LABEL -> {
                int[] c = s.at(p.x(), p.y());
                String text = p.text().isEmpty() ? "Aa" : p.text();
                Font font = Minecraft.getInstance().font;
                g.pose().pushPose();
                g.pose().translate(c[0], c[1] - 2, 0);
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90 * p.dir()));
                g.pose().scale(0.5f, 0.5f, 1);
                g.drawString(font, text, 0, 0, p.text().isEmpty() ? 0xFF808080 : 0xFFECECE4, false);
                g.pose().popPose();
            }
            default -> {
                if (k.isCell()) {
                    s.cell(k);
                    return true;
                }
                if (!k.isIntegrated()) {
                    return false;
                }
                if (k.isCustom()) {
                    s.chip(p.marking(), "", failed);
                    return true;
                }
                s.chip(k.marking().substring(2), role(k), failed);
            }
        }
        return true;
    }

    /** What a chip is, in a few capitals, under its type number. */
    private static String role(Kind k) {
        return switch (k) {
            case TIMER -> "TIMER";
            case DUAL_TIMER -> "2 TIMERS";
            case OPAMP_SINGLE -> "OP-AMP";
            case OPAMP, OPAMP_JFET -> "2 OP-AMPS";
            case OPAMP_QUAD -> "4 OP-AMPS";
            case COMPARATOR_DUAL -> "2 COMPS";
            case COMPARATOR_QUAD -> "4 COMPS";
            case AUDIO_AMP -> "AUDIO";
            case BAR_DRIVER -> "LEVEL METER";
            case ANALOG_SWITCH -> "4 SWITCHES";
            case ANALOG_MUX -> "1 OF 8 SWITCH";
            case DARLINGTON_ARRAY -> "7 DRIVERS";
            case MOTOR_DRIVER -> "2 H-BRIDGES";
            case QUAD_NAND -> "4 NAND";
            case QUAD_NOR -> "4 NOR";
            case HEX_INVERTER -> "6 NOT";
            case QUAD_AND -> "4 AND";
            case TRIPLE_NAND3 -> "3 NAND3";
            case HEX_SCHMITT -> "6 SCHMITT";
            case DUAL_NAND4 -> "2 NAND4";
            case QUAD_OR -> "4 OR";
            case QUAD_XOR -> "4 XOR";
            case QUAD_SCHMITT_NAND -> "4 S-NAND";
            case QUAD_BUFFER -> "4 BUFFERS";
            case OCTAL_BUFFER -> "8 BUFFERS";
            case BUS_TRANSCEIVER -> "8 TWO-WAY";
            case DECODER_3TO8 -> "3 TO 8";
            case DUAL_DECODER_2TO4 -> "2 x 2 TO 4";
            case SELECTOR_8TO1 -> "8 TO 1";
            case PRIORITY_ENCODER -> "8 TO 3";
            case MAGNITUDE_COMPARATOR -> "A ? B";
            case SEGMENT_DRIVER -> "BCD TO 7 SEG";
            case ADDER -> "ADDER";
            case MUX -> "4 x 2 TO 1";
            case PROM -> "PROM";
            case SHIFT_REGISTER, SHIFT_REGISTER_8, SERIAL_IN_REGISTER, PARALLEL_LOAD_REGISTER -> "SHIFT";
            case DUAL_FLIP_FLOP -> "2 D FF";
            case DUAL_JK -> "2 JK FF";
            case REGISTER -> "REGISTER";
            case OCTAL_LATCH -> "8 LATCHES";
            case OCTAL_FLIP_FLOP -> "8 D FF";
            case COUNTER_4BIT -> "0 TO 15";
            case DECADE_COUNTER -> "0 TO 9";
            case JOHNSON_COUNTER -> "1 OF 10";
            case RIPPLE_COUNTER -> "12 BITS";
            case OSCILLATOR_COUNTER -> "OSC + 14 BITS";
            case PROCESSOR -> "PROCESSOR";
            case RAM -> "32 K RAM";
            case EPROM -> "EPROM";
            case CLOCK -> "CLOCK";
            case SERIAL_PORT -> "SERIAL PORT";
            case MICROCONTROLLER -> "MICROCONTROLLER";
            default -> "";
        };
    }

    /** What to show beside a selected part's value box: its unit, or an LED's colour. */
    public static Component valueNote(Part p) {
        if (p.kind() == Kind.LED || p.kind() == Kind.SEVEN_SEGMENT) {
            return Component.translatable("voltaic.drafting.led_colour." + (int) Math.round(p.value()));
        }
        if (p.kind() == Kind.PROM) {
            return Component.translatable("voltaic.drafting.prom_note");
        }
        return Component.literal(p.kind().unit);
    }

    /** The hover text for a part: name, value, and when live its current and what it shows. */
    public static String describe(Part p, int index, @Nullable Board live, String nameKey) {
        StringBuilder sb = new StringBuilder(Component.translatable(nameKey).getString());
        Kind k = p.kind();
        if (k.isCustom()) {
            return p.marking();
        }
        if (k.hasText() && k != Kind.MICROCONTROLLER) {
            sb.append(" \"").append(p.text()).append('"');
        } else if (k == Kind.LED || k == Kind.SEVEN_SEGMENT) {
            sb.append(' ').append(valueNote(p).getString());
        } else if (k.hasValue()) {
            sb.append(' ').append(BoardDesign.formatValue(p.value())).append(k.unit);
        }
        if (live != null && k != Kind.LABEL && !k.isCell()) {
            if (live.partFailed(index)) {
                sb.append(", ").append(Component.translatable("voltaic.drafting.failed").getString());
            } else {
                sb.append(", ").append(Units.si(Math.abs(live.partCurrent(index)), "A"));
            }
        }
        return sb.toString();
    }

    /** The case of a part that has one, drawn before the pads of its leads, which lie inside it. */
    static void drawCase(GuiGraphics g, Part p, int x0, int y0, int cell) {
        double out = 5;
        switch (p.kind()) {
            case RELAY, RELAY_DPDT -> new Sym(g, p, x0, y0, cell, (i, j) -> LEAD)
                .housing(-cell - out, -cell - out, cell * (p.kind() == Kind.RELAY ? 1 : 2) + out, cell + out);
            case REDSTONE_RELAY -> new Sym(g, p, x0, y0, cell, (i, j) -> LEAD).housing(-out, -7, cell + out, out);
            default -> {}
        }
    }

    private static final int[] LED_COLOURS = {0xFFE03028, 0xFFF0C828, 0xFF40D850, 0xFF3C7CF0, 0xFFF4F6FA};

    /** The colour of an LED whose value is {@code value}, 1 to 5. */
    static int ledColour(int value) {
        return LED_COLOURS[Math.max(1, Math.min(LED_COLOURS.length, value)) - 1];
    }

    private static final int BAD = 0xFFE06050;
    private static final int HEAT = 0xFFFF9030;
    private static final int VIOLET = 0xFFB070FF;
    private static final int NEON = 0xFFFF7828;
    private static final int WARM = 0xFFFFE296;
    private static final int GLASS = 0xFF9AB4C0;
    private static final int MOV = 0xFF3A70B8; // blue epoxy, as the item and the placed part
    private static final int DIAL = 0xFFECE4CC;
    private static final int NEEDLE = 0xFF1E1A18;
    private static final int REDSTONE = 0xFFC0201A;
    private static final int COIL = 0xFFE09040;
    private static final int OCHRE = 0xFFD8A440;
    private static final int[] RGB = {0xFFFF4038, 0xFF40F058, 0xFF4880FF};

    /** Drawing helpers for one part, in screen pixels. */
    private static final class Sym {
        final GuiGraphics g;
        final Part p;
        final int x0;
        final int y0;
        final int cell;
        final IntBinaryOperator pointColor;
        /** Screen unit step along the part's direction. */
        final int vx;
        final int vy;

        Sym(GuiGraphics g, Part p, int x0, int y0, int cell, IntBinaryOperator pointColor) {
            this.g = g;
            this.p = p;
            this.x0 = x0;
            this.y0 = y0;
            this.cell = cell;
            this.pointColor = pointColor;
            this.vx = BoardDesign.DX[p.dir()];
            this.vy = BoardDesign.DY[p.dir()];
        }

        int[] at(int i, int j) {
            return new int[] {x0 + cell / 2 + i * cell, y0 + cell / 2 + j * cell};
        }

        /** Middle of a two-terminal part. */
        int[] mid() {
            int[][] t = p.terminals();
            int[] a = at(t[0][0], t[0][1]), b = at(t[1][0], t[1][1]);
            return new int[] {(a[0] + b[0]) / 2, (a[1] + b[1]) / 2};
        }

        /** Middle of all the part's leads. */
        int[] middle() {
            int[][] t = p.terminals();
            int x = 0, y = 0;
            for (int[] pt : t) {
                int[] q = at(pt[0], pt[1]);
                x += q[0];
                y += q[1];
            }
            return new int[] {x / t.length, y / t.length};
        }

        /** A moulded body round {@code m}, {@code along} and {@code across} pixels each way, its lettering in the middle. */
        void body(int[] m, int along, int across, String marking, boolean failed) {
            int hx = Math.abs(vx) * along + Math.abs(vy) * across, hy = Math.abs(vy) * along + Math.abs(vx) * across;
            Nib.plate(g, m[0], m[1], hx, hy, 0, EDGE);
            Nib.plate(g, m[0], m[1], hx, hy, 2, failed ? 0xFF3A1C18 : 0xFF202428);
            text(marking, m[0], m[1], failed ? BAD : 0xFFECECE4);
        }

        /** A seven-segment display: its body between the rows, the digit upright along the part's direction. */
        void digit(int packed, int colour, boolean failed) {
            int[] m = middle();
            int wx = BoardDesign.DX[(p.dir() + 1) & 3], wy = BoardDesign.DY[(p.dir() + 1) & 3]; // down the digit
            body(m, cell * 2 + 4, cell * 2 + 1, "", failed);
            // each bar: its middle (along, down) and half its length, lying along or down
            int[][] bars = {{0, -14, 6, 1}, {8, -7, 5, 0}, {8, 7, 5, 0}, {0, 14, 6, 1}, {-8, 7, 5, 0}, {-8, -7, 5, 0},
                {0, 0, 6, 1}, {14, 14, 0, 1}};
            for (int i = 0; i < bars.length; i++) {
                int level = failed ? 0 : packed >> 3 * i & 7;
                int c = level == 0 ? 0xFF3C2C2C : 0xFF000000 | shade(colour, 0.35 + 0.65 * level / 7);
                int x = m[0] + bars[i][0] * vx + bars[i][1] * wx, y = m[1] + bars[i][0] * vy + bars[i][1] * wy;
                if (bars[i][3] == 1) {
                    box(x, y, bars[i][2] + (i == 7 ? 1 : 0), 1, c);
                } else {
                    box(x, y, 1, bars[i][2], c);
                }
            }
            if (failed) {
                cross(m[0], m[1], BAD);
            }
        }

        private static int shade(int colour, double k) {
            return (int) ((colour >> 16 & 255) * k) << 16 | (int) ((colour >> 8 & 255) * k) << 8 | (int) ((colour & 255) * k);
        }

        /** Leads of a two-terminal part from its points to {@code gap} pixels short of its middle. */
        void leads(int gap) {
            int[][] t = p.terminals();
            int[] a = at(t[0][0], t[0][1]), b = at(t[1][0], t[1][1]), m = mid();
            line(a[0], a[1], m[0] - vx * gap, m[1] - vy * gap, pointColor.applyAsInt(t[0][0], t[0][1]));
            line(m[0] + vx * gap, m[1] + vy * gap, b[0], b[1], pointColor.applyAsInt(t[1][0], t[1][1]));
        }

        void line(int ax, int ay, int bx, int by, int color) {
            Nib.line(g, ax, ay, bx, by, 2, color);
        }

        void dot(int x, int y, int color) {
            Nib.disc(g, x, y, 6, color);
        }

        void cross(int x, int y, int color) {
            Nib.line(g, x - 2, y - 2, x + 2, y + 2, 3, color);
            Nib.line(g, x - 2, y + 2, x + 2, y - 2, 3, color);
        }

        /** A filled box {@code along} pixels each way along the part and {@code across} each way across. */
        void box(int x, int y, int along, int across, int color) {
            int hx = Math.abs(vx) * along + Math.abs(vy) * across, hy = Math.abs(vy) * along + Math.abs(vx) * across;
            g.fill(x - hx, y - hy, x + hx + 1, y + hy + 1, color);
        }

        void outline(int x, int y, int along, int across, int color) {
            int hx = Math.abs(vx) * along + Math.abs(vy) * across, hy = Math.abs(vy) * along + Math.abs(vx) * across;
            g.renderOutline(x - hx, y - hy, 2 * hx + 1, 2 * hy + 1, color);
        }

        void ring(int x, int y, int r, int color) {
            Nib.circle(g, x, y, r, 2, color);
        }

        /** A soft round light: {@code alpha} 0..1 of {@code color}. */
        void glow(int x, int y, int r, int color, double alpha) {
            double a = Math.max(0, Math.min(1, alpha));
            for (int i = 0; i < 3; i++) {
                Nib.disc(g, x, y, 4 * r + 4 - 2 * i * Math.max(1, r / 2 + 1), (int) Math.round(255 * a * (0.25 + 0.2 * i)) << 24 | color & 0xFFFFFF);
            }
        }

        /** Two arrows of light beside the part, coming in to it or going out. */
        void light(int mx, int my, boolean in, int col) {
            int ox = vx == 0 ? 1 : 0, oy = vx == 0 ? 0 : -1; // to the side that is up or right
            for (int e = -1; e <= 1; e += 2) {
                double nx = mx + 2.5 * e * Math.abs(vx) + 5 * ox, ny = my + 2.5 * e * Math.abs(vy) + 5 * oy;
                double fx = nx + 5 * ox + 2 * Math.abs(vx), fy = ny + 5 * oy - 2 * Math.abs(vy);
                Nib.line(g, nx, ny, fx, fy, 2, col);
                if (in) {
                    Nib.head(g, nx, ny, fx, fy, 3, col);
                } else {
                    Nib.head(g, fx, fy, nx, ny, 3, col);
                }
            }
        }

        /** A diode's triangle and bar at the middle, pointing to the second point. */
        void diode(int color) {
            int[] m = mid();
            Nib.head(g, m[0] + 2 * vx, m[1] + 2 * vy, m[0] - 3 * vx, m[1] - 3 * vy, 5.5, color);
            double bx = m[0] + 2.5 * vx, by = m[1] + 2.5 * vy, ox = 3.5 * Math.abs(vy), oy = 3.5 * Math.abs(vx);
            Nib.line(g, bx - ox, by - oy, bx + ox, by + oy, 3, EDGE);
        }

        /** Base to a bar beside the body, collector and emitter slanting off it, the emitter's arrow. */
        void bipolar(boolean npn) {
            int[][] t = p.terminals();
            int[] c = at(p.x(), p.y()), base = at(t[0][0], t[0][1]);
            int ux = Integer.signum(base[0] - c[0]), uy = Integer.signum(base[1] - c[1]), bx = c[0] + 3 * ux, by = c[1] + 3 * uy;
            ring(c[0], c[1], cell / 2 + 1, 0xFF8C8A7C);
            line(base[0], base[1], bx, by, pointColor.applyAsInt(t[0][0], t[0][1]));
            for (int i = 1; i <= 2; i++) {
                int[] q = at(t[i][0], t[i][1]);
                int ex = Integer.signum(q[0] - c[0]), ey = Integer.signum(q[1] - c[1]), colour = pointColor.applyAsInt(t[i][0], t[i][1]);
                line(q[0], q[1], c[0] + 5 * ex, c[1] + 5 * ey, colour);
                line(c[0] + 5 * ex, c[1] + 5 * ey, bx + ex, by + ey, colour);
                if (i == 2) { // the arrow: out of the emitter for NPN, into it for PNP
                    if (npn) {
                        Nib.head(g, c[0] + 4.5 * ex, c[1] + 4.5 * ey, bx + ex, by + ey, 3.2, 0xFF7CB8FF);
                    } else {
                        Nib.head(g, bx + 1.5 * ex - ux, by + 1.5 * ey - uy, c[0] + 5 * ex, c[1] + 5 * ey, 3.2, 0xFFFFA860);
                    }
                }
            }
            Nib.line(g, bx - 4 * Math.abs(uy), by - 4 * Math.abs(ux), bx + 4 * Math.abs(uy), by + 4 * Math.abs(ux), 3, EDGE);
        }

        /** A junction FET: gate meeting the channel bar, the arrow on the gate. */
        void vfet() {
            int[][] t = p.terminals();
            int[] c = at(p.x(), p.y()), gate = at(t[0][0], t[0][1]);
            int ux = Integer.signum(gate[0] - c[0]), uy = Integer.signum(gate[1] - c[1]);
            line(gate[0], gate[1], c[0], c[1], pointColor.applyAsInt(t[0][0], t[0][1]));
            for (int k = 1; k <= 2; k++) {
                int[] q = at(t[k][0], t[k][1]);
                line(q[0], q[1], c[0] - ux, c[1] - uy, pointColor.applyAsInt(t[k][0], t[k][1]));
            }
            line(c[0] - 4 * Math.abs(uy), c[1] - 4 * Math.abs(ux), c[0] + 4 * Math.abs(uy), c[1] + 4 * Math.abs(ux), EDGE);
            Nib.head(g, c[0] + ux, c[1] + uy, c[0] + 6 * ux, c[1] + 6 * uy, 4, 0xFF7CB8FF);
        }

        /** A tube: its envelope round the body, each lead to its electrode. */
        void tube(Kind k) {
            int[][] t = p.terminals();
            int[] c = at(p.x(), p.y());
            int r = cell - 2;
            for (int[] pt : t) {
                int[] q = at(pt[0], pt[1]);
                line(q[0], q[1], c[0] + (q[0] - c[0]) * 2 / 3, c[1] + (q[1] - c[1]) * 2 / 3, pointColor.applyAsInt(pt[0], pt[1]));
            }
            ring(c[0], c[1], r, GLASS);
            int[] an = at(t[0][0], t[0][1]);
            int ux = Integer.signum(an[0] - c[0]), uy = Integer.signum(an[1] - c[1]);
            // anode plate, grid (dashed), cathode
            int px = c[0] + ux * 4, py = c[1] + uy * 4;
            line(px - 3 * Math.abs(uy), py - 3 * Math.abs(ux), px + 3 * Math.abs(uy), py + 3 * Math.abs(ux), EDGE);
            for (int d = -3; d <= 3; d += 2) {
                g.fill(c[0] + d * Math.abs(uy), c[1] + d * Math.abs(ux), c[0] + d * Math.abs(uy) + 1,
                    c[1] + d * Math.abs(ux) + 1, EDGE);
            }
            if (k == Kind.PENTODE) {
                for (int d = -3; d <= 3; d += 2) {
                    g.fill(c[0] + ux * 2 + d * Math.abs(uy), c[1] + uy * 2 + d * Math.abs(ux),
                        c[0] + ux * 2 + d * Math.abs(uy) + 1, c[1] + uy * 2 + d * Math.abs(ux) + 1, EDGE);
                }
            }
            int kx = c[0] - ux * 3, ky = c[1] - uy * 3;
            line(kx - 2 * Math.abs(uy), ky - 2 * Math.abs(ux), kx + 2 * Math.abs(uy), ky + 2 * Math.abs(ux), EDGE);
            if (k == Kind.THYRATRON) {
                g.fill(c[0] + 2, c[1] + 2, c[0] + 4, c[1] + 4, EDGE); // the gas dot
            }
        }

        /** A case from ({@code a0}, {@code b0}) to ({@code a1}, {@code b1}), along and across; the copper below shows through. */
        void housing(double a0, double b0, double a1, double b1) {
            double[] u = from(a0, b0), v = from(a1, b1);
            int x = (int) Math.round(Math.min(u[0], v[0])), y = (int) Math.round(Math.min(u[1], v[1]));
            int x2 = (int) Math.round(Math.max(u[0], v[0])) + 1, y2 = (int) Math.round(Math.max(u[1], v[1])) + 1;
            g.fill(x + 1, y + 1, x2 - 1, y2 - 1, 0xB0202428);
            g.renderOutline(x, y, x2 - x, y2 - y, EDGE);
        }

        /**
         * A relay as it is in circuit diagrams: the coil between + and -, and for each pole a blade
         * hinged at the end of COM's lead that lies on the contact of NC, or of NO while the coil pulls.
         */
        void relay(int poles, boolean energised, boolean failed) {
            int[][] t = p.terminals();
            double c1 = cell, side = energised ? 1 : -1;
            // the coil: its two leads, and the turns on their former
            stroke(pointColor.applyAsInt(t[0][0], t[0][1]), -c1, -c1, -c1, -6);
            stroke(pointColor.applyAsInt(t[1][0], t[1][1]), -c1, 6, -c1, c1);
            int turns = failed ? BAD : energised ? WARM : COIL;
            for (int b = -5; b <= 5; b += 2) {
                stroke(turns, -c1 - 3, b + 0.5, -c1 + 3, b - 0.5);
            }
            stroke(EDGE, -c1 - 4, -6.5, -c1 + 4, -6.5);
            stroke(EDGE, -c1 - 4, 6.5, -c1 + 4, 6.5);
            word("+", -c1 + 6, -c1, 0xFFA8B0B8);
            word("-", -c1 + 6, c1, 0xFFA8B0B8);
            if (failed) {
                double[] m = from(-c1, 0);
                cross((int) Math.round(m[0]), (int) Math.round(m[1]), EDGE);
            }
            // what the armature moves, all the blades together
            double last = c1 * poles - 6;
            for (double a = -c1 + 5; a < last; a += 3) {
                double[] u = from(a, 3 * side), v = from(Math.min(last, a + 1.5), 3 * side);
                Nib.line(g, u[0], u[1], v[0], v[1], 1, 0xFF8C8A7C);
            }
            for (int pole = 0; pole < poles; pole++) {
                int[] com = t[2 + 3 * pole], no = t[3 + 3 * pole], nc = t[4 + 3 * pole];
                double at = c1 * (pole + 1), hinge = at - 8.5, stud = at - 3;
                stroke(pointColor.applyAsInt(com[0], com[1]), at, 0, hinge, 0);
                stroke(pointColor.applyAsInt(no[0], no[1]), at, c1, stud, 7);
                stroke(pointColor.applyAsInt(nc[0], nc[1]), at, -c1, stud, -7);
                for (int e = -1; e <= 1; e += 2) {
                    double[] q = from(stud, 7 * e);
                    Nib.disc(g, q[0], q[1], 5, EDGE);
                }
                double[] u = from(hinge, 0), v = from(stud, 6 * side);
                Nib.line(g, u[0], u[1], v[0], v[1], 3, energised ? WARM : EDGE);
                Nib.disc(g, u[0], u[1], 5, EDGE);
                word("NC", at - 6.5, -c1, energised ? 0xFFA8B0B8 : 0xFFFFFFFF);
                word("NO", at - 6.5, c1, energised ? 0xFFFFFFFF : 0xFFA8B0B8);
            }
        }

        /** A reed relay: a contact in a case, and beside it the block of redstone that pulls it shut. */
        void reed(boolean closed) {
            int[][] t = p.terminals();
            double c1 = cell, m = c1 / 2;
            stroke(pointColor.applyAsInt(t[0][0], t[0][1]), 0, 0, m - 3, 0);
            stroke(pointColor.applyAsInt(t[1][0], t[1][1]), m + 3, 0, c1, 0);
            double[] u = from(m - 3, 0), v = from(m + 3, closed ? 0 : -2.5), w = from(m + 3, 0), r = from(m, -5);
            if (closed) {
                glow((int) Math.round(r[0]), (int) Math.round(r[1]), 3, 0xFFFF3020, 0.8);
            }
            box((int) Math.round(r[0]), (int) Math.round(r[1]), 5, 1, closed ? 0xFFFF4030 : REDSTONE);
            Nib.line(g, u[0], u[1], v[0], v[1], 3, EDGE);
            Nib.disc(g, u[0], u[1], 5, EDGE);
            Nib.disc(g, w[0], w[1], 5, EDGE);
        }

        /** A switch blade at the middle, flat when closed. */
        void blade(boolean closed) {
            int[] m = mid();
            int sx = m[0] - 3 * vx, sy = m[1] - 3 * vy;
            int ex = m[0] + 3 * vx + (closed ? 0 : vy * -3), ey = m[1] + 3 * vy + (closed ? 0 : vx * -3);
            if (!closed && vx == 0 && vy == 0) {
                ey -= 3;
            }
            line(sx, sy, ex, ey, EDGE);
            dot(sx, sy, EDGE);
        }

        /**
         * A dual in-line chip: its body across the rows of leads, the notch at the first
         * column, a stub from every lead to the body, its type number and under it what it is.
         */
        void chip(String marking, String role, boolean failed) {
            int[][] t = p.terminals();
            int half = t.length / 2;
            int ax = BoardDesign.DX[(p.dir() + 1) & 3], ay = BoardDesign.DY[(p.dir() + 1) & 3];
            for (int[] pt : t) {
                int[] q = at(pt[0], pt[1]);
                int sgn = isNearRow(pt) ? 1 : -1; // toward the other row
                line(q[0], q[1], q[0] + sgn * ax * cell / 3, q[1] + sgn * ay * cell / 3,
                    pointColor.applyAsInt(pt[0], pt[1]));
            }
            int[] o = p.point(0, 0);
            int apart = 0; // the rows; three holes, or six for a wide chip
            for (int[] pt : t) {
                apart = Math.max(apart, (pt[0] - o[0]) * ax + (pt[1] - o[1]) * ay);
            }
            int[] far = p.point(half - 1, apart), end = p.point(0, apart);
            int[] a = at(o[0], o[1]), b = at(far[0], far[1]);
            int x0 = Math.min(a[0], b[0]), x1 = Math.max(a[0], b[0]), y0 = Math.min(a[1], b[1]), y1 = Math.max(a[1], b[1]);
            int inset = cell / 3, pad = cell / 3;
            // inset across the rows, padded past the end leads along them
            int ix = Math.abs(vy) * inset - Math.abs(vx) * pad, iy = Math.abs(vx) * inset - Math.abs(vy) * pad;
            g.fill(x0 + ix, y0 + iy, x1 - ix + 1, y1 - iy + 1, EDGE);
            g.fill(x0 + ix + 1, y0 + iy + 1, x1 - ix, y1 - iy, failed ? 0xFF3A1C18 : 0xFF202428);
            // the notch, at the end with leads 1 and 14
            int[] n1 = at(end[0], end[1]);
            int nx = (a[0] + n1[0]) / 2 - vx * pad, ny = (a[1] + n1[1]) / 2 - vy * pad;
            g.fill(nx - 1, ny - 1, nx + 2, ny + 2, EDGE);
            int[] c = {(x0 + x1) / 2, (y0 + y1) / 2};
            // both lines need a chip lying down, or one long enough; else the number alone
            boolean room = !role.isEmpty() && (vy == 0 ? x1 - x0 + 2 * pad : x1 - x0 - 2 * inset)
                > Minecraft.getInstance().font.width(role) / 2;
            Font font = Minecraft.getInstance().font;
            int most = 2 * (vy == 0 ? x1 - x0 + 2 * pad : x1 - x0 - 2 * inset) - 6; // a name can be long
            text(font.width(marking) > most ? font.plainSubstrByWidth(marking, most) : marking, c[0], c[1] - (room ? 3 : 0), failed ? BAD : 0xFFECECE4);
            if (room) {
                text(role, c[0], c[1] + 3, failed ? BAD : 0xFFA8B0B8);
            }
            if (failed) {
                cross(c[0], c[1] + 4, BAD);
            }
        }

        /** The place {@code a} pixels along and {@code b} across from the part's point. */
        private double[] from(double a, double b) {
            int[] o = at(p.x(), p.y());
            int wx = BoardDesign.DX[(p.dir() + 1) & 3], wy = BoardDesign.DY[(p.dir() + 1) & 3];
            return new double[] {o[0] + a * vx + b * wx, o[1] + a * vy + b * wy};
        }

        private void stroke(int colour, double... ab) {
            for (int i = 0; i + 3 < ab.length; i += 2) {
                double[] u = from(ab[i], ab[i + 1]), v = from(ab[i + 2], ab[i + 3]);
                Nib.line(g, u[0], u[1], v[0], v[1], 2, colour);
            }
        }

        /** A body with corners at {@code ab}, along and across, closed. */
        private void shape(int fill, double... ab) {
            double[] at = new double[ab.length], round = java.util.Arrays.copyOf(ab, ab.length + 2);
            for (int i = 0; i < ab.length; i += 2) {
                double[] q = from(ab[i], ab[i + 1]);
                at[i] = q[0];
                at[i + 1] = q[1];
            }
            round[ab.length] = ab[0];
            round[ab.length + 1] = ab[1];
            Nib.shape(g, fill, at);
            stroke(EDGE, round);
        }

        /** Corners along the curve from (a0, b0) to (a2, b2) that is pulled towards (a1, b1), the last left out. */
        private static void curve(java.util.List<Double> into, double a0, double b0, double a1, double b1, double a2, double b2) {
            for (int i = 0; i < 7; i++) {
                double t = i / 7.0, u = 1 - t;
                into.add(u * u * a0 + 2 * u * t * a1 + t * t * a2);
                into.add(u * u * b0 + 2 * u * t * b1 + t * t * b2);
            }
        }

        private void word(String text, double a, double b, int colour) {
            double[] q = from(a, b);
            text(text, (int) Math.round(q[0]), (int) Math.round(q[1]), colour);
        }

        /** A cell of a chip by the symbol it has in every circuit diagram; what it puts out shines through it. */
        void cell(Kind k) {
            int[][] t = p.terminals();
            String[] names = k.leadNames();
            int out = k == Kind.CELL_LATCH || k == Kind.CELL_FLIP_FLOP || k == Kind.CELL_ADDER ? 3 : t.length - 1;
            int fill = io.github.bernasdzn.voltaic.client.gui.Ink.mix(0xFF33303F, pointColor.applyAsInt(t[out][0], t[out][1]), 0.3);
            double c1 = cell, c2 = 2 * cell; // a step, two steps
            for (int i = 0; i < t.length; i++) { // every lead, to well inside the body
                int[] q = at(t[i][0], t[i][1]), o = at(p.x(), p.y());
                double a = (q[0] - o[0]) * vx + (q[1] - o[1]) * vy;
                boolean left = a < 1, below = !left && i < t.length - 1 && t.length == 3;
                int wx = BoardDesign.DX[(p.dir() + 1) & 3], wy = BoardDesign.DY[(p.dir() + 1) & 3];
                double b = (q[0] - o[0]) * wx + (q[1] - o[1]) * wy;
                stroke(pointColor.applyAsInt(t[i][0], t[i][1]), a, b, below ? a : left ? a + 9 : a - 7, below ? b - 9 : b);
            }
            java.util.List<Double> ab = new java.util.ArrayList<>();
            boolean inverts = false;
            double tip = 18, mid = c1;
            switch (k) {
                case CELL_NOT, CELL_SCHMITT, CELL_BUFFER, CELL_TRISTATE -> {
                    shape(fill, 5, -7, tip, 0, 5, 7);
                    mid = 0;
                    inverts = k == Kind.CELL_NOT || k == Kind.CELL_SCHMITT;
                    if (k == Kind.CELL_SCHMITT) {
                        stroke(EDGE, 6.5, 1.5, 9, 1.5, 9, -1.5, 11.5, -1.5);
                    }
                }
                case CELL_SWITCH -> {
                    shape(fill, 5, -6, c1, 0, 5, 6);
                    shape(fill, c2 - 5, -6, c1, 0, c2 - 5, 6);
                }
                case CELL_NAND, CELL_AND, CELL_NAND3 -> {
                    ab.addAll(java.util.List.of(5.0, -3.0));
                    curve(ab, 8, -3, tip, -3, tip, mid);
                    curve(ab, tip, mid, tip, c2 + 3, 8, c2 + 3);
                    ab.addAll(java.util.List.of(8.0, c2 + 3, 5.0, c2 + 3));
                    inverts = k != Kind.CELL_AND;
                }
                case CELL_NOR, CELL_OR, CELL_XOR, CELL_NOR3 -> {
                    double back = k == Kind.CELL_XOR ? 6 : 4;
                    curve(ab, back, -3, 14, -2, tip, mid);
                    curve(ab, tip, mid, 14, c2 + 2, back, c2 + 3);
                    curve(ab, back, c2 + 3, back + 6, mid, back, -3);
                    inverts = k == Kind.CELL_NOR || k == Kind.CELL_NOR3;
                }
                case CELL_MUX -> {
                    shape(fill, 5, -5, c2 - 5, 3, c2 - 5, c2 - 3, 5, c2 + 5);
                    word("0", 8, 0, EDGE);
                    word("1", 8, c1, EDGE);
                    word("S", 8, c2 - 1, EDGE);
                }
                default -> {
                    double wide = 3 * cell;
                    shape(fill, 5, -5, wide - 5, -5, wide - 5, c2 + 5, 5, c2 + 5);
                    if (k == Kind.CELL_ADDER) {
                        word("+", wide / 2, c1 - 1, EDGE);
                    }
                    for (int i = 0; i < t.length; i++) {
                        boolean left = i < out;
                        double b = left ? k == Kind.CELL_LATCH ? i * c2 : i * c1 : (i - out) * c2;
                        String name = names[i].equals("SUM") ? "S" : names[i].equals("COUT") ? "CO" : names[i].equals("CIN") ? "CI" : names[i];
                        if (name.equals("CLK")) { // the wedge of a clock
                            stroke(EDGE, 5, b - 3, 9, b, 5, b + 3);
                        } else {
                            word(name, left ? 10 : wide - 10, b, 0xFFD8D4E0);
                        }
                    }
                }
            }
            if (!ab.isEmpty()) {
                shape(fill, ab.stream().mapToDouble(Double::doubleValue).toArray());
                if (k == Kind.CELL_XOR) {
                    ab.clear();
                    curve(ab, 3, -3, 9, mid, 3, c2 + 3);
                    ab.addAll(java.util.List.of(3.0, c2 + 3));
                    stroke(EDGE, ab.stream().mapToDouble(Double::doubleValue).toArray());
                }
            }
            if (inverts) {
                double[] q = from(tip + 1.5, mid);
                Nib.disc(g, q[0], q[1], 7, EDGE);
                Nib.disc(g, q[0], q[1], 3, 0xFF33303F);
            }
        }

        /** Whether a chip's lead is in the row through the part's point (leads 8 onward). */
        private boolean isNearRow(int[] pt) {
            int[] o = p.point(0, 0);
            int ax = BoardDesign.DX[(p.dir() + 1) & 3], ay = BoardDesign.DY[(p.dir() + 1) & 3];
            return (pt[0] - o[0]) * ax + (pt[1] - o[1]) * ay == 0;
        }

        /** Text centred on (x, y) at half scale. */
        void text(String text, int x, int y, int color) {
            Font font = Minecraft.getInstance().font;
            g.pose().pushPose();
            g.pose().translate(x - font.width(text) * 0.25f + 0.5f, y - 1.5f, 0);
            g.pose().scale(0.5f, 0.5f, 1);
            g.drawString(font, text, 0, 0, color, false);
            g.pose().popPose();
        }
    }

    /** A cell's symbol for a drawer or a tag, {@code size} pixels across from (x, y). */
    static void cellIcon(GuiGraphics g, Kind kind, int x, int y, int size) {
        Part p = new Part(kind, 0, 0, 0, kind.defaultValue);
        int along = 0, across = 0;
        for (int[] t : p.terminals()) {
            along = Math.max(along, t[0]);
            across = Math.max(across, t[1]);
        }
        float scale = size / (float) (12 * Math.max(along, across) + 4);
        g.pose().pushPose();
        g.pose().translate(x + size / 2f, y + size / 2f, 0);
        g.pose().scale(scale, scale, 1);
        // the middle of the symbol, which hangs half a square in from the corner of its first point
        g.pose().translate(-6 - 6 * along - 0.5f, -6 - 6 * across - 0.5f, 0);
        draw(g, p, 0, null, 0, 0, 12, (i, j) -> LEAD, 0);
        g.pose().popPose();
    }

    /** The fallback symbol: a labelled body with a lead to each terminal. */
    public static void drawGeneric(GuiGraphics g, Part p, int x0, int y0, int cell) {
        Font font = Minecraft.getInstance().font;
        int[][] t = p.terminals();
        double cx = 0, cy = 0;
        for (int[] pt : t) {
            cx += pt[0];
            cy += pt[1];
        }
        int h = cell / 2;
        int bx = x0 + h + (int) Math.round(cx / t.length * cell), by = y0 + h + (int) Math.round(cy / t.length * cell);
        for (int[] pt : t) {
            line(g, bx, by, x0 + h + pt[0] * cell, y0 + h + pt[1] * cell);
        }
        g.fill(bx - 5, by - 4, bx + 6, by + 5, EDGE);
        g.fill(bx - 4, by - 3, bx + 5, by + 4, BODY);
        String code = p.kind().code;
        g.pose().pushPose();
        g.pose().translate(bx - font.width(code) * 0.25f + 0.5f, by - 1.5f, 0);
        g.pose().scale(0.5f, 0.5f, 1);
        g.drawString(font, code, 0, 0, 0xFFFFFFFF, false);
        g.pose().popPose();
    }

    private static void line(GuiGraphics g, int ax, int ay, int bx, int by) {
        Nib.line(g, ax, ay, bx, by, 2, LEAD);
    }
}
