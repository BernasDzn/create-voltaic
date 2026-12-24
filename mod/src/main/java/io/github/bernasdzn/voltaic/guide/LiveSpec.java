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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * A live circuit as its page describes it: the bench, what the reader can turn, what it shows
 * and what it asks for. The keys a {@code demo} and a {@code rig} share:
 * <pre>
 * caption: one or two sentences under it
 * slider: dyn.rpm 0..256 = 128 | Shaft speed, RPM
 * toggle: sw.closed | Knife switch
 * read: lamp.volts | Lamp voltage
 * plot: lamp.amps | Lamp current
 * goal: Light the lamp | lamp.brightness > 0.5
 * solve: sw.closed=1 wait=3   (how the check reaches the goals: a line a step, seconds after each)
 * span: 10          (seconds of circuit time across the plot)
 * speed: 0.01       (circuit seconds per second; 1 unless given)
 * warm: 12 quiet    (circuit seconds run before it is shown; quiet: its waves wait until then)
 * </pre>
 */
public final class LiveSpec {
    private static final List<String> SHARED = List.of("caption", "slider", "toggle", "read", "plot", "goal", "solve",
        "span", "speed", "warm");

    public final String type;
    public final Fields fields;
    public final String caption;
    public final double speed;
    /** Seconds of circuit time across the plot, or 0: chosen by the speed. */
    public final double span;
    /** Seconds run before it is first shown, so slow things have settled. */
    public final double warm;
    private final boolean quiet;
    private final Supplier<Bench> maker;

    private LiveSpec(String type, Fields fields, Supplier<Bench> maker) {
        this.type = type;
        this.fields = fields;
        this.maker = maker;
        caption = fields.get("caption", "");
        speed = fields.number("speed", 1);
        span = fields.number("span", 0);
        Fields.Field w = fields.field("warm");
        quiet = w != null && w.value().endsWith(" quiet");
        warm = w == null ? 0 : at(w, () -> Bench.number(w.value().replaceFirst(" quiet$", "")));
    }

    /**
     * Runs what is {@code left} of the warm-up, until {@code deadline} at most, and returns what
     * is then still left. A turn too short to get anywhere leaves it all: it isn't over before
     * its time has passed, or a valve would be shown with its cathode cold.
     */
    public double warmUp(Bench bench, double left, long deadline) {
        double before = bench.time();
        bench.hush(quiet);
        bench.advance(left, deadline);
        left -= bench.time() - before;
        if (left > 1e-9 && bench.runs()) {
            return left;
        }
        bench.hush(false);
        return 0;
    }

    /** Reads a {@code demo} or {@code rig} widget; throws {@link GuideException} on a mistake. */
    public static LiveSpec of(Markdown.Widget w, Layouts layouts) {
        List<String> own = w.type().equals("rig") ? RigBench.KEYS : BoardBench.KEYS;
        for (Fields.Field f : w.fields().all()) {
            if (!SHARED.contains(f.key()) && !own.contains(f.key())) {
                throw new GuideException("line " + f.line() + ": a " + w.type() + " has no '" + f.key() + "'");
            }
        }
        if (w.type().equals("rig")) {
            RigBench.Plan plan = RigBench.plan(w.fields());
            return new LiveSpec("rig", w.fields(), () -> new RigBench(plan));
        }
        BoardBench.Plan plan = BoardBench.plan(w.fields(), layouts);
        return new LiveSpec("demo", w.fields(), () -> new BoardBench(plan));
    }

    /** The circuit, freshly built and with its sliders at their starts. */
    public Bench build() {
        Bench b = maker.get();
        for (Bench.Slider s : sliders(b)) {
            b.set(s.name(), s.start());
        }
        return b;
    }

    public List<Bench.Slider> sliders(Bench b) {
        List<Bench.Slider> out = new ArrayList<>();
        for (Fields.Field f : fields.each("slider")) {
            out.add(at(f, () -> Bench.Slider.parse(f.value(), b)));
        }
        return out;
    }

    public List<Bench.Toggle> toggles() {
        List<Bench.Toggle> out = new ArrayList<>();
        for (Fields.Field f : fields.each("toggle")) {
            out.add(at(f, () -> Bench.Toggle.parse(f.value())));
        }
        return out;
    }

    public List<Bench.Reading> readings(Bench b) {
        return readings("read", b);
    }

    public List<Bench.Reading> plots(Bench b) {
        return readings("plot", b);
    }

    private List<Bench.Reading> readings(String key, Bench b) {
        List<Bench.Reading> out = new ArrayList<>();
        for (Fields.Field f : fields.each(key)) {
            out.add(at(f, () -> Bench.Reading.parse(f.value(), b)));
        }
        return out;
    }

    public List<Bench.Goal> goals() {
        List<Bench.Goal> out = new ArrayList<>();
        for (Fields.Field f : fields.each("goal")) {
            out.add(at(f, () -> Bench.Goal.parse(f.value())));
        }
        return out;
    }

    /** What the check does to reach the goals: values to set, then seconds to let the circuit run. */
    record Step(Map<String, Double> set, double seconds) {}

    List<Step> solution() {
        List<Step> out = new ArrayList<>();
        for (Fields.Field f : fields.each("solve")) {
            out.add(at(f, () -> {
                Map<String, Double> set = new LinkedHashMap<>();
                double wait = 3 * speed;
                for (String word : f.value().split("\\s+")) {
                    String[] eq = word.split("=", 2);
                    if (eq.length < 2) {
                        throw new GuideException("a solve line reads 'sw.closed=1 dyn.rpm=64 wait=3'");
                    }
                    if (eq[0].equals("wait")) {
                        wait = Bench.number(eq[1]);
                    } else {
                        set.put(eq[0], Bench.number(eq[1]));
                    }
                }
                return new Step(set, wait);
            }));
        }
        return out;
    }

    static <T> T at(Fields.Field f, Supplier<T> parse) {
        try {
            return parse.get();
        } catch (GuideException e) {
            throw e.getMessage().startsWith("line ") ? e : new GuideException("line " + f.line() + ": " + e.getMessage());
        }
    }
}
