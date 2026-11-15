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
package io.github.bernasdzn.voltaic.solver.board;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A circuit board as drawn on the drafting table: parts and wires laid on a grid of
 * points, and pins: points that are terminals of the placed board, as many as the
 * design needs, each where it sits on the board.
 *
 * <p>Two-terminal parts and wires lie on the edge from a point to its neighbour in
 * one of four directions; the direction also sets polarity (a diode's anode is at
 * the first point). A transistor sits on a point with its gate, drain and source on
 * three neighbours, rotated by its direction.
 *
 * <p>Designs travel as a compact text ({@link #encode}/{@link #decode}) on items and
 * in packets.
 */
public final class BoardDesign {
    public static final int WIDTH = 16;
    public static final int HEIGHT = 12;
    /** Most pins a board can have: each is a terminal for a wire. */
    public static final int MAX_PINS = 32;
    /** Most copper layers a board can have. */
    public static final int MAX_LAYERS = 4;
    private static final String MAGIC = "VB2";
    private static final String MAGIC_V1 = "VB1";

    public enum Kind {
        WIRE("W", 0, "", 0, 0), RESISTOR("R", 10_000, "\u03a9", 1, 1e9), CAPACITOR("C", 1e-6, "F", 1e-12, 1),
        INDUCTOR("L", 0.1, "H", 1e-6, 10),
        /** Value: breakdown voltage, 0 for an ordinary diode, else a Zener. */
        DIODE("D", 0, "V", 0, 1000),
        /** Value: transconductance parameter beta, in A/V\u00b2. */
        NMOS("N", 1e-3, "A/V\u00b2", 1e-5, 10), PMOS("P", 1e-3, "A/V\u00b2", 1e-5, 10),
        /** A wire link that hops over the traces between its ends. Value: its span, 2 to 5 points. */
        JUMPER("J", 2, "", 2, 5),
        /** A plated hole joining every copper layer at its point (double-sided and multilayer boards). */
        VIA("X", 0, "", 0, 0),
        /** A toggle switch between its two points, thrown by hand on the placed board. Starts open. */
        SWITCH("S", 0, "", 0, 0),
        /** A push button between its two points: closed only while it is held down. */
        BUTTON("B", 0, "", 0, 0),
        /**
         * A potentiometer: a track of {@code value} ohms from its first point to its third,
         * two steps along its direction, with the wiper on the point between. Turned by hand.
         */
        POT("T", 10_000, "\u03a9", 10, 1e7);

        public final String code;
        public final double defaultValue;
        /** Unit of the value, for display. */
        public final String unit;
        public final double minValue;
        public final double maxValue;

        Kind(String code, double defaultValue, String unit, double minValue, double maxValue) {
            this.code = code;
            this.defaultValue = defaultValue;
            this.unit = unit;
            this.minValue = minValue;
            this.maxValue = maxValue;
        }

        /** Whether the part has a value to set. */
        public boolean hasValue() {
            return this != WIRE && this != JUMPER && this != VIA && this != SWITCH && this != BUTTON;
        }

        /** Whether a hand works it on the placed board (a switch, button or potentiometer). */
        public boolean isControl() {
            return this == SWITCH || this == BUTTON || this == POT;
        }

        /**
         * Whether the part is copper on one layer (a trace). Everything else goes through
         * the board, so its leads touch every layer at their points.
         */
        public boolean isTrace() {
            return this == WIRE;
        }

        /** Clamps a value into this kind's range (a Zener below 1 V is an ordinary diode). */
        public double clampValue(double v) {
            if (this == DIODE && v < 1) {
                return 0;
            }
            return Math.max(minValue, Math.min(maxValue, v));
        }

        public boolean isTransistor() {
            return this == NMOS || this == PMOS;
        }

        static Kind of(String code) {
            for (Kind k : values()) {
                if (k.code.equals(code)) {
                    return k;
                }
            }
            throw new IllegalArgumentException("unknown part " + code);
        }
    }

    public enum PinKind {
        VCC("V"), GND("G"), IN("I"), OUT("O");

        public final String code;

        PinKind(String code) {
            this.code = code;
        }

        static PinKind of(String code) {
            for (PinKind k : values()) {
                if (k.code.equals(code)) {
                    return k;
                }
            }
            throw new IllegalArgumentException("unknown pin " + code);
        }
    }

    /** Unit steps for directions 0..3: right, down, left, up. */
    public static final int[] DX = {1, 0, -1, 0};
    public static final int[] DY = {0, 1, 0, -1};

    /**
     * A part. For a two-terminal part, terminal 0 is at (x, y) and terminal 1 one step in
     * direction {@code dir}. For a transistor, (x, y) is its body and its gate, drain and
     * source are the neighbours at directions dir+2, dir+3 and dir+1 (left, up and down
     * when dir is 0). A potentiometer's ends are at (x, y) and two steps along {@code dir},
     * its wiper one step along.
     */
    public record Part(Kind kind, int x, int y, int dir, double value, int layer) {
        public Part {
            if (dir < 0 || dir > 3) {
                throw new IllegalArgumentException("direction " + dir);
            }
            if (layer < 0 || layer >= MAX_LAYERS || layer > 0 && !kind.isTrace()) {
                throw new IllegalArgumentException("layer " + layer);
            }
        }

        /** A part on layer 0 (the only layer of a single-sided board). */
        public Part(Kind kind, int x, int y, int dir, double value) {
            this(kind, x, y, dir, value, 0);
        }

        /** Grid points of its terminals: two for a two-terminal part, gate, drain, source for a transistor. */
        public int[][] terminals() {
            if (kind.isTransistor()) {
                int g = (dir + 2) & 3, d = (dir + 3) & 3, s = (dir + 1) & 3;
                return new int[][] {{x + DX[g], y + DY[g]}, {x + DX[d], y + DY[d]}, {x + DX[s], y + DY[s]}};
            }
            if (kind == Kind.VIA) {
                return new int[][] {{x, y}};
            }
            if (kind == Kind.POT) {
                return new int[][] {{x, y}, {x + DX[dir], y + DY[dir]}, {x + 2 * DX[dir], y + 2 * DY[dir]}};
            }
            if (kind == Kind.JUMPER) {
                int span = (int) Math.round(kind.clampValue(value));
                return new int[][] {{x, y}, {x + DX[dir] * span, y + DY[dir] * span}};
            }
            return new int[][] {{x, y}, {x + DX[dir], y + DY[dir]}};
        }
    }

    /**
     * A pin: a terminal on the placed board at point (x, y), where wires attach.
     * {@code index} numbers the pins of each kind from 1, for their labels ("IN 2").
     */
    public record Pin(PinKind kind, int index, int x, int y) {
        /** Its label: the kind, and its number when it has one. */
        public String label() {
            return index > 0 ? kind.name() + " " + index : kind.name();
        }
    }

    private final List<Part> parts = new ArrayList<>();
    private final List<Pin> pins = new ArrayList<>();
    private double supplyVoltage = 12;
    private int layers = 1;
    private String name = "";

    public List<Part> parts() {
        return Collections.unmodifiableList(parts);
    }

    public List<Pin> pins() {
        return Collections.unmodifiableList(pins);
    }

    public void addPart(Part p) {
        parts.add(p);
    }

    public boolean removePart(Part p) {
        return parts.remove(p);
    }

    /**
     * Adds a pin, replacing any pin at its point. A pin numbered 0 takes the lowest
     * number its kind hasn't used. Returns the pin as added, or null when the board
     * already has {@link #MAX_PINS} pins.
     */
    public Pin addPin(Pin p) {
        int px = p.x(), py = p.y();
        pins.removeIf((q) -> q.x() == px && q.y() == py);
        if (pins.size() >= MAX_PINS) {
            return null;
        }
        if (p.index() <= 0) {
            int n = 1;
            while (pinNumbered(p.kind(), n)) {
                n++;
            }
            p = new Pin(p.kind(), n, p.x(), p.y());
        }
        pins.add(p);
        return p;
    }

    private boolean pinNumbered(PinKind kind, int n) {
        for (Pin q : pins) {
            if (q.kind() == kind && q.index() == n) {
                return true;
            }
        }
        return false;
    }

    public boolean removePin(Pin p) {
        return pins.remove(p);
    }

    /** The supply voltage the board is designed for. Below 80 % of it the board browns out. */
    public double supplyVoltage() {
        return supplyVoltage;
    }

    public void setSupplyVoltage(double v) {
        this.supplyVoltage = v;
    }

    /** Copper layers: 1 (single-sided), 2 (double-sided) or 4 (multilayer). */
    public int layers() {
        return layers;
    }

    public void setLayers(int layers) {
        if (layers != 1 && layers != 2 && layers != MAX_LAYERS) {
            throw new IllegalArgumentException("layers " + layers);
        }
        this.layers = layers;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name.replace("|", "").replace(";", "");
    }

    public static boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT;
    }

    /** Whether every terminal of a part lands on the board. */
    public static boolean fits(Part p) {
        for (int[] t : p.terminals()) {
            if (!inBounds(t[0], t[1])) {
                return false;
            }
        }
        return !p.kind().isTransistor() || inBounds(p.x(), p.y());
    }

    /** Pin at a point, or null. */
    public Pin pinAt(int x, int y) {
        for (Pin p : pins) {
            if (p.x() == x && p.y() == y) {
                return p;
            }
        }
        return null;
    }

    public int partCount(Kind kind) {
        int n = 0;
        for (Part p : parts) {
            if (p.kind() == kind) {
                n++;
            }
        }
        return n;
    }

    private static final String PREFIXES = "pnum kMG";
    private static final double[] SCALES = {1e-12, 1e-9, 1e-6, 1e-3, 1, 1e3, 1e6, 1e9};

    /**
     * Reads a value with an optional SI prefix, as engineers write them: "4.7k", "100n",
     * "2u2" (2.2 micro), "1M". Unit letters after the prefix are ignored. Returns NaN if
     * it can't be read.
     */
    public static double parseValue(String text) {
        String t = text.trim().replace("\u00b5", "u").replace(" ", "");
        int i = 0;
        while (i < t.length() && (Character.isDigit(t.charAt(i)) || t.charAt(i) == '.')) {
            i++;
        }
        if (i == 0) {
            return Double.NaN;
        }
        String number = t.substring(0, i);
        double scale = 1;
        if (i < t.length()) {
            int p = PREFIXES.indexOf(t.charAt(i));
            if (p >= 0 && t.charAt(i) != ' ') {
                scale = SCALES[p];
                // "4k7" style: digits after the prefix are the decimals
                int j = i + 1;
                while (j < t.length() && Character.isDigit(t.charAt(j))) {
                    j++;
                }
                if (j > i + 1 && !number.contains(".")) {
                    number = number + "." + t.substring(i + 1, j);
                }
            }
        }
        try {
            return Double.parseDouble(number) * scale;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** Formats a value with an SI prefix and three significant figures: 4700 -> "4.7k". */
    public static String formatValue(double v) {
        if (v == 0) {
            return "0";
        }
        double a = Math.abs(v);
        int p = 4;
        while (p > 0 && a < SCALES[p] * 0.9995) {
            p--;
        }
        while (p < SCALES.length - 1 && a >= SCALES[p + 1] * 0.9995) {
            p++;
        }
        String n = String.format(Locale.ROOT, "%.3g", v / SCALES[p]);
        if (n.contains(".")) {
            n = n.replaceAll("0+$", "").replaceAll("\\.$", "");
        }
        return n + (p == 4 ? "" : String.valueOf(PREFIXES.charAt(p)));
    }

    public BoardDesign copy() {
        return decode(encode());
    }

    public String encode() {
        StringBuilder sb = new StringBuilder(MAGIC).append('|')
            .append(String.format(Locale.ROOT, "%s", supplyVoltage)).append('|').append(name).append('|')
            .append(layers).append('|');
        for (int i = 0; i < parts.size(); i++) {
            Part p = parts.get(i);
            if (i > 0) {
                sb.append(';');
            }
            sb.append(p.kind().code).append(',').append(p.x()).append(',').append(p.y()).append(',')
                .append(p.dir()).append(',').append(String.format(Locale.ROOT, "%s", p.value()));
            if (p.layer() != 0) {
                sb.append(',').append(p.layer());
            }
        }
        sb.append('|');
        for (int i = 0; i < pins.size(); i++) {
            Pin p = pins.get(i);
            if (i > 0) {
                sb.append(';');
            }
            sb.append(p.kind().code).append(',').append(p.index()).append(',').append(p.x()).append(',').append(p.y());
        }
        return sb.toString();
    }

    /** Reads {@link #encode}'s text. Throws IllegalArgumentException on anything malformed. */
    public static BoardDesign decode(String text) {
        String[] f = text.split("\\|", -1);
        if (f.length == 5 && f[0].equals(MAGIC_V1)) {
            // version 1 had no layer count: insert it
            f = new String[] {MAGIC, f[1], f[2], "1", f[3], f[4]};
        }
        if (f.length != 6 || !f[0].equals(MAGIC)) {
            throw new IllegalArgumentException("not a board design");
        }
        BoardDesign d = new BoardDesign();
        try {
            d.supplyVoltage = Double.parseDouble(f[1]);
            d.name = f[2];
            d.setLayers(Integer.parseInt(f[3]));
            f = new String[] {f[0], f[1], f[2], f[4], f[5]};
            if (!f[3].isEmpty()) {
                for (String s : f[3].split(";")) {
                    String[] p = s.split(",");
                    Part part = new Part(Kind.of(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]),
                        Integer.parseInt(p[3]), Double.parseDouble(p[4]), p.length > 5 ? Integer.parseInt(p[5]) : 0);
                    if (part.layer() >= d.layers) {
                        throw new IllegalArgumentException("part on a missing layer: " + s);
                    }
                    if (!fits(part) || !(part.value() >= 0) || Double.isInfinite(part.value())) {
                        throw new IllegalArgumentException("part off the board: " + s);
                    }
                    d.parts.add(part);
                }
            }
            if (!f[4].isEmpty()) {
                for (String s : f[4].split(";")) {
                    String[] p = s.split(",");
                    Pin pin = new Pin(PinKind.of(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                    if (!inBounds(pin.x(), pin.y()) || pin.index() < 0 || pin.index() > 999
                        || d.pins.size() >= MAX_PINS || d.pinAt(pin.x(), pin.y()) != null) {
                        throw new IllegalArgumentException("bad pin: " + s);
                    }
                    d.pins.add(pin);
                }
            }
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("malformed board design: " + e.getMessage(), e);
        }
        if (!(d.supplyVoltage > 0) || d.supplyVoltage > 1000 || d.parts.size() > WIDTH * HEIGHT * 2) {
            throw new IllegalArgumentException("malformed board design");
        }
        return d;
    }
}
