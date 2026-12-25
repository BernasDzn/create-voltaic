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
package io.github.bernasdzn.voltaic.client.guide;

import io.github.bernasdzn.voltaic.client.gui.Canvas;
import io.github.bernasdzn.voltaic.guide.Numbers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Lines over a grid: one x axis, one y axis, a legend when there are several, and values on hover. */
final class Chart {
    /** One line. A NaN breaks it. {@code from} and {@code count} pick a run of its arrays. */
    record Series(String label, double[] x, double[] y, int from, int count) {
        Series(String label, double[] x, double[] y) {
            this(label, x, y, 0, x.length);
        }
    }

    private static final int LEFT = 40;
    private static final int BOTTOM = 14;

    String xLabel = "";
    String xUnit = "";
    String yLabel = "";
    String yUnit = "";
    boolean xLog;
    boolean yLog;
    double xFrom;
    double xTo;
    /** Ends of the y axis, or NaN to fit the lines. */
    double low = Double.NaN;
    double high = Double.NaN;
    /** Values the y axis shows whatever the lines do. */
    double coverLow = Double.NaN;
    double coverHigh = Double.NaN;
    /** The least the y axis covers: below it the lines only show the arithmetic's last digits. */
    double least = 1e-9;
    /** Whether the x axis gets numbers, or only its label. */
    boolean xNumbers = true;

    /** Height of the legend over the plot for these lines at this width. */
    static int legend(Canvas c, List<Series> lines, int w) {
        return lines.size() < 2 ? 0 : 11 * legendRows(c, lines, w);
    }

    private static int legendRows(Canvas c, List<Series> lines, int w) {
        int rows = 1, x = 0;
        for (Series s : lines) {
            int own = c.font.width(s.label()) + 22;
            if (x > 0 && x + own > w) {
                rows++;
                x = 0;
            }
            x += own;
        }
        return rows;
    }

    void draw(Canvas c, int x, int y, int w, int h, List<Series> lines) {
        int top = 16 + legend(c, lines, w - LEFT);
        int px = x + LEFT, py = y + top, pw = w - LEFT - 8, ph = h - top - BOTTOM;
        // the y axis says what it is over its top
        String head = yLabel + (yUnit.isEmpty() ? "" : yLabel.isEmpty() ? yUnit : ", " + yUnit);
        c.text(head, x + 5, y + 2, Look.DIM);
        if (lines.size() > 1) {
            int lx = px, ly = y + 12;
            for (int i = 0; i < lines.size(); i++) {
                int own = c.font.width(lines.get(i).label()) + 22;
                if (lx > px && lx + own > x + w) {
                    lx = px;
                    ly += 11;
                }
                c.fill(lx, ly + 3, 9, 2, color(i));
                c.text(lines.get(i).label(), lx + 12, ly, Look.TEXT);
                lx += own;
            }
        }
        double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
        for (Series s : lines) {
            for (int i = s.from; i < s.from + s.count; i++) {
                double v = s.y[i];
                if (!Double.isNaN(v) && !(yLog && v <= 0)) {
                    lo = Math.min(lo, v);
                    hi = Math.max(hi, v);
                }
            }
        }
        lo = Math.min(lo, Double.isNaN(coverLow) ? lo : coverLow);
        hi = Math.max(hi, Double.isNaN(coverHigh) ? hi : coverHigh);
        if (!(hi >= lo)) {
            lo = 0;
            hi = 1;
        }
        List<Double> ticks = new ArrayList<>();
        if (yLog) {
            lo = Double.isNaN(low) ? Math.pow(10, Math.floor(Math.log10(lo) + 1e-9)) : low;
            hi = Double.isNaN(high) ? Math.pow(10, Math.ceil(Math.log10(hi) - 1e-9)) : high;
            if (hi <= lo) {
                hi = lo * 10;
            }
            int skip = (int) Math.max(1, Math.ceil(Math.log10(hi / lo) / Math.max(1, ph / 14.0)));
            for (double v = Math.pow(10, Math.ceil(Math.log10(lo) - 1e-9)); v <= hi * 1.0001; v *= Math.pow(10, skip)) {
                ticks.add(v);
            }
        } else {
            if (Double.isNaN(low) && lo > 0 && lo < 0.6 * hi) {
                lo = 0;
            }
            if (Double.isNaN(high) && hi < 0 && hi > 0.6 * lo) {
                hi = 0;
            }
            lo = Double.isNaN(low) ? lo : low;
            hi = Double.isNaN(high) ? hi : high;
            if (Double.isNaN(high) && Math.max(Math.abs(lo), Math.abs(hi)) < least) {
                lo = 0;
                hi = 1;
            } else if (hi - lo < 0.05 * Math.max(Math.abs(lo), Math.abs(hi))) {
                // a level that holds is drawn level, not as whatever its last digits do
                double pad = 0.025 * Math.max(Math.abs(lo), Math.abs(hi));
                double mid = (lo + hi) / 2;
                hi = mid + pad;
                lo = mid - pad;
            }
            double from = lo, to = hi, step;
            int most = Math.max(2, ph / 18);
            do {
                step = Numbers.step(to - from, most);
                lo = Double.isNaN(low) ? Math.floor(from / step + 1e-6) * step : from;
                hi = Double.isNaN(high) ? Math.ceil(to / step - 1e-6) * step : to;
                // rounding out to whole steps can leave the numbers too little room
            } while (ph * step < 10 * (hi - lo) && --most > 0);
            for (double v = Math.ceil(lo / step - 1e-6) * step; v <= hi + step * 1e-6; v += step) {
                ticks.add(Math.abs(v) < step * 1e-6 ? 0 : v);
            }
        }
        for (double v : ticks) {
            int ty = (int) Math.round(py + ph - along(v, lo, hi, yLog) * ph);
            c.fill(px, ty, pw, 1, v == 0 && lo < 0 ? 0xFF4A6277 : 0xFF263644);
            String n = tick(v);
            c.text(n, px - 4 - c.font.width(n), ty - 4, Look.DIM);
        }
        if (xNumbers) {
            xTicks(c, px, py, pw, ph);
        }
        c.fill(px, py + ph, pw, 1, 0xFF4A6277);
        if (!xNumbers) {
            c.text(xLabel, px + pw - c.font.width(xLabel), py + ph + 4, Look.DIM);
        }
        c.clip(px, py - 1, pw, ph + 2);
        for (int k = 0; k < lines.size(); k++) {
            Series s = lines.get(k);
            List<double[]> path = new ArrayList<>(s.count);
            for (int i = s.from; i < s.from + s.count; i++) {
                double v = s.y[i];
                path.add(new double[] {px + along(s.x[i], xFrom, xTo, xLog) * pw,
                    yLog && v <= 0 ? Double.NaN : py + ph - along(v, lo, hi, yLog) * ph});
            }
            c.path(path, 1.5, color(k));
        }
        c.unclip();
        if (c.over(px, py, pw, ph)) {
            hover(c, px, py, pw, ph, lo, hi, lines);
        }
    }

    private static int color(int i) {
        return Look.SERIES[i % Look.SERIES.length];
    }

    private void xTicks(Canvas c, int px, int py, int pw, int ph) {
        String label = xLabel + (xUnit.isEmpty() ? "" : ", " + xUnit);
        int room = px + pw - c.font.width(label) - 8;
        List<Double> at = new ArrayList<>();
        if (xLog) {
            for (double v = Math.pow(10, Math.ceil(Math.log10(Math.min(xFrom, xTo)) - 1e-9));
                 v <= Math.max(xFrom, xTo) * 1.0001; v *= 10) {
                at.add(v);
            }
        } else {
            double a = Math.min(xFrom, xTo), b = Math.max(xFrom, xTo);
            double step = Numbers.step(b - a, Math.max(2, pw / 55));
            for (double v = Math.ceil(a / step - 1e-6) * step; v <= b + step * 1e-6; v += step) {
                at.add(Math.abs(v) < step * 1e-6 ? 0 : v);
            }
        }
        int free = px - 100;
        for (double v : at) {
            int tx = (int) Math.round(px + along(v, xFrom, xTo, xLog) * pw);
            c.fill(tx, py, 1, ph, 0xFF263644);
            String n = tick(v);
            int nx = Math.max(px - 6, tx - c.font.width(n) / 2);
            if (nx > free && nx + c.font.width(n) < room) {
                c.text(n, nx, py + ph + 4, Look.DIM);
                free = nx + c.font.width(n) + 6;
            }
        }
        c.text(label, px + pw - c.font.width(label), py + ph + 4, Look.TEXT);
    }

    private static double along(double v, double lo, double hi, boolean log) {
        return log ? Math.log(v / lo) / Math.log(hi / lo) : (v - lo) / (hi - lo);
    }

    /** A number on an axis: with its prefix, without its unit (the axis has it). */
    private static String tick(double v) {
        double a = Math.abs(v);
        if (a == 0) {
            return "0";
        }
        String s = Numbers.of(v, a >= 999.5 || a < 0.0995 ? "V" : "");
        return s.endsWith("V") ? s.substring(0, s.length() - 1).replace(" ", "") : s;
    }

    /** A hairline at the mouse, a dot on each line, and what each reads there. */
    private void hover(Canvas c, int px, int py, int pw, int ph, double lo, double hi, List<Series> lines) {
        double t = (c.mx - px) / pw;
        double at = xLog ? xFrom * Math.pow(xTo / xFrom, t) : xFrom + (xTo - xFrom) * t;
        c.fill((int) c.mx, py, 1, ph, 0x60FFFFFF);
        List<Component> tip = new ArrayList<>();
        tip.add(Component.literal((xLabel.isEmpty() ? "" : xLabel + " ") + Numbers.of(at, xUnit))
            .withStyle(s -> s.withColor(Look.DIM & 0xFFFFFF)));
        for (int k = 0; k < lines.size(); k++) {
            Series s = lines.get(k);
            int best = -1;
            double near = Double.POSITIVE_INFINITY;
            for (int i = s.from; i < s.from + s.count; i++) {
                double d = Math.abs(along(s.x[i], xFrom, xTo, xLog) - t);
                if (d < near && !Double.isNaN(s.y[i])) {
                    near = d;
                    best = i;
                }
            }
            if (best < 0) {
                continue;
            }
            double v = s.y[best];
            if (!(yLog && v <= 0)) {
                int dx = (int) Math.round(px + along(s.x[best], xFrom, xTo, xLog) * pw);
                int dy = (int) Math.round(py + ph - along(v, lo, hi, yLog) * ph);
                if (dy >= py - 1 && dy <= py + ph + 1) {
                    c.fill(dx - 2, dy - 2, 5, 5, 0xFF17212B);
                    c.fill(dx - 1, dy - 1, 3, 3, color(k));
                }
            }
            int color = color(k) & 0xFFFFFF;
            String label = lines.size() > 1 ? s.label() : yLabel;
            tip.add(Component.literal("■ ").withStyle(st -> st.withColor(color))
                .append(Component.literal((label.isEmpty() ? "" : label + "  ") + Numbers.of(v, yUnit))
                    .withStyle(st -> st.withColor(Look.TEXT & 0xFFFFFF))));
        }
        c.tip(tip);
    }
}
