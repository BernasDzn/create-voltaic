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
package io.github.bernasdzn.voltaic.client.gui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * What a beam writes on a tube: for each of a number of columns, the lowest and the highest it was.
 * A slow wave comes out as a line and a fast one as a band, both with the glow of the phosphor.
 */
public final class Trace {
    private final float[] low;
    private final float[] high;
    /** Columns with many turns of a wave in them, drawn as a dim band between two bright edges. */
    private final boolean[] band;

    /** Columns that hold NaN are left out. */
    public Trace(float[] low, float[] high) {
        this(low, high, new boolean[low.length]);
    }

    public Trace(float[] low, float[] high, boolean[] band) {
        this.low = low;
        this.high = high;
        this.band = band;
    }

    /** A function from 0 to {@code window}, looked at twelve times in each column. */
    public static Trace of(DoubleUnaryOperator f, double window, int columns) {
        int sub = 12;
        float[] low = new float[columns], high = new float[columns];
        double last = f.applyAsDouble(0);
        for (int i = 0; i < columns; i++) {
            double lo = last, hi = last;
            for (int k = 1; k <= sub; k++) {
                last = f.applyAsDouble(window * (i + (double) k / sub) / columns);
                lo = Math.min(lo, last);
                hi = Math.max(hi, last);
            }
            low[i] = (float) lo;
            high[i] = (float) hi;
        }
        return new Trace(low, high);
    }

    /**
     * Draws it in a box whose bottom stands for {@code lo} and whose top for {@code hi}.
     *
     * @param strength how bright, 0 to 1
     * @param swept    whether the beam can be seen going over it again and again
     */
    public void draw(Canvas c, int x, int y, int w, int h, double lo, double hi, int color, double strength, boolean swept) {
        int n = low.length;
        double k = h / (hi - lo);
        float cw = (float) w / n;
        double at = c.time * 0.7 % 1.25;
        c.g.flush();
        for (int pass = 0; pass < 2; pass++) {
            float half = pass == 0 ? 1.9f : 0.6f;
            double a = strength * (pass == 0 ? 0.16 : 0.92);
            Matrix4f m = c.g.pose().last().pose();
            VertexConsumer vc = c.g.bufferSource().getBuffer(RenderType.gui());
            for (int i = 0; i < n; i++) {
                if (Float.isNaN(low[i])) {
                    continue;
                }
                float top = (float) (y + (hi - high[i]) * k), bottom = (float) (y + (hi - low[i]) * k);
                double glow = a;
                if (swept) {
                    double behind = at - (double) i / n;
                    glow *= behind < 0 || behind > 0.5 ? 0.72 : 0.72 + 0.5 * (1 - behind / 0.5);
                }
                // a tall column is the beam racing past: it leaves less light
                glow *= Mth.clamp(1.25 - (bottom - top) / h * 0.5, 0.6, 1);
                int col = Ink.alpha(color, Math.min(1, glow));
                float x0 = x + i * cw - (pass == 0 ? 0.8f : 0), x1 = x + (i + 1) * cw + (pass == 0 ? 0.8f : 0);
                if (band[i] && pass == 1 && bottom - top > 3) {
                    box(vc, m, x0, x1, top, bottom, y, y + h, Ink.alpha(color, strength * 0.4));
                    box(vc, m, x0, x1, top - half, top + half, y, y + h, col);
                    box(vc, m, x0, x1, bottom - half, bottom + half, y, y + h, col);
                } else {
                    box(vc, m, x0, x1, top - half, bottom + half, y, y + h, col);
                }
            }
            c.g.flush();
        }
    }

    private static void box(VertexConsumer vc, Matrix4f m, float x0, float x1, float y0, float y1, int top, int bottom, int color) {
        y0 = Mth.clamp(y0, top, bottom);
        y1 = Mth.clamp(y1, top, bottom);
        if (y1 > y0) {
            vc.addVertex(m, x0, y0, 0).setColor(color);
            vc.addVertex(m, x0, y1, 0).setColor(color);
            vc.addVertex(m, x1, y1, 0).setColor(color);
            vc.addVertex(m, x1, y0, 0).setColor(color);
        }
    }
}
