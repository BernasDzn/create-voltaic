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
package io.github.bernasdzn.voltaic.guide;

import java.util.ArrayList;
import java.util.List;

/**
 * A characteristic curve on a page, measured on a live circuit rather than drawn: the circuit of a
 * {@code demo} or a {@code rig}, one quantity swept and others read once it has settled.
 * <pre>
 * design: VB2|...            (or layout:, or block: and wire: lines)
 * x: IN1 0..5 | Input, V     (or: time 0..0.02 | Time, s; "log" after the range sweeps by decades)
 * y: OUT1 | Output, V        (one line each)
 * series: R1.value = 1k, 10k | R = %s   (one line for each value)
 * steps: 60
 * settle: 0.05               (seconds of circuit time at each point)
 * scale: log                 (a logarithmic y axis)
 * </pre>
 */
public final class Curve {
    private static final List<String> KEYS = List.of("x", "y", "series", "steps", "settle", "scale", "caption", "from",
        "to");

    /** One line of the plot. A point that couldn't be measured is NaN. */
    public record Line(String label, double[] x, double[] y) {}

    public final String caption;
    public final String xLabel;
    public final String xUnit;
    public final String yLabel;
    public final String yUnit;
    public final double from;
    public final double to;
    public final boolean xLog;
    public final boolean yLog;
    /** Ends of the y axis if the page sets them, else NaN. */
    public final double low;
    public final double high;

    private final LiveSpec circuit;
    private final String sweep;
    private final int steps;
    private final double settle;
    private final List<Bench.Reading> readings = new ArrayList<>();
    private String seriesName;
    private String seriesLabel;
    private final List<Double> seriesValues = new ArrayList<>();

    public Curve(Markdown.Widget w, Layouts layouts) {
        Fields f = w.fields();
        caption = f.get("caption", "");
        Fields rest = f.without(KEYS);
        circuit = LiveSpec.of(new Markdown.Widget(f.has("block") ? "rig" : "demo", rest, w.line()), layouts);
        Bench bench = circuit.build();
        if (!bench.problems().isEmpty()) {
            throw new GuideException("line " + w.line() + ": " + bench.problems().get(0));
        }
        Fields.Field x = f.field("x");
        if (x == null || !f.has("y")) {
            throw new GuideException("line " + w.line() + ": a curve needs an 'x' and a 'y'");
        }
        String[] bar = x.value().split("\\|", 2);
        String[] head = bar[0].strip().split("\\s+");
        if (head.length < 2 || !head[1].contains("..")) {
            throw new GuideException("line " + x.line() + ": an x reads 'IN1 0..5 | Input, V'");
        }
        sweep = head[0];
        String[] range = head[1].split("\\.\\.", 2);
        from = LiveSpec.at(x, () -> Bench.number(range[0]));
        to = LiveSpec.at(x, () -> Bench.number(range[1]));
        xLog = head.length > 2 && head[2].equals("log");
        String[] xl = labelled(bar.length > 1 ? bar[1].strip() : sweep, sweep.equals("time") ? "s" : bench.unit(sweep));
        xLabel = xl[0];
        xUnit = xl[1];
        for (Fields.Field y : f.each("y")) {
            readings.add(LiveSpec.at(y, () -> Bench.Reading.parse(y.value(), bench)));
        }
        yLabel = readings.size() == 1 ? readings.get(0).label() : "";
        yUnit = readings.get(0).unit();
        yLog = f.get("scale", "").equals("log");
        low = f.has("from") ? LiveSpec.at(f.field("from"), () -> Bench.number(f.get("from", ""))) : Double.NaN;
        high = f.has("to") ? LiveSpec.at(f.field("to"), () -> Bench.number(f.get("to", ""))) : Double.NaN;
        steps = (int) f.number("steps", 60);
        settle = f.number("settle", 0.05);
        Fields.Field s = f.field("series");
        if (s != null) {
            String[] sb = s.value().split("\\|", 2);
            String[] eq = sb[0].split("=", 2);
            if (eq.length < 2) {
                throw new GuideException("line " + s.line() + ": a series reads 'R1.value = 1k, 10k | R = %s'");
            }
            seriesName = eq[0].strip();
            seriesLabel = sb.length > 1 ? sb[1].strip() : seriesName + " = %s";
            for (String v : Fields.split(eq[1])) {
                seriesValues.add(LiveSpec.at(s, () -> Bench.number(v)));
            }
        }
        if (!sweep.equals("time")) {
            LiveSpec.at(x, () -> {
                bench.set(sweep, from);
                return null;
            });
        }
        for (Bench.Reading r : readings) {
            r.expr().eval(bench::get);
        }
    }

    private static String[] labelled(String text, String unit) {
        int comma = text.lastIndexOf(", ");
        return comma > 0 && text.length() - comma <= 8
            ? new String[] {text.substring(0, comma), text.substring(comma + 2)} : new String[] {text, unit};
    }

    /** Measures it. Takes a moment: call it off the render thread. */
    public List<Line> measure() {
        List<Line> out = new ArrayList<>();
        int runs = Math.max(1, seriesValues.size());
        for (int run = 0; run < runs; run++) {
            Bench bench = circuit.build();
            String label = null;
            if (seriesName != null) {
                bench.set(seriesName, seriesValues.get(run));
                label = seriesLabel.replace("%s", io.github.bernasdzn.voltaic.solver.board.BoardDesign.formatValue(
                    seriesValues.get(run)) + (seriesLabel.endsWith("%s") ? bench.unit(seriesName) : ""));
            }
            double[] x = new double[steps + 1];
            double[][] y = new double[readings.size()][steps + 1];
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                x[i] = xLog ? from * Math.pow(to / from, t) : from + (to - from) * t;
                if (sweep.equals("time")) {
                    if (x[i] > bench.time()) {
                        bench.advance(x[i] - bench.time(), Long.MAX_VALUE);
                    }
                } else {
                    bench.set(sweep, x[i]);
                    bench.advance(i == 0 ? 4 * settle : settle, Long.MAX_VALUE);
                }
                for (int k = 0; k < y.length; k++) {
                    double v = readings.get(k).expr().eval(bench::get);
                    y[k][i] = Double.isFinite(v) ? v : Double.NaN;
                }
            }
            for (int k = 0; k < y.length; k++) {
                String l = label == null ? readings.get(k).label()
                    : readings.size() == 1 ? label : readings.get(k).label() + ", " + label;
                out.add(new Line(l, x, y[k]));
            }
        }
        return out;
    }
}
