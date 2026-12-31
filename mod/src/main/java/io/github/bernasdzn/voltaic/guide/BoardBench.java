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

import io.github.bernasdzn.voltaic.solver.board.Board;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Kind;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Part;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.Pin;
import io.github.bernasdzn.voltaic.solver.board.BoardDesign.PinKind;
import io.github.bernasdzn.voltaic.solver.board.ChipDesign;
import io.github.bernasdzn.voltaic.solver.board.ChipProgram;
import io.github.bernasdzn.voltaic.solver.board.Copper;
import io.github.bernasdzn.voltaic.solver.board.Surroundings;
import io.github.bernasdzn.voltaic.solver.element.Waveform;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A live circuit board on a page (a {@code demo}): the same {@link Board} a placed one runs.
 *
 * <p>Pins are named by their label without its space ({@code IN1}, {@code OUT1}, {@code VCC1})
 * or by their own name ({@code CLK}); an only pin of its kind needs no number. Parts are named by
 * their design code and their place in the parts list among their kind: {@code R1}, {@code R2},
 * {@code Q1}. {@code light}, {@code temperature} and {@code iron} are the board's surroundings.
 * A radio board's aerial is {@code aerial}, and what {@code station} lines put on the air are
 * {@code station}, {@code station2} and so on.
 *
 * <p>The board is a {@code layout} that ships with the mod, a {@code design} in its text form, or
 * drawn on the page itself, on the drafting table's 16 by 16 grid:
 * <pre>
 * supply: 9
 * part: R 4,2 down 1k          (a design code or a name: resistor, led; its first lead's point)
 * trace: 1,2 4,2               (copper through these points)
 * pin: VCC 1,2
 * pin: IN 1,6 CLK
 * </pre>
 */
public final class BoardBench implements Bench {
    /** What a demo's page can say besides the keys every live block shares. */
    static final List<String> KEYS = List.of("design", "layout", "sheet", "supply", "part", "trace", "pin", "drive", "clock", "wave", "load",
        "station", "light", "temperature", "iron");

    /** What stands outside a pin: a waveform behind a resistance. */
    private record Outside(String pin, Waveform wave, double ohms) {}

    public static final class Plan {
        final BoardDesign design;
        private final List<Outside> outside = new ArrayList<>();
        private final List<Airwaves.Station> stations = new ArrayList<>();
        private Surroundings surroundings = Surroundings.DEFAULT;

        private Plan(BoardDesign design) {
            this.design = design;
        }
    }

    static Plan plan(Fields f, Layouts layouts) {
        BoardDesign design;
        Fields.Field d = f.field("design");
        if (d != null) {
            design = LiveSpec.at(d, () -> decode(d.value()));
        } else {
            Fields.Field l = f.field("layout");
            design = l == null ? drawn(f, layouts) : layouts.get(l.value());
            if (design == null) {
                throw new GuideException("line " + l.line() + ": no ready-made layout '" + l.value() + "'");
            }
        }
        Plan plan = new Plan(design);
        double vcc = design.supplyVoltage();
        for (Fields.Field x : f.each("drive")) { // drive: IN1 = 5
            plan.outside.add(LiveSpec.at(x, () -> {
                String[] eq = x.value().split("=", 2);
                if (eq.length < 2) {
                    throw new GuideException("a drive reads 'IN1 = 5'");
                }
                return new Outside(eq[0].strip(), Waveform.dc(Bench.number(eq[1])), Board.SHORT);
            }));
        }
        for (Fields.Field x : f.each("clock")) { // clock: IN1 2  (hertz, between 0 and the supply)
            plan.outside.add(LiveSpec.at(x, () -> {
                String[] w = x.value().split("\\s+");
                if (w.length < 2) {
                    throw new GuideException("a clock reads 'IN1 2' (its frequency in hertz)");
                }
                Waveform v = new Waveform();
                v.shape = Waveform.Shape.SQUARE;
                v.frequency = Bench.number(w[1].replaceAll("Hz$", ""));
                v.amplitude = vcc / 2;
                v.offset = vcc / 2;
                return new Outside(w[0], v, Board.SHORT);
            }));
        }
        for (Fields.Field x : f.each("wave")) { // wave: IN1 sine 1k 50m offset 2.5 behind 600
            plan.outside.add(LiveSpec.at(x, () -> {
                String[] w = x.value().split("\\s+");
                if (w.length < 4) {
                    throw new GuideException("a wave reads 'IN1 sine 1k 50m' (hertz, peak volts)");
                }
                Waveform v = new Waveform();
                v.shape = Waveform.Shape.valueOf(w[1].toUpperCase(Locale.ROOT));
                v.frequency = Bench.number(w[2]);
                v.amplitude = Bench.number(w[3]);
                double ohms = Board.SHORT;
                for (int i = 4; i + 1 < w.length; i += 2) {
                    switch (w[i]) {
                        case "offset" -> v.offset = Bench.number(w[i + 1]);
                        case "behind" -> ohms = Bench.number(w[i + 1]);
                        default -> throw new GuideException("a wave takes 'offset' and 'behind', not '" + w[i] + "'");
                    }
                }
                return new Outside(w[0], v, ohms);
            }));
        }
        for (Fields.Field x : f.each("load")) { // load: OUT1 1k   (to ground)
            plan.outside.add(LiveSpec.at(x, () -> {
                String[] w = x.value().split("\\s+");
                if (w.length < 2) {
                    throw new GuideException("a load reads 'OUT1 1k'");
                }
                return new Outside(w[0], Waveform.dc(0), Bench.number(w[1]));
            }));
        }
        for (Fields.Field x : f.each("station")) { // station: 610k 30m tone 440   (hertz, peak volts in the aerial)
            plan.stations.add(LiveSpec.at(x, () -> Airwaves.parse(x.value())));
        }
        plan.surroundings = new Surroundings(f.number("temperature", 20), f.number("light", 300), f.number("iron", 0));
        // name mistakes show up here, with the page's author, rather than on a reader's screen
        BoardBench probe = new BoardBench(plan);
        for (Outside o : plan.outside) {
            probe.pin(o.pin);
        }
        if (!plan.stations.isEmpty() && !probe.air.connected()) {
            throw new GuideException("a station needs a board with an AERIAL pin on a tuned circuit");
        }
        return plan;
    }

    /** A board drawn on the page with {@code part}, {@code trace} and {@code pin} lines. */
    private static BoardDesign drawn(Fields f, Layouts layouts) {
        if (!f.has("part")) {
            throw new GuideException("a demo needs a 'layout', a 'design' or 'part' lines");
        }
        Fields.Field sheet = f.field("sheet");
        if (sheet != null && !sheet.value().equals("chip")) {
            throw new GuideException("a sheet is a 'chip', or a board without this line");
        }
        BoardDesign d = sheet == null ? new BoardDesign() : BoardDesign.forChip();
        d.setSupplyVoltage(f.number("supply", sheet == null ? 12 : d.supplyVoltage()));
        for (Fields.Field x : f.all()) {
            LiveSpec.at(x, () -> {
                String[] w = x.value().split("\\s+");
                switch (x.key()) {
                    case "part" -> {
                        if (w.length < 3) {
                            throw new GuideException("a part reads 'R 4,2 down 1k'");
                        }
                        Kind kind = kind(w[0]);
                        int[] at = point(d, w[1]);
                        int dir = List.of("right", "down", "left", "up").indexOf(w[2]);
                        if (dir < 0) {
                            throw new GuideException("a part points right, down, left or up, not '" + w[2] + "'");
                        }
                        double value = w.length > 3 && !kind.hasText() ? Bench.number(w[3]) : d.defaultValue(kind);
                        String text = kind.hasText() && w.length > 3
                            ? String.join(" ", List.of(w).subList(3, w.length)) : "";
                        if (kind == Kind.MICROCONTROLLER) { // (one of the programs it comes with, by its name)
                            if (!ChipProgram.EXAMPLES.contains(text)) {
                                throw new GuideException("no program '" + text + "' (" + String.join(", ", ChipProgram.EXAMPLES) + ")");
                            }
                            text = ChipProgram.pack(ChipProgram.example(text));
                        }
                        if (kind.isCustom()) { // (one of the chips that come with the mod, by its name)
                            BoardDesign etched = layouts.get("dies/" + text);
                            if (etched == null) {
                                throw new GuideException("no chip '" + text + "' among the layouts in dies/");
                            }
                            text = ChipDesign.pack(etched);
                        }
                        Part p = new Part(kind, at[0], at[1], dir, value, 0, text);
                        if (!d.holds(p)) {
                            throw new GuideException("this part hangs over the board's edge");
                        }
                        d.addPart(p);
                    }
                    case "trace" -> {
                        if (w.length < 2) {
                            throw new GuideException("a trace reads '1,2 4,2 4,5'");
                        }
                        for (int i = 1; i < w.length; i++) {
                            int[] a = point(d, w[i - 1]);
                            int[] b = point(d, w[i]);
                            if (a[0] != b[0] && a[1] != b[1]) {
                                throw new GuideException("copper runs straight: " + w[i - 1] + " to " + w[i]);
                            }
                            int sx = Integer.signum(b[0] - a[0]), sy = Integer.signum(b[1] - a[1]);
                            int dir = sx > 0 ? 0 : sy > 0 ? 1 : sx < 0 ? 2 : 3;
                            for (int px = a[0], py = a[1]; px != b[0] || py != b[1]; px += sx, py += sy) {
                                d.addPart(new Part(Kind.WIRE, px, py, dir, 0));
                            }
                        }
                    }
                    case "pin" -> {
                        if (w.length < 2) {
                            throw new GuideException("a pin reads 'IN 1,6 CLK'");
                        }
                        PinKind kind;
                        try {
                            kind = PinKind.valueOf(w[0].toUpperCase(Locale.ROOT));
                        } catch (IllegalArgumentException e) {
                            throw new GuideException("no pin kind '" + w[0] + "' (VCC, GND, IN, OUT, AERIAL, EARTH)");
                        }
                        int[] at = point(d, w[1]);
                        d.addPin(new Pin(kind, 0, at[0], at[1], 0, w.length > 2 ? w[2] : ""));
                    }
                    default -> { }
                }
                return null;
            });
        }
        return d;
    }

    private static Kind kind(String name) {
        for (Kind k : Kind.values()) {
            if (k.code.equals(name) || k.name().equalsIgnoreCase(name)) {
                return k;
            }
        }
        throw new GuideException("there is no board part '" + name + "'");
    }

    private static int[] point(BoardDesign on, String text) {
        if (!text.matches("\\d+,\\d+")) {
            throw new GuideException("'" + text + "' is not a point (4,2)");
        }
        String[] xy = text.split(",");
        int x = Integer.parseInt(xy[0]), y = Integer.parseInt(xy[1]);
        if (!on.holds(x, y)) {
            throw new GuideException("'" + text + "' is off the board: it runs from 0,0 to " + (on.size() - 1) + "," + (on.size() - 1));
        }
        return new int[] {x, y};
    }

    static BoardDesign decode(String text) {
        try {
            return BoardDesign.decode(text);
        } catch (RuntimeException e) {
            throw new GuideException("this design can't be read: " + e.getMessage());
        }
    }

    private final Plan plan;
    private BoardDesign design;
    private Board board;
    private final Waveform[] waves;
    private final double[] ohms;
    /** What a click puts on each input: what the page drives it with, or the supply. */
    private final double[] high;
    private boolean hushed;
    private Surroundings surroundings;
    private final Airwaves air;
    private double time;
    private boolean melted;
    /** Push buttons a click holds down, until {@link #letGo}. */
    private final Set<Integer> held = new HashSet<>();
    private double shortestPeriod = Double.POSITIVE_INFINITY;

    BoardBench(Plan plan) {
        this.plan = plan;
        design = plan.design;
        surroundings = plan.surroundings;
        air = new Airwaves(plan.stations);
        waves = new Waveform[design.pins().size()];
        ohms = new double[waves.length];
        high = new double[waves.length];
        for (int i = 0; i < waves.length; i++) {
            Pin p = design.pins().get(i);
            waves[i] = Waveform.dc(p.kind() == PinKind.VCC ? design.supplyOf(p) : 0);
            ohms[i] = p.kind() == PinKind.VCC || p.kind() == PinKind.IN ? Board.SHORT : Board.OPEN;
        }
        for (Outside o : plan.outside) {
            int i = pin(o.pin);
            waves[i] = o.wave.copy();
            ohms[i] = o.ohms;
            if (o.wave.isAlternating()) {
                shortestPeriod = Math.min(shortestPeriod, 1 / o.wave.frequency);
            }
        }
        for (int i = 0; i < waves.length; i++) {
            high[i] = waves[i].offset != 0 ? waves[i].offset : design.supplyVoltage();
        }
        rebuild();
    }

    private void rebuild() {
        Board old = board;
        board = new Board(design);
        board.setSurroundings(surroundings);
        if (old != null) {
            for (int i = 0; i < design.parts().size(); i++) {
                board.setControl(i, old.control(i));
            }
            board.setRedstone(old.redstone());
        }
        if (board.hasCarrierBand()) {
            for (int i = 0; i < waves.length; i++) {
                if (design.pins().get(i).kind() == PinKind.AERIAL) {
                    air.connect(board, i);
                }
            }
        }
        melted = false;
        drive();
    }

    public BoardDesign design() {
        return design;
    }

    public Board board() {
        return board;
    }

    public boolean melted() {
        return melted;
    }

    @Override
    public double time() {
        return time;
    }

    @Override
    public boolean runs() {
        return board.runnable() && !melted;
    }

    @Override
    public void hush(boolean on) {
        hushed = on;
    }

    @Override
    public List<String> broken() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < design.parts().size(); i++) {
            if (board.partFailed(i)) {
                out.add(designator(design, i));
            }
        }
        if (melted) {
            out.add("a trace");
        }
        return out;
    }

    /** Valves whose heater isn't glowing yet, by name. */
    List<String> coldValves() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < design.parts().size(); i++) {
            Kind k = design.parts().get(i).kind();
            if ((k == Kind.TRIODE || k == Kind.PENTODE || k == Kind.THYRATRON) && board.lastIndicator(i, 0) < 0.5) {
                out.add(designator(design, i));
            }
        }
        return out;
    }

    @Override
    public List<String> problems() {
        List<String> out = new ArrayList<>();
        for (Board.Problem p : board.problems()) {
            out.add("the board can't run: " + p.name().toLowerCase(Locale.ROOT).replace('_', ' '));
        }
        return out;
    }

    // ---- names ----------------------------------------------------------------------

    /** Index of the pin called {@code name}; throws when there is none. */
    private int pin(String name) {
        int i = pinOrMinus(name);
        if (i < 0) {
            List<String> have = new ArrayList<>();
            for (Pin p : design.pins()) {
                have.add(p.name().isEmpty() ? p.label().replace(" ", "") : p.name());
            }
            throw new GuideException("the board has no pin '" + name + "'; it has " + String.join(", ", have));
        }
        return i;
    }

    private int pinOrMinus(String name) {
        int only = -1;
        int count = 0;
        for (int i = 0; i < design.pins().size(); i++) {
            Pin p = design.pins().get(i);
            if (p.label().replace(" ", "").equalsIgnoreCase(name) || p.name().equalsIgnoreCase(name)) {
                return i;
            }
            if (p.kind().name().equalsIgnoreCase(name)) {
                only = i;
                count++;
            }
        }
        return count == 1 ? only : -1;
    }

    /** The name a part goes by on this board: its kind's code and its number among them. */
    public static String designator(BoardDesign d, int index) {
        Kind k = d.parts().get(index).kind();
        int n = 1;
        for (int i = 0; i < index; i++) {
            if (d.parts().get(i).kind() == k) {
                n++;
            }
        }
        return k.code + n;
    }

    private int part(String name) {
        for (int i = 0; i < design.parts().size(); i++) {
            Kind k = design.parts().get(i).kind();
            if (k != Kind.WIRE && name.startsWith(k.code) && designator(design, i).equals(name)) {
                return i;
            }
        }
        return -1;
    }

    private static String[] split(String name) {
        int dot = name.indexOf('.');
        return dot < 0 ? new String[] {name, ""} : new String[] {name.substring(0, dot), name.substring(dot + 1)};
    }

    @Override
    public double get(String name) {
        String[] n = split(name);
        switch (name) {
            case "time" -> {
                return time;
            }
            case "light" -> {
                return surroundings.lux();
            }
            case "temperature" -> {
                return surroundings.ambientCelsius();
            }
            case "iron" -> {
                return surroundings.ferrous();
            }
            case "redstone" -> {
                return board.redstone() ? 1 : 0;
            }
            case "aerial.amps" -> {
                return air.amps();
            }
            case "aerial.watts" -> {
                return air.watts();
            }
            case "carrier" -> { // where the board's band is, hertz
                return board.hasCarrierBand() ? board.carrierBand().frequency() : 0;
            }
            case "tuned" -> { // where its tuned circuit rings, hertz
                double f = board.naturalFrequency();
                return Double.isNaN(f) ? 0 : f;
            }
            case "supply.amps" -> {
                return board.runnable() ? board.supplyCurrent() : 0;
            }
            default -> { }
        }
        Airwaves.Station station = station(n[0]);
        if (station != null) {
            return switch (n[1]) {
                case "", "on" -> station.on ? 1 : 0;
                case "volts" -> station.volts;
                case "frequency" -> station.frequency;
                default -> throw new GuideException("a station has on, volts and frequency, not '" + n[1] + "'");
            };
        }
        int part = part(n[0]);
        int pin = pinOrMinus(n[0]);
        if (pin >= 0 && (part < 0 || n[1].isEmpty())) {
            return switch (n[1]) {
                case "", "volts" -> board.runnable() ? board.pinVoltage(pin) : 0;
                case "amps" -> board.runnable() ? board.pinCurrent(pin) : 0;
                case "drive" -> waves[pin].offset;
                case "ohms" -> ohms[pin];
                case "frequency" -> waves[pin].frequency;
                case "amplitude" -> waves[pin].amplitude;
                default -> throw new GuideException("a pin has volts, amps, drive, ohms, frequency and amplitude, not '" + n[1] + "'");
            };
        }
        if (part < 0) {
            throw new GuideException("nothing on the board is called '" + n[0] + "'");
        }
        Part p = design.parts().get(part);
        return switch (n[1]) {
            case "amps" -> board.runnable() ? board.partCurrent(part) : 0;
            case "volts" -> {
                int[][] t = p.terminals();
                yield board.runnable() ? board.probe(t[0][0], t[0][1]) - board.probe(t[1][0], t[1][1]) : 0;
            }
            case "carrier" -> { // peak volts of carrier on its first lead
                int[] t = p.terminals()[0];
                yield board.carrierAt(t[0], t[1]);
            }
            case "watts" -> Math.abs(get(n[0] + ".amps") * get(n[0] + ".volts"));
            case "glow" -> board.lastIndicator(part, 0);
            case "value" -> p.value();
            case "failed" -> board.partFailed(part) ? 1 : 0;
            case "", "set" -> board.control(part);
            case "digit" -> board.partMemory(part);
            default -> throw new GuideException("a part has amps, volts, watts, carrier, glow, value, set, digit and failed, not '"
                + n[1] + "'");
        };
    }

    @Override
    public void set(String name, double value) {
        switch (name) {
            case "light" -> surroundings = new Surroundings(surroundings.ambientCelsius(), value, surroundings.ferrous());
            case "temperature" -> surroundings = new Surroundings(value, surroundings.lux(), surroundings.ferrous());
            case "iron" -> surroundings = new Surroundings(surroundings.ambientCelsius(), surroundings.lux(), value);
            case "redstone" -> {
                board.setRedstone(value >= 0.5);
                return;
            }
            default -> {
                setPart(name, value);
                return;
            }
        }
        board.setSurroundings(surroundings);
    }

    /** The station called {@code name}: {@code station} is the first, {@code station2} the second; else null. */
    private Airwaves.Station station(String name) {
        if (!name.matches("station\\d*")) {
            return null;
        }
        int i = name.length() == 7 ? 0 : Integer.parseInt(name.substring(7)) - 1;
        if (i < 0 || i >= air.stations.size()) {
            throw new GuideException("there is no " + name + " on the air");
        }
        return air.stations.get(i);
    }

    private void setPart(String name, double value) {
        String[] n = split(name);
        Airwaves.Station station = station(n[0]);
        if (station != null) {
            switch (n[1]) {
                case "", "on" -> station.on = value >= 0.5;
                case "volts" -> station.volts = value;
                case "frequency" -> station.frequency = value;
                default -> throw new GuideException("a station's on, volts and frequency can be set, not '" + n[1] + "'");
            }
            return;
        }
        int part = part(n[0]);
        int pin = pinOrMinus(n[0]);
        if (pin >= 0 && (part < 0 || n[1].isEmpty())) {
            switch (n[1]) {
                case "", "drive", "volts" -> waves[pin] = Waveform.dc(value);
                case "ohms" -> ohms[pin] = value;
                case "frequency" -> {
                    waves[pin].frequency = value;
                    shortestPeriod = 1 / value;
                }
                case "amplitude" -> waves[pin].amplitude = value;
                default -> throw new GuideException("a pin's volts, ohms, frequency and amplitude can be set, not '"
                    + n[1] + "'");
            }
            drive();
            return;
        }
        if (part < 0) {
            throw new GuideException("nothing on the board is called '" + n[0] + "'");
        }
        Part p = design.parts().get(part);
        switch (n[1]) {
            case "value" -> {
                double v = p.kind().clampValue(value);
                if (v != p.value()) {
                    BoardDesign next = design.copy();
                    next.setPart(part, p.withValue(v));
                    design = next;
                    rebuild();
                }
            }
            case "", "set" -> {
                if (!p.kind().isControl()) {
                    throw new GuideException(n[0] + " is not worked by hand; set its .value");
                }
                board.setControl(part, value);
            }
            default -> throw new GuideException("a part's value can be set, not '" + n[1] + "'");
        }
    }

    @Override
    public String unit(String name) {
        String[] n = split(name);
        if (name.equals("light")) {
            return "lux";
        }
        if (name.equals("temperature")) {
            return "\u00b0C";
        }
        if (name.equals("time")) {
            return "s";
        }
        if (name.equals("carrier") || name.equals("tuned")) {
            return "Hz";
        }
        if (n[1].equals("value") && part(n[0]) >= 0) {
            return design.parts().get(part(n[0])).kind().unit;
        }
        return switch (n[1]) {
            case "amps" -> "A";
            case "volts", "drive", "amplitude", "carrier" -> "V";
            case "watts" -> "W";
            case "ohms" -> "\u03a9";
            case "frequency" -> "Hz";
            default -> pinOrMinus(n[0]) >= 0 && n[1].isEmpty() ? "V" : "";
        };
    }

    // ---- hands on the board --------------------------------------------------------

    /** A click on part {@code index}: works a switch or a button, closes a redstone relay, or swaps a failed part. */
    public boolean poke(int index) {
        if (index < 0 || index >= design.parts().size()) {
            return false;
        }
        if (melted || board.partFailed(index)) {
            rebuild();
            return true;
        }
        Kind k = design.parts().get(index).kind();
        if (k == Kind.REDSTONE_RELAY) {
            board.setRedstone(!board.redstone());
            return true;
        }
        if (!k.isControl() || k.isContinuousControl()) {
            return false;
        }
        double now = board.control(index);
        if (k.isMomentary()) {
            board.setControl(index, 1);
            held.add(index);
        } else {
            board.setControl(index, now >= 0.5 ? 0 : 1);
        }
        return true;
    }

    /** Whether part {@code index} is a knob that can be turned: by dragging it, {@link #turn}. */
    public boolean isKnob(int index) {
        return index >= 0 && index < design.parts().size() && !melted && !board.partFailed(index)
            && design.parts().get(index).kind().isContinuousControl();
    }

    /** Where knob {@code index} stands, 0 to 1. */
    public double knob(int index) {
        return board.control(index);
    }

    public void turn(int index, double to) {
        board.setControl(index, Math.round(Math.max(0, Math.min(1, to)) * 1000) / 1000.0);
    }

    /**
     * A click on input pin {@code pin}: between 0 V and what the page drives it with, or the
     * board's supply if that is nothing. (The supply on a 6.3 V heater would burn it out.)
     */
    public boolean pokePin(int pin) {
        if (design.pins().get(pin).kind() != PinKind.IN || waves[pin].isAlternating()) {
            return false;
        }
        waves[pin] = Waveform.dc(waves[pin].offset / high[pin] > 0.5 ? 0 : high[pin]);
        drive();
        return true;
    }

    /** Lets go of every push button held by {@link #poke} (called a moment after, in the reader's time). */
    public void letGo() {
        for (int i : held) {
            board.setControl(i, 0);
        }
        held.clear();
    }

    public boolean holding() {
        return !held.isEmpty();
    }

    // ---- running -------------------------------------------------------------------

    private void drive() {
        for (int i = 0; i < waves.length; i++) {
            board.setPinDrive(i, hushed ? waves[i].offset : waves[i].value(time), ohms[i]);
        }
    }

    @Override
    public void advance(double seconds, long deadline) {
        if (!runs()) {
            return;
        }
        double end = time + seconds;
        double step = hushed ? 0.05 : Math.min(0.05, shortestPeriod / 48);
        while (time < end - 1e-12 && (System.nanoTime() < deadline || deadline == Long.MAX_VALUE)) {
            double h = Math.min(step, end - time);
            drive();
            air.tune();
            double covered = board.circuit().advance(h, deadline).covered();
            if (covered <= 0) {
                break;
            }
            time += covered;
            Copper copper = board.copper();
            if (copper != null && copper.update(covered).length > 0) {
                melted = true;
                break;
            }
        }
        board.tickRadio();
        board.takeIndicators();
    }
}
