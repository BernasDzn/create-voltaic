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

    private static final int LEAD = 0xFFB8C4D0;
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
                // two little arrows of light leaving it
                int[] m = s.mid();
                int ox = s.vy * 4, oy = -s.vx * 4;
                if (ox == 0 && oy == 0) {
                    oy = -4;
                }
                for (int e = -1; e <= 1; e += 2) {
                    s.line(m[0] + e * s.vx * 2 + ox / 2, m[1] + e * s.vy * 2 + oy / 2, m[0] + e * s.vx * 2 + ox,
                        m[1] + e * s.vy * 2 + oy, col);
                }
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
                s.dot(m[0] - s.vx * 2, m[1] - s.vy * 2, EDGE);
                s.dot(m[0] + s.vx * 2, m[1] + s.vy * 2, EDGE);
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
            case REDSTONE_RELAY -> {
                boolean closed = live != null && live.redstone();
                s.leads(3);
                int[] m = s.mid();
                s.blade(closed);
                s.box(m[0] - s.vy * 3, m[1] + s.vx * 3, 2, 1, REDSTONE);
            }
            case VOLTMETER, AMMETER -> {
                s.leads(5);
                int[] m = s.mid();
                s.ring(m[0], m[1], 6, EDGE);
                g.fill(m[0] - 4, m[1] - 4, m[0] + 5, m[1] + 5, DIAL);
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
                g.fill(m[0] - 4, m[1] - 4, m[0] + 5, m[1] + 5, DIAL);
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
                s.dot(kx - 2 * s.vy, ky - 2 * s.vx, 0xFF202020);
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
                s.leads(6);
                int[] m = s.mid();
                s.outline(m[0], m[1], 6, 2, failed ? BAD : EDGE);
                int ox = s.vy * 4, oy = -s.vx * 4;
                if (ox == 0 && oy == 0) {
                    oy = -4;
                }
                if (k == Kind.THERMISTOR) {
                    s.line(m[0] - 5 * s.vx - 4 * s.vy, m[1] - 5 * s.vy + 4 * s.vx, m[0] + 5 * s.vx + 4 * s.vy,
                        m[1] + 5 * s.vy - 4 * s.vx, HEAT);
                    s.line(m[0] + 5 * s.vx + 4 * s.vy, m[1] + 5 * s.vy - 4 * s.vx, m[0] + 5 * s.vx + 4 * s.vy - s.vx * 3,
                        m[1] + 5 * s.vy - 4 * s.vx - s.vy * 3, HEAT);
                } else {
                    s.light(m[0], m[1], a);
                }
            }
            case PHOTODIODE -> {
                s.leads(3);
                s.diode(failed ? BAD : EDGE);
                s.light(s.mid()[0], s.mid()[1], 0);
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
            case OPAMP -> s.chip("OA", failed);
            case SHIFT_REGISTER, DUAL_FLIP_FLOP, REGISTER, ADDER, MUX, PROM -> s.chip(switch (k) {
                case SHIFT_REGISTER -> "SR4";
                case DUAL_FLIP_FLOP -> "2xD";
                case REGISTER -> "REG";
                case ADDER -> "ADD";
                case MUX -> "MUX";
                default -> "ROM";
            }, failed);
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
                return false;
            }
        }
        return true;
    }

    /** What to show beside a selected part's value box: its unit, or an LED's colour. */
    public static Component valueNote(Part p) {
        if (p.kind() == Kind.LED) {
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
        if (k.hasText()) {
            sb.append(" \"").append(p.text()).append('"');
        } else if (k == Kind.LED) {
            sb.append(' ').append(valueNote(p).getString());
        } else if (k.hasValue()) {
            sb.append(' ').append(BoardDesign.formatValue(p.value())).append(k.unit);
        }
        if (live != null && k != Kind.LABEL) {
            if (live.partFailed(index)) {
                sb.append(", ").append(Component.translatable("voltaic.drafting.failed").getString());
            } else {
                sb.append(", ").append(Units.si(Math.abs(live.partCurrent(index)), "A"));
            }
        }
        return sb.toString();
    }

    private static final int[] LED_COLOURS = {0xFFE03028, 0xFFF0C828, 0xFF40D850, 0xFF3C7CF0, 0xFFF4F6FA};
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

        /** Leads of a two-terminal part from its points to {@code gap} pixels short of its middle. */
        void leads(int gap) {
            int[][] t = p.terminals();
            int[] a = at(t[0][0], t[0][1]), b = at(t[1][0], t[1][1]), m = mid();
            line(a[0], a[1], m[0] - vx * gap, m[1] - vy * gap, pointColor.applyAsInt(t[0][0], t[0][1]));
            line(m[0] + vx * gap, m[1] + vy * gap, b[0], b[1], pointColor.applyAsInt(t[1][0], t[1][1]));
        }

        void line(int ax, int ay, int bx, int by, int color) {
            int n = Math.max(Math.abs(bx - ax), Math.abs(by - ay));
            for (int k = 0; k <= n; k++) {
                int x = ax + Math.round((bx - ax) * k / (float) Math.max(1, n));
                int y = ay + Math.round((by - ay) * k / (float) Math.max(1, n));
                g.fill(x, y, x + 1, y + 1, color);
            }
        }

        void dot(int x, int y, int color) {
            g.fill(x - 1, y - 1, x + 2, y + 2, color);
        }

        void cross(int x, int y, int color) {
            line(x - 2, y - 2, x + 2, y + 2, color);
            line(x - 2, y + 2, x + 2, y - 2, color);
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

        /** An octagon of radius {@code r}. */
        void ring(int x, int y, int r, int color) {
            int c = Math.max(1, r * 2 / 5);
            line(x - r + c, y - r, x + r - c, y - r, color);
            line(x - r + c, y + r, x + r - c, y + r, color);
            line(x - r, y - r + c, x - r, y + r - c, color);
            line(x + r, y - r + c, x + r, y + r - c, color);
            line(x - r, y - r + c, x - r + c, y - r, color);
            line(x + r - c, y - r, x + r, y - r + c, color);
            line(x - r, y + r - c, x - r + c, y + r, color);
            line(x + r - c, y + r, x + r, y + r - c, color);
        }

        /** A soft square of light: {@code alpha} 0..1 of {@code color}. */
        void glow(int x, int y, int r, int color, double alpha) {
            int al = (int) Math.round(255 * Math.max(0, Math.min(1, alpha)));
            int c = al << 24 | color & 0xFFFFFF;
            g.fill(x - r, y - r, x + r + 1, y + r + 1, c);
            int inner = Math.min(255, al + 60) << 24 | color & 0xFFFFFF;
            g.fill(x - r / 2, y - r / 2, x + r / 2 + 1, y + r / 2 + 1, inner);
        }

        /** Two arrows of light coming in from beside the part, brightening with {@code a} (0..1). */
        void light(int mx, int my, double a) {
            int ox = vy * 6, oy = -vx * 6;
            if (ox == 0 && oy == 0) {
                oy = -6;
            }
            int col = WARM;
            for (int e = -1; e <= 1; e += 2) {
                int sx = mx + e * vx * 3 + ox * 2, sy = my + e * vy * 3 + oy * 2;
                int tx = mx + e * vx * 3 + ox / 2, ty = my + e * vy * 3 + oy / 2;
                line(sx, sy, tx, ty, col);
                dot(tx, ty, col);
            }
        }

        /** A diode's triangle and bar at the middle, pointing to the second point. */
        void diode(int color) {
            int[] m = mid();
            for (int k = 0; k < 4; k++) {
                int half = 3 - k;
                int cx = m[0] + (k - 2) * vx, cy = m[1] + (k - 2) * vy;
                g.fill(cx - half * Math.abs(vy), cy - half * Math.abs(vx), cx + half * Math.abs(vy) + 1,
                    cy + half * Math.abs(vx) + 1, color);
            }
            int bx = m[0] + 2 * vx, by = m[1] + 2 * vy;
            g.fill(bx - 3 * Math.abs(vy), by - 3 * Math.abs(vx), bx + 3 * Math.abs(vy) + 1, by + 3 * Math.abs(vx) + 1, EDGE);
        }

        /** Base to a bar beside the body, collector and emitter slanting off it, the emitter's arrow. */
        void bipolar(boolean npn) {
            int[][] t = p.terminals();
            int[] c = at(p.x(), p.y()), base = at(t[0][0], t[0][1]), col = at(t[1][0], t[1][1]), em = at(t[2][0], t[2][1]);
            int ux = Integer.signum(base[0] - c[0]), uy = Integer.signum(base[1] - c[1]);
            line(base[0], base[1], c[0] + 2 * ux, c[1] + 2 * uy, pointColor.applyAsInt(t[0][0], t[0][1]));
            int bx = c[0] + 2 * ux, by = c[1] + 2 * uy;
            line(bx - 4 * Math.abs(uy), by - 4 * Math.abs(ux), bx + 4 * Math.abs(uy), by + 4 * Math.abs(ux), EDGE);
            int cx2 = (col[0] + c[0]) / 2 - ux * 2, cy2 = (col[1] + c[1]) / 2 - uy * 2;
            int ex2 = (em[0] + c[0]) / 2 - ux * 2, ey2 = (em[1] + c[1]) / 2 - uy * 2;
            line(bx, by, cx2, cy2, pointColor.applyAsInt(t[1][0], t[1][1]));
            line(cx2, cy2, col[0], col[1], pointColor.applyAsInt(t[1][0], t[1][1]));
            line(bx, by, ex2, ey2, pointColor.applyAsInt(t[2][0], t[2][1]));
            line(ex2, ey2, em[0], em[1], pointColor.applyAsInt(t[2][0], t[2][1]));
            // the arrow: out of the emitter for NPN, into it for PNP
            int ax = npn ? ex2 : (bx + ex2) / 2, ay = npn ? ey2 : (by + ey2) / 2;
            g.fill(ax - 1, ay - 1, ax + 2, ay + 2, npn ? 0xFF60A0F0 : 0xFFF0A050);
            ring(c[0], c[1], cell / 2 + 1, 0x80E8DCC0);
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
            g.fill(c[0] + 2 * ux - 1, c[1] + 2 * uy - 1, c[0] + 2 * ux + 2, c[1] + 2 * uy + 2, 0xFF60A0F0);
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

        /** A coil box down the left, a blade from COM to NO or NC for each pole. */
        void relay(int poles, boolean energised, boolean failed) {
            int[][] t = p.terminals();
            int[] c = at(p.x(), p.y());
            for (int[] pt : t) {
                int[] q = at(pt[0], pt[1]);
                g.fill(q[0] - 1, q[1] - 1, q[0] + 2, q[1] + 2, pointColor.applyAsInt(pt[0], pt[1]));
            }
            int[] c1 = at(t[0][0], t[0][1]), c2 = at(t[1][0], t[1][1]);
            int kx = (c1[0] + c2[0]) / 2, ky = (c1[1] + c2[1]) / 2;
            line(c1[0], c1[1], c2[0], c2[1], pointColor.applyAsInt(t[0][0], t[0][1]));
            g.fill(kx - 3, ky - 3, kx + 4, ky + 4, failed ? BAD : COIL);
            for (int pole = 0; pole < poles; pole++) {
                int[] com = at(t[2 + 3 * pole][0], t[2 + 3 * pole][1]);
                int[] to = at(t[(energised ? 3 : 4) + 3 * pole][0], t[(energised ? 3 : 4) + 3 * pole][1]);
                int[] other = at(t[(energised ? 4 : 3) + 3 * pole][0], t[(energised ? 4 : 3) + 3 * pole][1]);
                line(com[0], com[1], (com[0] + to[0] * 3) / 4, (com[1] + to[1] * 3) / 4, EDGE);
                g.fill(other[0] - 1, other[1] - 1, other[0] + 2, other[1] + 2, 0x80E8DCC0);
            }
            // the mechanical link from coil to blades
            for (int d = 0; d <= Math.abs(c[0] - kx) + Math.abs(c[1] - ky); d += 3) {
                double f = d / (double) Math.max(1, Math.abs(c[0] - kx) + Math.abs(c[1] - ky));
                int x = (int) Math.round(kx + (c[0] - kx) * f), y = (int) Math.round(ky + (c[1] - ky) * f);
                g.fill(x, y, x + 1, y + 1, 0xA0E8DCC0);
            }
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
         * column, a stub from every lead to the body, and its marking.
         */
        void chip(String marking, boolean failed) {
            int[][] t = p.terminals();
            int half = t.length / 2;
            int ax = BoardDesign.DX[(p.dir() + 1) & 3], ay = BoardDesign.DY[(p.dir() + 1) & 3];
            for (int[] pt : t) {
                int[] q = at(pt[0], pt[1]);
                int sgn = isNearRow(pt) ? 1 : -1; // toward the other row
                line(q[0], q[1], q[0] + sgn * ax * cell / 3, q[1] + sgn * ay * cell / 3,
                    pointColor.applyAsInt(pt[0], pt[1]));
            }
            int[] a = at(p.point(0, 0)[0], p.point(0, 0)[1]), b = at(p.point(half - 1, 3)[0], p.point(half - 1, 3)[1]);
            int x0 = Math.min(a[0], b[0]), x1 = Math.max(a[0], b[0]), y0 = Math.min(a[1], b[1]), y1 = Math.max(a[1], b[1]);
            int inset = cell / 3, pad = cell / 3;
            // inset across the rows, padded past the end leads along them
            int ix = Math.abs(vy) * inset - Math.abs(vx) * pad, iy = Math.abs(vx) * inset - Math.abs(vy) * pad;
            g.fill(x0 + ix, y0 + iy, x1 - ix + 1, y1 - iy + 1, EDGE);
            g.fill(x0 + ix + 1, y0 + iy + 1, x1 - ix, y1 - iy, failed ? 0xFF3A1C18 : 0xFF202428);
            // the notch, at the end with leads 1 and 14
            int[] n0 = at(p.point(0, 0)[0], p.point(0, 0)[1]), n1 = at(p.point(0, 3)[0], p.point(0, 3)[1]);
            int nx = (n0[0] + n1[0]) / 2 - vx * pad, ny = (n0[1] + n1[1]) / 2 - vy * pad;
            g.fill(nx - 1, ny - 1, nx + 2, ny + 2, EDGE);
            int[] c = {(x0 + x1) / 2, (y0 + y1) / 2};
            text(marking, c[0], c[1], failed ? BAD : 0xFFECECE4);
            if (failed) {
                cross(c[0], c[1] + 4, BAD);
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
        int n = Math.max(Math.abs(bx - ax), Math.abs(by - ay));
        for (int k = 0; k <= n; k++) {
            int x = ax + (bx - ax) * k / Math.max(1, n), y = ay + (by - ay) * k / Math.max(1, n);
            g.fill(x, y, x + 1, y + 1, LEAD);
        }
    }
}
